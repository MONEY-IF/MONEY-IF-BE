package com.umc.moneyif.domain.member.entity;

/**
 * 가입 방법. DB에는 이름 그대로 영문 저장한다.
 */
public enum Provider {

    /** 이메일로 직접 가입한 회원 */
    LOCAL,

    /** 카카오로 가입한 회원 */
    KAKAO
}
