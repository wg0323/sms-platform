package com.company.sms.module.stats.job;

import com.company.sms.module.stats.mapper.DailyStatMapper;
import com.company.sms.module.stats.model.SmsDailyStat;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DailyStatJobTest {

    private final DailyStatMapper mapper = mock(DailyStatMapper.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T02:00:00Z"), ZoneId.of("Asia/Shanghai"));
    private final DailyStatJob job = new DailyStatJob(mapper, clock);

    private SmsDailyStat row() {
        SmsDailyStat stat = new SmsDailyStat();
        stat.appId = 1L;
        stat.type = "VERIFY";
        stat.channelId = 3L;
        stat.total = 10;
        stat.accepted = 8;
        stat.success = 7;
        stat.failed = 1;
        stat.expired = 0;
        return stat;
    }

    @Test
    void aggregate_deletes_then_inserts_idempotently() {
        when(mapper.aggregate(any(), any())).thenReturn(List.of(row()));

        job.aggregate(LocalDate.of(2026, 11, 27));
        job.aggregate(LocalDate.of(2026, 11, 27));

        verify(mapper, times(2)).deleteByDate(LocalDate.of(2026, 11, 27));
        verify(mapper, times(2)).insertBatch(anyList());
        verify(mapper, times(2)).aggregate(
            LocalDateTime.of(2026, 11, 27, 0, 0), LocalDateTime.of(2026, 11, 28, 0, 0));
    }

    @Test
    void empty_aggregate_still_clears_the_day_without_insert() {
        when(mapper.aggregate(any(), any())).thenReturn(List.of());
        job.aggregate(LocalDate.of(2026, 11, 27));
        verify(mapper).deleteByDate(LocalDate.of(2026, 11, 27));
        verify(mapper, never()).insertBatch(anyList());
    }
}
