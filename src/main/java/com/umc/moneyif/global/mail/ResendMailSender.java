package com.umc.moneyif.global.mail;

import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Resend HTTP API로 메일을 보낸다.
 *
 * <p>본문에는 인증번호 같은 민감한 값이 들어가므로 로그로 남기지 않는다.
 * 실패했을 때도 받는 주소와 상태 코드만 남긴다.
 */
@Slf4j
public class ResendMailSender implements MailSender {

    private static final String SEND_URL = "https://api.resend.com/emails";

    /**
     * 발송은 트랜잭션 안에서, 그것도 이메일별 잠금을 쥔 채로 일어난다.
     * Resend가 응답하지 않으면 그동안 잠금과 커넥션이 묶이므로 상한을 둔다.
     */
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final RestClient restClient;
    private final String from;

    public ResendMailSender(String apiKey, String from) {
        this.restClient = RestClient.builder()
                .baseUrl(SEND_URL)
                .requestFactory(requestFactory())
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .build();
        this.from = from;
    }

    private static JdkClientHttpRequestFactory requestFactory() {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(TIMEOUT)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(TIMEOUT);
        return factory;
    }

    @Override
    public void send(String to, String subject, String body) {
        Map<String, Object> payload = Map.of(
                "from", from,
                "to", List.of(to),
                "subject", subject,
                "text", body);
        try {
            restClient.post()
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            // 보낸 내용은 남기지 않는다. 주소만으로도 원인 추적에 충분하다.
            log.error("메일 발송 실패. to={}, subject={}", to, subject, e);
            throw new BaseException(ErrorResponseCode.SERVER_ERROR);
        }
    }
}
