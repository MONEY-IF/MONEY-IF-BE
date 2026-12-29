package com.umc.moneyif.domain.savings.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import java.time.LocalDate;
import lombok.Builder;

@Builder
public record SavingsPlanCreateResponse(
    Long planId,
    Long monthlyAmount,
    Integer savingDay,
    @JsonProperty("isMonthEnd")
    boolean monthEnd,
    String purposeName,
    Long purposeAmount,
    Long periodId,
    LocalDate periodStartDate,
    LocalDate periodEndDate,
    Long targetAmount
) {

    public static SavingsPlanCreateResponse from(SavingsPlan plan, SavingsPeriod period) {
        return SavingsPlanCreateResponse.builder()
                .planId(plan.getSavingsPlanId())
                .monthlyAmount(plan.getMonthlyAmount())
                .savingDay(plan.getSavingDay())
                .monthEnd(plan.isMonthEnd())
                .purposeName(plan.getPurposeName())
                .purposeAmount(plan.getPurposeAmount())
                .periodId(period.getSavingsPeriodId())
                .periodStartDate(period.getPeriodStartDate())
                .periodEndDate(period.getPeriodEndDate())
                .targetAmount(period.getTargetAmount())
                .build();
    }
}
