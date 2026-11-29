package com.company.sms.module.otp.service.impl;

import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;
import com.company.sms.common.PhoneTools;
import com.company.sms.common.model.SmsType;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.otp.model.OtpSendCommand;
import com.company.sms.module.otp.model.SmsVerifyRecord;
import com.company.sms.module.otp.mapper.VerifyRecordMapper;
import com.company.sms.module.otp.model.VerifyResult;
import com.company.sms.module.send.model.SendOutcome;
import com.company.sms.module.send.model.SendRequest;
import com.company.sms.infra.crypto.SecretCipher;
import com.company.sms.module.otp.service.OtpService;
import com.company.sms.module.send.service.SendService;
import com.company.sms.module.template.service.TemplateService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class OtpServiceImpl implements OtpService {

    private static final long VERIFY_OK = 1;
    private static final long VERIFY_EXPIRED = 0;
    private static final long VERIFY_LOCKED = -1;

    private final SendService sendService;
    private final TemplateService templates;
    private final StringRedisTemplate redis;
    private final DefaultRedisScript<List> verifyScript;
    private final ObjectMapper json;
    private final VerifyRecordMapper audit;
    private final Clock clock;
    private final SecretCipher cipher;
    private final String pepper;
    private final int ttlSeconds;
    private final int maxAttempts;
    private final SecureRandom random = new SecureRandom();

    @Autowired
    public OtpServiceImpl(SendService sendService, TemplateService templates, StringRedisTemplate redis,
                      @Value("${sms.otp.ttl-seconds}") int ttlSeconds,
                      @Value("${sms.otp.max-attempts}") int maxAttempts,
                      @Value("${sms.crypto.phone-pepper}") String pepper,
                      ObjectMapper json, VerifyRecordMapper audit, SecretCipher cipher, Clock clock) {
        this(sendService, templates, redis, loadVerifyScript(), json, audit, clock, cipher, pepper,
            ttlSeconds, maxAttempts);
    }

    OtpServiceImpl(SendService sendService, TemplateService templates, StringRedisTemplate redis,
               DefaultRedisScript<List> verifyScript, ObjectMapper json, VerifyRecordMapper audit,
               Clock clock, SecretCipher cipher, String pepper, int ttlSeconds, int maxAttempts) {
        this.sendService = sendService;
        this.templates = templates;
        this.redis = redis;
        this.verifyScript = verifyScript;
        this.json = json;
        this.audit = audit;
        this.clock = clock;
        this.cipher = cipher;
        this.pepper = pepper;
        this.ttlSeconds = ttlSeconds;
        this.maxAttempts = maxAttempts;
    }

    @Override
    public SendOutcome send(SmsApp app, OtpSendCommand command) {
        // 幂等重试不得覆盖已下发的验证码
        Optional<SendOutcome> replay = sendService.findReplay(app.id, command.requestId(),
            command.phone(), command.templateId());
        if (replay.isPresent()) {
            return replay.get();
        }
        long templateId = parseTemplateId(command.templateId());
        templates.require(app.id, templateId, SmsType.VERIFY);

        String code = String.format("%06d", random.nextInt(1_000_000));
        String salt = UUID.randomUUID().toString().replace("-", "");
        String key = key(app.id, command.scene(), PhoneTools.hash(command.phone(), pepper));
        Map<String, Object> value = Map.of("codeHash", sha256(code, salt), "salt", salt, "attempts", 0);
        redis.opsForValue().set(key, write(value), Duration.ofSeconds(ttlSeconds));
        SendOutcome outcome;
        try {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("code", code);
            outcome = sendService.send(app, new SendRequest(command.requestId(), command.phone(),
                command.templateId(), params, command.scene(), command.captchaToken(),
                command.requestIp()));
        } catch (RuntimeException e) {
            redis.delete(key);
            audit(app, command.phone(), command.scene(), "SEND", "FAIL");
            throw e;
        }
        audit(app, command.phone(), command.scene(), "SEND", "OK");
        return outcome;
    }

    @Override
    public VerifyResult verify(SmsApp app, String phone, String scene, String code) {
        String key = key(app.id, scene, PhoneTools.hash(phone, pepper));
        String raw = redis.opsForValue().get(key);
        if (raw == null) {
            return result(false, ErrorCode.OTP_EXPIRED, 0);
        }
        try {
            JsonNode node = json.readTree(raw);
            String codeHash = sha256(code, node.path("salt").asText());
            List<?> outcome = redis.execute(verifyScript, List.of(key), codeHash,
                String.valueOf(maxAttempts));
            if (outcome == null || outcome.size() < 2) {
                throw new IllegalStateException("bad otp verify result");
            }
            long status = ((Number) outcome.get(0)).longValue();
            if (status == VERIFY_OK) {
                audit(app, phone, scene, "VERIFY", "OK");
                return result(true, null, 0);
            }
            if (status == VERIFY_EXPIRED) {
                audit(app, phone, scene, "VERIFY", "EXPIRED");
                return result(false, ErrorCode.OTP_EXPIRED, 0);
            }
            if (status == VERIFY_LOCKED) {
                audit(app, phone, scene, "VERIFY", "LOCKED");
                return result(false, ErrorCode.OTP_LOCKED, 0);
            }
            int attempts = ((Number) outcome.get(1)).intValue();
            audit(app, phone, scene, "VERIFY", "FAIL");
            return result(false, ErrorCode.OTP_CODE_ERROR, maxAttempts - attempts);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR);
        }
    }

    private static DefaultRedisScript<List> loadVerifyScript() {
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("lua/otp_verify.lua"));
        script.setResultType(List.class);
        return script;
    }

    private long parseTemplateId(String templateId) {
        try {
            return Long.parseLong(templateId);
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "templateId 非法");
        }
    }

    private VerifyResult result(boolean ok, ErrorCode errorCode, int remaining) {
        return new VerifyResult(ok, errorCode, remaining);
    }

    private String key(long appId, String scene, String phoneHash) {
        return "otp:" + appId + ":" + scene + ":" + phoneHash;
    }

    private String sha256(String code, String salt) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest((code + ":" + salt).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String write(Map<String, Object> value) {
        try {
            return json.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private void audit(SmsApp app, String phone, String scene, String action, String result) {
        SmsVerifyRecord record = new SmsVerifyRecord();
        record.appId = app.id;
        record.phoneEnc = cipher.encrypt(phone);
        record.phoneMask = PhoneTools.mask(phone);
        record.phoneHash = PhoneTools.hash(phone, pepper);
        record.scene = scene;
        record.action = action;
        record.result = result;
        audit.insert(record);
    }
}
