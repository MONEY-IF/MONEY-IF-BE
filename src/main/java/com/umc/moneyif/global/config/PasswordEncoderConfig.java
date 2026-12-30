package com.umc.moneyif.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 비밀번호 해시 방식. 가입과 로그인이 같은 빈을 써야 하므로 한곳에 둔다.
 *
 * <p>SecurityConfig가 아니라 별도 설정으로 둔 이유: SecurityConfig가 이 빈을 쓰는
 * 서비스를 다시 참조하게 되면 순환 참조가 생긴다.
 */
@Configuration
public class PasswordEncoderConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
