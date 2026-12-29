package com.umc.moneyif.domain.auth.exception;

import com.umc.moneyif.global.response.code.BaseResponseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum AuthErrorCode implements BaseResponseCode {

    /** 만료됐을 뿐이므로, 클라이언트는 재발급을 시도하면 된다. */
    EXPIRED_TOKEN("AUTH_401_1", 401, "토큰이 만료되었습니다."),

    /** 서명 불일치·형식 오류 등. 재발급으로 풀 수 없으니 다시 로그인해야 한다. */
    INVALID_TOKEN("AUTH_401_2", 401, "유효하지 않은 토큰입니다."),

    /** 리프레시 토큰을 액세스 토큰 자리에 넣는 등 용도가 맞지 않는 경우. */
    TOKEN_TYPE_MISMATCH("AUTH_401_3", 401, "토큰의 용도가 올바르지 않습니다.");

    private final String code;
    private final int httpStatus;
    private final String message;
}
