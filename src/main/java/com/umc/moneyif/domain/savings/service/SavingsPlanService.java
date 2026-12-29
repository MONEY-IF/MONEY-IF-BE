package com.umc.moneyif.domain.savings.service;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.savings.dto.SavingsPlanCreateRequest;
import com.umc.moneyif.domain.savings.dto.SavingsPlanCreateResponse;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.exception.SavingsErrorCode;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.time.Clock;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SavingsPlanService {

    private final MemberRepository memberRepository;
    private final SavingsPlanRepository planRepository;
    private final SavingsPeriodRepository periodRepository;
    private final SavingsPeriodCalculator periodCalculator;
    private final Clock clock;

    // 설정과 첫 기간 중 하나라도 저장에 실패하면 함께 롤백함
    @Transactional
    public SavingsPlanCreateResponse create(Long memberId, SavingsPlanCreateRequest request) {
        if (memberId == null) {
            throw new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST);
        }
        // 회원 행을 잠가 같은 회원의 동시 등록을 순서대로 처리함
        Member member = memberRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST));
        if (planRepository.existsByMember_MemberId(memberId)) {
            throw new BaseException(SavingsErrorCode.PLAN_ALREADY_EXISTS);
        }

        // 말일 기준은 특정 일자 대신 monthEnd로 구분하므로 저축일을 비워 저장함
        Integer savingDay = request.monthEnd() ? null : request.savingDay();
        SavingsPeriodCalculator.PeriodDates dates = periodCalculator.calculateFirstPeriod(
                LocalDate.now(clock), savingDay, request.monthEnd());

        SavingsPlan plan = SavingsPlan.builder()
                .member(member)
                .monthlyAmount(request.monthlyAmount())
                .savingDay(savingDay)
                .monthEnd(request.monthEnd())
                .purposeName(request.purposeName())
                .purposeAmount(request.purposeAmount())
                .build();
        // 첫 기간도 남은 일수에 비례해 줄이지 않고 목표 전액을 적용함
        SavingsPeriod period = SavingsPeriod.builder()
                .member(member)
                .baseAmount(request.monthlyAmount())
                .targetAmount(request.monthlyAmount())
                .rest(false)
                .periodStartDate(dates.startDate())
                .periodEndDate(dates.endDate())
                .build();

        planRepository.save(plan);
        periodRepository.save(period);
        return SavingsPlanCreateResponse.from(plan, period);
    }
}
