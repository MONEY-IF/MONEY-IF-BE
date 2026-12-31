package com.umc.moneyif.domain.auth.service;

import com.umc.moneyif.domain.auth.dto.EmailVerificationConfirmRequest;
import com.umc.moneyif.domain.auth.dto.EmailVerificationConfirmResponse;
import com.umc.moneyif.domain.auth.dto.EmailVerificationRequest;
import com.umc.moneyif.domain.auth.dto.EmailVerificationResponse;
import com.umc.moneyif.domain.auth.entity.EmailVerification;
import com.umc.moneyif.domain.auth.entity.VerificationPurpose;
import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import com.umc.moneyif.domain.auth.repository.EmailVerificationRepository;
import com.umc.moneyif.global.exception.BaseException;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private static final VerificationPurpose PURPOSE = VerificationPurpose.SIGNUP;

    private final EmailVerificationRepository verificationRepository;
    private final EmailVerificationSlotRegistry slotRegistry;
    private final EmailVerificationIssuer issuer;
    private final VerificationAttemptRecorder attemptRecorder;
    private final EmailVerificationProperties properties;
    private final Clock clock;

    /**
     * 인증번호 발송. 트랜잭션 두 개로 나뉜다.
     *
     * <p>먼저 자리를 만들어 커밋하고, 그다음 발급 트랜잭션이 그 자리를 잡는다.
     * 순서를 지키는 이유는 커넥션이다. 발급 트랜잭션 안에서 자리를 만들면
     * 요청 하나가 커넥션 두 개를 동시에 쥔다.
     *
     * <p><b>이 메서드에 {@code @Transactional}을 붙이면 안 된다.</b> 붙이는 순간
     * 자리 만들기가 발급 트랜잭션에 합류해 위 구분이 사라진다.
     */
    public EmailVerificationResponse send(EmailVerificationRequest request) {
        String email = normalize(request.email());

        slotRegistry.ensureSlot(email, PURPOSE);
        return issuer.issue(email, PURPOSE);
    }

    /**
     * 인증번호를 확인한다.
     *
     * <p>틀렸을 때는 {@link VerificationAttemptRecorder}가 별도 트랜잭션으로 횟수를
     * 먼저 올린 뒤 예외를 던진다. 같은 트랜잭션에서 올리면 예외와 함께 롤백되어
     * 5회 제한이 영영 동작하지 않는다.
     *
     * <p>아래 {@code hasExceededAttempts} 검사만으로는 동시 요청을 막지 못한다.
     * 두 요청이 같은 횟수를 읽고 둘 다 통과할 수 있기 때문이다. 실제 차단은
     * 횟수를 올리는 UPDATE가 조건부로 수행하고, 이 검사는 맞는 번호를 들고 온
     * 요청까지 막기 위해 남겨둔다.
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
            throw mismatchOrExceeded(verification.getEmailVerificationId());
        }

        verification.verify(now);
        return new EmailVerificationConfirmResponse(now.plus(properties.verifiedValidity()));
    }

    /**
     * 틀린 횟수를 올려 보고, 올라가지 않았으면 이미 한도를 채운 것이다.
     *
     * <p>한도 검사와 증가를 UPDATE 한 번으로 묶었기 때문에, 같은 번호로 동시에
     * 틀린 요청이 들어와도 허용되는 횟수를 넘겨 통과시키지 않는다.
     */
    private BaseException mismatchOrExceeded(Long verificationId) {
        boolean counted = attemptRecorder.record(verificationId, properties.maxAttempts());
        return counted
                ? new BaseException(AuthErrorCode.VERIFICATION_CODE_MISMATCH)
                : new BaseException(AuthErrorCode.VERIFICATION_ATTEMPT_EXCEEDED);
    }

    // 대소문자나 앞뒤 공백 때문에 같은 주소가 다르게 세어지지 않도록 맞춘다.
    private String normalize(String email) {
        return email.trim().toLowerCase();
    }
}
