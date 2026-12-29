package com.umc.moneyif.domain.auth.jwt;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 비밀키는 환경변수 JWT_SECRET에서 주입받는다. 코드와 설정 파일에 값을 두지 않는다.
 */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        String secret,
        Duration accessTokenExpiry,
        Duration refreshTokenExpiry
) {
}
