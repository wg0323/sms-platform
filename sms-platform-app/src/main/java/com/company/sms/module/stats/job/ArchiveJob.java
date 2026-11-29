package com.company.sms.module.stats.job;

import com.company.sms.module.send.mapper.SendRecordMapper;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class ArchiveJob {

    private static final Logger log = LoggerFactory.getLogger(ArchiveJob.class);
    private static final int RETENTION_MONTHS = 6;
    private static final int BATCH_SIZE = 1000;

    private final SendRecordMapper records;
    private final Clock clock;

    @Scheduled(cron = "0 0 3 * * *")
    @SchedulerLock(name = "archiveRecords", lockAtMostFor = "1h")
    public void run() {
        LocalDateTime cutoff = LocalDateTime.now(clock).minusMonths(RETENTION_MONTHS);
        int deleted;
        do {
            deleted = records.deleteOlderThan(cutoff, BATCH_SIZE);
        } while (deleted == BATCH_SIZE);
        log.info("archived send records older than {}", cutoff);
    }
}
