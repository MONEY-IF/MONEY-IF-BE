package com.umc.moneyif.domain.savings.service;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.moa.entity.GrowthStage;
import com.umc.moneyif.domain.moa.entity.Moa;
import com.umc.moneyif.domain.moa.entity.MoaStatus;
import com.umc.moneyif.domain.moa.repository.MoaRepository;
import com.umc.moneyif.domain.savings.dto.SavingsSettlementResponse;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.entity.SavingsSettlement;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SavingsSettlementExecutionService {

    private final MemberRepository memberRepository;
    private final MoaRepository moaRepository;
    private final SavingsPlanRepository planRepository;
    private final SavingsPeriodRepository periodRepository;
    private final SavingsPeriodCalculator periodCalculator;
    private final SavingsSettlementProcessor processor;
    private final Clock clock;

    @Transactional
    public SavingsSettlementResponse settleAll(Long memberId) {
        if (memberId == null) {
            throw new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST);
        }
        // 기록 등록·취소와 같은 회원 잠금으로 정산·잔액·기간 생성을 직렬화한다.
        Member member = memberRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST));
        Moa moa = moaRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BaseException(ErrorResponseCode.SERVER_ERROR));
        LocalDate today = LocalDate.now(clock);
        MoaStatus statusBefore = moa.getStatus();
        GrowthStage stageBefore = moa.getGrowthStage();

        planRepository.findByMember_MemberId(memberId)
                .ifPresent(plan -> createMissingPeriods(member, plan, today));

        int count = 0;
        BigDecimal experience = BigDecimal.ZERO;
        int achievementReward = 0;
        int excessReward = 0;
        boolean firstSettlement = false;
        SavingsSettlement latest = null;
        // 생성한 기간도 포함해 마감된 유효 목표 기간만 오래된 순서로 처리한다.
        for (SavingsPeriod period : periodRepository.findPendingSettlements(memberId, today)) {
            var result = processor.settle(period, moa);
            latest = result.settlement();
            count++;
            experience = experience.add(latest.getExperienceAmount());
            try {
                achievementReward = Math.addExact(achievementReward, result.achievementRewardAcorn());
                excessReward = Math.addExact(excessReward, result.excessRewardAcorn());
            } catch (ArithmeticException exception) {
                throw new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR);
            }
            firstSettlement |= result.firstSettlement();
        }

        GrowthStage stageAfter = moa.getGrowthStage();
        return new SavingsSettlementResponse(count,
                latest == null ? null : latest.getSavingsSettlementId(),
                latest == null ? null : latest.getSavingsPeriod().getSavingsPeriodId(),
                latest == null ? null : latest.getSavingsPeriod().getPeriodStartDate(),
                latest == null ? null : latest.getSavingsPeriod().getPeriodEndDate(),
                latest == null ? null : latest.getTargetAmount(),
                latest == null ? null : latest.getSavedAmount(),
                latest == null ? null : latest.getAchievementRate(),
                experience, moa.getTotalExperience(), statusBefore, moa.getStatus(),
                stageBefore, stageAfter,
                stageAfter.getRequiredExperience() > stageBefore.getRequiredExperience(),
                firstSettlement, achievementReward, excessReward, moa.getAcornBalance(),
                latest == null ? null : latest.getSettledAt(),
                stageAfter.experienceToNextStage(moa.getTotalExperience()));
    }

    private void createMissingPeriods(Member member, SavingsPlan plan, LocalDate today) {
        if (plan.getMonthlyAmount() <= 0) {
            return;
        }
        SavingsPeriod latest = periodRepository
                .findFirstByMember_MemberIdOrderByPeriodEndDateDescSavingsPeriodIdDesc(member.getMemberId())
                .orElseThrow(() -> new BaseException(ErrorResponseCode.SERVER_ERROR));
        // 현재 진행할 기간까지 생성한다. 마감일 당일은 아직 정산하지 않는다.
        while (latest.getPeriodEndDate().isBefore(today)) {
            var dates = periodCalculator.calculateNextPeriod(latest.getPeriodEndDate(),
                    plan.getSavingDay(), plan.isMonthEnd());
            boolean rest = plan.consumeNextRest();
            latest = periodRepository.save(SavingsPeriod.builder()
                    .member(member)
                    .baseAmount(plan.getMonthlyAmount())
                    .targetAmount(rest ? 0L : plan.getMonthlyAmount())
                    .rest(rest)
                    .periodStartDate(dates.startDate())
                    .periodEndDate(dates.endDate())
                    .build());
        }
    }
}
