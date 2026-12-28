package com.umc.moneyif.domain.savings.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SavingsPlanCreateRequest(

    @NotNull(message = "저축 목표 금액은 필수입니다.")
    @Min(value = 1, message = "저축 목표 금액은 1원 이상이어야 합니다.")
    Long monthlyAmount,

    @Min(value = 1, message = "저축일은 1일부터 31일까지 선택할 수 있습니다.")
    @Max(value = 31, message = "저축일은 1일부터 31일까지 선택할 수 있습니다.")
    Integer savingDay,

    @JsonProperty("isMonthEnd")
    @NotNull(message = "말일 기준 여부는 필수입니다.")
    Boolean monthEnd,

    @Size(max = 100, message = "모으는 목적은 100자 이하여야 합니다.")
    String purposeName,

    @Min(value = 1, message = "모으는 목표 금액은 1원 이상이어야 합니다.")
    Long purposeAmount
) {

    @JsonIgnore
    @AssertTrue(message = "말일 기준이 아니면 저축일을 입력해야 합니다.")
    public boolean isSavingDayValid() {
        return monthEnd == null || monthEnd || savingDay != null;
    }
}
