package com.umc.moneyif.domain.member.service;

import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import com.umc.moneyif.domain.member.dto.AgreementRequest;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.entity.MemberAgreement;
import com.umc.moneyif.domain.member.entity.TermsType;
import com.umc.moneyif.domain.member.repository.MemberAgreementRepository;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 약관 동의를 저장한다. 이메일 가입은 가입과 같은 트랜잭션에서, 카카오는 약관 화면에서 부른다.
 */
@Service
@RequiredArgsConstructor
public class MemberAgreementService {

    private final MemberRepository memberRepository;
    private final MemberAgreementRepository agreementRepository;

    /**
     * 약관 동의를 저장한다. 같은 회원으로 여러 번 불러도 약관마다 한 행만 남는다.
     *
     * <p>약관 화면에서 버튼을 연타하면 같은 요청이 동시에 들어온다. 둘 다 "아직 없음"을
     * 보고 넣으면 {@code (member_id, terms_type)} 유니크 위반으로 500이 난다. 그래서
     * 회원 행을 먼저 잠가 같은 회원의 저장을 한 줄로 세우고, 기존 행은 잠금 조회로
     * 최신 상태를 읽는다.
     */
    @Transactional
    public void agree(Long memberId, List<AgreementRequest> agreements, LocalDateTime now) {
        boolean requiredAgreed = agreements.stream()
                .filter(a -> a.termsType().isRequired())
                .allMatch(AgreementRequest::isAgreed);
        if (!requiredAgreed) {
            throw new BaseException(AuthErrorCode.REQUIRED_TERMS_NOT_AGREED);
        }

        Member member = memberRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR));
        Map<TermsType, MemberAgreement> existing = agreementRepository
                .findAllByMemberIdForUpdate(memberId).stream()
                .collect(Collectors.toMap(MemberAgreement::getTermsType, Function.identity()));

        for (AgreementRequest request : agreements) {
            MemberAgreement agreement = existing.get(request.termsType());
            if (agreement != null) {
                agreement.change(request.isAgreed(), now);
            } else {
                agreementRepository.save(
                        MemberAgreement.of(member, request.termsType(), request.isAgreed(), now));
            }
        }
    }
}
