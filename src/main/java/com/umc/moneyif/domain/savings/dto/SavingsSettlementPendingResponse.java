package com.umc.moneyif.domain.savings.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

public record SavingsSettlementPendingResponse(
    @Schema(description = "전체 미정산 대상 존재 여부. 팝업 표시 여부는 period로 판단")
    boolean hasPendingSettlement,
    @Schema(description = "쉬는 기간과 목표 금액이 없는 기간을 제외한 전체 미정산 대상 수")
    int pendingCount,
    @Schema(description = "직전 기간이 미정산 대상이면 반환. 대상이 아니거나 생성되지 않았으면 null")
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
