package com.umc.moneyif.domain.auth.dto;

/**
 * @param accessToken          API 호출에 쓰는 토큰. Authorization: Bearer 로 보낸다
 * @param refreshToken         액세스 토큰이 만료되면 재발급에 쓴다
 * @param accessTokenExpiresIn 액세스 토큰이 몇 초 뒤에 만료되는지
 */
public record LoginResponse(
        String accessToken,
        String refreshToken,
        long accessTokenExpiresIn
) {
}
