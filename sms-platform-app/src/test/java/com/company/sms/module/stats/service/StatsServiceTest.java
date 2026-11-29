package com.company.sms.module.stats.service;
import com.company.sms.module.stats.service.StatsService;
import com.company.sms.module.stats.service.impl.StatsServiceImpl;
import com.company.sms.module.stats.mapper.DailyStatMapper;
import com.company.sms.module.stats.model.SmsDailyStat;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StatsServiceTest {

    private final DailyStatMapper mapper = mock(DailyStatMapper.class);
    private final StatsService service = new StatsServiceImpl(mapper);

    private SmsDailyStat row(LocalDate date, String type, int total, int success, int failed) {
        SmsDailyStat stat = new SmsDailyStat();
        stat.statDate = date;
        stat.appId = 1L;
        stat.type = type;
        stat.channelId = 3L;
        stat.total = total;
        stat.accepted = total;
        stat.success = success;
        stat.failed = failed;
        stat.expired = 0;
        return stat;
    }

    @Test
    void overview_sums_by_app_and_type() {
        LocalDate day = LocalDate.of(2026, 11, 27);
        when(mapper.range(day, day, null)).thenReturn(List.of(
            row(day, "VERIFY", 10, 8, 2),
            row(day, "VERIFY", 5, 5, 0),
            row(day, "MARKETING", 7, 6, 1)));

        List<StatsService.StatRow> rows = service.overview(day, day, null);

        assertThat(rows).hasSize(2);
        StatsService.StatRow verify = rows.stream()
            .filter(r -> "VERIFY".equals(r.type())).findFirst().orElseThrow();
        assertThat(verify.total()).isEqualTo(15);
        assertThat(verify.success()).isEqualTo(13);
        assertThat(verify.failed()).isEqualTo(2);
    }

    @Test
    void trend_sums_by_date_across_types() {
        LocalDate day1 = LocalDate.of(2026, 11, 26);
        LocalDate day2 = LocalDate.of(2026, 11, 27);
        when(mapper.range(day1, day2, 1L)).thenReturn(List.of(
            row(day1, "VERIFY", 10, 9, 1),
            row(day1, "MARKETING", 5, 4, 1),
            row(day2, "VERIFY", 2, 2, 0)));

        List<StatsService.TrendPoint> points = service.trend(day1, day2, 1L);

        assertThat(points).hasSize(2);
        assertThat(points.get(0).date()).isEqualTo(day1);
        assertThat(points.get(0).total()).isEqualTo(15);
        assertThat(points.get(0).success()).isEqualTo(13);
        assertThat(points.get(1).total()).isEqualTo(2);
    }

    @Test
    void range_is_validated() {
        assertThatThrownBy(() -> service.overview(LocalDate.of(2026, 11, 28),
            LocalDate.of(2026, 11, 27), null))
            .extracting("code.code").isEqualTo(40005);
        verifyNoInteractions(mapper);
    }
}
