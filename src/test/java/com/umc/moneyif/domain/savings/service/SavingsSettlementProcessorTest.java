package com.umc.moneyif.domain.savings.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.moa.entity.Moa;
import com.umc.moneyif.domain.moa.entity.MoaStatus;
import com.umc.moneyif.domain.reward.entity.AcornTransaction;
import com.umc.moneyif.domain.reward.entity.RewardGrant;
import com.umc.moneyif.domain.reward.entity.RewardType;
import com.umc.moneyif.domain.reward.repository.AcornTransactionRepository;
import com.umc.moneyif.domain.reward.repository.RewardGrantRepository;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsSettlement;
import com.umc.moneyif.domain.savings.exception.SavingsErrorCode;
import com.umc.moneyif.domain.savings.repository.SavingsRecordRepository;
import com.umc.moneyif.domain.savings.repository.SavingsSettlementRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class SavingsSettlementProcessorTest {

    private final SavingsRecordRepository records = mock(SavingsRecordRepository.class);
    private final SavingsSettlementRepository settlements = mock(SavingsSettlementRepository.class);
    private final RewardGrantRepository rewards = mock(RewardGrantRepository.class);
    private final AcornTransactionRepository transactions = mock(AcornTransactionRepository.class);
    private final SavingsSettlementProcessor processor = new SavingsSettlementProcessor(
            records, settlements, rewards, transactions,
            new SavingsSettlementCalculator(new SavingsRecordCalculator(20)),
            Clock.fixed(Instant.parse("2027-01-25T15:00:00Z"), ZoneId.of("Asia/Seoul")));
    private SavingsPeriod period;
    private Moa moa;

    @BeforeEach
    void setUp() {
        Member member = Member.createLocal("settle@example.com", "hash", "settle");
        ReflectionTestUtils.setField(member, "memberId", 1L);
        period = SavingsPeriod.builder().member(member).baseAmount(300000L).targetAmount(300000L)
                .periodStartDate(LocalDate.of(2026, 12, 26))
                .periodEndDate(LocalDate.of(2027, 1, 25)).build();
        ReflectionTestUtils.setField(period, "savingsPeriodId", 10L);
        moa = Moa.builder().member(member).totalExperience(new BigDecimal("50.00"))
                .status(MoaStatus.TIRED).acornBalance(80L).build();
        when(settlements.save(any(SavingsSettlement.class))).thenAnswer(i -> i.getArgument(0));
        when(rewards.save(any(RewardGrant.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void savesSnapshotPaysSeparateRewardsAndRecordsEachBalanceUsingKoreanTime() {
        when(records.sumAmountByPeriodId(10L)).thenReturn(330000L);
        var result = processor.settle(period, moa);
        assertTrue(result.firstSettlement());
        assertEquals(30, result.achievementRewardAcorn());
        assertEquals(5, result.excessRewardAcorn());
        assertEquals(new BigDecimal("150.00"), moa.getTotalExperience());
        assertEquals(MoaStatus.HEALTHY, moa.getStatus());
        assertEquals(115L, moa.getAcornBalance());
        assertEquals(MoaStatus.TIRED, result.settlement().getStatusBefore());
        assertEquals(MoaStatus.HEALTHY, result.settlement().getStatusAfter());
        assertEquals(330000L, result.settlement().getSavedAmount());
        assertEquals(LocalDateTime.of(2027, 1, 26, 0, 0), result.settlement().getSettledAt());
        var grants = ArgumentCaptor.forClass(RewardGrant.class);
        verify(rewards, times(2)).save(grants.capture());
        assertEquals(RewardType.SAVINGS_ACHIEVEMENT, grants.getAllValues().get(0).getRewardType());
        assertEquals(RewardType.SAVINGS_EXCESS, grants.getAllValues().get(1).getRewardType());
        for (RewardGrant grant : grants.getAllValues()) {
            assertSame(result.settlement(), grant.getSavingsSettlement());
            assertNull(grant.getSavingsPeriod());
            assertNull(grant.getMilestonePercent());
        }
        var ledger = ArgumentCaptor.forClass(AcornTransaction.class);
        verify(transactions, times(2)).save(ledger.capture());
        assertEquals(110L, ledger.getAllValues().get(0).getBalanceAfter());
        assertEquals(115L, ledger.getAllValues().get(1).getBalanceAfter());
    }

    @Test
    void firstZeroSavingSettlementProtectsStatusAndCreatesNoRewardEntries() {
        var result = processor.settle(period, moa);
        assertTrue(result.firstSettlement());
        assertEquals(MoaStatus.TIRED, moa.getStatus());
        assertEquals(new BigDecimal("50.00"), moa.getTotalExperience());
        verifyNoInteractions(rewards, transactions);
    }

    @Test
    void subsequentZeroSavingSettlementWorsensStatus() {
        when(settlements.existsBySavingsPeriod_Member_MemberId(1L)).thenReturn(true);
        assertFalse(processor.settle(period, moa).firstSettlement());
        assertEquals(MoaStatus.DIRTY, moa.getStatus());
    }

    @Test
    void rejectsDuplicateBeforeChangingMoaOrPayingRewards() {
        when(settlements.existsBySavingsPeriod_SavingsPeriodId(10L)).thenReturn(true);
        var exception = assertThrows(BaseException.class, () -> processor.settle(period, moa));
        assertEquals(SavingsErrorCode.PERIOD_ALREADY_SETTLED, exception.getBaseResponseCode());
        verifyNoInteractions(records, rewards, transactions);
        verify(settlements, never()).save(any());
        assertEquals(80L, moa.getAcornBalance());
    }

    @Test
    void rejectsDeadlineTodayAndOtherOwnersBeforeRepositoryAccess() {
        ReflectionTestUtils.setField(period, "periodEndDate", LocalDate.of(2027, 1, 26));
        assertEquals(ErrorResponseCode.BAD_REQUEST_ERROR,
                assertThrows(BaseException.class, () -> processor.settle(period, moa))
                        .getBaseResponseCode());
        Member other = Member.createLocal("other@example.com", "hash", "other");
        ReflectionTestUtils.setField(other, "memberId", 2L);
        ReflectionTestUtils.setField(moa, "member", other);
        assertEquals(ErrorResponseCode.ACCESS_DENIED_REQUEST,
                assertThrows(BaseException.class, () -> processor.settle(period, moa))
                        .getBaseResponseCode());
        verifyNoInteractions(records, settlements, rewards, transactions);
    }
}
