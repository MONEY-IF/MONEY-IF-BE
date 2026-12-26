package com.umc.moneyif.global.exception;

import com.umc.moneyif.global.response.code.BaseResponseCode;
import lombok.Getter;

@Getter
public class BaseException extends RuntimeException {
    private final BaseResponseCode baseResponseCode;

    public BaseException(BaseResponseCode baseResponseCode) {
        super(baseResponseCode.getMessage());
        this.baseResponseCode = baseResponseCode;
    }
}
