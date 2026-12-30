package com.umc.moneyif.global.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class MailConfigTest {

    private static final String FROM = "mail.from=onboarding@resend.dev";

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withUserConfiguration(MailConfig.class);
    }

    @Test
    @DisplayName("키가 있으면 Resend로 보낸다")
    void usesResendWhenApiKeyExists() {
        runner().withPropertyValues(FROM, "mail.api-key=re_test_key")
                .run(context -> assertThat(context).getBean(MailSender.class)
                        .isInstanceOf(ResendMailSender.class));
    }

    @Test
    @DisplayName("로컬에서 키가 없으면 로그로 출력한다")
    void usesLoggingWhenNoApiKeyOnLocal() {
        runner().withPropertyValues(FROM, "mail.api-key=")
                .run(context -> assertThat(context).getBean(MailSender.class)
                        .isInstanceOf(LoggingMailSender.class));
    }

    @Test
    @DisplayName("환경변수가 없어 placeholder 문자열이 들어와도 로그 출력으로 간다")
    void treatsUnresolvedPlaceholderAsMissing() {
        // 실제 RESEND_API_KEY를 쓰면 키를 넣어둔 사람의 PC에서는 값이 채워져 테스트가 깨진다.
        // 아무도 설정하지 않을 이름을 써서 "못 채운 placeholder"만 확인한다.
        runner().withPropertyValues(FROM, "mail.api-key=${MAIL_API_KEY_NEVER_SET}")
                .run(context -> assertThat(context).getBean(MailSender.class)
                        .isInstanceOf(LoggingMailSender.class));
    }

    @Test
    @DisplayName("prod에서 키가 없으면 기동이 실패한다")
    void failsToStartOnProdWithoutApiKey() {
        runner().withPropertyValues(FROM, "mail.api-key=")
                .withPropertyValues("spring.profiles.active=prod")
                .run(context -> assertThat(context)
                        .hasFailed()
                        .getFailure()
                        .rootCause()
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessageContaining("RESEND_API_KEY"));
    }

    @Test
    @DisplayName("prod에서는 로그 출력 구현체가 만들어지지 않는다")
    void neverUsesLoggingSenderOnProd() {
        runner().withPropertyValues(FROM, "mail.api-key=")
                .withPropertyValues("spring.profiles.active=prod")
                .run(context -> assertThat(context).hasFailed());

        // 키가 있으면 prod에서도 정상 기동하되 Resend를 쓴다.
        runner().withPropertyValues(FROM, "mail.api-key=re_test_key")
                .withPropertyValues("spring.profiles.active=prod")
                .run(context -> assertThat(context).getBean(MailSender.class)
                        .isInstanceOf(ResendMailSender.class)
                        .isNotInstanceOf(LoggingMailSender.class));
    }

    @Test
    @DisplayName("보내는 주소가 비어 있으면 기동이 실패한다")
    void failsWhenFromIsBlank() {
        runner().withPropertyValues("mail.from=", "mail.api-key=re_test_key")
                .run(context -> assertThat(context)
                        .hasFailed()
                        .getFailure()
                        .rootCause()
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessageContaining("mail.from"));
    }

    @Test
    @DisplayName("prod가 아닌 다른 프로필에서는 로그 출력이 허용된다")
    void allowsLoggingOnNonProdProfile() {
        runner().withPropertyValues(FROM, "mail.api-key=")
                .withPropertyValues("spring.profiles.active=dev")
                .run(context -> assertThat(context).getBean(MailSender.class)
                        .isInstanceOf(LoggingMailSender.class));
    }
}
