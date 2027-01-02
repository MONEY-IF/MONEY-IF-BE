package com.umc.moneyif.domain.member.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 약관 4종이 빠짐없이, 한 번씩만 들어왔는지 본다. 동의 여부는 보지 않는다.
 *
 * <p>동의하지 않은 약관도 false로 보내기로 했다. 빠진 약관을 거절로 볼지 아직 안 물어본
 * 것으로 볼지 서버가 추측하지 않도록 전부 받는다.
 */
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = CompleteAgreementsValidator.class)
public @interface CompleteAgreements {

    String message() default "약관 4개 항목을 한 번씩 모두 보내주세요.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
