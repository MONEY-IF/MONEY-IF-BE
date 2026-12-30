package com.umc.moneyif.domain.savings.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SavingsRecordCreateResponse(
    Long recordId,
    Long periodId,
    Long amount,
    LocalDate savedOn,
    Long savedAmount,
    BigDecimal achievementRate,
    Integer milestoneRewardAcorn,
    Integer guideRewardAcorn,
    Long acornBalance,
    Boolean guideCompleted
) {
}
