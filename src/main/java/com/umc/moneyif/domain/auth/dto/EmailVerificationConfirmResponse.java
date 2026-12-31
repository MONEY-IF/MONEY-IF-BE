package com.umc.moneyif.domain.auth.dto;

import java.time.LocalDateTime;

/**
 * @param verifiedUntil 이 시각까지 가입에 쓸 수 있다. 가입에 한 번 쓰면 더는 쓸 수 없다.
 */
public record EmailVerificationConfirmResponse(
        LocalDateTime verifiedUntil
) {
}
