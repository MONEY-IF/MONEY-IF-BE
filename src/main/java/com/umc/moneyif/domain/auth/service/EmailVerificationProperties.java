package com.umc.moneyif.domain.auth.service;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "auth.email-verification")
public record EmailVerificationProperties(
        Duration expiry,
        Duration resendCooldown,
        Duration dailyWindow,
        int dailyLimit,
        int maxAttempts,
        /** 인증 완료 뒤 가입에 쓸 수 있는 시간. 실제 소모는 가입 API에서 한다. */
        Duration verifiedValidity
) {
}
