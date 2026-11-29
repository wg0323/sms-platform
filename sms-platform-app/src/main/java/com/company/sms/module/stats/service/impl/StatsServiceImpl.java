package com.company.sms.module.stats.service.impl;

import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;
import com.company.sms.module.stats.mapper.DailyStatMapper;
import com.company.sms.module.stats.model.SmsDailyStat;
import com.company.sms.module.stats.service.StatsService;
import com.company.sms.module.stats.service.StatsService.StatRow;
import com.company.sms.module.stats.service.StatsService.TrendPoint;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class StatsServiceImpl implements StatsService {

    private final DailyStatMapper mapper;

    @Override
    public List<StatRow> overview(LocalDate from, LocalDate to, Long appId) {
        validateRange(from, to);
        Map<String, long[]> sums = new LinkedHashMap<>();
        for (SmsDailyStat row : mapper.range(from, to, appId)) {
            long[] acc = sums.computeIfAbsent(row.appId + "|" + row.type, key -> new long[6]);
            acc[0] += nvl(row.total);
            acc[1] += nvl(row.accepted);
            acc[2] += nvl(row.success);
            acc[3] += nvl(row.failed);
            acc[4] += nvl(row.expired);
            acc[5] = row.appId;
        }
        List<StatRow> rows = new ArrayList<>();
        sums.forEach((key, acc) -> rows.add(new StatRow(acc[5], key.substring(key.indexOf('|') + 1),
            (int) acc[0], (int) acc[1], (int) acc[2], (int) acc[3], (int) acc[4])));
        return rows;
    }

    @Override
    public List<TrendPoint> trend(LocalDate from, LocalDate to, Long appId) {
        validateRange(from, to);
        Map<LocalDate, long[]> sums = new TreeMap<>();
        for (SmsDailyStat row : mapper.range(from, to, appId)) {
            long[] acc = sums.computeIfAbsent(row.statDate, key -> new long[3]);
            acc[0] += nvl(row.total);
            acc[1] += nvl(row.success);
            acc[2] += nvl(row.failed);
        }
        List<TrendPoint> points = new ArrayList<>();
        sums.forEach((date, acc) -> points.add(new TrendPoint(date,
            (int) acc[0], (int) acc[1], (int) acc[2])));
        return points;
    }

    private void validateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "from/to 非法");
        }
    }

    private long nvl(Integer value) {
        return value == null ? 0 : value;
    }
}
