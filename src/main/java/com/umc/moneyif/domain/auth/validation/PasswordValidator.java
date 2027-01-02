package com.umc.moneyif.domain.auth.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * 비어 있음 → 너무 긺 → 규칙 위반 순서로 본다.
 *
 * <p><b>길이 상한은 글자 수가 아니라 UTF-8 바이트 수다.</b> BCrypt는 72바이트까지만
 * 받고, 지금 쓰는 Spring Security는 넘으면 잘라 쓰지 않고 예외를 던져 500이 난다.
 * 한글은 한 글자에 3바이트라 25자면 이미 넘는다. {@code @Size}는 글자 수를 세서
 * 이걸 못 막는다.
 */
public class PasswordValidator implements ConstraintValidator<Password, String> {

    static final String REQUIRED_MESSAGE = "비밀번호는 필수입니다.";
    static final String TOO_LONG_MESSAGE = "비밀번호가 너무 깁니다.";
    static final String RULE_MESSAGE = "비밀번호는 8자 이상이며 영문과 숫자를 포함해야 합니다.";

    static final int MIN_LENGTH = 8;
    static final int MAX_BYTES = 72;

    private static final Pattern LETTER = Pattern.compile("[A-Za-z]");
    private static final Pattern DIGIT = Pattern.compile("[0-9]");

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
        String message = violation(password);
        if (message == null) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
        return false;
    }

    private String violation(String password) {
        if (password == null || password.isBlank()) {
            return REQUIRED_MESSAGE;
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return TOO_LONG_MESSAGE;
        }
        if (password.codePointCount(0, password.length()) < MIN_LENGTH
                || !LETTER.matcher(password).find()
                || !DIGIT.matcher(password).find()) {
            return RULE_MESSAGE;
        }
        return null;
    }
}
