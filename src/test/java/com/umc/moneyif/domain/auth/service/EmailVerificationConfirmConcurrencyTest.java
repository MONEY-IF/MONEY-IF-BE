package com.umc.moneyif.domain.auth.service;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.umc.moneyif.domain.auth.dto.EmailVerificationConfirmRequest;
import com.umc.moneyif.domain.auth.dto.EmailVerificationRequest;
import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import com.umc.moneyif.domain.auth.repository.EmailVerificationRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.mail.MailSender;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 인증번호 확인(confirm)의 동시성 문제 두 가지를 진짜 DB에서 재현한다.
 *
 * <p><b>커넥션 풀 고갈.</b> confirm이 커넥션을 쥔 채 틀린 횟수 기록에서 커넥션을
 * 하나 더 달라고 하면, 풀이 찰 만큼 동시에 들어왔을 때 모두가 서로를 기다린다.
 * 풀을 2개로 줄여 그 상황을 매번 만든다. 웹 요청에서는 open-in-view가 요청 내내
 * 커넥션을 쥐고 있을 수 있어서, 서비스를 직접 부르지 않고 HTTP로 보낸다.
 *
 * <p><b>횟수 덮어쓰기.</b> 맞는 번호를 든 요청이 행을 읽은 직후 다른 요청들이
 * 5회를 채우면, 인증이 성공하고 읽어둔 옛 횟수로 DB가 덮인다. 그 순간을 운에
 * 맡기지 않도록, 읽기가 끝난 직후에 끼어드는 훅을 리포지토리에 건다.
 */
@SpringBootTest(properties = {
        "spring.datasource.hikari.maximum-pool-size=2",
        "spring.datasource.hikari.connection-timeout=2000"
})
@AutoConfigureMockMvc
class EmailVerificationConfirmConcurrencyTest {

    private static final String EMAIL = "confirm-race@moneyif.test";
    private static final int THREADS = 10;

    /** 읽기 직후 한 번만 실행할 훅. 발송 쪽 읽기에는 걸리지 않게 쓸 때만 건다. */
    private static final AtomicReference<Runnable> AFTER_READ = new AtomicReference<>();

    private static final Map<String, String> SENT_CODES = new ConcurrentHashMap<>();

    @TestConfiguration
    static class Config {

        @Bean
        @Primary
        MailSender recordingMailSender() {
            return (to, subject, body) ->
                    SENT_CODES.put(to, body.replaceAll("(?s).*인증번호는 (\\d{6}).*", "$1"));
        }

        @Bean
        static BeanPostProcessor afterReadHook() {
            return new BeanPostProcessor() {
                @Override
                public Object postProcessAfterInitialization(Object bean, String beanName) {
                    if (!(bean instanceof EmailVerificationRepository repository)) {
                        return bean;
                    }
                    return Proxy.newProxyInstance(
                            EmailVerificationRepository.class.getClassLoader(),
                            new Class<?>[] {EmailVerificationRepository.class},
                            (proxy, method, args) -> {
                                Object result;
                                try {
                                    result = method.invoke(repository, args);
                                } catch (InvocationTargetException e) {
                                    throw e.getCause();
                                }
                                if (method.getName().startsWith("findFirstByEmailAndPurpose")) {
                                    Runnable hook = AFTER_READ.getAndSet(null);
                                    if (hook != null) {
                                        hook.run();
                                    }
                                }
                                return result;
                            });
                }
            };
        }
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private EmailVerificationService service;
    @Autowired private EmailVerificationProperties properties;
    @Autowired private JdbcTemplate jdbcTemplate;

    @BeforeEach
    @AfterEach
    void clean() {
        AFTER_READ.set(null);
        SENT_CODES.clear();
        jdbcTemplate.update("delete from email_verification where email = ?", EMAIL);
        jdbcTemplate.update("delete from email_verification_lock where email = ?", EMAIL);
    }

    private long latestId() {
        return jdbcTemplate.queryForObject(
                "select max(email_verification_id) from email_verification where email = ?",
                Long.class, EMAIL);
    }

    private int attemptCount() {
        return jdbcTemplate.queryForObject(
                "select attempt_count from email_verification where email_verification_id = ?",
                Integer.class, latestId());
    }

    @Test
    @DisplayName("틀린 번호 10개가 동시에 와도 커넥션을 기다리다 500이 나지 않는다")
    void doesNotExhaustConnectionPool() throws Exception {
        service.send(new EmailVerificationRequest(EMAIL));
        String wrongCode = SENT_CODES.get(EMAIL).equals("000000") ? "111111" : "000000";

        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        List<Integer> statuses = new CopyOnWriteArrayList<>();
        List<Throwable> crashes = new CopyOnWriteArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        long startedAt;
        try {
            for (int i = 0; i < THREADS; i++) {
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        statuses.add(mockMvc.perform(post("/api/auth/email-verifications/confirm")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("""
                                                {"email":"%s","code":"%s"}""".formatted(EMAIL, wrongCode)))
                                .andReturn().getResponse().getStatus());
                    } catch (Throwable t) {
                        crashes.add(t);
                    }
                });
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            startedAt = System.currentTimeMillis();
            start.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(90, TimeUnit.SECONDS), "요청이 끝나지 않았다");
        } finally {
            pool.shutdownNow();
        }
        long elapsed = System.currentTimeMillis() - startedAt;

        Map<Integer, Long> histogram = new TreeMap<>();
        statuses.forEach(s -> histogram.merge(s, 1L, Long::sum));

        assertTrue(crashes.isEmpty(), "요청 자체가 터졌다: " + crashes);
        assertEquals(Map.of(400, (long) THREADS), histogram,
                "전부 400이어야 한다. 상태 분포=" + histogram + ", 걸린 시간=" + elapsed + "ms");
        assertEquals(properties.maxAttempts(), attemptCount(), "틀린 횟수가 한도와 다르다");
    }

    @Test
    @DisplayName("맞는 번호를 동시에 두 번 보내면 한 번만 인증되고 나머지는 이미 인증된 것으로 거부된다")
    void verifiesOnlyOnceWhenCorrectCodeIsSentTwice() throws Exception {
        service.send(new EmailVerificationRequest(EMAIL));
        String correctCode = SENT_CODES.get(EMAIL);

        CountDownLatch start = new CountDownLatch(1);
        List<Object> outcomes = new CopyOnWriteArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int i = 0; i < 2; i++) {
                pool.submit(() -> {
                    try {
                        start.await();
                        service.confirm(new EmailVerificationConfirmRequest(EMAIL, correctCode));
                        outcomes.add("성공");
                    } catch (BaseException e) {
                        outcomes.add(e.getBaseResponseCode());
                    } catch (Throwable t) {
                        outcomes.add(t);
                    }
                });
            }
            start.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }

        // 순서에 따라 뒤 요청이 선검사(isVerified)에서 걸리기도, UPDATE 0행으로 걸리기도 한다.
        // 어느 쪽이든 응답은 같아야 한다.
        assertEquals(1, outcomes.stream().filter("성공"::equals).count(), "결과=" + outcomes);
        assertEquals(1, outcomes.stream().filter(AuthErrorCode.VERIFICATION_NOT_FOUND::equals).count(),
                "결과=" + outcomes);
    }

    @Test
    @DisplayName("맞는 번호를 읽은 직후 다른 요청이 먼저 인증하면, 웹 요청에서도 이미 인증된 것으로 거부된다")
    void rejectsAsAlreadyVerifiedWhenOtherRequestVerifiedMeanwhile() throws Exception {
        service.send(new EmailVerificationRequest(EMAIL));
        String correctCode = SENT_CODES.get(EMAIL);
        long id = latestId();

        // 두 요청이 모두 인증 전 상태를 읽고, 다른 쪽이 먼저 인증을 마친 상황을 만든다.
        // 뒤 요청은 UPDATE 0행으로 떨어져 다시 읽어 이유를 고르는데, open-in-view가 요청 내내
        // 같은 영속성 컨텍스트를 쥐고 있으면 처음 읽은 옛 엔티티가 그대로 돌아온다.
        // 서비스를 직접 부르면 open-in-view가 없어 재현되지 않으므로 HTTP로 보낸다.
        AFTER_READ.set(() -> {
            Thread other = new Thread(() -> jdbcTemplate.update(
                    "update email_verification set verified_at = now() where email_verification_id = ?",
                    id));
            other.start();
            try {
                other.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        String body = mockMvc.perform(post("/api/auth/email-verifications/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","code":"%s"}""".formatted(EMAIL, correctCode)))
                .andReturn().getResponse().getContentAsString();

        assertTrue(body.contains("\"code\":\"AUTH_400_1\""),
                "이미 인증된 번호인데 다른 이유로 거부됐다. 응답=" + body);
    }

    @Test
    @DisplayName("맞는 번호를 읽은 직후 5회가 채워지면 인증되지 않고 횟수도 덮이지 않는다")
    void doesNotVerifyOrResetCountWhenLimitReachedMeanwhile() {
        service.send(new EmailVerificationRequest(EMAIL));
        String correctCode = SENT_CODES.get(EMAIL);
        long id = latestId();
        int maxAttempts = properties.maxAttempts();

        // confirm이 행을 읽은 바로 그 순간, 다른 요청들이 5회를 채운 상황을 만든다.
        // 같은 스레드에서 실행하면 confirm의 트랜잭션에 합류해 버리므로 별도 스레드에서 커밋한다.
        AFTER_READ.set(() -> {
            Thread other = new Thread(() -> jdbcTemplate.update(
                    "update email_verification set attempt_count = ? where email_verification_id = ?",
                    maxAttempts, id));
            other.start();
            try {
                other.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        Throwable thrown = null;
        try {
            service.confirm(new EmailVerificationConfirmRequest(EMAIL, correctCode));
        } catch (Throwable t) {
            thrown = t;
        }
        Throwable outcome = thrown;
        int storedCount = attemptCount();
        LocalDateTime verifiedAt = jdbcTemplate.queryForObject(
                "select verified_at from email_verification where email_verification_id = ?",
                LocalDateTime.class, id);

        // 증상이 셋이라 한 번에 모두 보이도록 묶는다.
        assertAll(
                () -> assertTrue(outcome instanceof BaseException e
                                && e.getBaseResponseCode() == AuthErrorCode.VERIFICATION_ATTEMPT_EXCEEDED,
                        "5회를 다 채운 번호인데 초과로 거부되지 않았다. 결과=" + outcome),
                () -> assertEquals(maxAttempts, storedCount, "읽어둔 옛 횟수로 DB가 덮였다"),
                () -> assertNull(verifiedAt, "인증 완료로 기록됐다"));
    }
}
