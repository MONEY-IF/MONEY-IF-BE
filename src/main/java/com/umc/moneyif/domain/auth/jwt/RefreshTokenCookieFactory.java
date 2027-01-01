package com.umc.moneyif.domain.auth.jwt;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * 리프레시 토큰을 담는 쿠키를 만든다.
 *
 * <p>HttpOnly라 자바스크립트가 읽을 수 없다. 본문으로 내보내면 프론트가 결국
 * localStorage에 넣게 되고, XSS가 한 번 터질 때 60일짜리 토큰이 통째로 샌다.
 */
@Component
@RequiredArgsConstructor
public class RefreshTokenCookieFactory {

    public static final String COOKIE_NAME = "refreshToken";

    /**
     * 저축·판정 API 요청마다 쿠키가 따라붙지 않도록 좁혀둔다.
     * 재발급과 로그아웃은 이 경로 안에 있어서 문제없다.
     */
    private static final String PATH = "/api/auth";

    /** 배포는 moneyif.com / api.moneyif.com처럼 같은 도메인 아래라 Lax로 충분하다. */
    private static final String SAME_SITE = "Lax";

    private final JwtProperties jwtProperties;
    private final RefreshTokenCookieProperties cookieProperties;

    public ResponseCookie create(String refreshToken) {
        return build(refreshToken, jwtProperties.refreshTokenExpiry().toSeconds());
    }

    /** 로그아웃에서 쓴다. 수명을 0으로 줘서 브라우저가 쿠키를 지우게 한다. */
    public ResponseCookie expire() {
        return build("", 0);
    }

    private ResponseCookie build(String value, long maxAgeSeconds) {
        return ResponseCookie.from(COOKIE_NAME, value)
                .httpOnly(true)
                .secure(cookieProperties.secure())
                .sameSite(SAME_SITE)
                .path(PATH)
                .maxAge(maxAgeSeconds)
                .build();
    }
}
