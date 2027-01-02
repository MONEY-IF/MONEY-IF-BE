package com.umc.moneyif.domain.moa.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.umc.moneyif.global.exception.BaseException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class GrowthStageTest {

    @Test
    void resolvesEveryStageBoundaryAndRemainingExperience() {
        assertStage("0", GrowthStage.BABY, "100");
        assertStage("99.99", GrowthStage.BABY, "0.01");
        assertStage("100", GrowthStage.CHILD, "200");
        assertStage("299.99", GrowthStage.CHILD, "0.01");
        assertStage("300", GrowthStage.TEEN, "300");
        assertStage("599.99", GrowthStage.TEEN, "0.01");
        assertStage("600", GrowthStage.ADULT, "0");
        assertStage("1000", GrowthStage.ADULT, "0");
    }

    @Test
    void rejectsInvalidExperienceAndMismatchedStage() {
        assertThrows(BaseException.class, () -> GrowthStage.from(null));
        assertThrows(BaseException.class, () -> GrowthStage.from(new BigDecimal("-1")));
        assertThrows(BaseException.class,
                () -> GrowthStage.BABY.experienceToNextStage(new BigDecimal("300")));
    }

    private void assertStage(String experience, GrowthStage expected, String remaining) {
        BigDecimal total = new BigDecimal(experience);
        assertEquals(expected, GrowthStage.from(total));
        assertEquals(0, new BigDecimal(remaining)
                .compareTo(expected.experienceToNextStage(total)));
    }
}
