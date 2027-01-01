package com.umc.moneyif.domain.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.umc.moneyif.domain.auth.dto.EmailVerificationConfirmRequest;
import com.umc.moneyif.domain.auth.dto.EmailVerificationRequest;
import com.umc.moneyif.domain.auth.entity.VerificationPurpose;
import com.umc.moneyif.domain.auth.dto.RetryAfter;
import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.mail.MailSender;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 같은 이메일로 동시에 들어온 요청이 제한을 넘기지 못하는지 진짜 DB에서 확인한다.
 *
 * <p>동시성은 트랜잭션이 실제로 커밋되고 잠금이 걸려야 재현된다. 그래서
 * {@code @Transactional} 없이 돌리고, 각 테스트가 직접 뒷정리를 한다.
 *
 * <p>스레드를 미리 띄워 {@link CountDownLatch} 앞에 세워두고 한 번에 푼다.
 * 순서대로 부르면 경합 자체가 일어나지 않아 수정 전 코드도 통과한다.
 */
@SpringBootTest
class EmailVerificationConcurrencyTest {

    /** 자리가 아직 없는 이메일. 자리 만들기부터 경합한다. */
    private static final String FRESH_EMAIL = "race-fresh@moneyif.test";

    /** 자리가 이미 있는 이메일. 잠금 경합만 일어난다. */
    private static final String EXISTING_EMAIL = "race-existing@moneyif.test";

    private static final int THREADS = 8;

    @TestConfiguration
    static class StubMailConfig {
        @Bean
        @Primary
        MailSender stubMailSender() {
            return (to, subject, body) -> {
            };
        }
    }

    @Autowired private EmailVerificationService service;
    @Autowired private EmailVerificationSlotRegistry slotRegistry;
    @Autowired private EmailVerificationProperties properties;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private javax.sql.DataSource dataSource;

    @BeforeEach
    @AfterEach
    void clean() {
        for (String email : List.of(FRESH_EMAIL, EXISTING_EMAIL)) {
            jdbcTemplate.update("delete from email_verification where email = ?", email);
            jdbcTemplate.update("delete from email_verification_lock where email = ?", email);
        }
    }

    private long issuedCount(String email) {
        return jdbcTemplate.queryForObject(
                "select count(*) from email_verification where email = ?", Long.class, email);
    }

    private long slotCount(String email) {
        return jdbcTemplate.queryForObject(
                "select count(*) from email_verification_lock where email = ?", Long.class, email);
    }

    /** 스레드 {@value #THREADS}개를 동시에 풀고, 각 실행이 던진 예외를 모아 돌려준다. */
    private Outcome runTogether(Runnable action) throws InterruptedException {
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(THREADS);
        AtomicInteger succeeded = new AtomicInteger();
        List<Throwable> failures = new CopyOnWriteArrayList<>();

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        try {
            for (int i = 0; i < THREADS; i++) {
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        action.run();
                        succeeded.incrementAndGet();
                    } catch (Throwable t) {
                        failures.add(t);
                    } finally {
                        done.countDown();
                    }
                });
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS), "스레드가 제때 준비되지 않았다");
            start.countDown();
            assertTrue(done.await(60, TimeUnit.SECONDS), "동시 요청이 제때 끝나지 않았다");
        } finally {
            pool.shutdownNow();
        }
        return new Outcome(succeeded.get(), failures);
    }

    private record Outcome(int succeeded, List<Throwable> failures) {

        long countOf(AuthErrorCode code) {
            return failures.stream()
                    .filter(BaseException.class::isInstance)
                    .map(BaseException.class::cast)
                    .filter(e -> e.getBaseResponseCode() == code)
                    .count();
        }

        String describe() {
            return failures.stream()
                    .map(t -> t instanceof BaseException e
                            ? e.getBaseResponseCode().getCode()
                            : t.getClass().getSimpleName() + ": " + t.getMessage())
                    .toList()
                    .toString();
        }
    }

    @Test
    @DisplayName("처음 보는 이메일로 동시에 발송 요청해도 한 건만 나간다")
    void allowsOnlyOneSendForFreshEmail() throws InterruptedException {
        Outcome outcome = runTogether(
                () -> service.send(new EmailVerificationRequest(FRESH_EMAIL)));

        assertEquals(1, outcome.succeeded(), "성공이 1건이 아니다. 실패 내역=" + outcome.describe());
        assertEquals(1, issuedCount(FRESH_EMAIL), "발급 기록이 1건이 아니다");
        assertEquals(1, slotCount(FRESH_EMAIL), "자리가 1개가 아니다");
        assertEquals(THREADS - 1L, outcome.countOf(AuthErrorCode.VERIFICATION_RESEND_TOO_SOON),
                "나머지가 모두 429로 떨어지지 않았다. 실패 내역=" + outcome.describe());
    }

    @Test
    @DisplayName("자리가 이미 있는 이메일로 동시에 발송 요청해도 한 건만 나간다")
    void allowsOnlyOneSendWhenSlotExists() throws InterruptedException {
        slotRegistry.ensureSlot(EXISTING_EMAIL, VerificationPurpose.SIGNUP);
        assertEquals(1, slotCount(EXISTING_EMAIL), "사전 준비 실패: 자리가 만들어지지 않았다");

        Outcome outcome = runTogether(
                () -> service.send(new EmailVerificationRequest(EXISTING_EMAIL)));

        assertEquals(1, outcome.succeeded(), "성공이 1건이 아니다. 실패 내역=" + outcome.describe());
        assertEquals(1, issuedCount(EXISTING_EMAIL), "발급 기록이 1건이 아니다");
        assertEquals(THREADS - 1L, outcome.countOf(AuthErrorCode.VERIFICATION_RESEND_TOO_SOON),
                "나머지가 모두 429로 떨어지지 않았다. 실패 내역=" + outcome.describe());
    }

    @Test
    @DisplayName("동시에 틀린 번호를 넣어도 허용된 횟수를 넘겨 시도할 수 없다")
    void doesNotExceedAttemptLimitUnderConcurrency() throws InterruptedException {
        service.send(new EmailVerificationRequest(EXISTING_EMAIL));
        int maxAttempts = properties.maxAttempts();

        Outcome outcome = runTogether(() -> service.confirm(
                new EmailVerificationConfirmRequest(EXISTING_EMAIL, "000000")));

        assertEquals(0, outcome.succeeded(), "틀린 번호인데 인증에 성공했다");
        assertEquals(maxAttempts, storedAttemptCount(),
                "틀린 횟수가 한도를 넘겨 쌓였다. 실패 내역=" + outcome.describe());
        assertEquals(maxAttempts, outcome.countOf(AuthErrorCode.VERIFICATION_CODE_MISMATCH),
                "시도로 인정된 요청 수가 한도와 다르다. 실패 내역=" + outcome.describe());
        assertEquals(THREADS - (long) maxAttempts,
                outcome.countOf(AuthErrorCode.VERIFICATION_ATTEMPT_EXCEEDED),
                "한도를 넘은 요청이 초과로 거부되지 않았다. 실패 내역=" + outcome.describe());
    }

    /**
     * 위 테스트들은 둘 중 무엇으로 막혔든 429를 받으므로, NOWAIT이 실제로 동작하는지는
     * 구분하지 못한다. 여기서는 자리를 확실히 쥔 상태를 만들어 그 경로만 확인한다.
     *
     * <p>MySQL이 NOWAIT 실패로 주는 오류를 스프링이 잠금 실패로 옮겨주지 않으면
     * 다른 예외가 그대로 올라와 이 테스트가 깨진다.
     */
    @Test
    @DisplayName("다른 요청이 자리를 쥐고 있으면 기다리지 않고 429를 받는다")
    void failsFastWhileSlotIsHeld() throws Exception {
        slotRegistry.ensureSlot(EXISTING_EMAIL, VerificationPurpose.SIGNUP);

        try (Connection holder = dataSource.getConnection()) {
            holder.setAutoCommit(false);
            try (PreparedStatement statement = holder.prepareStatement(
                    "select email_verification_lock_id from email_verification_lock "
                            + "where email = ? for update")) {
                statement.setString(1, EXISTING_EMAIL);
                try (ResultSet rows = statement.executeQuery()) {
                    assertTrue(rows.next(), "사전 준비 실패: 잡을 자리가 없다");
                }
            }

            long startedAt = System.currentTimeMillis();
            BaseException thrown = assertThrows(BaseException.class,
                    () -> service.send(new EmailVerificationRequest(EXISTING_EMAIL)));
            long elapsed = System.currentTimeMillis() - startedAt;

            assertEquals(AuthErrorCode.VERIFICATION_RESEND_TOO_SOON, thrown.getBaseResponseCode());
            assertEquals(properties.resendCooldown().toSeconds(),
                    ((RetryAfter) thrown.getData()).retryAfterSeconds());
            assertTrue(elapsed < 5_000,
                    "기다리지 않고 바로 떨어져야 하는데 " + elapsed + "ms 걸렸다");
            assertEquals(0, issuedCount(EXISTING_EMAIL), "잠긴 동안 발급이 일어났다");

            holder.rollback();
        }
    }

    private int storedAttemptCount() {
        return jdbcTemplate.queryForObject(
                "select attempt_count from email_verification where email = ? "
                        + "order by email_verification_id desc limit 1",
                Integer.class, EXISTING_EMAIL);
    }
}
