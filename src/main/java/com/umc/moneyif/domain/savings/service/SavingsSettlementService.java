package com.umc.moneyif.domain.savings.service;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.savings.dto.SavingsSettlementPendingResponse;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.domain.savings.repository.SavingsRecordRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SavingsSettlementService {

    private final MemberRepository memberRepository;
    private final SavingsPeriodRepository periodRepository;
    private final SavingsRecordRepository recordRepository;
    private final SavingsRecordCalculator calculator;
    private final Clock clock;
    private final SavingsPlanRepository planRepository;
    private final SavingsPeriodCalculator periodCalculator;
    private final SavingsPeriodSyncService periodSyncService;

    @Transactional
    public SavingsSettlementPendingResponse pending(Long memberId) {
        if (memberId == null) {
            throw new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST);
        }
        Member member = memberRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST));

        LocalDate today = LocalDate.now(clock);
        // 기록 보충 전에 직전·현재 기간을 준비한 뒤 정산 전 확인 대상을 조회한다.
        periodSyncService.sync(member, today);
        List<SavingsPeriod> periods = periodRepository.findPendingSettlements(memberId, today);
        if (periods.isEmpty()) {
            return SavingsSettlementPendingResponse.empty();
        }

        // 직전 기간이 제외됐거나 생성되지 않았어도 더 오래된 기간으로 대체하지 않는다.
        SavingsPeriod period = planRepository.findByMember_MemberId(memberId)
                .flatMap(plan -> {
                    LocalDate previousEndDate = periodCalculator.calculateFirstPeriod(
                            today, plan.getSavingDay(), plan.isMonthEnd()).startDate().minusDays(1);
                    return periods.stream()
                            .filter(candidate -> candidate.getPeriodEndDate().equals(previousEndDate))
                            .findFirst();
                })
                .orElse(null);
        if (period == null) {
            return SavingsSettlementPendingResponse.empty();
        }
        long savedAmount = recordRepository.sumAmountByPeriodId(period.getSavingsPeriodId());
        return new SavingsSettlementPendingResponse(
                new SavingsSettlementPendingResponse.Period(
                        period.getSavingsPeriodId(), period.getPeriodStartDate(),
                        period.getPeriodEndDate(), period.getTargetAmount(), savedAmount,
                        calculator.achievementRate(period, savedAmount)));
    }
}
