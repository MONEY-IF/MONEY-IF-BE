package com.umc.moneyif.domain.auth.filter;

import com.umc.moneyif.domain.auth.jwt.JwtProvider;
import com.umc.moneyif.global.exception.BaseException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authorization 헤더의 액세스 토큰을 확인하고 memberId를 꺼내 넘긴다.
 *
 * <p>memberId는 request attribute로 넣는다. 기존 컨트롤러들이 이미
 * {@code @RequestAttribute("memberId")}로 받고 있어서, 이렇게 해야 기존 코드를
 * 고치지 않고 그대로 동작한다.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** 컨트롤러가 @RequestAttribute로 꺼내 쓰는 이름. */
    public static final String MEMBER_ID_ATTRIBUTE = "memberId";

    private static final String BEARER_PREFIX = "Bearer ";
    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private final JwtProvider jwtProvider;
    private final AuthErrorResponseWriter errorResponseWriter;

    /**
     * 공개 경로는 아예 건너뛴다.
     *
     * <p>프론트가 공통 인터셉터로 모든 요청에 토큰을 붙이는 경우가 많은데,
     * 그냥 두면 만료된 토큰을 들고 로그인하러 온 사용자가 로그인조차 못 하게 된다.
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return SecurityPaths.PUBLIC.stream().anyMatch(pattern -> PATH_MATCHER.match(pattern, path));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String token = resolveToken(request);
        if (token == null) {
            // 토큰이 아예 없으면 여기서 막지 않는다. 인증이 필요한 경로인지는
            // SecurityConfig가 판단하고, 거절은 JwtAuthenticationEntryPoint가 한다.
            filterChain.doFilter(request, response);
            return;
        }

        Long memberId;
        try {
            memberId = jwtProvider.getMemberIdFromAccessToken(token);
        } catch (BaseException e) {
            // 만료·위조·용도 불일치. 이유를 그대로 내려줘야 프론트가 재발급할지
            // 다시 로그인시킬지 판단할 수 있다.
            SecurityContextHolder.clearContext();
            errorResponseWriter.write(response, e.getBaseResponseCode());
            return;
        }

        request.setAttribute(MEMBER_ID_ATTRIBUTE, memberId);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(memberId, null, List.of()));
        filterChain.doFilter(request, response);
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return null;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }
}
