package com.company.sms.module.send.service.impl;

import com.company.sms.module.channel.spi.SmsChannelAdapter;
import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;
import com.company.sms.common.PhoneTools;
import com.company.sms.common.model.*;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.send.guard.FrequencyGuard;
import com.company.sms.module.send.guard.GuardContext;
import com.company.sms.module.send.guard.GuardResult;
import com.company.sms.module.send.model.RouteTarget;
import com.company.sms.module.send.support.MessageIdGenerator;
import com.company.sms.module.send.model.SendOutcome;
import com.company.sms.module.send.mapper.SendRecordMapper;
import com.company.sms.module.send.model.SendRequest;
import com.company.sms.module.send.model.SmsSendRecord;
import com.company.sms.module.stats.support.StatsCounter;
import com.company.sms.module.template.model.SmsTemplate;
import com.company.sms.infra.crypto.SecretCipher;
import com.company.sms.module.blacklist.service.BlacklistService;
import com.company.sms.module.captcha.service.CaptchaTokenService;
import com.company.sms.module.send.service.RoutingService;
import com.company.sms.module.send.service.SendService;
import com.company.sms.module.template.service.TemplateService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SendServiceImpl implements SendService {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\w+)}");
    private static final int MAX_ATTEMPTS = 2;

    private final TemplateService templates;
    private final RoutingService routing;
    private final BlacklistService blacklist;
    private final FrequencyGuard frequencyGuard;
    private final CaptchaTokenService captchaTokens;
    private final SendRecordMapper records;
    private final Map<Provider, SmsChannelAdapter> adapters;
    private final SecretCipher cipher;
    private final String pepper;
    private final Optional<StatsCounter> stats;
    private final ObjectMapper json = new ObjectMapper();

    public SendServiceImpl(TemplateService templates, RoutingService routing, BlacklistService blacklist,
                       FrequencyGuard frequencyGuard, CaptchaTokenService captchaTokens,
                       SendRecordMapper records, List<SmsChannelAdapter> adapterList,
                       SecretCipher cipher, @Value("${sms.crypto.phone-pepper}") String pepper,
                       Optional<StatsCounter> stats) {
        this.templates = templates;
        this.routing = routing;
        this.blacklist = blacklist;
        this.frequencyGuard = frequencyGuard;
        this.captchaTokens = captchaTokens;
        this.records = records;
        this.cipher = cipher;
        this.pepper = pepper;
        this.stats = stats;
        Map<Provider, SmsChannelAdapter> map = new EnumMap<>(Provider.class);
        adapterList.forEach(a -> map.put(a.provider(), a));
        this.adapters = map;
    }

    @Override
    public SendOutcome send(SmsApp app, SendRequest req) {
        SmsTemplate template = templates.requireEnabled(app.id, parseTemplateId(req.templateId()));
        SmsType type = SmsType.valueOf(template.type);
        String phoneHash = PhoneTools.hash(req.phone(), pepper);

        SmsSendRecord existing = records.findByRequest(app.id, req.requestId());
        if (existing != null) {
            if (!existing.phoneHash.equals(phoneHash) || !existing.templateId.equals(template.id)
                || !paramsEqual(existing.params, req.params())) {
                throw new BizException(ErrorCode.IDEMPOTENT_CONFLICT);
            }
            return new SendOutcome(existing.messageId, existing.status);
        }

        // 1) 人机校验令牌
        if (app.captchaMode != null && !"OFF".equals(app.captchaMode)) {
            if (type == SmsType.VERIFY || (req.captchaToken() != null && !req.captchaToken().isBlank())) {
                if (!captchaTokens.consume(app.id, phoneHash, req.scene(), req.captchaToken())) {
                    throw new BizException(ErrorCode.TOKEN_INVALID);
                }
            }
        }
        // 2) 黑名单
        if (blacklist.isBlocked(app.id, phoneHash, type)) {
            throw new BizException(ErrorCode.BLACKLISTED);
        }
        // 3) 频控
        GuardResult guard = frequencyGuard.check(new GuardContext(app.id, type, phoneHash,
            req.scene() == null ? req.templateId() : req.scene(), app.qpsLimit, quotaOf(app, type)));
        if (!guard.allowed()) {
            throw new BizException(guard.denyCode());
        }
        // 4) 模板参数校验
        validateParams(template.content, req.params());
        // 5) 落记录（PENDING）
        SmsSendRecord record = new SmsSendRecord();
        record.messageId = MessageIdGenerator.next();
        record.requestId = req.requestId();
        record.appId = app.id;
        record.templateId = template.id;
        record.type = type.name();
        record.phoneEnc = cipher.encrypt(req.phone());
        record.phoneMask = PhoneTools.mask(req.phone());
        record.phoneHash = phoneHash;
        record.params = toJson(req.params());
        record.status = "PENDING";
        record.requestIp = req.requestIp();
        try {
            records.insert(record);
        } catch (DuplicateKeyException e) {
            SmsSendRecord duplicate = records.findByRequest(app.id, req.requestId());
            if (duplicate == null) {
                throw e;
            }
            if (!duplicate.phoneHash.equals(phoneHash) || !duplicate.templateId.equals(template.id)
                || !paramsEqual(duplicate.params, req.params())) {
                throw new BizException(ErrorCode.IDEMPOTENT_CONFLICT);
            }
            return new SendOutcome(duplicate.messageId, duplicate.status);
        }
        // 6) 路由与故障切换
        List<RouteTarget> candidates = routing.candidates(app, template.id);
        if (candidates.isEmpty()) {
            records.markFailed(record.id, ErrorCode.CHANNEL_UNAVAILABLE.name(), "no bound channel");
            stats.ifPresent(s -> s.onTerminal(app.id, type, false));
            throw new BizException(ErrorCode.CHANNEL_UNAVAILABLE);
        }
        ProviderErrorCode lastError = ProviderErrorCode.UNKNOWN;
        String lastText = null;
        int attempts = 0;
        for (RouteTarget target : candidates) {
            if (attempts >= MAX_ATTEMPTS) {
                break;
            }
            attempts++;
            SmsChannelAdapter adapter = adapters.get(target.provider());
            if (adapter == null) {
                continue;
            }
            SendResult result = adapter.send(target.credential(),
                new SendCommand(record.messageId, req.phone(), target.vendorTemplateId(),
                    target.signName(), req.params()));
            if (result.accepted()) {
                records.markAccepted(record.id, target.channelId(), result.providerMsgId());
                stats.ifPresent(s -> s.onAccepted(app.id, type));
                return new SendOutcome(record.messageId, "ACCEPTED");
            }
            lastError = result.errorCode();
            lastText = result.errorText();
            if (!result.retryable()) {
                break;
            }
        }
        records.markFailed(record.id, lastError.name(), lastText);
        stats.ifPresent(s -> s.onTerminal(app.id, type, false));
        if (lastError == ProviderErrorCode.BALANCE_INSUFFICIENT) {
            throw new BizException(ErrorCode.BALANCE_INSUFFICIENT);
        }
        throw new BizException(ErrorCode.CHANNEL_UNAVAILABLE);
    }

    /** 批量 Worker 派发已落库的 PENDING 明细（不重复做频控/限名单等入口校验）。 */
    @Override
    public SendOutcome dispatchExisting(SmsApp app, SmsSendRecord record) {
        SmsTemplate template = templates.requireEnabled(app.id, record.templateId);
        List<RouteTarget> candidates = routing.candidates(app, template.id);
        if (candidates.isEmpty()) {
            records.markFailed(record.id, ErrorCode.CHANNEL_UNAVAILABLE.name(), "no bound channel");
            stats.ifPresent(s -> s.onTerminal(app.id, SmsType.valueOf(record.type), false));
            throw new BizException(ErrorCode.CHANNEL_UNAVAILABLE);
        }
        Map<String, String> params = fromJson(record.params);
        ProviderErrorCode lastError = ProviderErrorCode.UNKNOWN;
        String lastText = null;
        int attempts = 0;
        for (RouteTarget target : candidates) {
            if (attempts >= MAX_ATTEMPTS) {
                break;
            }
            attempts++;
            SmsChannelAdapter adapter = adapters.get(target.provider());
            if (adapter == null) {
                continue;
            }
            SendResult result = adapter.send(target.credential(),
                new SendCommand(record.messageId, cipher.decrypt(record.phoneEnc),
                    target.vendorTemplateId(), target.signName(), params));
            if (result.accepted()) {
                records.markAccepted(record.id, target.channelId(), result.providerMsgId());
                stats.ifPresent(s -> s.onAccepted(app.id, SmsType.valueOf(record.type)));
                return new SendOutcome(record.messageId, "ACCEPTED");
            }
            lastError = result.errorCode();
            lastText = result.errorText();
            if (!result.retryable()) {
                break;
            }
        }
        records.markFailed(record.id, lastError.name(), lastText);
        stats.ifPresent(s -> s.onTerminal(app.id, SmsType.valueOf(record.type), false));
        throw new BizException(lastError == ProviderErrorCode.BALANCE_INSUFFICIENT
            ? ErrorCode.BALANCE_INSUFFICIENT : ErrorCode.CHANNEL_UNAVAILABLE);
    }

    @Override
    public Optional<SendOutcome> queryStatus(long appId, String messageId) {
        SmsSendRecord record = records.findByMessageId(appId, messageId);
        return record == null ? Optional.empty()
            : Optional.of(new SendOutcome(record.messageId, record.status));
    }

    /** 幂等预检：供托管验证码在生成新验证码前避免覆盖已下发号码。参数中的 code 由平台生成，不参与比对。 */
    @Override
    public Optional<SendOutcome> findReplay(long appId, String requestId, String phone, String templateId) {
        SmsSendRecord existing = records.findByRequest(appId, requestId);
        if (existing == null) {
            return Optional.empty();
        }
        if (!existing.phoneHash.equals(PhoneTools.hash(phone, pepper))
            || !existing.templateId.equals(parseTemplateId(templateId))) {
            throw new BizException(ErrorCode.IDEMPOTENT_CONFLICT);
        }
        return Optional.of(new SendOutcome(existing.messageId, existing.status));
    }

    private long parseTemplateId(String templateId) {
        try {
            return Long.parseLong(templateId);
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "templateId 非法");
        }
    }

    private int quotaOf(SmsApp app, SmsType type) {
        return switch (type) {
            case VERIFY -> app.quotaVerifyDaily;
            case NOTIFY -> app.quotaNotifyDaily;
            case MARKETING -> app.quotaMarketingDaily;
        };
    }

    private void validateParams(String content, Map<String, String> params) {
        Matcher matcher = PLACEHOLDER.matcher(content);
        while (matcher.find()) {
            if (params == null || !params.containsKey(matcher.group(1))) {
                throw new BizException(ErrorCode.TEMPLATE_PARAM_INVALID, "missing " + matcher.group(1));
            }
        }
    }

    private boolean paramsEqual(String storedJson, Map<String, String> params) {
        if (storedJson == null) {
            return params == null || params.isEmpty();
        }
        try {
            Map<String, String> stored = json.readValue(storedJson, new TypeReference<Map<String, String>>() {
            });
            return Objects.equals(stored, params);
        } catch (Exception e) {
            return false;
        }
    }

    private String toJson(Map<String, String> params) {
        try {
            return json.writeValueAsString(params);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private Map<String, String> fromJson(String value) {
        if (value == null || value.isBlank()) {
            return Map.of();
        }
        try {
            return json.readValue(value, new TypeReference<Map<String, String>>() {
            });
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
