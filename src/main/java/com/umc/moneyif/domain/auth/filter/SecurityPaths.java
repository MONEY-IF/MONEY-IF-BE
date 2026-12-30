package com.umc.moneyif.domain.auth.filter;

import java.util.List;

/**
 * 토큰 없이 부를 수 있는 경로.
 *
 * <p>SecurityConfig의 permitAll 목록과 JwtAuthenticationFilter의 건너뛸 목록이
 * 어긋나면, 공개 API인데 만료된 토큰 때문에 401이 나는 식으로 엇나간다.
 * 그래서 한곳에서만 정의한다.
 */
public final class SecurityPaths {

    public static final List<String> PUBLIC = List.of(
            "/api/auth/login",
            "/api/auth/signup",
            "/api/auth/reissue",
            "/api/auth/email-verifications/**",
            "/api/auth/kakao/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/v3/api-docs/**",
            // 서버 내부 오류가 401로 가려지지 않도록 열어둔다.
            "/error"
    );

    private SecurityPaths() {
    }
}
