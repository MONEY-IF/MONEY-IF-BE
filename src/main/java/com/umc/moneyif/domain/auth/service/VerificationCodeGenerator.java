package com.umc.moneyif.domain.auth.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/** 인증번호를 만든다. 추측하기 어려워야 하므로 SecureRandom을 쓴다. */
@Component
public class VerificationCodeGenerator {

    private static final int BOUND = 1_000_000;

    private final SecureRandom random = new SecureRandom();

    /** 앞자리가 0이어도 6자리를 유지한다. */
    public String generate() {
        return String.format("%06d", random.nextInt(BOUND));
    }
}
