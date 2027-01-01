package com.umc.moneyif.domain.auth.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 가입 비밀번호 규칙. 실패 이유에 따라 문구가 다르다.
 *
 * <p>여러 제약을 따로 걸면 하나의 값이 여러 개에 걸릴 때 어느 문구가 나갈지 정해지지
 * 않는다. 응답에는 문구 하나만 나가므로, 검사 순서를 정해 한 곳에서 한다.
 */
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = PasswordValidator.class)
public @interface Password {

    String message() default PasswordValidator.RULE_MESSAGE;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
