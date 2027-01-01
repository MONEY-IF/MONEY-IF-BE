package com.umc.moneyif.domain.savings.service;

import com.umc.moneyif.domain.moa.entity.Moa;
import com.umc.moneyif.domain.reward.entity.AcornTransaction;
import com.umc.moneyif.domain.reward.entity.AcornTransactionType;
import com.umc.moneyif.domain.reward.entity.RewardGrant;
import com.umc.moneyif.domain.reward.entity.RewardType;
import com.umc.moneyif.domain.reward.repository.AcornTransactionRepository;
import com.umc.moneyif.domain.reward.repository.RewardGrantRepository;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsSettlement;
import com.umc.moneyif.domain.savings.exception.SavingsErrorCode;
import com.umc.moneyif.domain.savings.repository.SavingsRecordRepository;
import com.umc.moneyif.domain.savings.repository.SavingsSettlementRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 일괄 서비스가 회원 잠금을 획득한 뒤 오래된 기간부터 호출한다. */
@Component
@RequiredArgsConstructor
public class SavingsSettlementProcessor {

    private final SavingsRecordRepository recordRepository;
    private final SavingsSettlementRepository settlementRepository;
    private final RewardGrantRepository rewardGrantRepository;
    private final AcornTransactionRepository acornTransactionRepository;
    private final SavingsSettlementCalculator calculator;
    private final Clock clock;

    // 기간별 별도 커밋을 막고 일괄 정산의 트랜잭션에 참여한다.
    @Transactional(propagation = Propagation.MANDATORY)
    public Result settle(SavingsPeriod period, Moa moa) {
        if (!period.getMember().getMemberId().equals(moa.getMember().getMemberId())) {
            throw new BaseException(ErrorResponseCode.ACCESS_DENIED_REQUEST);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (!period.getPeriodEndDate().isBefore(LocalDate.from(now))) {
            throw new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR);
        }
        if (settlementRepository.existsBySavingsPeriod_SavingsPeriodId(period.getSavingsPeriodId())) {
            throw new BaseException(SavingsErrorCode.PERIOD_ALREADY_SETTLED);
        }
        boolean firstSettlement = !settlementRepository.existsBySavingsPeriod_Member_MemberId(
                period.getMember().getMemberId());
        long savedAmount = recordRepository.sumAmountByPeriodId(period.getSavingsPeriodId());
        var calculation = calculator.calculate(period, savedAmount, moa.getStatus(), firstSettlement);
        SavingsSettlement settlement = settlementRepository.save(SavingsSettlement.builder()
                .savingsPeriod(period)
                .targetAmount(period.getTargetAmount())
                .savedAmount(savedAmount)
                .achievementRate(calculation.achievementRate())
                .experienceAmount(calculation.experienceAmount())
                .statusBefore(moa.getStatus())
                .statusAfter(calculation.statusAfter())
                .settledAt(now)
                .build());

        moa.applySettlement(calculation.experienceAmount(), calculation.statusAfter());
        payReward(settlement, moa, RewardType.SAVINGS_ACHIEVEMENT,
                calculation.achievementRewardAcorn(), now);
        payReward(settlement, moa, RewardType.SAVINGS_EXCESS,
                calculation.excessRewardAcorn(), now);
        return new Result(settlement, firstSettlement,
                calculation.achievementRewardAcorn(), calculation.excessRewardAcorn());
    }

    private void payReward(SavingsSettlement settlement, Moa moa, RewardType type,
            int amount, LocalDateTime now) {
        if (amount == 0) {
            return;
        }
        moa.addAcorns(amount);
        RewardGrant reward = rewardGrantRepository.save(RewardGrant.builder()
                .member(moa.getMember())
                .rewardType(type)
                .savingsSettlement(settlement)
                .acornAmount((long) amount)
                .grantedAt(now)
                .build());
        acornTransactionRepository.save(AcornTransaction.builder()
                .member(moa.getMember())
                .transactionType(AcornTransactionType.REWARD)
                .rewardGrant(reward)
                .amount((long) amount)
                .balanceAfter(moa.getAcornBalance())
                .build());
    }

    public record Result(SavingsSettlement settlement, boolean firstSettlement,
            int achievementRewardAcorn, int excessRewardAcorn) {
    }
}
