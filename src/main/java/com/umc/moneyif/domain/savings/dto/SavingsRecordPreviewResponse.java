package com.umc.moneyif.domain.savings.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SavingsRecordPreviewResponse(
    Long periodId,
    LocalDate periodStartDate,
    LocalDate periodEndDate,
    Long targetAmount,
    Long savedAmountBefore,
    Long savedAmountAfter,
    BigDecimal achievementRateBefore,
    BigDecimal achievementRateAfter,
    Integer expectedRewardAcorn,
    Long amountToNextReward
) {
}
