package com.company.sms.reconcile.job;

import com.company.sms.channel.spi.SmsChannelAdapter;
import com.company.sms.common.spi.Provider;
import com.company.sms.common.enums.SmsType;
import com.company.sms.common.dto.StatusResult;
import com.company.sms.channel.support.ChannelCredentialFactory;
import com.company.sms.channel.entity.SmsChannel;
import com.company.sms.channel.mapper.SmsChannelMapper;
import com.company.sms.send.mapper.SendRecordMapper;
import com.company.sms.send.entity.SmsSendRecord;
import com.company.sms.stats.support.StatsCounter;
import com.company.sms.framework.crypto.SecretCipher;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class StatusReconcileJob {

    private static final Logger log = LoggerFactory.getLogger(StatusReconcileJob.class);
    private static final int RECONCILE_AFTER_MINUTES = 10;
    private static final int EXPIRE_AFTER_HOURS = 24;
    private static final int BATCH_SIZE = 200;

    private final SendRecordMapper records;
    private final SmsChannelMapper channelMapper;
    private final ChannelCredentialFactory credentialFactory;
    private final List<SmsChannelAdapter> adapterList;
    private final SecretCipher cipher;
    private final Optional<StatsCounter> stats;
    private final Clock clock;

    @Scheduled(fixedDelay = 60_000)
    @SchedulerLock(name = "statusReconcile", lockAtMostFor = "15m")
    public void run() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<SmsSendRecord> candidates = records.reconcileCandidates(
            now.minusMinutes(RECONCILE_AFTER_MINUTES), BATCH_SIZE);
        for (SmsSendRecord record : candidates) {
            try {
                reconcile(record, now);
            } catch (Exception e) {
                log.warn("reconcile failed for record {}", record.id, e);
            }
        }
    }

    private SmsChannelAdapter adapter(Provider provider) {
        return adapterList.stream().filter(a -> a.provider() == provider).findFirst().orElse(null);
    }

    private void reconcile(SmsSendRecord record, LocalDateTime now) {
        if (record.channelId == null || record.providerMsgId == null || record.createTime == null) {
            return;
        }
        SmsChannel channel = channelMapper.findById(record.channelId);
        if (channel == null) {
            return;
        }
        SmsChannelAdapter adapter = adapter(Provider.valueOf(channel.provider));
        if (adapter == null) {
            return;
        }
        StatusResult result = adapter.queryStatus(credentialFactory.credentialOf(channel.id),
            record.providerMsgId, cipher.decrypt(record.phoneEnc), record.createTime.toLocalDate());
        SmsType type = SmsType.valueOf(record.type);
        switch (result.state()) {
            case SUCCESS -> {
                records.markTerminal(record.id, "SUCCESS", null, null);
                stats.ifPresent(s -> s.onTerminal(record.appId, type, true));
            }
            case FAILED -> {
                records.markTerminal(record.id, "FAILED", "PROVIDER_FAILED", result.errorText());
                stats.ifPresent(s -> s.onTerminal(record.appId, type, false));
            }
            case UNKNOWN -> {
                if (record.createTime.isBefore(now.minusHours(EXPIRE_AFTER_HOURS))) {
                    records.markTerminal(record.id, "EXPIRED", "NO_RECEIPT", null);
                    stats.ifPresent(s -> s.onTerminal(record.appId, type, false));
                }
            }
        }
    }
}
