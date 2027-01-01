package com.umc.moneyif.domain.auth.jwt;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 리프레시 토큰 쿠키 설정.
 *
 * @param secure HTTPS에서만 쿠키를 주고받을지. 로컬은 http라 꺼야 한다.
 *               기본값은 true이고, 설정을 깜빡했을 때 보안이 약해지는 쪽이 아니라
 *               로컬에서 눈에 띄게 동작하지 않는 쪽으로 틀어지게 한 것이다.
 */
@ConfigurationProperties(prefix = "auth.refresh-token-cookie")
public record RefreshTokenCookieProperties(boolean secure) {
}
