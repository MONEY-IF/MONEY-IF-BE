package com.umc.moneyif.domain.auth.jwt;

import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import com.umc.moneyif.global.exception.BaseException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

/**
 * JWT 발급과 검증만 담당한다. 저장소를 모르므로 토큰이 DB에서 폐기됐는지는
 * 여기서 판단하지 않는다.
 */
@Component
public class JwtProvider {

    /** 토큰 용도를 담는 claim 이름. */
    private static final String CLAIM_TOKEN_TYPE = "type";

    private final SecretKey secretKey;
    private final Duration accessTokenExpiry;
    private final Duration refreshTokenExpiry;
    private final Clock clock;

    /** HS256이 요구하는 최소 키 길이. */
    private static final int MIN_SECRET_BYTES = 32;

    public JwtProvider(JwtProperties properties, Clock clock) {
        this.secretKey = toSecretKey(properties.secret());
        this.accessTokenExpiry = properties.accessTokenExpiry();
        this.refreshTokenExpiry = properties.refreshTokenExpiry();
        this.clock = clock;
    }

    /**
     * 비밀키가 없거나 짧으면 기동 단계에서 바로 멈춘다. 잘못된 설정으로 서버가
     * 뜨면 로그인은 되는데 토큰이 안 먹는 식으로 뒤늦게 드러나기 때문이다.
     */
    private static SecretKey toSecretKey(String secret) {
        // 환경변수가 없으면 Spring이 "${JWT_SECRET}" 문자열을 그대로 넘긴다.
        if (secret == null || secret.isBlank() || secret.startsWith("${")) {
            throw new IllegalStateException(
                    "JWT_SECRET 환경변수가 설정되지 않았습니다. "
                            + "openssl rand -base64 48 로 만든 값을 넣어주세요.");
        }
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET은 " + MIN_SECRET_BYTES + "바이트 이상이어야 합니다. "
                            + "현재 " + bytes.length + "바이트입니다. "
                            + "openssl rand -base64 48 로 만든 값을 넣어주세요.");
        }
        return Keys.hmacShaKeyFor(bytes);
    }

    public String issueAccessToken(Long memberId) {
        return issue(memberId, TokenType.ACCESS, accessTokenExpiry);
    }

    public String issueRefreshToken(Long memberId) {
        return issue(memberId, TokenType.REFRESH, refreshTokenExpiry);
    }

    /**
     * 이메일 인증을 마쳤다는 증명값을 만든다. 인증번호를 직접 맞힌 요청만 받으므로,
     * 가입할 때 이 값을 확인하면 남이 인증한 이메일로 가입하는 것을 막을 수 있다.
     *
     * @param verificationId 인증을 마친 email_verification 행의 ID
     */
    public String issueVerificationToken(Long verificationId, Duration validity) {
        return issue(verificationId, TokenType.VERIFICATION, validity);
    }

    /**
     * 증명값에서 인증 ID를 꺼낸다. 서명이 틀렸거나, 만료됐거나, 다른 용도의 토큰이면 비어 있다.
     *
     * <p>로그인 토큰과 달리 실패 이유를 나누지 않는다. 어느 경우든 가입 쪽에서는
     * "인증을 다시 하세요"로 같기 때문이다.
     */
    public Optional<Long> readVerificationId(String token) {
        try {
            return Optional.of(readSubject(token, TokenType.VERIFICATION));
        } catch (BaseException e) {
            return Optional.empty();
        }
    }

    /**
     * 토큰마다 jti에 무작위 값을 넣는다. 없으면 같은 회원에게 같은 초에 발급한 토큰이
     * 글자까지 똑같아져, 리프레시 토큰 해시의 유니크 제약에 걸려 500이 난다.
     */
    private String issue(Long subject, TokenType tokenType, Duration expiry) {
        Instant now = clock.instant();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(subject))
                .claim(CLAIM_TOKEN_TYPE, tokenType.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expiry)))
                .signWith(secretKey)
                .compact();
    }

    /**
     * 액세스 토큰에서 회원 ID를 꺼낸다. 리프레시 토큰을 넘기면 거부한다.
     */
    public Long getMemberIdFromAccessToken(String token) {
        return readSubject(token, TokenType.ACCESS);
    }

    /**
     * 리프레시 토큰에서 회원 ID를 꺼낸다. 액세스 토큰을 넘기면 거부한다.
     */
    public Long getMemberIdFromRefreshToken(String token) {
        return readSubject(token, TokenType.REFRESH);
    }

    private Long readSubject(String token, TokenType expected) {
        Claims claims = parse(token);
        if (!expected.name().equals(claims.get(CLAIM_TOKEN_TYPE, String.class))) {
            throw new BaseException(AuthErrorCode.TOKEN_TYPE_MISMATCH);
        }
        try {
            return Long.valueOf(claims.getSubject());
        } catch (NumberFormatException e) {
            throw new BaseException(AuthErrorCode.INVALID_TOKEN);
        }
    }

    private Claims parse(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(secretKey)
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            // 재발급으로 풀 수 있는 경우라 따로 구분한다.
            throw new BaseException(AuthErrorCode.EXPIRED_TOKEN);
        } catch (JwtException | IllegalArgumentException e) {
            // 서명 불일치, 형식 오류, null·빈 문자열 모두 여기로 온다.
            throw new BaseException(AuthErrorCode.INVALID_TOKEN);
        }
    }
}
