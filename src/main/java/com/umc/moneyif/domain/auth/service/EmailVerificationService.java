package com.umc.moneyif.domain.auth.service;

import com.umc.moneyif.domain.auth.dto.EmailVerificationConfirmRequest;
import com.umc.moneyif.domain.auth.dto.EmailVerificationConfirmResponse;
import com.umc.moneyif.domain.auth.dto.EmailVerificationRequest;
import com.umc.moneyif.domain.auth.dto.EmailVerificationResponse;
import com.umc.moneyif.domain.auth.dto.RetryAfter;
import com.umc.moneyif.domain.auth.entity.EmailVerification;
import com.umc.moneyif.domain.auth.entity.VerificationPurpose;
import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import com.umc.moneyif.domain.auth.repository.EmailVerificationRepository;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.mail.MailSender;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private static final VerificationPurpose PURPOSE = VerificationPurpose.SIGNUP;
    private static final String MAIL_SUBJECT = "[MONEY IF] 이메일 인증번호";

    private final EmailVerificationRepository verificationRepository;
    private final MemberRepository memberRepository;
    private final VerificationCodeGenerator codeGenerator;
    private final VerificationAttemptRecorder attemptRecorder;
    private final MailSender mailSender;
    private final EmailVerificationProperties properties;
    private final Clock clock;

    /**
     * 인증번호를 발급하고 메일로 보낸다.
     *
     * <p>메일 발송이 실패하면 예외가 밖으로 나가 이 트랜잭션이 통째로 롤백된다.
     * 방금 저장한 발급 기록도 함께 사라지므로, 받지 못한 메일이 24시간 횟수를
     * 깎지 않는다. 그래서 발송은 저장한 뒤 마지막에 한다.
     */
    @Transactional
    public EmailVerificationResponse send(EmailVerificationRequest request) {
        String email = normalize(request.email());
        LocalDateTime now = LocalDateTime.now(clock);

        if (memberRepository.existsByEmail(email)) {
            throw new BaseException(AuthErrorCode.EMAIL_ALREADY_REGISTERED);
        }
        verificationRepository
                .findFirstByEmailAndPurposeOrderByCreatedAtDescEmailVerificationIdDesc(email, PURPOSE)
                .ifPresent(latest -> checkResendCooldown(latest, now));
        checkDailyLimit(email, now);

        String code = codeGenerator.generate();
        LocalDateTime expiresAt = now.plus(properties.expiry());
        verificationRepository.save(EmailVerification.issue(email, code, PURPOSE, expiresAt));

        mailSender.send(email, MAIL_SUBJECT, buildBody(code));
        return new EmailVerificationResponse(expiresAt, properties.resendCooldown().toSeconds());
    }

    /**
     * 인증번호를 확인한다.
     *
     * <p>틀렸을 때는 {@link VerificationAttemptRecorder}가 별도 트랜잭션으로 횟수를
     * 먼저 올린 뒤 예외를 던진다. 같은 트랜잭션에서 올리면 예외와 함께 롤백되어
     * 5회 제한이 영영 동작하지 않는다.
     */
    @Transactional
    public EmailVerificationConfirmResponse confirm(EmailVerificationConfirmRequest request) {
        String email = normalize(request.email());
        LocalDateTime now = LocalDateTime.now(clock);

        EmailVerification verification = verificationRepository
                .findFirstByEmailAndPurposeOrderByCreatedAtDescEmailVerificationIdDesc(email, PURPOSE)
                .orElseThrow(() -> new BaseException(AuthErrorCode.VERIFICATION_NOT_FOUND));

        if (verification.isVerified()) {
            // 이미 인증을 마친 번호다. 다시 받아야 한다.
            throw new BaseException(AuthErrorCode.VERIFICATION_NOT_FOUND);
        }
        if (verification.hasExceededAttempts(properties.maxAttempts())) {
            throw new BaseException(AuthErrorCode.VERIFICATION_ATTEMPT_EXCEEDED);
        }
        if (verification.isExpired(now)) {
            throw new BaseException(AuthErrorCode.VERIFICATION_EXPIRED);
        }
        if (!verification.matches(request.code())) {
            attemptRecorder.record(verification.getEmailVerificationId());
            throw new BaseException(AuthErrorCode.VERIFICATION_CODE_MISMATCH);
        }

        verification.verify(now);
        return new EmailVerificationConfirmResponse(now.plus(properties.verifiedValidity()));
    }

    private void checkResendCooldown(EmailVerification latest, LocalDateTime now) {
        LocalDateTime availableAt = latest.getCreatedAt().plus(properties.resendCooldown());
        if (now.isBefore(availableAt)) {
            long remaining = Math.max(1, Duration.between(now, availableAt).toSeconds());
            throw new BaseException(AuthErrorCode.VERIFICATION_RESEND_TOO_SOON,
                    new RetryAfter(remaining));
        }
    }

    private void checkDailyLimit(String email, LocalDateTime now) {
        LocalDateTime from = now.minus(properties.dailyWindow());
        long sent = verificationRepository
                .countByEmailAndPurposeAndCreatedAtAfter(email, PURPOSE, from);
        if (sent >= properties.dailyLimit()) {
            throw new BaseException(AuthErrorCode.VERIFICATION_DAILY_LIMIT_EXCEEDED);
        }
    }

    // 대소문자나 앞뒤 공백 때문에 같은 주소가 다르게 세어지지 않도록 맞춘다.
    private String normalize(String email) {
        return email.trim().toLowerCase();
    }

    private String buildBody(String code) {
        return """
                인증번호는 %s 입니다.
                %d분 안에 입력해주세요.""".formatted(code, properties.expiry().toMinutes());
    }
}
