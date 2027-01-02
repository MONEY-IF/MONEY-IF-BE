package com.umc.moneyif.domain.finance.dto;

import com.umc.moneyif.domain.finance.constant.AmountLimit;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "들어오는 돈과 고정지출이 함께 쓰는 추가 요청")
public record MonthlyItemCreateRequest(

    @Schema(description = "이름. 비워도 된다.", example = "월급")
    @Size(max = 50, message = "이름은 50자 이하여야 합니다.")
    String name,

    @Schema(description = "금액(원)", example = "700000")
    @NotNull(message = "금액은 필수입니다.")
    @Min(value = 1, message = "금액은 1원 이상이어야 합니다.")
    @Max(value = AmountLimit.MAX_AMOUNT, message = "금액은 10억 원 이하여야 합니다.")
    Long amount,

    @Schema(description = "매월 날짜. 그날이 없는 달은 말일로 계산한다.", example = "10")
    @NotNull(message = "매월 날짜는 필수입니다.")
    @Min(value = 1, message = "매월 날짜는 1일부터 31일까지 입력할 수 있습니다.")
    @Max(value = 31, message = "매월 날짜는 1일부터 31일까지 입력할 수 있습니다.")
    Integer dayOfMonth
) {
}
