package com.umc.moneyif.domain.savings.service;

import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 저축 합계, 표시용 지킴률과 예상 구간 보상을 계산한다. 저장이나 보상 지급은 수행하지 않는다. */
@Component
public class SavingsRecordCalculator {

    // 작은 구간부터 확인해야 다음 미지급 구간까지 남은 금액을 찾을 수 있다.
    private static final List<Integer> MILESTONES = List.of(25, 50, 75, 100);
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");
    // 구간당 지급 개수는 application.yaml의 정책값을 사용한다.
    private final int acornsPerMilestone;

    public SavingsRecordCalculator(
            @Value("${savings.rewards.acorns-per-milestone:20}") int acornsPerMilestone) {
        this.acornsPerMilestone = acornsPerMilestone;
    }

    /** grantedMilestones는 취소 여부와 관계없이 해당 기간에 이미 지급된 구간이다. */
    public Calculation calculate(SavingsPeriod period, long savedBefore,
            long amount, Set<Integer> grantedMilestones) {
        long savedAfter;
        try {
            // Long 범위를 넘는 합계가 음수로 바뀌지 않도록 오버플로를 검사한다.
            savedAfter = Math.addExact(savedBefore, amount);
        } catch (ArithmeticException exception) {
            throw new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR);
        }
        // 쉬는 기간도 저축 합계는 계산하지만 지킴률과 보상은 계산하지 않는다.
        if (period.isRest()) {
            return new Calculation(savedAfter, null, null, 0, null, List.of());
        }

        int expectedRewardAcorn = 0;
        Long amountToNextReward = null;
        List<MilestoneReward> milestoneRewards = new ArrayList<>();
        for (int milestone : MILESTONES) {
            if (grantedMilestones.contains(milestone)) {
                // 기록 취소로 저축 합계가 줄었더라도 이미 받은 구간은 다시 지급하지 않는다.
                continue;
            }
            long threshold = milestoneAmount(period.getTargetAmount(), milestone);
            if (savedAfter >= threshold) {
                // 한 번의 입력으로 여러 구간을 달성하면 미지급 구간 보상을 모두 합산한다.
                expectedRewardAcorn += acornsPerMilestone;
                milestoneRewards.add(new MilestoneReward(milestone, acornsPerMilestone));
            } else if (amountToNextReward == null) {
                // 이번 입력으로 달성한 구간을 제외하고, 아직 도달하지 못한 첫 미지급 구간이다.
                amountToNextReward = threshold - savedAfter;
            }
        }
        return new Calculation(savedAfter,
                achievementRate(period, savedBefore),
                achievementRate(period, savedAfter),
                expectedRewardAcorn, amountToNextReward, List.copyOf(milestoneRewards));
    }

    // 화면에 표시할 값만 소수 둘째 자리로 반올림하고 최대 100.00%로 제한한다.
    public BigDecimal achievementRate(SavingsPeriod period, long savedAmount) {
        if (period.isRest()) {
            return null;
        }
        return BigDecimal.valueOf(savedAmount)
                .multiply(HUNDRED)
                .divide(BigDecimal.valueOf(period.getTargetAmount()), 2, RoundingMode.HALF_UP)
                .min(HUNDRED);
    }

    private long milestoneAmount(long targetAmount, int milestone) {
        // 표시용 지킴률 대신 원 단위로 올림한 실제 달성 금액을 비교한다.
        return BigDecimal.valueOf(targetAmount)
                .multiply(BigDecimal.valueOf(milestone))
                .divide(HUNDRED, 0, RoundingMode.CEILING)
                .longValueExact();
    }

    /** 쉬는 기간에는 두 지킴률과 다음 보상 필요 금액이 null이며, 남은 구간이 없어도 필요 금액은 null이다. */
    public record Calculation(
        long savedAmountAfter,
        BigDecimal achievementRateBefore,
        BigDecimal achievementRateAfter,
        int expectedRewardAcorn,
        Long amountToNextReward,
        List<MilestoneReward> milestoneRewards
    ) {
    }

    public record MilestoneReward(int milestonePercent, int acornAmount) {
    }
}
