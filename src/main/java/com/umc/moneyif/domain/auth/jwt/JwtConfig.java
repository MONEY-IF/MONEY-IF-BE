package com.umc.moneyif.domain.auth.jwt;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({JwtProperties.class, RefreshTokenCookieProperties.class})
public class JwtConfig {
}
