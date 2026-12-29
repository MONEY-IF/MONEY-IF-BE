package com.umc.moneyif.global.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.data.auditing.DateTimeProvider;

class ClockConfigTest {

    @Test
    void usesKoreanDateAcrossUtcMidnightBoundary() {
        ClockConfig config = new ClockConfig();
        Clock clock = Clock.fixed(Instant.parse("2026-12-29T15:30:00Z"),
                config.clock().getZone());
        DateTimeProvider provider = config.auditingDateTimeProvider(clock);

        assertEquals(ZoneId.of("Asia/Seoul"), clock.getZone());
        assertEquals(LocalDateTime.of(2026, 12, 30, 0, 30),
                provider.getNow().orElseThrow());
    }
}
