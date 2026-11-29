package com.company.sms.module.blacklist.service.impl;

import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;
import com.company.sms.common.PageResult;
import com.company.sms.common.PhoneTools;
import com.company.sms.common.model.SmsType;
import com.company.sms.module.blacklist.mapper.BlacklistMapper;
import com.company.sms.module.blacklist.model.SmsBlacklist;
import com.company.sms.module.blacklist.service.BlacklistService;
import com.company.sms.module.blacklist.service.BlacklistService.BlacklistView;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class BlacklistServiceImpl implements BlacklistService {

    private static final Set<String> SCOPES = Set.of("GLOBAL", "APP");
    private static final Set<String> TYPE_SCOPES = Set.of("ALL", "MARKETING");

    private final BlacklistMapper mapper;
    private final Clock clock;
    private final String pepper;

    public BlacklistServiceImpl(BlacklistMapper mapper, Clock clock,
                            @Value("${sms.crypto.phone-pepper}") String pepper) {
        this.mapper = mapper;
        this.clock = clock;
        this.pepper = pepper;
    }

    @Override
    public boolean isBlocked(long appId, String phoneHash, SmsType type) {
        LocalDateTime now = LocalDateTime.now(clock);
        List<SmsBlacklist> rows = mapper.findActive(phoneHash);
        for (SmsBlacklist row : rows) {
            if (row.expiresAt != null && !row.expiresAt.isAfter(now)) {
                continue;
            }
            if ("APP".equals(row.scope) && (row.appId == null || row.appId != appId)) {
                continue;
            }
            if ("ALL".equals(row.typeScope)) {
                return true;
            }
            if ("MARKETING".equals(row.typeScope) && type == SmsType.MARKETING) {
                return true;
            }
        }
        return false;
    }

    @Override
    public long add(String scope, Long appId, String typeScope, String phone,
                    String reason, LocalDateTime expiresAt) {
        if (!SCOPES.contains(scope) || !TYPE_SCOPES.contains(typeScope)
            || phone == null || phone.isBlank() || ("APP".equals(scope) && appId == null)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "scope/typeScope/phone 非法");
        }
        SmsBlacklist row = new SmsBlacklist();
        row.scope = scope;
        row.appId = appId;
        row.typeScope = typeScope;
        row.phoneHash = PhoneTools.hash(phone, pepper);
        row.reason = reason;
        row.expiresAt = expiresAt;
        mapper.insert(row);
        return row.id;
    }

    @Override
    public PageResult<BlacklistView> list(int page, int size) {
        List<BlacklistView> list = mapper.page(Math.max(0, (page - 1) * size), size).stream()
            .map(row -> new BlacklistView(row.id, row.scope, row.appId, row.typeScope,
                row.phoneHash.substring(0, 8), row.reason, row.expiresAt))
            .toList();
        return new PageResult<>(list, (int) mapper.count());
    }

    @Override
    public void delete(long id) {
        mapper.delete(id);
    }
}
