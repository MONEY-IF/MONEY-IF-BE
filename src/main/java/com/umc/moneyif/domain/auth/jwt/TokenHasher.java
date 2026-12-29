package com.umc.moneyif.domain.auth.jwt;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.stereotype.Component;

/**
 * 리프레시 토큰을 DB에 저장하기 전에 해시한다.
 *
 * <p>BCrypt를 쓰지 않는 이유: BCrypt는 같은 입력도 매번 다른 결과를 내서
 * 토큰 값으로 행을 찾을 수 없다. 재발급·로그아웃은 받은 토큰으로 행을 조회해야
 * 하므로 결과가 일정한 SHA-256을 쓴다. 토큰은 비밀번호와 달리 길이와 무작위성이
 * 충분해서 무차별 대입 위험이 낮다.
 */
@Component
public class TokenHasher {

    /** SHA-256 결과를 소문자 hex로 바꾼 64자. refresh_token.token_hash와 길이가 같다. */
    public String hash(String token) {
        MessageDigest digest = newDigest();
        byte[] hashed = digest.digest(token.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder(hashed.length * 2);
        for (byte b : hashed) {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16));
            hex.append(Character.forDigit(b & 0xF, 16));
        }
        return hex.toString();
    }

    private MessageDigest newDigest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            // SHA-256은 모든 JVM이 반드시 제공한다. 여기 올 일은 없다.
            throw new IllegalStateException("SHA-256을 사용할 수 없습니다.", e);
        }
    }
}
