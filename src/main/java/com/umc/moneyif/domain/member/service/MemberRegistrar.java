package com.umc.moneyif.domain.member.service;

import com.umc.moneyif.domain.guide.entity.GuideProgress;
import com.umc.moneyif.domain.guide.repository.GuideProgressRepository;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.moa.entity.Moa;
import com.umc.moneyif.domain.moa.entity.MoaStatus;
import com.umc.moneyif.domain.moa.repository.MoaRepository;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원을 만든다. 회원 행과 함께 모아와 시작 가이드 진행 상태를 같이 만든다.
 *
 * <p>약관 저장은 여기에 넣지 않는다. 카카오는 첫 로그인에서 회원이 먼저 생기고
 * 약관은 나중에 받기 때문이다. 약관은 {@link MemberAgreementService}가 맡는다.
 */
@Component
@RequiredArgsConstructor
public class MemberRegistrar {

    private final MemberRepository memberRepository;
    private final MoaRepository moaRepository;
    private final GuideProgressRepository guideProgressRepository;

    /**
     * 같은 이메일이 동시에 가입하면 회원 저장에서 유니크 위반이 난다.
     * 그 예외는 호출하는 쪽이 받아서 응답을 고른다.
     */
    @Transactional
    public Member register(Member member) {
        Member saved = memberRepository.save(member);

        moaRepository.save(Moa.builder()
                .member(saved)
                .totalExperience(BigDecimal.ZERO)
                .status(MoaStatus.HEALTHY)
                .acornBalance(0L)
                .build());
        guideProgressRepository.save(GuideProgress.builder()
                .member(saved)
                .build());
        return saved;
    }
}
