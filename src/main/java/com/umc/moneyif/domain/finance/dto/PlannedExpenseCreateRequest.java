package com.umc.moneyif.domain.finance.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.OptBoolean;
import com.umc.moneyif.domain.finance.constant.AmountLimit;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record PlannedExpenseCreateRequest(

    @Schema(description = "이름. 비워도 된다.", example = "여행")
    @Size(max = 50, message = "이름은 50자 이하여야 합니다.")
    String name,

    @Schema(description = "금액(원)", example = "300000")
    @NotNull(message = "금액은 필수입니다.")
    @Min(value = 1, message = "금액은 1원 이상이어야 합니다.")
    @Max(value = AmountLimit.MAX_AMOUNT, message = "금액은 10억 원 이하여야 합니다.")
    Long amount,

    @Schema(description = "돈이 나갈 날. 오늘부터 입력할 수 있다.", example = "2027-12-20")
    @NotNull(message = "예정지출 날짜는 필수입니다.")
    // 시각이 붙은 값은 시간대 때문에 하루 앞당겨질 수 있어 날짜만 받는다.
    @JsonFormat(pattern = "uuuu-MM-dd", lenient = OptBoolean.FALSE)
    LocalDate plannedDate
) {
}
