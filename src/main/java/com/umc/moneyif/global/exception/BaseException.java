package com.umc.moneyif.global.exception;

import com.umc.moneyif.global.response.code.BaseResponseCode;
import lombok.Getter;

@Getter
public class BaseException extends RuntimeException {
    private final BaseResponseCode baseResponseCode;

    /** 응답 data에 함께 내려줄 값. 없으면 null이며 기존 동작과 같다. */
    private final Object data;

    public BaseException(BaseResponseCode baseResponseCode) {
        this(baseResponseCode, null);
    }

    public BaseException(BaseResponseCode baseResponseCode, Object data) {
        super(baseResponseCode.getMessage());
        this.baseResponseCode = baseResponseCode;
        this.data = data;
    }
}
