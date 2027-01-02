package com.umc.moneyif.domain.finance.dto;

import com.umc.moneyif.domain.finance.entity.FinanceProfile;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public record FinanceProfileResponse(
    @Schema(description = "통장 잔액(원). 입력 전이면 null")
    Long balance,
    @Schema(description = "잔액을 입력하거나 맞다고 확인한 날. 입력 전이면 null")
    LocalDate balanceEnteredOn,
    @Schema(description = "잔액을 입력한 뒤 지난 날수. 입력 전이면 null")
    Integer balanceAgeDays,
    @Schema(description = "하루 생활비(원). 입력 전이면 null")
    Long dailyLivingCost,
    @Schema(description = "마지노선(원). 입력 전이면 0")
    Long floorAmount
) {

    public static FinanceProfileResponse empty() {
        return new FinanceProfileResponse(null, null, null, null, 0L);
    }

    public static FinanceProfileResponse from(FinanceProfile profile, LocalDate today) {
        LocalDate enteredOn = profile.getBalanceEnteredOn();
        return new FinanceProfileResponse(profile.getBalance(), enteredOn,
                enteredOn == null ? null : (int) ChronoUnit.DAYS.between(enteredOn, today),
                profile.getDailyLivingCost(), profile.getFloorAmount());
    }
}
