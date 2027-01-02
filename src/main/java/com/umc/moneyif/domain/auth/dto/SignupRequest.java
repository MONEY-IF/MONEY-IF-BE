package com.umc.moneyif.domain.auth.dto;

import com.umc.moneyif.domain.auth.validation.Password;
import com.umc.moneyif.domain.member.dto.AgreementRequest;
import com.umc.moneyif.domain.member.validation.CompleteAgreements;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 이메일 가입. 닉네임은 받지 않는다. 가입 화면에 없고 프로필 수정에서 정한다.
 */
public record SignupRequest(

        @NotBlank(message = "이메일은 필수입니다.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        @Size(max = 255, message = "이메일은 255자 이하여야 합니다.")
        String email,

        /**
         * 인증번호 확인 응답으로 받은 증명값. 검증 애노테이션을 달지 않는다. 비었거나 틀렸거나
         * 만료됐으면 모두 같은 AUTH_400_5로 "인증을 다시 하세요"를 알려야 하기 때문이다.
         */
        String verificationToken,

        @Password
        String password,

        @CompleteAgreements
        List<@Valid AgreementRequest> agreements
) {
    /** 로그인과 같은 이유로 검증 전에 이메일의 앞뒤 공백을 떼어낸다. {@link LoginRequest} 참고. */
    public SignupRequest {
        email = (email == null) ? null : email.trim();
    }

    /** 비밀번호와 증명값이 로그나 디버거에 찍히지 않도록 가린다. */
    @Override
    public String toString() {
        return "SignupRequest[email=" + email + ", verificationToken=****, password=****, agreements="
                + agreements + "]";
    }
}
