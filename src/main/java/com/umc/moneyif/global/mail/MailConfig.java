package com.umc.moneyif.global.mail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

/**
 * 키가 있으면 실제 발송, 없으면 로그 출력을 고른다.
 *
 * <p>단 배포(prod)에서는 로그 출력을 허용하지 않는다. 인증번호가 로그에 남기 때문이다.
 * 그래서 prod인데 키가 없으면 기동 단계에서 멈춘다.
 */
@Slf4j
@Configuration
@EnableConfigurationProperties(MailProperties.class)
public class MailConfig {

    private static final String PROD_PROFILE = "prod";

    @Bean
    public MailSender mailSender(MailProperties properties, Environment environment) {
        boolean isProd = environment.acceptsProfiles(Profiles.of(PROD_PROFILE));
        String from = requireFrom(properties.from());

        if (hasApiKey(properties)) {
            log.info("메일 발송: Resend를 사용합니다. from={}", from);
            return new ResendMailSender(properties.apiKey(), from);
        }
        if (isProd) {
            throw new IllegalStateException(
                    "RESEND_API_KEY 환경변수가 없습니다. "
                            + "배포 환경에서는 인증번호를 로그로 출력할 수 없으므로 기동을 중단합니다.");
        }
        log.warn("""
                
                ┌─ 메일을 실제로 보내지 않습니다 ───────────────────────
                │ RESEND_API_KEY가 없어 내용을 로그로만 출력합니다.
                │ 로컬 개발용이며, 배포 환경에서는 기동이 중단됩니다.
                └──────────────────────────────────────────────────""");
        return new LoggingMailSender();
    }

    private boolean hasApiKey(MailProperties properties) {
        String apiKey = properties.apiKey();
        // 환경변수가 없으면 Spring이 "${RESEND_API_KEY}" 문자열을 그대로 넘기는 경우가 있다.
        return apiKey != null && !apiKey.isBlank() && !apiKey.startsWith("${");
    }

    private String requireFrom(String from) {
        if (from == null || from.isBlank() || from.startsWith("${")) {
            throw new IllegalStateException(
                    "보내는 주소(mail.from)가 비어 있습니다. MAIL_FROM 환경변수를 확인해주세요.");
        }
        return from;
    }
}
