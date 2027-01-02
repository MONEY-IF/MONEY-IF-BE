package com.umc.moneyif.domain.auth.service;

import com.umc.moneyif.domain.auth.dto.EmailVerificationConfirmRequest;
import com.umc.moneyif.domain.auth.dto.EmailVerificationConfirmResponse;
import com.umc.moneyif.domain.auth.dto.EmailVerificationRequest;
import com.umc.moneyif.domain.auth.dto.EmailVerificationResponse;
import com.umc.moneyif.domain.auth.entity.EmailVerification;
import com.umc.moneyif.domain.auth.entity.VerificationPurpose;
import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import com.umc.moneyif.domain.auth.jwt.JwtProvider;
import com.umc.moneyif.domain.auth.repository.EmailVerificationRepository;
import com.umc.moneyif.global.exception.BaseException;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private static final VerificationPurpose PURPOSE = VerificationPurpose.SIGNUP;

    private final EmailVerificationRepository verificationRepository;
    private final EmailVerificationSlotRegistry slotRegistry;
    private final EmailVerificationIssuer issuer;
    private final VerificationAttemptRecorder attemptRecorder;
    private final VerificationCompleter completer;
    private final EmailVerificationProperties properties;
    private final JwtProvider jwtProvider;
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
     * <p><b>이 메서드에 {@code @Transactional}을 붙이면 안 된다.</b> 읽은 엔티티를 바꿔
     * 저장하는 방식으로 돌아가면, 읽은 뒤 다른 요청이 틀린 횟수를 채웠을 때 읽어둔 옛
     * 횟수가 DB를 덮어 5회 제한이 풀린다. 또 틀린 횟수 기록이 커넥션을 하나 더 달라고
     * 하면서, 동시에 틀린 요청이 몰리면 풀이 바닥나 로그인까지 멈춘다.
     *
     * <p>그래서 판정은 읽어둔 값이 아니라 UPDATE의 조건이 한다. 맞으면
     * {@link VerificationCompleter}가, 틀리면 {@link VerificationAttemptRecorder}가
     * 각자의 짧은 트랜잭션에서 조건부로 바꾸고 바뀌었는지를 돌려준다.
     *
     * <p>아래 선검사들은 흔한 경우를 DB 쓰기 없이 돌려보내기 위한 것이고,
     * 동시 요청을 막는 건 UPDATE다.
     */
    public EmailVerificationConfirmResponse confirm(EmailVerificationConfirmRequest request) {
        String email = normalize(request.email());
        LocalDateTime now = LocalDateTime.now(clock);

        EmailVerification verification = findLatest(email);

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

        Long id = verification.getEmailVerificationId();
        if (!completer.complete(id, properties.maxAttempts(), now)) {
            throw whyNotCompleted(id);
        }
        // 인증번호를 맞힌 이 요청에만 증명값을 준다. 가입은 이메일이 아니라 이 값으로 확인한다.
        return new EmailVerificationConfirmResponse(now.plus(properties.verifiedValidity()),
                jwtProvider.issueVerificationToken(id, properties.verifiedValidity()));
    }

    private EmailVerification findLatest(String email) {
        return verificationRepository
                .findFirstByEmailAndPurposeOrderByCreatedAtDescEmailVerificationIdDesc(email, PURPOSE)
                .orElseThrow(() -> new BaseException(AuthErrorCode.VERIFICATION_NOT_FOUND));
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

    /**
     * 맞는 번호였는데 인증 완료로 바뀌지 않았다. 그사이 무슨 일이 있었는지 다시 읽어 고른다.
     *
     * <p>같은 번호로 두 번 눌러 다른 요청이 먼저 인증했다면, 이미 인증을 마친 번호를
     * 다시 쓸 때와 같은 응답을 준다. 그게 아니면 그사이 한도가 찬 것이다.
     *
     * <p>{@link #findLatest}로 다시 읽으면 안 된다. 웹 요청에서는 처음 읽은 옛 엔티티가
     * 돌아와 항상 인증 전으로 보이고, 그사이 재발송됐다면 다른 번호를 보게 된다.
     * 방금 UPDATE가 실패한 그 행의 지금 상태를 본다.
     */
    private BaseException whyNotCompleted(Long verificationId) {
        return verificationRepository.existsByEmailVerificationIdAndVerifiedAtIsNotNull(verificationId)
                ? new BaseException(AuthErrorCode.VERIFICATION_NOT_FOUND)
                : new BaseException(AuthErrorCode.VERIFICATION_ATTEMPT_EXCEEDED);
    }

    // 대소문자나 앞뒤 공백 때문에 같은 주소가 다르게 세어지지 않도록 맞춘다.
    private String normalize(String email) {
        return email.trim().toLowerCase();
    }
}
