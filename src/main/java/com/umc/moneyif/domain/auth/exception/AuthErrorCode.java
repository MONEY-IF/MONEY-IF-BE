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
    TOKEN_TYPE_MISMATCH("AUTH_401_3", 401, "토큰의 용도가 올바르지 않습니다."),

    /**
     * 없는 이메일과 비밀번호 불일치를 하나로 묶는다. 구분해서 내리면
     * 어떤 이메일이 가입돼 있는지 긁어갈 수 있다.
     */
    LOGIN_FAILED("AUTH_401_4", 401, "이메일 또는 비밀번호가 올바르지 않습니다."),

    /** 토큰 없이 보호된 API를 부른 경우. */
    TOKEN_REQUIRED("AUTH_401_5", 401, "로그인이 필요합니다."),

    /** 카카오로 가입한 계정은 비밀번호가 없어 이메일 로그인을 할 수 없다. */
    SOCIAL_LOGIN_REQUIRED("AUTH_401_6", 401,
            "카카오로 가입한 계정입니다. 카카오 로그인을 이용해주세요.");

    private final String code;
    private final int httpStatus;
    private final String message;
}
