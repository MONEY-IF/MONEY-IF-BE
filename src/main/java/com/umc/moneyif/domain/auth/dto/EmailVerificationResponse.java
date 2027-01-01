package com.umc.moneyif.domain.auth.dto;

import java.time.LocalDateTime;

/**
 * @param expiresAt            인증번호 만료 시각
 * @param resendAvailableAfter 다음 재발송까지 기다려야 하는 초
 */
public record EmailVerificationResponse(
        LocalDateTime expiresAt,
        long resendAvailableAfter
) {
}
