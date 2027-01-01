package com.umc.moneyif.domain.member.dto;

import com.umc.moneyif.domain.member.entity.TermsType;
import jakarta.validation.constraints.NotNull;

/** 약관 하나에 대한 동의 여부. 동의하지 않은 약관도 false로 보낸다. */
public record AgreementRequest(

        @NotNull(message = "약관 종류는 필수입니다.")
        TermsType termsType,

        @NotNull(message = "약관 동의 여부는 필수입니다.")
        Boolean isAgreed
) {
}
