package com.umc.moneyif.domain.savings.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record SavingsRecordRequest(

    @NotNull(message = "저축 금액은 필수입니다.")
    @Min(value = 1, message = "저축 금액은 1원 이상이어야 합니다.")
    Long amount,

    @NotNull(message = "실제 저축한 날짜는 필수입니다.")
    LocalDate savedOn
) {
}
