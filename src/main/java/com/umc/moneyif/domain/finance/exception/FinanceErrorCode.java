package com.umc.moneyif.domain.finance.exception;

import com.umc.moneyif.global.response.code.BaseResponseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum FinanceErrorCode implements BaseResponseCode {

    INVALID_AMOUNT("FINANCE_400_1", 400, "금액을 확인해주세요."),
    PLANNED_DATE_PAST("FINANCE_400_2", 400, "지난 날짜는 예정지출로 입력할 수 없습니다."),
    ITEM_NOT_FOUND("FINANCE_404_1", 404, "재정 항목을 찾을 수 없습니다."),
    PROFILE_REQUIRED("FINANCE_409_1", 409, "잔액과 하루 생활비를 먼저 입력해주세요.");

    private final String code;
    private final int httpStatus;
    private final String message;
}
