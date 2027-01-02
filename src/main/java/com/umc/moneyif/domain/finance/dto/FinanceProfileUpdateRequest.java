package com.umc.moneyif.domain.finance.dto;

import com.umc.moneyif.domain.finance.constant.AmountLimit;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Schema(description = "빼거나 null로 보낸 값은 바꾸지 않는다.")
public record FinanceProfileUpdateRequest(

    @Schema(description = "통장 잔액(원). 음수 가능. 보내면 금액이 같아도 입력일이 오늘로 바뀐다.",
            example = "780000")
    @Min(value = -AmountLimit.MAX_AMOUNT, message = "통장 잔액은 -10억 원 이상이어야 합니다.")
    @Max(value = AmountLimit.MAX_AMOUNT, message = "통장 잔액은 10억 원 이하여야 합니다.")
    Long balance,

    @Schema(description = "하루 생활비(원)", example = "10000")
    @Min(value = 0, message = "하루 생활비는 0원 이상이어야 합니다.")
    @Max(value = AmountLimit.MAX_AMOUNT, message = "하루 생활비는 10억 원 이하여야 합니다.")
    Long dailyLivingCost,

    @Schema(description = "마지노선(원). 비우려면 0을 보낸다.", example = "100000")
    @Min(value = 0, message = "마지노선은 0원 이상이어야 합니다.")
    @Max(value = AmountLimit.MAX_AMOUNT, message = "마지노선은 10억 원 이하여야 합니다.")
    Long floorAmount
) {
}
