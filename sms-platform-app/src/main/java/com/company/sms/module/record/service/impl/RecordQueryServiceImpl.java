package com.company.sms.module.record.service.impl;

import com.company.sms.common.PageResult;
import com.company.sms.module.send.mapper.SendRecordMapper;
import com.company.sms.module.record.service.RecordQueryService;
import com.company.sms.module.record.service.RecordQueryService.RecordView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RecordQueryServiceImpl implements RecordQueryService {

    private final SendRecordMapper records;

    @Override
    public PageResult<RecordView> search(Long appId, String status, LocalDate from, LocalDate to,
                                         int page, int size) {
        LocalDateTime fromTime = from == null ? null : from.atStartOfDay();
        LocalDateTime toTime = to == null ? null : to.plusDays(1).atStartOfDay();
        List<RecordView> list = records.search(appId, status, fromTime, toTime,
                Math.max(0, (page - 1) * size), size).stream()
            .map(r -> new RecordView(r.messageId, r.appId, r.type, r.phoneMask, r.status,
                r.errorCode, r.errorMsg, r.channelId, r.createTime, r.acceptedAt))
            .toList();
        return new PageResult<>(list, (int) records.countSearch(appId, status, fromTime, toTime));
    }
}
