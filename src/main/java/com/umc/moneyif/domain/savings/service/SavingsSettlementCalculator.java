package com.umc.moneyif.domain.savings.service;

import com.umc.moneyif.domain.moa.entity.MoaStatus;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 한 기간의 정산 결과만 계산하며 경험치·잔액·이력을 변경하지 않는다. */
@Component
@RequiredArgsConstructor
public class SavingsSettlementCalculator {

    private static final int ACHIEVEMENT_REWARD_ACORN = 30;
    private static final int EXCESS_STEP_REWARD_ACORN = 5;
    private static final int MAX_EXCESS_STEPS = 4;

    private final SavingsRecordCalculator recordCalculator;

    public Calculation calculate(SavingsPeriod period, long savedAmount,
            MoaStatus statusBefore, boolean firstSettlement) {
        if (period == null || period.isRest() || period.getTargetAmount() == null
                || period.getTargetAmount() <= 0 || savedAmount < 0 || statusBefore == null) {
            throw new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR);
        }

        BigDecimal rate = recordCalculator.achievementRate(period, savedAmount);
        boolean achieved = savedAmount >= period.getTargetAmount();
        // 지킴률은 100으로 제한되므로 초과 보상은 실제 금액으로 따로 계산한다.
        // 목표의 10%를 원 단위로 먼저 반올림하지 않아 작은 목표에서도 경계가 정확하다.
        int excessSteps = achieved ? BigDecimal.valueOf(savedAmount)
                .subtract(BigDecimal.valueOf(period.getTargetAmount()))
                .multiply(BigDecimal.TEN)
                .divide(BigDecimal.valueOf(period.getTargetAmount()), 0, RoundingMode.DOWN)
                .min(BigDecimal.valueOf(MAX_EXCESS_STEPS)).intValueExact() : 0;

        MoaStatus statusAfter = statusBefore;
        if (achieved) {
            statusAfter = switch (statusBefore) {
                case HEALTHY, TIRED -> MoaStatus.HEALTHY;
                case DIRTY -> MoaStatus.TIRED;
            };
        } else if (rate.compareTo(BigDecimal.valueOf(50)) < 0 && !firstSettlement) {
            statusAfter = switch (statusBefore) {
                case HEALTHY -> MoaStatus.TIRED;
                case TIRED, DIRTY -> MoaStatus.DIRTY;
            };
        }

        // 백분율 67은 비율 0.67 × 100이므로 지급 경험치도 67이다.
        return new Calculation(rate, rate, achieved ? ACHIEVEMENT_REWARD_ACORN : 0,
                excessSteps * EXCESS_STEP_REWARD_ACORN, statusAfter);
    }

    public record Calculation(
            BigDecimal achievementRate,
            BigDecimal experienceAmount,
            int achievementRewardAcorn,
            int excessRewardAcorn,
            MoaStatus statusAfter
    ) {
    }
}
