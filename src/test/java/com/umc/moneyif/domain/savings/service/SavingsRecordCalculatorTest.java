package com.umc.moneyif.domain.savings.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SavingsRecordCalculatorTest {

    private final SavingsRecordCalculator calculator = new SavingsRecordCalculator(20);

    @Test
    void truncatesFractionalRateInsteadOfRoundingUp() {
        assertEquals(new BigDecimal("66"),
                calculator.achievementRate(period(3L, false), 2L));
        assertEquals(new BigDecimal("49"),
                calculator.achievementRate(period(100000L, false), 49999L));
        assertEquals(BigDecimal.ZERO,
                calculator.achievementRate(period(100000L, false), 1L));
    }

    @Test
    void matchesPreviewExampleAndSkipsPreviouslyGrantedMilestones() {
        SavingsRecordCalculator.Calculation result = calculator.calculate(
                period(300000L, false), 150000L, 100000L, Set.of(25, 50));

        assertEquals(250000L, result.savedAmountAfter());
        assertEquals(new BigDecimal("50"), result.achievementRateBefore());
        assertEquals(new BigDecimal("83"), result.achievementRateAfter());
        assertEquals(20, result.expectedRewardAcorn());
        assertEquals(50000L, result.amountToNextReward());
        assertEquals(List.of(new SavingsRecordCalculator.MilestoneReward(75, 20)),
                result.milestoneRewards());
    }

    @Test
    void grantsAllFourUnpaidMilestonesAtOnceAndCapsRate() {
        SavingsRecordCalculator.Calculation result = calculator.calculate(
                period(300000L, false), 0L, 400000L, Set.of());

        assertEquals(new BigDecimal("100"), result.achievementRateAfter());
        assertEquals(80, result.expectedRewardAcorn());
        assertNull(result.amountToNextReward());
    }

    @Test
    void keepsRateBelow100AndDoesNotGrantFinalMilestoneWhenOneWonShort() {
        SavingsRecordCalculator.Calculation result = calculator.calculate(
                period(100000L, false), 99998L, 1L, Set.of(25, 50, 75));

        assertEquals(new BigDecimal("99"), result.achievementRateAfter());
        assertEquals(0, result.expectedRewardAcorn());
        assertEquals(1L, result.amountToNextReward());
    }

    @Test
    void roundsFractionalWonThresholdUp() {
        SavingsRecordCalculator.Calculation result = calculator.calculate(
                period(101L, false), 0L, 25L, Set.of());

        assertEquals(0, result.expectedRewardAcorn());
        assertEquals(1L, result.amountToNextReward());
    }

    @Test
    void preservesPreviouslyGrantedMilestonesAfterCancellation() {
        SavingsRecordCalculator.Calculation result = calculator.calculate(
                period(300000L, false), 0L, 100000L, Set.of(25, 50));

        assertEquals(0, result.expectedRewardAcorn());
        assertEquals(125000L, result.amountToNextReward());
    }

    @Test
    void returnsNoNextRewardWhenAllMilestonesWerePreviouslyGranted() {
        SavingsRecordCalculator.Calculation result = calculator.calculate(
                period(300000L, false), 0L, 1L, Set.of(25, 50, 75, 100));

        assertEquals(0, result.expectedRewardAcorn());
        assertNull(result.amountToNextReward());
    }

    @Test
    void restPeriodHasNoRatesOrRewardsEvenWithZeroTarget() {
        SavingsRecordCalculator.Calculation result = calculator.calculate(
                period(0L, true), 100L, 200L, Set.of());

        assertEquals(300L, result.savedAmountAfter());
        assertNull(result.achievementRateBefore());
        assertNull(result.achievementRateAfter());
        assertEquals(0, result.expectedRewardAcorn());
        assertNull(result.amountToNextReward());
    }

    @Test
    void supportsOneWonTarget() {
        SavingsRecordCalculator.Calculation result = calculator.calculate(
                period(1L, false), 0L, 1L, Set.of());

        assertEquals(80, result.expectedRewardAcorn());
        assertNull(result.amountToNextReward());
    }

    @Test
    void usesConfiguredRewardAmount() {
        SavingsRecordCalculator.Calculation result = new SavingsRecordCalculator(30).calculate(
                period(100L, false), 0L, 100L, Set.of());

        assertEquals(120, result.expectedRewardAcorn());
        assertEquals(List.of(30, 30, 30, 30), result.milestoneRewards().stream()
                .map(SavingsRecordCalculator.MilestoneReward::acornAmount).toList());
    }

    @Test
    void thresholdMultiplicationDoesNotOverflowLong() {
        SavingsRecordCalculator.Calculation result = calculator.calculate(
                period(Long.MAX_VALUE, false), Long.MAX_VALUE - 1, 1L, Set.of());

        assertEquals(80, result.expectedRewardAcorn());
        assertNull(result.amountToNextReward());
    }

    @Test
    void rejectsUnrepresentableSumInsteadOfWrappingNegative() {
        BaseException exception = assertThrows(BaseException.class,
                () -> calculator.calculate(period(300000L, false), Long.MAX_VALUE, 1L, Set.of()));

        assertEquals(ErrorResponseCode.BAD_REQUEST_ERROR, exception.getBaseResponseCode());
    }

    @Test
    void calculatesRateFromRemainingAmountWithoutCalculatingRewards() {
        assertEquals(new BigDecimal("25"),
                calculator.achievementRate(period(300000L, false), 75000L));
        assertEquals(new BigDecimal("100"),
                calculator.achievementRate(period(300000L, false), 400000L));
    }

    @Test
    void restPeriodRateIsNullWhenRecalculatingAfterCancellation() {
        assertNull(calculator.achievementRate(period(0L, true), 75000L));
    }

    private SavingsPeriod period(long target, boolean rest) {
        return SavingsPeriod.builder().targetAmount(target).rest(rest).build();
    }
}
