package com.umc.moneyif.domain.auth.dto;

/**
 * 서비스가 컨트롤러에 넘기는 로그인 결과.
 *
 * <p>리프레시 토큰은 쿠키로 나가고 본문에는 담기지 않아서, 응답 DTO와 따로 들고 다닌다.
 * 쿠키를 만드는 일은 서블릿을 아는 컨트롤러가 맡는다.
 */
public record LoginResult(
        LoginResponse response,
        String refreshToken
) {
}
