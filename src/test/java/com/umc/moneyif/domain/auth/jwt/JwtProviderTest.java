package com.umc.moneyif.domain.auth.jwt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import com.umc.moneyif.global.exception.BaseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JwtProviderTest {

    private static final String SECRET = "test-secret-key-at-least-32-bytes-long-for-hs256";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Instant NOW = Instant.parse("2026-12-29T13:00:00Z");
    private static final Long MEMBER_ID = 42L;

    private JwtProvider providerAt(Instant instant) {
        return providerAt(instant, SECRET);
    }

    private JwtProvider providerAt(Instant instant, String secret) {
        JwtProperties properties = new JwtProperties(
                secret, Duration.ofMinutes(30), Duration.ofDays(60));
        return new JwtProvider(properties, Clock.fixed(instant, SEOUL));
    }

    @Test
    @DisplayName("액세스 토큰에서 회원 ID를 꺼낼 수 있다")
    void readsMemberIdFromAccessToken() {
        JwtProvider provider = providerAt(NOW);
        String token = provider.issueAccessToken(MEMBER_ID);
        assertEquals(MEMBER_ID, provider.getMemberIdFromAccessToken(token));
    }

    @Test
    @DisplayName("리프레시 토큰에서 회원 ID를 꺼낼 수 있다")
    void readsMemberIdFromRefreshToken() {
        JwtProvider provider = providerAt(NOW);
        String token = provider.issueRefreshToken(MEMBER_ID);
        assertEquals(MEMBER_ID, provider.getMemberIdFromRefreshToken(token));
    }

    @Test
    @DisplayName("리프레시 토큰을 액세스 토큰 자리에 넣으면 거부한다")
    void rejectsRefreshTokenUsedAsAccessToken() {
        JwtProvider provider = providerAt(NOW);
        String refreshToken = provider.issueRefreshToken(MEMBER_ID);

        BaseException e = assertThrows(BaseException.class,
                () -> provider.getMemberIdFromAccessToken(refreshToken));
        assertEquals(AuthErrorCode.TOKEN_TYPE_MISMATCH, e.getBaseResponseCode());
    }

    @Test
    @DisplayName("액세스 토큰을 리프레시 토큰 자리에 넣어도 거부한다")
    void rejectsAccessTokenUsedAsRefreshToken() {
        JwtProvider provider = providerAt(NOW);
        String accessToken = provider.issueAccessToken(MEMBER_ID);

        BaseException e = assertThrows(BaseException.class,
                () -> provider.getMemberIdFromRefreshToken(accessToken));
        assertEquals(AuthErrorCode.TOKEN_TYPE_MISMATCH, e.getBaseResponseCode());
    }

    @Test
    @DisplayName("액세스 토큰은 30분 뒤에 만료된다")
    void accessTokenExpiresAfterThirtyMinutes() {
        String token = providerAt(NOW).issueAccessToken(MEMBER_ID);

        // 29분 59초 시점에는 아직 살아 있다.
        JwtProvider justBefore = providerAt(NOW.plus(Duration.ofMinutes(29).plusSeconds(59)));
        assertEquals(MEMBER_ID, justBefore.getMemberIdFromAccessToken(token));

        // 30분 1초 시점에는 만료다.
        JwtProvider justAfter = providerAt(NOW.plus(Duration.ofMinutes(30).plusSeconds(1)));
        BaseException e = assertThrows(BaseException.class,
                () -> justAfter.getMemberIdFromAccessToken(token));
        assertEquals(AuthErrorCode.EXPIRED_TOKEN, e.getBaseResponseCode());
    }

    @Test
    @DisplayName("리프레시 토큰은 60일 뒤에 만료된다")
    void refreshTokenExpiresAfterSixtyDays() {
        String token = providerAt(NOW).issueRefreshToken(MEMBER_ID);

        JwtProvider day59 = providerAt(NOW.plus(Duration.ofDays(59)));
        assertEquals(MEMBER_ID, day59.getMemberIdFromRefreshToken(token));

        JwtProvider day61 = providerAt(NOW.plus(Duration.ofDays(61)));
        BaseException e = assertThrows(BaseException.class,
                () -> day61.getMemberIdFromRefreshToken(token));
        assertEquals(AuthErrorCode.EXPIRED_TOKEN, e.getBaseResponseCode());
    }

    @Test
    @DisplayName("다른 비밀키로 서명된 토큰은 만료가 아니라 위조로 거부한다")
    void rejectsTokenSignedWithAnotherSecret() {
        String forged = providerAt(NOW, "another-secret-key-at-least-32-bytes-long-xxxxx")
                .issueAccessToken(MEMBER_ID);

        BaseException e = assertThrows(BaseException.class,
                () -> providerAt(NOW).getMemberIdFromAccessToken(forged));
        assertEquals(AuthErrorCode.INVALID_TOKEN, e.getBaseResponseCode());
    }

    @Test
    @DisplayName("형식이 깨진 값은 예외가 새지 않고 INVALID_TOKEN으로 바뀐다")
    void convertsMalformedInputToErrorCode() {
        JwtProvider provider = providerAt(NOW);
        for (String bad : new String[]{"", "   ", "not-a-jwt", "a.b.c", "a.b", null}) {
            BaseException e = assertThrows(BaseException.class,
                    () -> provider.getMemberIdFromAccessToken(bad),
                    "입력값: " + bad);
            assertEquals(AuthErrorCode.INVALID_TOKEN, e.getBaseResponseCode(),
                    "입력값: " + bad);
        }
    }

    @Test
    @DisplayName("만료와 위조는 서로 다른 에러 코드로 구분된다")
    void distinguishesExpiryFromForgery() {
        assertNotEquals(AuthErrorCode.EXPIRED_TOKEN.getCode(),
                AuthErrorCode.INVALID_TOKEN.getCode());
    }

    @Test
    @DisplayName("비밀키가 32바이트 미만이면 안내 메시지와 함께 기동 시점에 실패한다")
    void rejectsShortSecretAtConstruction() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> providerAt(NOW, "too-short"));
        assertTrue(e.getMessage().contains("32바이트 이상"), e.getMessage());
    }

    @Test
    @DisplayName("JWT_SECRET이 없으면 placeholder 문자열을 알아채고 안내한다")
    void rejectsUnresolvedPlaceholder() {
        for (String bad : new String[]{null, "", "   ", "${JWT_SECRET}"}) {
            IllegalStateException e = assertThrows(IllegalStateException.class,
                    () -> providerAt(NOW, bad), "입력값: " + bad);
            assertTrue(e.getMessage().contains("JWT_SECRET"), e.getMessage());
        }
    }

    @Test
    @DisplayName("같은 회원이라도 발급 시각이 다르면 다른 토큰이 나온다")
    void issuesDifferentTokenAtDifferentTime() {
        String first = providerAt(NOW).issueAccessToken(MEMBER_ID);
        String second = providerAt(NOW.plusSeconds(1)).issueAccessToken(MEMBER_ID);
        assertNotEquals(first, second);
    }

    @Test
    @DisplayName("같은 회원에게 같은 초에 발급해도 토큰이 서로 다르다")
    void issuesDifferentTokenWithinSameSecond() {
        // 시각을 고정했으므로 발급 시각과 만료 시각이 완전히 같다. jti가 없으면 두 토큰이 같아져
        // 리프레시 토큰 해시의 유니크 제약에 걸린다.
        JwtProvider provider = providerAt(NOW);
        assertNotEquals(provider.issueRefreshToken(MEMBER_ID), provider.issueRefreshToken(MEMBER_ID));
        assertNotEquals(provider.issueAccessToken(MEMBER_ID), provider.issueAccessToken(MEMBER_ID));
    }

    @Test
    @DisplayName("인증 증명값에서 인증 ID를 꺼낼 수 있다")
    void readsVerificationIdFromProof() {
        JwtProvider provider = providerAt(NOW);
        String proof = provider.issueVerificationToken(7L, Duration.ofMinutes(30));
        assertEquals(7L, provider.readVerificationId(proof).orElseThrow());
    }

    @Test
    @DisplayName("인증 증명값은 로그인 토큰으로 쓸 수 없고, 로그인 토큰은 증명값으로 쓸 수 없다")
    void keepsProofAndLoginTokensApart() {
        JwtProvider provider = providerAt(NOW);
        String proof = provider.issueVerificationToken(MEMBER_ID, Duration.ofMinutes(30));

        BaseException e = assertThrows(BaseException.class,
                () -> provider.getMemberIdFromAccessToken(proof));
        assertEquals(AuthErrorCode.TOKEN_TYPE_MISMATCH, e.getBaseResponseCode());
        assertFalse(provider.readVerificationId(provider.issueAccessToken(MEMBER_ID)).isPresent());
        assertFalse(provider.readVerificationId(provider.issueRefreshToken(MEMBER_ID)).isPresent());
    }

    @Test
    @DisplayName("만료됐거나, 서명이 다르거나, 비어 있는 증명값은 인증 ID 없이 돌려준다")
    void returnsEmptyForUnusableProof() {
        String proof = providerAt(NOW).issueVerificationToken(7L, Duration.ofMinutes(30));

        assertFalse(providerAt(NOW.plus(Duration.ofMinutes(31))).readVerificationId(proof).isPresent());
        assertFalse(providerAt(NOW, SECRET + "-other").readVerificationId(proof).isPresent());
        for (String bad : new String[]{null, "", "not-a-jwt"}) {
            assertFalse(providerAt(NOW).readVerificationId(bad).isPresent(), "입력값: " + bad);
        }
    }
}
