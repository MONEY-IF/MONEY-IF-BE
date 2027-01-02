package com.umc.moneyif.domain.auth.dto;

import java.time.LocalDateTime;

/**
 * @param verifiedUntil     이 시각까지 가입에 쓸 수 있다. 가입에 한 번 쓰면 더는 쓸 수 없다.
 * @param verificationToken 가입 요청에 그대로 넣어 보내는 증명값. 인증번호를 맞힌 사람만 받는다.
 */
public record EmailVerificationConfirmResponse(
        LocalDateTime verifiedUntil,
        String verificationToken
) {
    /** 증명값이 로그나 디버거에 찍히지 않도록 가린다. */
    @Override
    public String toString() {
        return "EmailVerificationConfirmResponse[verifiedUntil=" + verifiedUntil
                + ", verificationToken=****]";
    }
}
