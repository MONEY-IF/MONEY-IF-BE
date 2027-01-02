package com.umc.moneyif.domain.member.entity;

/**
 * 약관 종류. 가입에는 필수 약관 셋에 모두 동의해야 한다.
 */
public enum TermsType {
    AGE_14(true),
    SERVICE(true),
    PRIVACY(true),
    NOTIFICATION(false);

    private final boolean required;

    TermsType(boolean required) {
        this.required = required;
    }

    public boolean isRequired() {
        return required;
    }
}
