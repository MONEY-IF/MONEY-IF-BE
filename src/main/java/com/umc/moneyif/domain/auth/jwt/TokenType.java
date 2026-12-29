package com.umc.moneyif.domain.auth.jwt;

/**
 * 토큰 용도. 토큰 안에 claim으로 넣어, 리프레시 토큰을 액세스 토큰 자리에
 * 쓰는 것을 막는다.
 */
public enum TokenType {

    ACCESS,

    REFRESH
}
