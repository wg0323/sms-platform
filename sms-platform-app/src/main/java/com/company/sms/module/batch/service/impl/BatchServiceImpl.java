package com.company.sms.module.batch.service.impl;

import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;
import com.company.sms.common.PageResult;
import com.company.sms.common.PhoneTools;
import com.company.sms.common.model.SmsType;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.batch.model.BatchCreateCommand;
import com.company.sms.module.batch.mapper.BatchMapper;
import com.company.sms.module.batch.model.BatchTarget;
import com.company.sms.module.batch.model.BatchView;
import com.company.sms.module.batch.model.SmsBatch;
import com.company.sms.module.send.guard.FrequencyGuard;
import com.company.sms.module.send.guard.GuardContext;
import com.company.sms.module.send.guard.GuardResult;
import com.company.sms.module.send.support.MessageIdGenerator;
import com.company.sms.module.send.mapper.SendRecordMapper;
import com.company.sms.module.send.model.SmsSendRecord;
import com.company.sms.module.template.model.SmsTemplate;
import com.company.sms.infra.crypto.SecretCipher;
import com.company.sms.module.batch.service.BatchService;
import com.company.sms.module.batch.service.BatchService.BatchDetail;
import com.company.sms.module.batch.service.BatchService.BatchRecordView;
import com.company.sms.module.blacklist.service.BlacklistService;
import com.company.sms.module.template.service.TemplateService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class BatchServiceImpl implements BatchService {

    private static final int MAX_TARGETS = 5000;
    private static final Pattern PHONE = Pattern.compile("^1\\d{10}$");

    private final TemplateService templates;
    private final BlacklistService blacklist;
    private final FrequencyGuard frequencyGuard;
    private final BatchMapper batches;
    private final SendRecordMapper records;
    private final SecretCipher cipher;
    private final Clock clock;
    private final String pepper;
    private final int windowStart;
    private final int windowEnd;
    private final SecureRandom random = new SecureRandom();
    private final ObjectMapper json = new ObjectMapper();

    public BatchServiceImpl(TemplateService templates, BlacklistService blacklist,
                        FrequencyGuard frequencyGuard, BatchMapper batches, SendRecordMapper records,
                        SecretCipher cipher, Clock clock,
                        @Value("${sms.crypto.phone-pepper}") String pepper,
                        @Value("${sms.limits.marketing-window-start}") int windowStart,
                        @Value("${sms.limits.marketing-window-end}") int windowEnd) {
        this.templates = templates;
        this.blacklist = blacklist;
        this.frequencyGuard = frequencyGuard;
        this.batches = batches;
        this.records = records;
        this.cipher = cipher;
        this.clock = clock;
        this.pepper = pepper;
        this.windowStart = windowStart;
        this.windowEnd = windowEnd;
    }

    @Override
    public BatchView create(SmsApp app, BatchCreateCommand command) {
        SmsBatch existing = batches.findByRequest(app.id, command.requestId());
        if (existing != null) {
            return view(existing);
        }
        SmsTemplate template = templates.requireEnabled(app.id, parseTemplateId(command.templateId()));
        SmsType type = SmsType.valueOf(template.type);
        if (type == SmsType.VERIFY) {
            throw new BizException(ErrorCode.PARAM_INVALID, "验证码不支持批量发送");
        }
        if (command.targets() == null || command.targets().isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "targets 不能为空");
        }
        if (command.targets().size() > MAX_TARGETS) {
            throw new BizException(ErrorCode.PARAM_INVALID, "单批最多 5000 条");
        }

        SmsBatch batch = new SmsBatch();
        batch.batchId = "B" + System.currentTimeMillis() + String.format("%04d", random.nextInt(10000));
        batch.requestId = command.requestId();
        batch.appId = app.id;
        batch.templateId = template.id;
        batch.type = type.name();
        batch.totalCount = command.targets().size();
        batch.acceptedCount = 0;
        batch.rejectedCount = 0;
        batch.status = type == SmsType.MARKETING && !inMarketingWindow() ? "WAITING" : "RUNNING";
        batches.insert(batch);

        int accepted = 0;
        int rejected = 0;
        int index = 0;
        for (BatchTarget target : command.targets()) {
            index++;
            String rejectCode = precheck(app, type, target);
            if (rejectCode == null) {
                accepted++;
                insertRecord(app, template, batch.batchId, target, index, "PENDING", null);
            } else {
                rejected++;
                insertRecord(app, template, batch.batchId, target, index, "REJECTED", rejectCode);
            }
        }
        batch.acceptedCount = accepted;
        batch.rejectedCount = rejected;
        batches.updateCounts(batch.id, accepted, rejected);
        return view(batch);
    }

    @Override
    public BatchDetail query(long appId, String batchId, int page, int size) {
        SmsBatch batch = batches.findByBatchId(batchId);
        if (batch == null || batch.appId != appId) {
            throw new BizException(ErrorCode.PARAM_INVALID, "批次不存在");
        }
        List<BatchRecordView> rows = records.pageByBatch(batchId, Math.max(0, (page - 1) * size), size)
            .stream()
            .map(r -> new BatchRecordView(r.messageId, r.phoneMask, r.status, r.errorCode, r.createTime))
            .toList();
        return new BatchDetail(view(batch), new PageResult<>(rows, nvl(batch.totalCount)));
    }

    private String precheck(SmsApp app, SmsType type, BatchTarget target) {
        if (target.phone() == null || !PHONE.matcher(target.phone()).matches()) {
            return "INVALID_PHONE";
        }
        String phoneHash = PhoneTools.hash(target.phone(), pepper);
        if (blacklist.isBlocked(app.id, phoneHash, type)) {
            return "BLACKLISTED";
        }
        GuardResult guard = frequencyGuard.check(new GuardContext(app.id, type, phoneHash, "batch",
            app.qpsLimit, quotaOf(app, type)));
        return guard.allowed() ? null : guard.denyCode().name();
    }

    private void insertRecord(SmsApp app, SmsTemplate template, String batchId, BatchTarget target,
                              int index, String status, String errorCode) {
        SmsSendRecord record = new SmsSendRecord();
        record.messageId = MessageIdGenerator.next();
        record.requestId = batchId + "-" + index;
        record.appId = app.id;
        record.batchId = batchId;
        record.templateId = template.id;
        record.type = template.type;
        record.phoneEnc = cipher.encrypt(target.phone());
        record.phoneMask = PhoneTools.mask(target.phone());
        record.phoneHash = PhoneTools.hash(target.phone(), pepper);
        record.params = toJson(target.params());
        record.status = status;
        record.errorCode = errorCode;
        records.insert(record);
    }

    private int quotaOf(SmsApp app, SmsType type) {
        return switch (type) {
            case VERIFY -> app.quotaVerifyDaily;
            case NOTIFY -> app.quotaNotifyDaily;
            case MARKETING -> app.quotaMarketingDaily;
        };
    }

    private boolean inMarketingWindow() {
        int hour = LocalTime.now(clock).getHour();
        return hour >= windowStart && hour < windowEnd;
    }

    private long parseTemplateId(String templateId) {
        try {
            return Long.parseLong(templateId);
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "templateId 非法");
        }
    }

    private BatchView view(SmsBatch batch) {
        return new BatchView(batch.batchId, batch.status, nvl(batch.totalCount),
            nvl(batch.acceptedCount), nvl(batch.rejectedCount));
    }

    private int nvl(Integer value) {
        return value == null ? 0 : value;
    }

    private String toJson(Map<String, String> params) {
        try {
            return json.writeValueAsString(params);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
