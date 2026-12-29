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

    private Moa moa(long balance) {
        return Moa.builder()
                .totalExperience(new BigDecimal("150.00"))
                .status(MoaStatus.HEALTHY)
                .acornBalance(balance)
                .build();
    }
}
