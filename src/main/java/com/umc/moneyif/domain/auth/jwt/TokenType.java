package com.umc.moneyif.domain.auth.jwt;

/**
 * 토큰 용도. 토큰 안에 claim으로 넣어, 리프레시 토큰을 액세스 토큰 자리에
 * 쓰는 것을 막는다.
 */
public enum TokenType {

    ACCESS,

    REFRESH,

    /** 이메일 인증을 마친 사람에게 주는 가입용 증명값. 로그인 토큰으로는 쓸 수 없다. */
    VERIFICATION
}
