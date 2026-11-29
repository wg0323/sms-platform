package com.company.sms.module.reconcile.job;

import com.company.sms.module.channel.spi.SmsChannelAdapter;
import com.company.sms.common.model.Provider;
import com.company.sms.common.model.SmsType;
import com.company.sms.common.model.StatusResult;
import com.company.sms.module.channel.support.ChannelCredentialFactory;
import com.company.sms.module.channel.model.SmsChannel;
import com.company.sms.module.channel.mapper.SmsChannelMapper;
import com.company.sms.module.send.mapper.SendRecordMapper;
import com.company.sms.module.send.model.SmsSendRecord;
import com.company.sms.module.stats.support.StatsCounter;
import com.company.sms.infra.crypto.SecretCipher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StatusReconcileJobTest {

    private final SendRecordMapper records = mock(SendRecordMapper.class);
    private final SmsChannelMapper channelMapper = mock(SmsChannelMapper.class);
    private final ChannelCredentialFactory credentialFactory = mock(ChannelCredentialFactory.class);
    private final SmsChannelAdapter adapter = mock(SmsChannelAdapter.class);
    private final StatsCounter stats = mock(StatsCounter.class);
    private final SecretCipher cipher = new SecretCipher(Base64.getEncoder().encodeToString(new byte[32]));
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T02:00:00Z"), ZoneId.of("Asia/Shanghai"));
    private StatusReconcileJob job;
    private SmsSendRecord record;

    @BeforeEach
    void setUp() {
        when(adapter.provider()).thenReturn(Provider.ALIYUN);
        job = new StatusReconcileJob(records, channelMapper, credentialFactory,
            List.of(adapter), cipher, Optional.of(stats), clock);
        record = new SmsSendRecord();
        record.id = 9L;
        record.appId = 1L;
        record.type = "VERIFY";
        record.channelId = 3L;
        record.providerMsgId = "p1";
        record.phoneEnc = cipher.encrypt("13800001234");
        record.status = "ACCEPTED";
        record.createTime = LocalDateTime.now(clock).minusHours(25);
        when(records.reconcileCandidates(any(LocalDateTime.class), eq(200))).thenReturn(List.of(record));
        SmsChannel channel = new SmsChannel();
        channel.id = 3L;
        channel.provider = "ALIYUN";
        channel.status = 1;
        when(channelMapper.findById(3L)).thenReturn(channel);
        when(credentialFactory.credentialOf(3L)).thenReturn(Map.of());
    }

    @Test
    void unknown_status_older_than_24h_becomes_expired() {
        when(adapter.queryStatus(any(), eq("p1"), eq("13800001234"), any(LocalDate.class)))
            .thenReturn(StatusResult.unknown());
        job.run();
        verify(records).markTerminal(9L, "EXPIRED", "NO_RECEIPT", null);
    }

    @Test
    void success_status_marks_terminal_and_counts_stats() {
        when(adapter.queryStatus(any(), eq("p1"), eq("13800001234"), any(LocalDate.class)))
            .thenReturn(new StatusResult(StatusResult.State.SUCCESS, null));
        job.run();
        verify(records).markTerminal(9L, "SUCCESS", null, null);
        verify(stats).onTerminal(1L, SmsType.VERIFY, true);
    }
}
