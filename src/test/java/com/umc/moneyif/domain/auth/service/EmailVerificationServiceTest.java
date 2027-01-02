package com.umc.moneyif.domain.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.umc.moneyif.domain.auth.dto.EmailVerificationConfirmRequest;
import com.umc.moneyif.domain.auth.dto.EmailVerificationRequest;
import com.umc.moneyif.domain.auth.dto.RetryAfter;
import com.umc.moneyif.domain.auth.entity.EmailVerification;
import com.umc.moneyif.domain.auth.entity.VerificationPurpose;
import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import com.umc.moneyif.domain.auth.jwt.JwtProvider;
import com.umc.moneyif.domain.auth.repository.EmailVerificationRepository;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.mail.MailSender;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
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
 * 실제 DB에 붙어서 돌린다.
 *
 * <p>틀린 횟수가 예외와 함께 롤백되지 않는지는 진짜로 커밋이 일어나야 확인할 수 있다.
 * 그래서 이 테스트에는 @Transactional을 붙이지 않고, 각 테스트가 직접 뒷정리를 한다.
 */
@SpringBootTest
class EmailVerificationServiceTest {

    private static final String EMAIL = "verify-test@moneyif.test";

    @TestConfiguration
    static class StubMailConfig {
        @Bean
        @Primary
        MailSender stubMailSender() {
            return new RecordingMailSender();
        }
    }

    /** 보낸 내용을 모아두고, 실패도 흉내낼 수 있는 가짜 발송기. */
    static class RecordingMailSender implements MailSender {
        final List<String> bodies = new ArrayList<>();
        boolean shouldFail = false;

        @Override
        public void send(String to, String subject, String body) {
            if (shouldFail) {
                throw new IllegalStateException("메일 발송 실패 시뮬레이션");
            }
            bodies.add(body);
        }
    }

    @Autowired private EmailVerificationService service;
    @Autowired private EmailVerificationRepository verificationRepository;
    @Autowired private MemberRepository memberRepository;
    @Autowired private EmailVerificationProperties properties;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private JwtProvider jwtProvider;
    @Autowired private Clock clock;
    @Autowired private MailSender mailSender;

    private RecordingMailSender mail() {
        return (RecordingMailSender) mailSender;
    }

    @BeforeEach
    @AfterEach
    void clean() {
        jdbcTemplate.update("delete from email_verification where email = ?", EMAIL);
        jdbcTemplate.update("delete from email_verification_lock where email = ?", EMAIL);
        memberRepository.findByEmail(EMAIL).ifPresent(memberRepository::delete);
        mail().bodies.clear();
        mail().shouldFail = false;
    }

    private String sendAndReadCode() {
        service.send(new EmailVerificationRequest(EMAIL));
        String body = mail().bodies.get(mail().bodies.size() - 1);
        return body.replaceAll("(?s).*인증번호는 (\\d{6}).*", "$1");
    }

    /** 쿨다운을 피하려고 발급 시각을 과거로 돌린 기록을 심는다. */
    private EmailVerification seed(String code, LocalDateTime createdAt, LocalDateTime expiresAt) {
        EmailVerification saved = verificationRepository.save(
                EmailVerification.issue(EMAIL, code, VerificationPurpose.SIGNUP, expiresAt));
        jdbcTemplate.update("update email_verification set created_at = ? where email_verification_id = ?",
                createdAt, saved.getEmailVerificationId());
        return saved;
    }

    private int storedAttemptCount(Long id) {
        return jdbcTemplate.queryForObject(
                "select attempt_count from email_verification where email_verification_id = ?",
                Integer.class, id);
    }

    private long rowCount() {
        return jdbcTemplate.queryForObject(
                "select count(*) from email_verification where email = ?", Long.class, EMAIL);
    }

    @Test
    @DisplayName("발송하면 인증번호가 메일로 나가고 기록이 남는다")
    void sendsCodeAndSavesRecord() {
        String code = sendAndReadCode();
        assertTrue(code.matches("\\d{6}"), "메일 본문에서 읽은 값: " + code);
        assertEquals(1, rowCount());
    }

    @Test
    @DisplayName("이미 가입된 이메일로는 발송하지 않는다")
    void rejectsAlreadyRegisteredEmail() {
        memberRepository.save(Member.createLocal(EMAIL, "hash", "기존"));

        BaseException e = assertThrows(BaseException.class,
                () -> service.send(new EmailVerificationRequest(EMAIL)));
        assertEquals(AuthErrorCode.EMAIL_ALREADY_REGISTERED, e.getBaseResponseCode());
        assertEquals(0, rowCount());
    }

    @Test
    @DisplayName("카카오로 가입된 이메일은 카카오 로그인으로 안내하도록 따로 알린다")
    void rejectsKakaoRegisteredEmailSeparately() {
        memberRepository.save(Member.createKakao("kakao-verification-test", EMAIL, null));

        BaseException e = assertThrows(BaseException.class,
                () -> service.send(new EmailVerificationRequest(EMAIL)));
        assertEquals(AuthErrorCode.EMAIL_REGISTERED_WITH_KAKAO, e.getBaseResponseCode());
        assertEquals(0, rowCount());
    }

    @Test
    @DisplayName("1분 안에 재발송하면 남은 초를 함께 알려준다")
    void tellsRemainingSecondsOnResend() {
        service.send(new EmailVerificationRequest(EMAIL));

        BaseException e = assertThrows(BaseException.class,
                () -> service.send(new EmailVerificationRequest(EMAIL)));
        assertEquals(AuthErrorCode.VERIFICATION_RESEND_TOO_SOON, e.getBaseResponseCode());

        RetryAfter data = assertInstanceOf(RetryAfter.class, e.getData());
        assertTrue(data.retryAfterSeconds() > 0
                        && data.retryAfterSeconds() <= properties.resendCooldown().toSeconds(),
                "남은 초: " + data.retryAfterSeconds());
    }

    @Test
    @DisplayName("24시간에 정해진 횟수를 넘기면 거부한다")
    void rejectsOverDailyLimit() {
        LocalDateTime now = LocalDateTime.now(clock);
        for (int i = 0; i < properties.dailyLimit(); i++) {
            // 쿨다운에 먼저 걸리지 않도록 발급 시각을 한 시간씩 벌려둔다.
            seed("10000" + i, now.minusHours(i + 1L), now.plusMinutes(5));
        }

        BaseException e = assertThrows(BaseException.class,
                () -> service.send(new EmailVerificationRequest(EMAIL)));
        assertEquals(AuthErrorCode.VERIFICATION_DAILY_LIMIT_EXCEEDED, e.getBaseResponseCode());
    }

    @Test
    @DisplayName("메일 발송이 실패하면 발급 기록도 남지 않아 횟수가 깎이지 않는다")
    void doesNotCountFailedSend() {
        mail().shouldFail = true;

        assertThrows(Exception.class, () -> service.send(new EmailVerificationRequest(EMAIL)));
        assertEquals(0, rowCount(), "받지도 못한 메일이 24시간 횟수를 깎으면 안 된다");

        // 실패 직후 다시 보내도 쿨다운에 걸리지 않는다.
        mail().shouldFail = false;
        service.send(new EmailVerificationRequest(EMAIL));
        assertEquals(1, rowCount());
    }

    @Test
    @DisplayName("맞는 번호를 넣으면 인증되고, 그 인증 ID가 든 가입용 증명값을 준다")
    void confirmsWithCorrectCode() {
        String code = sendAndReadCode();

        var response = service.confirm(new EmailVerificationConfirmRequest(EMAIL, code));
        EmailVerification verified = verificationRepository.findAll().get(0);
        assertNotNull(response.verifiedUntil());
        assertNotNull(verified.getVerifiedAt());
        assertEquals(verified.getEmailVerificationId(),
                jwtProvider.readVerificationId(response.verificationToken()).orElseThrow());
    }

    @Test
    @DisplayName("인증을 마친 번호는 다시 쓸 수 없다")
    void rejectsAlreadyVerifiedCode() {
        String code = sendAndReadCode();
        service.confirm(new EmailVerificationConfirmRequest(EMAIL, code));

        BaseException e = assertThrows(BaseException.class,
                () -> service.confirm(new EmailVerificationConfirmRequest(EMAIL, code)));
        assertEquals(AuthErrorCode.VERIFICATION_NOT_FOUND, e.getBaseResponseCode());
    }

    @Test
    @DisplayName("재발송하면 이전 번호로는 인증되지 않는다")
    void oldCodeStopsWorkingAfterResend() {
        LocalDateTime now = LocalDateTime.now(clock);
        seed("111111", now.minusMinutes(2), now.plusMinutes(3));
        String newCode = sendAndReadCode();

        BaseException e = assertThrows(BaseException.class,
                () -> service.confirm(new EmailVerificationConfirmRequest(EMAIL, "111111")));
        assertEquals(AuthErrorCode.VERIFICATION_CODE_MISMATCH, e.getBaseResponseCode());

        assertNotNull(service.confirm(
                new EmailVerificationConfirmRequest(EMAIL, newCode)).verifiedUntil());
    }

    @Test
    @DisplayName("유효 시간이 지난 번호는 만료로 거부한다")
    void rejectsExpiredCode() {
        LocalDateTime now = LocalDateTime.now(clock);
        seed("222222", now.minusMinutes(10), now.minusMinutes(5));

        BaseException e = assertThrows(BaseException.class,
                () -> service.confirm(new EmailVerificationConfirmRequest(EMAIL, "222222")));
        assertEquals(AuthErrorCode.VERIFICATION_EXPIRED, e.getBaseResponseCode());
    }

    @Test
    @DisplayName("발급한 적 없으면 먼저 요청하라고 안내한다")
    void rejectsWhenNeverIssued() {
        BaseException e = assertThrows(BaseException.class,
                () -> service.confirm(new EmailVerificationConfirmRequest(EMAIL, "333333")));
        assertEquals(AuthErrorCode.VERIFICATION_NOT_FOUND, e.getBaseResponseCode());
    }

    @Test
    @DisplayName("실제 DB에서 5번 틀리면 횟수가 쌓이고, 그 뒤로는 맞는 번호도 거부된다")
    void keepsAttemptCountAfterThrowingAndBlocksAtLimit() {
        String code = sendAndReadCode();
        Long id = verificationRepository.findAll().get(0).getEmailVerificationId();

        for (int i = 1; i <= properties.maxAttempts(); i++) {
            BaseException e = assertThrows(BaseException.class, () ->
                    service.confirm(new EmailVerificationConfirmRequest(EMAIL, "000000")));
            assertEquals(AuthErrorCode.VERIFICATION_CODE_MISMATCH, e.getBaseResponseCode());

            // 예외를 던졌어도 증가분은 DB에 남아 있어야 한다.
            assertEquals(i, storedAttemptCount(id), i + "번째로 틀린 뒤 attempt_count");
        }

        // 횟수를 다 쓴 뒤에는 맞는 번호를 넣어도 통하지 않는다.
        BaseException blocked = assertThrows(BaseException.class, () ->
                service.confirm(new EmailVerificationConfirmRequest(EMAIL, code)));
        assertEquals(AuthErrorCode.VERIFICATION_ATTEMPT_EXCEEDED, blocked.getBaseResponseCode());

        assertNull(jdbcTemplate.queryForObject(
                        "select verified_at from email_verification where email_verification_id = ?",
                        LocalDateTime.class, id),
                "막힌 뒤에 인증 완료로 바뀌면 안 된다");
        assertEquals(properties.maxAttempts(), storedAttemptCount(id));
    }
}
