package com.umc.moneyif.domain.auth.service;

import com.umc.moneyif.domain.auth.dto.LoginResult;
import com.umc.moneyif.domain.auth.dto.SignupRequest;
import com.umc.moneyif.domain.auth.entity.EmailVerification;
import com.umc.moneyif.domain.auth.entity.VerificationPurpose;
import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import com.umc.moneyif.domain.auth.repository.EmailVerificationRepository;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.entity.Provider;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.member.service.MemberAgreementService;
import com.umc.moneyif.domain.member.service.MemberRegistrar;
import com.umc.moneyif.global.exception.BaseException;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SignupService {

    private final MemberRepository memberRepository;
    private final EmailVerificationRepository verificationRepository;
    private final MemberRegistrar memberRegistrar;
    private final MemberAgreementService agreementService;
    private final TokenIssuer tokenIssuer;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationProperties verificationProperties;
    private final Clock clock;

    /**
     * 이메일로 가입하고 바로 로그인된 상태를 돌려준다.
     *
     * <p>회원, 모아, 시작 가이드, 약관, 리프레시 토큰을 한 트랜잭션에서 만든다. 중간에
     * 하나라도 실패하면 회원 행도 남지 않는다.
     *
     * <p>인증번호는 따로 "썼다"고 표시하지 않는다. 가입하면 회원 행이 생겨서 같은 이메일로
     * 다시 가입하려 하면 이미 가입된 이메일로 막힌다.
     */
    @Transactional
    public LoginResult signup(SignupRequest request) {
        String email = normalize(request.email());
        LocalDateTime now = LocalDateTime.now(clock);

        memberRepository.findByEmail(email).ifPresent(existing -> {
            throw new BaseException(existing.getProvider() == Provider.KAKAO
                    ? AuthErrorCode.EMAIL_REGISTERED_WITH_KAKAO
                    : AuthErrorCode.EMAIL_ALREADY_REGISTERED);
        });
        if (!isVerified(email, now)) {
            throw new BaseException(AuthErrorCode.EMAIL_NOT_VERIFIED);
        }

        Member member = register(email, request.password());
        agreementService.agree(member.getMemberId(), request.agreements(), now);
        return tokenIssuer.issue(member);
    }

    /**
     * 가장 최근 인증번호로 인증을 마쳤고, 그 뒤 유효 시간(30분)이 지나지 않았는지.
     * 인증 후 번호를 다시 받았다면 가장 최근 번호는 인증 전이라 다시 인증해야 한다.
     */
    private boolean isVerified(String email, LocalDateTime now) {
        return verificationRepository
                .findFirstByEmailAndPurposeOrderByCreatedAtDescEmailVerificationIdDesc(
                        email, VerificationPurpose.SIGNUP)
                .map(EmailVerification::getVerifiedAt)
                .filter(verifiedAt -> now.isBefore(
                        verifiedAt.plus(verificationProperties.verifiedValidity())))
                .isPresent();
    }

    /**
     * 같은 이메일로 동시에 가입하면 둘 다 위의 중복 검사를 통과한다. 뒤 요청은 회원 저장에서
     * 이메일 유니크 위반이 나는데, 그대로 두면 500이라 이미 가입된 이메일로 바꿔 내린다.
     * 예외를 다시 던지므로 트랜잭션은 그대로 롤백된다.
     */
    private Member register(String email, String rawPassword) {
        Member member = Member.createLocal(email, passwordEncoder.encode(rawPassword), null);
        try {
            return memberRegistrar.register(member);
        } catch (DataIntegrityViolationException e) {
            throw new BaseException(AuthErrorCode.EMAIL_ALREADY_REGISTERED);
        }
    }

    // 로그인과 같은 방식으로 맞춘다. 다르면 가입한 이메일로 로그인이 안 된다.
    private String normalize(String email) {
        return email.trim().toLowerCase();
    }
}
