package com.umc.moneyif.domain.finance.service;

import com.umc.moneyif.domain.finance.dto.FinanceProfileResponse;
import com.umc.moneyif.domain.finance.dto.FinanceProfileUpdateRequest;
import com.umc.moneyif.domain.finance.dto.FinanceResponse;
import com.umc.moneyif.domain.finance.entity.FinanceProfile;
import com.umc.moneyif.domain.finance.repository.FinanceProfileRepository;
import com.umc.moneyif.domain.finance.repository.FixedExpenseRepository;
import com.umc.moneyif.domain.finance.repository.IncomeRepository;
import com.umc.moneyif.domain.finance.repository.PlannedExpenseRepository;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.domain.savings.repository.SavingsRecordRepository;
import com.umc.moneyif.domain.savings.service.SavingsPeriodCalculator;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.time.Clock;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 판정에 쓰는 재정 정보를 조회하고 저장한다. 저축 정보는 읽기만 한다. */
@Service
@RequiredArgsConstructor
public class FinanceService {

    private final MemberRepository memberRepository;
    private final FinanceProfileRepository financeProfileRepository;
    private final IncomeRepository incomeRepository;
    private final FixedExpenseRepository fixedExpenseRepository;
    private final PlannedExpenseRepository plannedExpenseRepository;
    private final SavingsPlanRepository savingsPlanRepository;
    private final SavingsPeriodRepository savingsPeriodRepository;
    private final SavingsRecordRepository savingsRecordRepository;
    private final SavingsPeriodCalculator savingsPeriodCalculator;
    private final Clock clock;

    /** 재정 정보를 입력한 적이 없어도 오류 없이 빈 값을 돌려준다. */
    @Transactional(readOnly = true)
    public FinanceResponse get(Long memberId) {
        if (memberId == null || memberRepository.findByMemberId(memberId).isEmpty()) {
            throw new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST);
        }
        LocalDate today = LocalDate.now(clock);
        FinanceProfileResponse profile = financeProfileRepository.findByMember_MemberId(memberId)
                .map(found -> FinanceProfileResponse.from(found, today))
                .orElseGet(FinanceProfileResponse::empty);
        return FinanceResponse.of(profile,
                incomeRepository.findAllByMember_MemberIdOrderByIncomeIdAsc(memberId),
                fixedExpenseRepository.findAllByMember_MemberIdOrderByFixedExpenseIdAsc(memberId),
                plannedExpenseRepository.findUpcoming(memberId, today),
                savingsPlanRepository.findByMember_MemberId(memberId)
                        .map(plan -> savingPlan(memberId, plan, today))
                        .orElse(null));
    }

    /** 보낸 값만 바꾼다. 재정 프로필이 없으면 새로 만든다. */
    @Transactional
    public FinanceProfileResponse updateProfile(Long memberId, FinanceProfileUpdateRequest request) {
        if (memberId == null) {
            throw new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST);
        }
        // 첫 저장이 동시에 와도 프로필이 하나만 생기고, 서로 다른 값을 덮어쓰지 않도록 회원 행을 잠근다.
        Member member = memberRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST));
        LocalDate today = LocalDate.now(clock);
        FinanceProfile profile = financeProfileRepository.findByMember_MemberId(memberId)
                .orElseGet(() -> financeProfileRepository.save(
                        FinanceProfile.builder().member(member).build()));

        if (request.balance() != null) {
            profile.updateBalance(request.balance(), today);
        }
        if (request.dailyLivingCost() != null) {
            profile.updateDailyLivingCost(request.dailyLivingCost());
        }
        if (request.floorAmount() != null) {
            profile.updateFloorAmount(request.floorAmount());
        }
        return FinanceProfileResponse.from(profile, today);
    }

    private FinanceResponse.SavingPlanItem savingPlan(
            Long memberId, SavingsPlan plan, LocalDate today) {
        SavingsPeriod period = savingsPeriodRepository.findByMemberAndSavedOn(memberId, today)
                .orElse(null);
        LocalDate savingDate;
        long remainingAmount;
        if (period == null) {
            // 이번 기간이 아직 만들어지지 않았으면 판정 계산과 똑같이 다음 저축일에 목표 전액이 남았다고 본다.
            savingDate = savingsPeriodCalculator.calculateFirstPeriod(
                    today, plan.getSavingDay(), plan.isMonthEnd()).endDate();
            remainingAmount = plan.isNextRest() ? 0 : plan.getMonthlyAmount();
        } else {
            savingDate = period.getPeriodEndDate();
            remainingAmount = period.isRest() ? 0 : Math.max(0, period.getTargetAmount()
                    - savingsRecordRepository.sumAmountByPeriodId(period.getSavingsPeriodId()));
        }
        return new FinanceResponse.SavingPlanItem(plan.getPurposeName(), plan.getMonthlyAmount(),
                plan.getSavingDay(), savingDate, remainingAmount);
    }
}
