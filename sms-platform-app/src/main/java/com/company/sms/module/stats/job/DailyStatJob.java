package com.company.sms.module.stats.job;

import com.company.sms.module.stats.mapper.DailyStatMapper;
import com.company.sms.module.stats.model.SmsDailyStat;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
public class DailyStatJob {

    private final DailyStatMapper mapper;
    private final Clock clock;

    @Scheduled(cron = "0 10 0 * * *")
    @SchedulerLock(name = "dailyStat", lockAtMostFor = "30m")
    public void run() {
        aggregate(LocalDate.now(clock).minusDays(1));
    }

    public void aggregate(LocalDate date) {
        LocalDateTime from = date.atStartOfDay();
        LocalDateTime to = date.plusDays(1).atStartOfDay();
        List<SmsDailyStat> rows = mapper.aggregate(from, to);
        rows.forEach(row -> row.statDate = date);
        mapper.deleteByDate(date);
        if (!rows.isEmpty()) {
            mapper.insertBatch(rows);
        }
    }
}
