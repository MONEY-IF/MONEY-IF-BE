package com.umc.moneyif.domain.auth.service;

import com.umc.moneyif.domain.auth.dto.EmailVerificationResponse;
import com.umc.moneyif.domain.auth.dto.RetryAfter;
import com.umc.moneyif.domain.auth.entity.EmailVerification;
import com.umc.moneyif.domain.auth.entity.VerificationPurpose;
import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import com.umc.moneyif.domain.auth.repository.EmailVerificationLockRepository;
import com.umc.moneyif.domain.auth.repository.EmailVerificationRepository;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.mail.MailSender;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 인증번호를 실제로 발급하는 트랜잭션.
 *
 * <p>{@link EmailVerificationService}에서 떼어낸 이유는 트랜잭션 경계 때문이다.
 * 자리 만들기는 이 트랜잭션이 열리기 전에 끝나야 하는데, 같은 클래스 안에서
 * 부르면 프록시를 거치지 않아 경계를 나눌 수 없다.
 */
@Component
@RequiredArgsConstructor
public class EmailVerificationIssuer {

    private static final String MAIL_SUBJECT = "[MONEY IF] 이메일 인증번호";

    private final EmailVerificationRepository verificationRepository;
    private final EmailVerificationLockRepository lockRepository;
    private final MemberRepository memberRepository;
    private final VerificationCodeGenerator codeGenerator;
    private final MailSender mailSender;
    private final EmailVerificationProperties properties;
    private final Clock clock;

    /**
     * 인증번호를 발급하고 메일로 보낸다.
     *
     * <p>메일 발송이 실패하면 예외가 밖으로 나가 이 트랜잭션이 통째로 롤백된다.
     * 방금 저장한 발급 기록도 함께 사라지므로, 받지 못한 메일이 24시간 횟수를
     * 깎지 않는다. 그래서 발송은 저장한 뒤 마지막에 한다.
     *
     * <p>자리를 잡는 일이 <b>첫 문장</b>이어야 한다. 그 앞에 다른 조회를 넣으면
     * REPEATABLE READ라 읽기 뷰가 그 시점에 고정되고, 자리를 잡은 뒤에도 경쟁
     * 요청이 커밋하기 전의 데이터를 보게 된다. 잠금을 쥐고도 1분 제한을 통과하는
     * 셈이라, 이 순서가 이 클래스의 핵심이다.
     */
    @Transactional
    public EmailVerificationResponse issue(String email, VerificationPurpose purpose) {
        acquireSlot(email, purpose);

        LocalDateTime now = LocalDateTime.now(clock);
        memberRepository.findByEmail(email).ifPresent(member -> {
            throw new BaseException(AuthErrorCode.emailRegistered(member.getProvider()));
        });
        verificationRepository
                .findFirstByEmailAndPurposeOrderByCreatedAtDescEmailVerificationIdDesc(email, purpose)
                .ifPresent(latest -> checkResendCooldown(latest, now));
        checkDailyLimit(email, purpose, now);

        String code = codeGenerator.generate();
        LocalDateTime expiresAt = now.plus(properties.expiry());
        verificationRepository.save(EmailVerification.issue(email, code, purpose, expiresAt));

        mailSender.send(email, MAIL_SUBJECT, buildBody(code));
        return new EmailVerificationResponse(expiresAt, properties.resendCooldown().toSeconds());
    }

    /**
     * 같은 이메일의 다른 요청이 처리 중이면 기다리지 않고 429로 돌려보낸다.
     *
     * <p>기다렸어도 결론은 같다. 앞 요청이 발급 기록을 남기는 순간 1분 제한에
     * 걸리기 때문이다. 남은 초는 쿨다운 전체를 그대로 준다. 앞 요청이 바로 뒤에
     * 커밋하므로 거의 1분이 통째로 남는다.
     */
    private void acquireSlot(String email, VerificationPurpose purpose) {
        try {
            // 자리가 없으면 잠그지 못한 채로 통과해 버린다. 자리는 지우지 않으므로
            // 비어 있다면 ensureSlot을 건너뛴 호출이고, 조용히 넘어가서는 안 된다.
            lockRepository.acquire(email, purpose.name())
                    .orElseThrow(() -> new IllegalStateException(
                            "발송 자리가 없습니다. ensureSlot을 먼저 호출해야 합니다."));
        } catch (PessimisticLockingFailureException e) {
            throw new BaseException(AuthErrorCode.VERIFICATION_RESEND_TOO_SOON,
                    new RetryAfter(properties.resendCooldown().toSeconds()));
        }
    }

    private void checkResendCooldown(EmailVerification latest, LocalDateTime now) {
        LocalDateTime availableAt = latest.getCreatedAt().plus(properties.resendCooldown());
        if (now.isBefore(availableAt)) {
            long remaining = Math.max(1, Duration.between(now, availableAt).toSeconds());
            throw new BaseException(AuthErrorCode.VERIFICATION_RESEND_TOO_SOON,
                    new RetryAfter(remaining));
        }
    }

    private void checkDailyLimit(String email, VerificationPurpose purpose, LocalDateTime now) {
        LocalDateTime from = now.minus(properties.dailyWindow());
        long sent = verificationRepository
                .countByEmailAndPurposeAndCreatedAtAfter(email, purpose, from);
        if (sent >= properties.dailyLimit()) {
            throw new BaseException(AuthErrorCode.VERIFICATION_DAILY_LIMIT_EXCEEDED);
        }
    }

    private String buildBody(String code) {
        return """
                인증번호는 %s 입니다.
                %d분 안에 입력해주세요.""".formatted(code, properties.expiry().toMinutes());
    }
}
