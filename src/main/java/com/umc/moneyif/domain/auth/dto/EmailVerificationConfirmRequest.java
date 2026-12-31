package com.umc.moneyif.domain.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EmailVerificationConfirmRequest(

        @NotBlank(message = "이메일은 필수입니다.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        @Size(max = 255, message = "이메일은 255자 이하여야 합니다.")
        String email,

        @NotBlank(message = "인증번호는 필수입니다.")
        @Pattern(regexp = "\\d{6}", message = "인증번호는 숫자 6자리입니다.")
        String code
) {
    /**
     * 검증 전에 이메일의 앞뒤 공백을 떼어낸다.
     *
     * <p>@Email은 역직렬화 직후, 서비스에 닿기 전에 돌아간다. 그래서 서비스에서
     * trim을 해봐야 늦고, 주소를 복사해 붙이며 공백이 끼면 400으로 막힌다.
     */
    public EmailVerificationConfirmRequest {
        email = (email == null) ? null : email.trim();
    }
}
