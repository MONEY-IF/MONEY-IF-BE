package com.umc.moneyif.domain.savings.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SavingsSettlementPendingResponse(
    boolean hasPendingSettlement,
    int pendingCount,
    Period period
) {

    public static SavingsSettlementPendingResponse empty() {
        return new SavingsSettlementPendingResponse(false, 0, null);
    }

    public record Period(
        Long periodId,
        LocalDate periodStartDate,
        LocalDate periodEndDate,
        Long targetAmount,
        Long savedAmount,
        BigDecimal achievementRate
    ) {
    }
}
