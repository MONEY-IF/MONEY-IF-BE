package com.umc.moneyif.domain.moa.entity;

import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 성장 단계는 저장하지 않고 누적 경험치에서 계산한다. */
@Getter
@RequiredArgsConstructor
public enum GrowthStage {
    BABY(0),
    CHILD(100),
    TEEN(300),
    ADULT(600);

    private final int requiredExperience;

    public static GrowthStage from(BigDecimal totalExperience) {
        if (totalExperience == null || totalExperience.signum() < 0) {
            throw new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR);
        }
        if (totalExperience.compareTo(BigDecimal.valueOf(ADULT.requiredExperience)) >= 0) {
            return ADULT;
        }
        if (totalExperience.compareTo(BigDecimal.valueOf(TEEN.requiredExperience)) >= 0) {
            return TEEN;
        }
        if (totalExperience.compareTo(BigDecimal.valueOf(CHILD.requiredExperience)) >= 0) {
            return CHILD;
        }
        return BABY;
    }

    public BigDecimal experienceToNextStage(BigDecimal totalExperience) {
        if (from(totalExperience) != this) {
            throw new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR);
        }
        return switch (this) {
            case BABY -> BigDecimal.valueOf(CHILD.requiredExperience).subtract(totalExperience);
            case CHILD -> BigDecimal.valueOf(TEEN.requiredExperience).subtract(totalExperience);
            case TEEN -> BigDecimal.valueOf(ADULT.requiredExperience).subtract(totalExperience);
            case ADULT -> BigDecimal.ZERO;
        };
    }
}
