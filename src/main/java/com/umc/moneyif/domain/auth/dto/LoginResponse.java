package com.umc.moneyif.domain.auth.dto;

/**
 * 로그인 응답 본문.
 *
 * <p>리프레시 토큰은 여기 담지 않는다. HttpOnly 쿠키로 따로 내보내므로
 * 자바스크립트가 읽을 수 없고, XSS가 터져도 빼갈 수 없다.
 *
 * @param accessToken          API 호출에 쓰는 토큰. Authorization: Bearer 로 보낸다
 * @param accessTokenExpiresIn 액세스 토큰이 몇 초 뒤에 만료되는지
 */
public record LoginResponse(
        String accessToken,
        long accessTokenExpiresIn
) {
}
