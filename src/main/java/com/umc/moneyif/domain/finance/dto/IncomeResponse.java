package com.umc.moneyif.domain.finance.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.umc.moneyif.domain.finance.entity.Income;
import io.swagger.v3.oas.annotations.media.Schema;

public record IncomeResponse(
    Long id,
    String name,
    @Schema(description = "금액(원). 온보딩에서 날짜만 받았으면 null")
    Long amount,
    Integer dayOfMonth,
    @Schema(description = "온보딩에서 고른 대표 수입일인지")
    @JsonProperty("isPrimary")
    boolean primary
) {

    public static IncomeResponse from(Income income) {
        return new IncomeResponse(income.getIncomeId(), income.getName(), income.getAmount(),
                income.getDayOfMonth(), income.isPrimary());
    }
}
