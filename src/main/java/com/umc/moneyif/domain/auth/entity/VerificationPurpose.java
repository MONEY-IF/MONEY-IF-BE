package com.umc.moneyif.domain.auth.entity;

/** 인증번호 용도. DB에는 이름 그대로 영문 저장한다. */
public enum VerificationPurpose {

    SIGNUP,

    /** 비밀번호 찾기. 2순위라 아직 쓰지 않는다. */
    PASSWORD_RESET
}
