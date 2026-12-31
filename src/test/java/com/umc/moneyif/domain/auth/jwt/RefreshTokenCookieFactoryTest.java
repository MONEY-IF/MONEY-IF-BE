package com.umc.moneyif.domain.auth.jwt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

/**
 * 쿠키 속성을 고정한다.
 *
 * <p>HttpOnly가 빠지면 자바스크립트가 리프레시 토큰을 읽을 수 있게 되는데,
 * 기능은 멀쩡히 돌아가서 눈으로는 알아채기 어렵다. 그래서 테스트로 묶어둔다.
 */
class RefreshTokenCookieFactoryTest {

    private static final String TOKEN = "refresh-token-value";

    private RefreshTokenCookieFactory factory(boolean secure) {
        JwtProperties jwt = new JwtProperties(
                "test-secret-key-at-least-32-bytes-long-for-hs256",
                Duration.ofMinutes(30), Duration.ofDays(60));
        return new RefreshTokenCookieFactory(jwt, new RefreshTokenCookieProperties(secure));
    }

    @Test
    @DisplayName("자바스크립트가 읽지 못하도록 HttpOnly로 만든다")
    void marksHttpOnly() {
        assertTrue(factory(true).create(TOKEN).isHttpOnly());
    }

    @Test
    @DisplayName("인증 경로에만 쿠키를 붙인다")
    void limitsPathToAuth() {
        assertEquals("/api/auth", factory(true).create(TOKEN).getPath());
    }

    @Test
    @DisplayName("SameSite는 Lax다")
    void usesLaxSameSite() {
        assertEquals("Lax", factory(true).create(TOKEN).getSameSite());
    }

    @Test
    @DisplayName("수명은 리프레시 토큰과 같은 60일이다")
    void matchesRefreshTokenExpiry() {
        assertEquals(Duration.ofDays(60), factory(true).create(TOKEN).getMaxAge());
    }

    @Test
    @DisplayName("설정을 켜면 Secure가 붙는다")
    void addsSecureWhenEnabled() {
        ResponseCookie cookie = factory(true).create(TOKEN);
        assertTrue(cookie.isSecure());
        assertTrue(cookie.toString().contains("Secure"), cookie.toString());
    }

    @Test
    @DisplayName("설정을 끄면 Secure가 빠진다. 로컬은 http라 이게 필요하다")
    void omitsSecureWhenDisabled() {
        ResponseCookie cookie = factory(false).create(TOKEN);
        assertFalse(cookie.isSecure());
        assertFalse(cookie.toString().contains("Secure"), cookie.toString());
    }

    @Test
    @DisplayName("값은 그대로 담는다")
    void keepsTokenValue() {
        assertEquals(TOKEN, factory(true).create(TOKEN).getValue());
    }

    @Test
    @DisplayName("로그아웃용 쿠키는 값이 비고 수명이 0이라 브라우저가 지운다")
    void expiresCookieForLogout() {
        ResponseCookie cookie = factory(true).expire();
        assertEquals("", cookie.getValue());
        assertEquals(Duration.ZERO, cookie.getMaxAge());
        assertEquals("/api/auth", cookie.getPath());
        assertTrue(cookie.isHttpOnly());
    }
}
