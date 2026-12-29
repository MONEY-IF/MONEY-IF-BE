package com.umc.moneyif.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /**
     * JWT 인증을 붙이기 전까지 쓰는 임시 설정이다.
     * Spring Security는 기본값이 전체 인증 요구라, 이 설정이 없으면 기존 API와
     * Swagger가 모두 막힌다. 실제 인증 규칙은 JWT 필터와 함께 채운다.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                // 토큰 기반이라 세션과 폼 로그인을 쓰지 않음
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // WebConfig의 CORS 설정을 시큐리티 필터에서도 적용함
                .cors(Customizer.withDefaults())
                // TODO: JWT 필터 추가 시 엔드포인트별 인증 규칙으로 교체함
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .build();
    }
}
