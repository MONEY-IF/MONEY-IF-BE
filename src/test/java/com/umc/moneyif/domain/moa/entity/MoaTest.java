package com.umc.moneyif.domain.moa.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoaTest {

    @Test
    void addingRewardsChangesOnlyAcornBalance() {
        Moa moa = moa(30L);

        moa.addAcorns(80L);

        assertEquals(110L, moa.getAcornBalance());
        assertEquals(new BigDecimal("150.00"), moa.getTotalExperience());
        assertEquals(MoaStatus.HEALTHY, moa.getStatus());
    }

    @Test
    void rejectsNegativeRewardWithoutChangingBalance() {
        Moa moa = moa(30L);

        BaseException exception = assertThrows(BaseException.class, () -> moa.addAcorns(-20L));

        assertEquals(ErrorResponseCode.BAD_REQUEST_ERROR, exception.getBaseResponseCode());
        assertEquals(30L, moa.getAcornBalance());
    }

    @Test
    void rejectsOverflowWithoutChangingBalance() {
        Moa moa = moa(Long.MAX_VALUE);

        BaseException exception = assertThrows(BaseException.class, () -> moa.addAcorns(20L));

        assertEquals(ErrorResponseCode.BAD_REQUEST_ERROR, exception.getBaseResponseCode());
        assertEquals(Long.MAX_VALUE, moa.getAcornBalance());
    }

    @Test
    void settlementAddsExperienceAndChangesStatusWithoutChangingAcorns() {
        Moa moa = moa(30L);
        moa.applySettlement(new BigDecimal("100"), MoaStatus.TIRED);
        assertEquals(new BigDecimal("250.00"), moa.getTotalExperience());
        assertEquals(MoaStatus.TIRED, moa.getStatus());
        assertEquals(30L, moa.getAcornBalance());
        assertEquals(GrowthStage.CHILD, moa.getGrowthStage());
    }

    @Test
    void experienceKeepsAccumulatingAfterAdultStage() {
        Moa moa = moa(30L);
        moa.applySettlement(new BigDecimal("450"), MoaStatus.HEALTHY);
        assertEquals(GrowthStage.ADULT, moa.getGrowthStage());
        moa.applySettlement(new BigDecimal("100"), MoaStatus.HEALTHY);
        assertEquals(new BigDecimal("700.00"), moa.getTotalExperience());
        assertEquals(GrowthStage.ADULT, moa.getGrowthStage());
    }

    @Test
    void invalidSettlementDoesNotChangeExperienceOrStatus() {
        Moa moa = moa(30L);
        assertThrows(BaseException.class, () -> moa.applySettlement(null, MoaStatus.TIRED));
        assertThrows(BaseException.class,
                () -> moa.applySettlement(new BigDecimal("-1"), MoaStatus.TIRED));
        assertThrows(BaseException.class, () -> moa.applySettlement(BigDecimal.ZERO, null));
        assertThrows(BaseException.class,
                () -> moa.applySettlement(new BigDecimal("0.001"), MoaStatus.TIRED));
        assertThrows(BaseException.class,
                () -> moa.applySettlement(new BigDecimal("9999999999999.99"), MoaStatus.TIRED));
        assertEquals(new BigDecimal("150.00"), moa.getTotalExperience());
        assertEquals(MoaStatus.HEALTHY, moa.getStatus());
        assertEquals(30L, moa.getAcornBalance());
    }

    @Test
    void zeroExperienceCanStillReflectSettlementStatus() {
        Moa moa = moa(30L);
        moa.applySettlement(BigDecimal.ZERO, MoaStatus.TIRED);
        assertEquals(new BigDecimal("150.00"), moa.getTotalExperience());
        assertEquals(MoaStatus.TIRED, moa.getStatus());
    }

    private Moa moa(long balance) {
        return Moa.builder()
                .totalExperience(new BigDecimal("150.00"))
                .status(MoaStatus.HEALTHY)
                .acornBalance(balance)
                .build();
    }
}
