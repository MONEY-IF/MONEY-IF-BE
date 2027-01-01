package com.umc.moneyif.domain.auth.exception;

import static com.umc.moneyif.global.constant.StaticValue.BAD_REQUEST;
import static com.umc.moneyif.global.constant.StaticValue.CONFLICT;
import static com.umc.moneyif.global.constant.StaticValue.TOO_MANY_REQUESTS;

import com.umc.moneyif.domain.member.entity.Provider;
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
            "카카오로 가입한 계정입니다. 카카오 로그인을 이용해주세요."),

    /** 이미 이메일로 가입된 이메일. */
    EMAIL_ALREADY_REGISTERED("AUTH_409_1", CONFLICT, "이미 가입된 이메일입니다."),

    /** 카카오로 가입된 이메일. 화면에서 카카오 로그인으로 안내하도록 따로 내린다. */
    EMAIL_REGISTERED_WITH_KAKAO("AUTH_409_2", CONFLICT,
            "카카오로 가입된 이메일입니다. 카카오 로그인을 이용해주세요."),

    /** 발급한 인증번호가 없거나 이미 인증을 마친 경우. */
    VERIFICATION_NOT_FOUND("AUTH_400_1", BAD_REQUEST, "인증번호를 먼저 요청해주세요."),

    /** 5분이 지난 경우. 다시 받으면 되므로 불일치와 구분한다. */
    VERIFICATION_EXPIRED("AUTH_400_2", BAD_REQUEST, "인증번호가 만료되었습니다. 다시 요청해주세요."),

    VERIFICATION_CODE_MISMATCH("AUTH_400_3", BAD_REQUEST, "인증번호가 일치하지 않습니다."),

    /** 5번 틀린 번호. 맞는 번호를 넣어도 더 이상 통과시키지 않는다. */
    VERIFICATION_ATTEMPT_EXCEEDED("AUTH_400_4", BAD_REQUEST,
            "인증번호를 너무 많이 틀렸습니다. 다시 요청해주세요."),

    /** 가입하려는 이메일의 인증을 마치지 않았거나, 인증한 지 30분이 지난 경우. */
    EMAIL_NOT_VERIFIED("AUTH_400_5", BAD_REQUEST, "이메일 인증을 먼저 완료해주세요."),

    /** 만 14세 이상, 서비스 이용약관, 개인정보 처리방침 중 하나라도 동의하지 않은 경우. */
    REQUIRED_TERMS_NOT_AGREED("AUTH_400_6", BAD_REQUEST, "필수 약관에 모두 동의해주세요."),

    /** data에 남은 초(retryAfterSeconds)를 함께 내려준다. */
    VERIFICATION_RESEND_TOO_SOON("AUTH_429_1", TOO_MANY_REQUESTS,
            "잠시 후 다시 요청해주세요."),

    VERIFICATION_DAILY_LIMIT_EXCEEDED("AUTH_429_2", TOO_MANY_REQUESTS,
            "하루 인증번호 요청 횟수를 모두 사용했습니다.");

    private final String code;
    private final int httpStatus;
    private final String message;

    /**
     * 이미 가입된 이메일을 가입 방법에 따라 고른다. 가입과 인증번호 발송이 같이 쓴다.
     * 화면이 가입 방법별로 다른 문구와 버튼을 보여주기 때문에 구분해서 내린다.
     */
    public static AuthErrorCode emailRegistered(Provider provider) {
        return provider == Provider.KAKAO ? EMAIL_REGISTERED_WITH_KAKAO : EMAIL_ALREADY_REGISTERED;
    }
}
