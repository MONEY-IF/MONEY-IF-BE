package com.umc.moneyif.domain.auth.filter;

import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * 토큰 없이 보호된 API를 부른 경우의 응답.
 *
 * <p>이걸 지정하지 않으면 Spring Security 기본 동작이 403이나 HTML 페이지를 내보낸다.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final AuthErrorResponseWriter errorResponseWriter;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException authException) throws IOException {
        errorResponseWriter.write(response, AuthErrorCode.TOKEN_REQUIRED);
    }
}
