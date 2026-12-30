package com.umc.moneyif.global.mail;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * apiKey는 환경변수 RESEND_API_KEY에서 주입받는다. 코드와 설정 파일에 값을 두지 않는다.
 * 로컬에서는 비어 있을 수 있고, 그때는 로그 출력 구현체가 쓰인다.
 */
@ConfigurationProperties(prefix = "mail")
public record MailProperties(
        String from,
        String apiKey
) {
}
