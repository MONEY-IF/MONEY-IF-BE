package com.umc.moneyif.domain.savings.exception;

import com.umc.moneyif.global.response.code.BaseResponseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum SavingsErrorCode implements BaseResponseCode {

    PLAN_ALREADY_EXISTS("SAVINGS_409_1", 409, "이미 저축 설정이 등록되어 있습니다.");

    private final String code;
    private final int httpStatus;
    private final String message;
}
