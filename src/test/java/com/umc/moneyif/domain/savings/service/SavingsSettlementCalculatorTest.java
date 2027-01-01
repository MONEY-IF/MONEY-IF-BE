package com.umc.moneyif.domain.savings.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.umc.moneyif.domain.moa.entity.MoaStatus;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class SavingsSettlementCalculatorTest {

    private final SavingsSettlementCalculator calculator =
            new SavingsSettlementCalculator(new SavingsRecordCalculator(20));

    @Test
    void truncatesRateAndAwardsMatchingExperience() {
        var result = calculate(3, 2, MoaStatus.HEALTHY, false);
        assertEquals(new BigDecimal("66"), result.achievementRate());
        assertEquals(new BigDecimal("66"), result.experienceAmount());
        assertEquals(0, result.achievementRewardAcorn());
        assertEquals(0, result.excessRewardAcorn());
        assertEquals(BigDecimal.ZERO,
                calculate(100, 0, MoaStatus.HEALTHY, false).experienceAmount());
    }

    @Test
    void awardsThirtyOnlyAtFullTargetAndCapsExperience() {
        assertEquals(0, calculate(100, 99, MoaStatus.TIRED, false).achievementRewardAcorn());
        var result = calculate(100, 100, MoaStatus.TIRED, false);
        assertEquals(30, result.achievementRewardAcorn());
        assertEquals(0, result.excessRewardAcorn());
        assertEquals(new BigDecimal("100"), result.experienceAmount());
        var exceeded = calculate(100, 200, MoaStatus.HEALTHY, false);
        assertEquals(new BigDecimal("100"), exceeded.achievementRate());
        assertEquals(new BigDecimal("100"), exceeded.experienceAmount());
    }

    @Test
    void awardsEachCompleteTenPercentExcessAndCapsAtTwenty() {
        long[] amounts = {100, 109, 110, 119, 120, 129, 130, 139, 140, 200};
        int[] rewards = {0, 0, 5, 5, 10, 10, 15, 15, 20, 20};
        for (int i = 0; i < amounts.length; i++) {
            assertEquals(rewards[i],
                    calculate(100, amounts[i], MoaStatus.HEALTHY, false).excessRewardAcorn(),
                    "savedAmount=" + amounts[i]);
        }
        assertEquals(0, calculate(101, 111, MoaStatus.HEALTHY, false).excessRewardAcorn());
        assertEquals(5, calculate(101, 112, MoaStatus.HEALTHY, false).excessRewardAcorn());
    }

    @Test
    void handlesSmallAndLargeAmountsWithoutOverflow() {
        assertEquals(20, calculate(1, Long.MAX_VALUE, MoaStatus.HEALTHY, false)
                .excessRewardAcorn());
        assertEquals(0, calculate(Long.MAX_VALUE, Long.MAX_VALUE, MoaStatus.HEALTHY, false)
                .excessRewardAcorn());
        assertEquals(new BigDecimal("99"), calculate(Long.MAX_VALUE, Long.MAX_VALUE - 1,
                MoaStatus.HEALTHY, false).achievementRate());
    }

    @Test
    void changesStatusOneStepAndHonorsFirstSettlement() {
        for (MoaStatus status : MoaStatus.values()) {
            assertEquals(status, calculate(100, 0, status, true).statusAfter());
            assertEquals(status, calculate(100, 49, status, true).statusAfter());
            assertEquals(status, calculate(100, 50, status, false).statusAfter());
            assertEquals(status, calculate(100, 99, status, false).statusAfter());
        }
        assertEquals(MoaStatus.TIRED, calculate(100, 49, MoaStatus.HEALTHY, false).statusAfter());
        assertEquals(MoaStatus.DIRTY, calculate(100, 0, MoaStatus.TIRED, false).statusAfter());
        assertEquals(MoaStatus.DIRTY, calculate(100, 0, MoaStatus.DIRTY, false).statusAfter());
        assertEquals(MoaStatus.TIRED, calculate(100, 100, MoaStatus.DIRTY, true).statusAfter());
        assertEquals(MoaStatus.HEALTHY, calculate(100, 100, MoaStatus.TIRED, false).statusAfter());
        assertEquals(MoaStatus.HEALTHY, calculate(100, 100, MoaStatus.HEALTHY, false).statusAfter());
    }

    @Test
    void appliesFirstSettlementProtectionOnlyToFirstPeriodInSequence() {
        var first = calculate(100, 0, MoaStatus.HEALTHY, true);
        var second = calculate(100, 0, first.statusAfter(), false);
        var third = calculate(100, 0, second.statusAfter(), false);
        assertEquals(MoaStatus.HEALTHY, first.statusAfter());
        assertEquals(MoaStatus.TIRED, second.statusAfter());
        assertEquals(MoaStatus.DIRTY, third.statusAfter());
    }

    @Test
    void rejectsNonSettleablePeriodsAndNegativeAmountsWithGlobalCode() {
        var exception = assertThrows(BaseException.class,
                () -> calculate(0, 0, MoaStatus.HEALTHY, false));
        assertEquals(ErrorResponseCode.BAD_REQUEST_ERROR, exception.getBaseResponseCode());
        assertThrows(BaseException.class, () -> calculate(-1, 0, MoaStatus.HEALTHY, false));
        assertThrows(BaseException.class, () -> calculate(100, -1, MoaStatus.HEALTHY, false));
        assertThrows(BaseException.class, () -> calculator.calculate(
                SavingsPeriod.builder().targetAmount(100L).rest(true).build(),
                100, MoaStatus.HEALTHY, false));
    }

    private SavingsSettlementCalculator.Calculation calculate(long target, long saved,
            MoaStatus status, boolean first) {
        return calculator.calculate(SavingsPeriod.builder().targetAmount(target).build(),
                saved, status, first);
    }
}
