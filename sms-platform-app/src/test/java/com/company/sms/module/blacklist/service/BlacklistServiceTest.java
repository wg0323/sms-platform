package com.company.sms.module.blacklist.service;
import com.company.sms.module.blacklist.service.BlacklistService;
import com.company.sms.module.blacklist.service.impl.BlacklistServiceImpl;
import com.company.sms.module.blacklist.mapper.BlacklistMapper;
import com.company.sms.module.blacklist.model.SmsBlacklist;

import com.company.sms.common.model.SmsType;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class BlacklistServiceTest {

    private final BlacklistMapper mapper = mock(BlacklistMapper.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T02:00:00Z"), ZoneId.of("Asia/Shanghai"));
    private final BlacklistService service = new BlacklistServiceImpl(mapper, clock, "pepper");

    private SmsBlacklist row(String scope, Long appId, String typeScope, Integer expiresDays) {
        SmsBlacklist b = new SmsBlacklist();
        b.scope = scope;
        b.appId = appId;
        b.typeScope = typeScope;
        b.expiresAt = expiresDays == null ? null : LocalDateTime.now(clock).plusDays(expiresDays);
        return b;
    }

    @Test
    void global_all_blocks_every_type() {
        when(mapper.findActive("ph")).thenReturn(List.of(row("GLOBAL", null, "ALL", null)));
        assertThat(service.isBlocked(1, "ph", SmsType.VERIFY)).isTrue();
    }

    @Test
    void marketing_optout_does_not_block_verify() {
        when(mapper.findActive("ph")).thenReturn(List.of(row("GLOBAL", null, "MARKETING", null)));
        assertThat(service.isBlocked(1, "ph", SmsType.VERIFY)).isFalse();
        assertThat(service.isBlocked(1, "ph", SmsType.MARKETING)).isTrue();
    }

    @Test
    void app_scope_only_applies_to_that_app() {
        when(mapper.findActive("ph")).thenReturn(List.of(row("APP", 2L, "ALL", null)));
        assertThat(service.isBlocked(1, "ph", SmsType.VERIFY)).isFalse();
        assertThat(service.isBlocked(2, "ph", SmsType.VERIFY)).isTrue();
    }

    @Test
    void expired_rows_are_ignored_defensively() {
        SmsBlacklist expired = row("GLOBAL", null, "ALL", -1);
        when(mapper.findActive("ph")).thenReturn(List.of(expired));
        assertThat(service.isBlocked(1, "ph", SmsType.VERIFY)).isFalse();
    }
}
