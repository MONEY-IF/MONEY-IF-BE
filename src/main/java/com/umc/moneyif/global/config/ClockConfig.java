package com.umc.moneyif.global.config;

import static com.umc.moneyif.global.constant.StaticValue.BUSINESS_ZONE_ID;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.system(BUSINESS_ZONE_ID);
    }

    @Bean
    public DateTimeProvider auditingDateTimeProvider(Clock clock) {
        return () -> Optional.of(LocalDateTime.now(clock));
    }
}
