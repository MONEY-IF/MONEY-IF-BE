package com.umc.moneyif.domain.savings.service;

import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.savings.dto.SavingsSettlementPendingResponse;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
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

    @Transactional(readOnly = true)
    public SavingsSettlementPendingResponse pending(Long memberId) {
        if (memberId == null || memberRepository.findByMemberId(memberId).isEmpty()) {
            throw new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST);
        }

        List<SavingsPeriod> periods = periodRepository.findPendingSettlements(
                memberId, LocalDate.now(clock));
        if (periods.isEmpty()) {
            return SavingsSettlementPendingResponse.empty();
        }

        SavingsPeriod period = periods.getFirst();
        long savedAmount = recordRepository.sumAmountByPeriodId(period.getSavingsPeriodId());
        return new SavingsSettlementPendingResponse(true, periods.size(),
                new SavingsSettlementPendingResponse.Period(
                        period.getSavingsPeriodId(), period.getPeriodStartDate(),
                        period.getPeriodEndDate(), period.getTargetAmount(), savedAmount,
                        calculator.achievementRate(period, savedAmount)));
    }
}
