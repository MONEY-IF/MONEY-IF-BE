package com.umc.moneyif.domain.savings.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.umc.moneyif.domain.guide.entity.GuideProgress;
import com.umc.moneyif.domain.guide.repository.GuideProgressRepository;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.moa.entity.Moa;
import com.umc.moneyif.domain.moa.entity.MoaStatus;
import com.umc.moneyif.domain.moa.repository.MoaRepository;
import com.umc.moneyif.domain.reward.entity.AcornTransaction;
import com.umc.moneyif.domain.reward.entity.RewardGrant;
import com.umc.moneyif.domain.reward.entity.RewardType;
import com.umc.moneyif.domain.reward.repository.AcornTransactionRepository;
import com.umc.moneyif.domain.reward.repository.RewardGrantRepository;
import com.umc.moneyif.domain.savings.dto.SavingsRecordCreateResponse;
import com.umc.moneyif.domain.savings.dto.SavingsRecordRequest;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.entity.SavingsRecord;
import com.umc.moneyif.domain.savings.entity.SavingsRecordSourceType;
import com.umc.moneyif.domain.savings.exception.SavingsErrorCode;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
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
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;

class SavingsRecordCreateServiceTest {

    private final MemberRepository members = mock(MemberRepository.class);
    private final SavingsPlanRepository plans = mock(SavingsPlanRepository.class);
    private final SavingsPeriodRepository periods = mock(SavingsPeriodRepository.class);
    private final SavingsRecordRepository records = mock(SavingsRecordRepository.class);
    private final SavingsSettlementRepository settlements = mock(SavingsSettlementRepository.class);
    private final RewardGrantRepository rewards = mock(RewardGrantRepository.class);
    private final MoaRepository moas = mock(MoaRepository.class);
    private final GuideProgressRepository guides = mock(GuideProgressRepository.class);
    private final AcornTransactionRepository transactions = mock(AcornTransactionRepository.class);
    private final SavingsPeriodSyncService syncService = mock(SavingsPeriodSyncService.class);
    private final LocalDate today = LocalDate.of(2026, 12, 29);
    private SavingsRecordService service;
    private Member member;
    private SavingsPeriod period;
    private Moa moa;
    private GuideProgress guide;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-28T15:30:00Z"), ZoneId.of("Asia/Seoul"));
        service = new SavingsRecordService(members, plans, periods, records, settlements,
                rewards, moas, guides, transactions, new SavingsRecordCalculator(20), clock, syncService);
        member = Member.createLocal("create@example.com", "test-hash", "create");
        ReflectionTestUtils.setField(member, "memberId", 1L);
        ReflectionTestUtils.setField(member, "createdAt", LocalDateTime.of(2026, 12, 29, 0, 0));
        period = SavingsPeriod.builder()
                .member(member).baseAmount(300000L).targetAmount(300000L).rest(false)
                .periodStartDate(LocalDate.of(2026, 12, 26))
                .periodEndDate(LocalDate.of(2027, 1, 25)).build();
        ReflectionTestUtils.setField(period, "savingsPeriodId", 10L);
        moa = Moa.builder().member(member).totalExperience(new BigDecimal("150.00"))
                .status(MoaStatus.HEALTHY).acornBalance(5L).build();
        guide = GuideProgress.builder().member(member).build();

        when(members.findByMemberIdForUpdate(1L)).thenReturn(Optional.of(member));
        when(plans.findByMember_MemberId(1L)).thenReturn(Optional.of(
                SavingsPlan.builder().member(member).monthlyAmount(300000L).savingDay(25).build()));
        when(periods.findByMemberAndSavedOn(eq(1L), any())).thenReturn(Optional.of(period));
        when(moas.findByMember_MemberId(1L)).thenReturn(Optional.of(moa));
        when(guides.findByMember_MemberId(1L)).thenReturn(Optional.of(guide));
        when(rewards.findGrantedMilestones(10L)).thenReturn(Set.of());
        when(records.save(any(SavingsRecord.class))).thenAnswer(invocation -> {
            SavingsRecord record = invocation.getArgument(0);
            ReflectionTestUtils.setField(record, "savingsRecordId", 100L);
            return record;
        });
        when(rewards.save(any(RewardGrant.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void preparesPeriodAfterLockAndBeforeFindingRecordDate() {
        service.create(1L, new SavingsRecordRequest(100000L, today));

        InOrder order = inOrder(members, plans, syncService, periods);
        order.verify(members).findByMemberIdForUpdate(1L);
        order.verify(plans).findByMember_MemberId(1L);
        order.verify(syncService).sync(eq(member), any(SavingsPlan.class), eq(today));
        order.verify(periods).findByMemberAndSavedOn(1L, today);
        verify(plans, never()).existsByMember_MemberId(any());
        org.mockito.Mockito.verifyNoMoreInteractions(plans);
    }

    @Test
    void savesRecordPaysMilestoneAndPreservesExperienceAndStatus() {
        LocalDate savedOn = today.minusDays(1);
        SavingsRecordCreateResponse response = service.create(1L,
                new SavingsRecordRequest(100000L, savedOn));

        assertEquals(100L, response.recordId());
        assertEquals(10L, response.periodId());
        assertEquals(savedOn, response.savedOn());
        assertEquals(100000L, response.savedAmount());
        assertEquals(new BigDecimal("33"), response.achievementRate());
        assertEquals(20, response.milestoneRewardAcorn());
        assertEquals(0, response.guideRewardAcorn());
        assertEquals(25L, response.acornBalance());
        assertFalse(response.guideCompleted());
        assertEquals(new BigDecimal("150.00"), moa.getTotalExperience());
        assertEquals(MoaStatus.HEALTHY, moa.getStatus());
        assertEquals(LocalDateTime.of(2026, 12, 29, 0, 30), guide.getFirstSavingCompletedAt());

        ArgumentCaptor<SavingsRecord> record = ArgumentCaptor.forClass(SavingsRecord.class);
        verify(records).save(record.capture());
        assertEquals(period, record.getValue().getSavingsPeriod());
        assertEquals(SavingsRecordSourceType.MANUAL, record.getValue().getSourceType());
        verify(members, never()).findByMemberId(any());
        InOrder order = inOrder(members, records, rewards);
        order.verify(members).findByMemberIdForUpdate(1L);
        order.verify(records).sumAmountByPeriodId(10L);
        order.verify(rewards).findGrantedMilestones(10L);
    }

    @Test
    void paysFourMilestonesAndRecordsRunningBalances() {
        SavingsRecordCreateResponse response = service.create(1L, request(300000L));

        assertEquals(80, response.milestoneRewardAcorn());
        assertEquals(85L, response.acornBalance());
        ArgumentCaptor<RewardGrant> grants = ArgumentCaptor.forClass(RewardGrant.class);
        verify(rewards, times(4)).save(grants.capture());
        assertEquals(List.of(25, 50, 75, 100), grants.getAllValues().stream()
                .map(RewardGrant::getMilestonePercent).toList());
        for (RewardGrant grant : grants.getAllValues()) {
            assertEquals(period, grant.getSavingsPeriod());
            assertEquals(20L, grant.getAcornAmount());
            assertEquals(RewardType.SAVINGS_MILESTONE, grant.getRewardType());
        }
        ArgumentCaptor<AcornTransaction> changes = ArgumentCaptor.forClass(AcornTransaction.class);
        verify(transactions, times(4)).save(changes.capture());
        assertEquals(List.of(25L, 45L, 65L, 85L), changes.getAllValues().stream()
                .map(AcornTransaction::getBalanceAfter).toList());
        assertEquals(grants.getAllValues(), changes.getAllValues().stream()
                .map(AcornTransaction::getRewardGrant).toList());
    }

    @Test
    void recalculatesUsingLatestSumAndSkipsPreviouslyGrantedMilestones() {
        when(records.sumAmountByPeriodId(10L)).thenReturn(150000L);
        when(rewards.findGrantedMilestones(10L)).thenReturn(Set.of(25, 50));

        SavingsRecordCreateResponse response = service.create(1L, request(100000L));

        assertEquals(250000L, response.savedAmount());
        assertEquals(20, response.milestoneRewardAcorn());
        ArgumentCaptor<RewardGrant> grant = ArgumentCaptor.forClass(RewardGrant.class);
        verify(rewards).save(grant.capture());
        assertEquals(75, grant.getValue().getMilestonePercent());
    }

    @Test
    void reregisteringAfterCancellationDoesNotPayGrantedMilestonesAgain() {
        when(rewards.findGrantedMilestones(10L)).thenReturn(Set.of(25, 50, 75, 100));

        SavingsRecordCreateResponse response = service.create(1L, request(300000L));

        assertEquals(0, response.milestoneRewardAcorn());
        assertEquals(5L, response.acornBalance());
        verify(rewards, never()).save(any());
        verifyNoInteractions(transactions);
    }

    @Test
    void paysGuideRewardSeparatelyWhenBothStepsAreCompleted() {
        ReflectionTestUtils.setField(guide, "firstConsultationCompletedAt",
                LocalDateTime.of(2026, 12, 28, 12, 0));

        SavingsRecordCreateResponse response = service.create(1L, request(300000L));

        assertTrue(response.guideCompleted());
        assertEquals(80, response.milestoneRewardAcorn());
        assertEquals(20, response.guideRewardAcorn());
        assertEquals(105L, response.acornBalance());
        ArgumentCaptor<RewardGrant> grants = ArgumentCaptor.forClass(RewardGrant.class);
        verify(rewards, times(5)).save(grants.capture());
        RewardGrant guideGrant = grants.getAllValues().get(4);
        assertEquals(RewardType.GUIDE_COMPLETION, guideGrant.getRewardType());
        assertNull(guideGrant.getSavingsPeriod());
        assertNull(guideGrant.getMilestonePercent());
    }

    @Test
    void doesNotPayPreviouslyGrantedGuideRewardAgain() {
        LocalDateTime original = LocalDateTime.of(2026, 12, 28, 12, 0);
        ReflectionTestUtils.setField(guide, "firstConsultationCompletedAt", original);
        ReflectionTestUtils.setField(guide, "firstSavingCompletedAt", original);
        when(rewards.existsByMember_MemberIdAndRewardType(1L, RewardType.GUIDE_COMPLETION))
                .thenReturn(true);

        SavingsRecordCreateResponse response = service.create(1L, request(1L));

        assertTrue(response.guideCompleted());
        assertEquals(0, response.guideRewardAcorn());
        assertEquals(original, guide.getFirstSavingCompletedAt());
        verify(rewards, never()).save(any());
        verifyNoInteractions(transactions);
    }

    @Test
    void restPeriodSavesRecordWithoutMilestoneRewards() {
        ReflectionTestUtils.setField(period, "rest", true);
        ReflectionTestUtils.setField(period, "targetAmount", 0L);

        SavingsRecordCreateResponse response = service.create(1L, request(300000L));

        assertEquals(300000L, response.savedAmount());
        assertNull(response.achievementRate());
        assertEquals(0, response.milestoneRewardAcorn());
        assertEquals(5L, response.acornBalance());
        verify(records).save(any(SavingsRecord.class));
        verify(rewards, never()).save(any());
        verifyNoInteractions(transactions);
    }

    @Test
    void rejectsSettledPeriodWithoutWriting() {
        when(settlements.existsBySavingsPeriod_SavingsPeriodId(10L)).thenReturn(true);

        BaseException exception = assertThrows(BaseException.class,
                () -> service.create(1L, request(100000L)));

        assertEquals(SavingsErrorCode.PERIOD_ALREADY_SETTLED, exception.getBaseResponseCode());
        verify(records, never()).save(any());
        verify(rewards, never()).save(any());
        verifyNoInteractions(moas, guides, transactions);
    }

    @Test
    void rejectsMissingMoaWithoutInitializingItInRegistration() {
        when(moas.findByMember_MemberId(1L)).thenReturn(Optional.empty());

        BaseException exception = assertThrows(BaseException.class,
                () -> service.create(1L, request(100000L)));

        assertEquals(ErrorResponseCode.SERVER_ERROR, exception.getBaseResponseCode());
        verify(moas, never()).save(any());
        verify(records, never()).save(any());
    }

    @Test
    void rejectsMissingGuideWithoutInitializingItInRegistration() {
        when(guides.findByMember_MemberId(1L)).thenReturn(Optional.empty());

        BaseException exception = assertThrows(BaseException.class,
                () -> service.create(1L, request(100000L)));

        assertEquals(ErrorResponseCode.SERVER_ERROR, exception.getBaseResponseCode());
        verify(guides, never()).save(any());
        verify(records, never()).save(any());
    }

    @Test
    void rejectsFutureDateWithoutWriting() {
        BaseException exception = assertThrows(BaseException.class,
                () -> service.create(1L, new SavingsRecordRequest(100000L, today.plusDays(1))));

        assertEquals(ErrorResponseCode.BAD_REQUEST_ERROR, exception.getBaseResponseCode());
        verify(records, never()).save(any());
        verifyNoInteractions(transactions);
    }

    @Test
    void rejectsMissingMemberIdWithoutQuerying() {
        BaseException exception = assertThrows(BaseException.class,
                () -> service.create(null, request(100000L)));

        assertEquals(ErrorResponseCode.UNAUTHORIZED_REQUEST, exception.getBaseResponseCode());
        verifyNoInteractions(members, records, rewards, moas, guides, transactions);
    }

    private SavingsRecordRequest request(long amount) {
        return new SavingsRecordRequest(amount, today);
    }
}
