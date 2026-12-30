package com.umc.moneyif.domain.savings.dto;

import java.math.BigDecimal;

public record SavingsRecordCancelResponse(
    Long recordId,
    Long periodId,
    Long savedAmount,
    BigDecimal achievementRate,
    Long acornBalance
) {
}
