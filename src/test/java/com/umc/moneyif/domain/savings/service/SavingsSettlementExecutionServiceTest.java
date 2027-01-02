package com.umc.moneyif.domain.savings.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.moa.entity.GrowthStage;
import com.umc.moneyif.domain.moa.entity.Moa;
import com.umc.moneyif.domain.moa.entity.MoaStatus;
import com.umc.moneyif.domain.moa.repository.MoaRepository;
import com.umc.moneyif.domain.reward.entity.RewardGrant;
import com.umc.moneyif.domain.reward.repository.AcornTransactionRepository;
import com.umc.moneyif.domain.reward.repository.RewardGrantRepository;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.entity.SavingsSettlement;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.domain.savings.repository.SavingsRecordRepository;
import com.umc.moneyif.domain.savings.repository.SavingsSettlementRepository;
import com.umc.moneyif.global.exception.BaseException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class SavingsSettlementExecutionServiceTest {

    private final MemberRepository members = mock(MemberRepository.class);
    private final MoaRepository moas = mock(MoaRepository.class);
    private final SavingsPlanRepository plans = mock(SavingsPlanRepository.class);
    private final SavingsPeriodRepository periods = mock(SavingsPeriodRepository.class);
    private final SavingsRecordRepository records = mock(SavingsRecordRepository.class);
    private final SavingsSettlementRepository settlements = mock(SavingsSettlementRepository.class);
    private final RewardGrantRepository rewards = mock(RewardGrantRepository.class);
    private final AcornTransactionRepository ledger = mock(AcornTransactionRepository.class);
    private final Clock clock = Clock.fixed(
            Instant.parse("2027-04-30T15:00:00Z"), ZoneId.of("Asia/Seoul"));
    private final SavingsSettlementProcessor processor = new SavingsSettlementProcessor(
            records, settlements, rewards, ledger,
            new SavingsSettlementCalculator(new SavingsRecordCalculator(20)), clock);
    private final SavingsSettlementExecutionService service = new SavingsSettlementExecutionService(
            members, moas, periods,
            new SavingsPeriodSyncService(plans, periods, new SavingsPeriodCalculator()), processor, clock);
    private final List<SavingsPeriod> storedPeriods = new ArrayList<>();
    private final List<SavingsSettlement> storedSettlements = new ArrayList<>();
    private Member member;
    private Moa moa;
    private SavingsPlan plan;

    @BeforeEach
    void setUp() {
        member = Member.createLocal("batch@example.com", "hash", "batch");
        ReflectionTestUtils.setField(member, "memberId", 1L);
        moa = Moa.builder().member(member).totalExperience(BigDecimal.ZERO)
                .status(MoaStatus.HEALTHY).acornBalance(80L).build();
        plan = SavingsPlan.builder().member(member).monthlyAmount(100L).monthEnd(true).build();
        when(members.findByMemberIdForUpdate(1L)).thenReturn(Optional.of(member));
        when(moas.findByMember_MemberId(1L)).thenReturn(Optional.of(moa));
        when(plans.findByMember_MemberId(1L)).thenReturn(Optional.of(plan));
        when(periods.findFirstByMember_MemberIdOrderByPeriodEndDateDescSavingsPeriodIdDesc(1L))
                .thenAnswer(i -> storedPeriods.stream()
                        .max(java.util.Comparator.comparing(SavingsPeriod::getPeriodEndDate)));
        when(periods.save(any(SavingsPeriod.class))).thenAnswer(i -> {
            SavingsPeriod period = i.getArgument(0);
            ReflectionTestUtils.setField(period, "savingsPeriodId", (long) storedPeriods.size() + 1);
            storedPeriods.add(period);
            return period;
        });
        when(periods.findPendingSettlements(1L, LocalDate.of(2027, 5, 1))).thenAnswer(i ->
                storedPeriods.stream().filter(p -> !p.isRest() && p.getTargetAmount() > 0
                        && p.getPeriodEndDate().isBefore(LocalDate.of(2027, 5, 1))
                        && storedSettlements.stream().noneMatch(s -> s.getSavingsPeriod() == p))
                        .sorted(java.util.Comparator.comparing(SavingsPeriod::getPeriodStartDate))
                        .toList());
        when(settlements.existsBySavingsPeriod_Member_MemberId(1L))
                .thenAnswer(i -> !storedSettlements.isEmpty());
        when(settlements.save(any(SavingsSettlement.class))).thenAnswer(i -> {
            SavingsSettlement settlement = i.getArgument(0);
            ReflectionTestUtils.setField(settlement, "savingsSettlementId",
                    (long) storedSettlements.size() + 1);
            storedSettlements.add(settlement);
            return settlement;
        });
        when(rewards.save(any(RewardGrant.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void generatesMissingPeriodsSettlesOldestFirstAndReturnsTotalsWithLatestPeriod() {
        addPeriod(LocalDate.of(2027, 2, 28));
        when(records.sumAmountByPeriodId(1L)).thenReturn(50L);
        when(records.sumAmountByPeriodId(2L)).thenReturn(100L);
        when(records.sumAmountByPeriodId(3L)).thenReturn(140L);
        var response = service.settleAll(1L);
        assertEquals(3, response.settledCount());
        assertEquals(4, storedPeriods.size());
        assertEquals(LocalDate.of(2027, 5, 31), storedPeriods.get(3).getPeriodEndDate());
        assertEquals(LocalDate.of(2027, 4, 30), response.periodEndDate());
        assertEquals(140L, response.savedAmount());
        assertEquals(0, new BigDecimal("250").compareTo(response.experienceAmount()));
        assertEquals(60, response.achievementRewardAcorn());
        assertEquals(20, response.excessRewardAcorn());
        assertEquals(160L, response.acornBalance());
        assertEquals(GrowthStage.BABY, response.growthStageBefore());
        assertEquals(GrowthStage.CHILD, response.growthStageAfter());
        assertTrue(response.hasGrown());
        assertTrue(response.isFirstSettlement());
        var order = inOrder(members, moas, plans, records);
        order.verify(members).findByMemberIdForUpdate(1L);
        order.verify(moas).findByMember_MemberId(1L);
        order.verify(plans).findByMember_MemberId(1L);
        order.verify(records).sumAmountByPeriodId(1L);
        order.verify(records).sumAmountByPeriodId(2L);
        order.verify(records).sumAmountByPeriodId(3L);
    }

    @Test
    void protectsOnlyFirstSettlementAndReturnsOverallStatusChange() {
        addPeriod(LocalDate.of(2027, 2, 28));
        var response = service.settleAll(1L);
        assertEquals(MoaStatus.HEALTHY, storedSettlements.get(0).getStatusAfter());
        assertEquals(MoaStatus.TIRED, storedSettlements.get(1).getStatusAfter());
        assertEquals(MoaStatus.DIRTY, storedSettlements.get(2).getStatusAfter());
        assertEquals(MoaStatus.HEALTHY, response.statusBefore());
        assertEquals(MoaStatus.DIRTY, response.statusAfter());
    }

    @Test
    void consumesRestReservationOnceAndExcludesRestFromCount() {
        addPeriod(LocalDate.of(2027, 2, 28));
        ReflectionTestUtils.setField(plan, "nextRest", true);
        var response = service.settleAll(1L);
        assertTrue(storedPeriods.get(1).isRest());
        assertEquals(0L, storedPeriods.get(1).getTargetAmount());
        assertFalse(storedPeriods.get(2).isRest());
        assertEquals(100L, storedPeriods.get(2).getTargetAmount());
        assertFalse(plan.isNextRest());
        assertEquals(2, response.settledCount());
    }

    @Test
    void repeatedRequestReturnsZeroWithoutChangingBalanceOrWritingMoreSettlements() {
        addPeriod(LocalDate.of(2027, 4, 30));
        service.settleAll(1L);
        var response = service.settleAll(1L);
        assertEquals(0, response.settledCount());
        assertNull(response.settlementId());
        assertNull(response.periodId());
        assertNull(response.achievementRate());
        assertNull(response.settledAt());
        assertEquals(1, storedSettlements.size());
        assertEquals(2, storedPeriods.size());
        assertEquals(80L, response.acornBalance());
        assertEquals(response.statusBefore(), response.statusAfter());
        assertFalse(response.isFirstSettlement());
        assertFalse(response.hasGrown());
        verifyNoInteractions(rewards, ledger);
    }

    @Test
    void noPlanReturnsZeroAndCurrentPeriodDoesNotConsumeRestReservation() {
        when(plans.findByMember_MemberId(1L)).thenReturn(Optional.empty());
        assertEquals(0, service.settleAll(1L).settledCount());
        verify(periods, never()).save(any());
        when(plans.findByMember_MemberId(1L)).thenReturn(Optional.of(plan));
        addPeriod(LocalDate.of(2027, 5, 31));
        ReflectionTestUtils.setField(plan, "nextRest", true);
        assertEquals(0, service.settleAll(1L).settledCount());
        assertTrue(plan.isNextRest());
    }

    @Test
    void rejectsMissingAuthenticationBeforeDependentReads() {
        assertThrows(BaseException.class, () -> service.settleAll(null));
        when(members.findByMemberIdForUpdate(1L)).thenReturn(Optional.empty());
        assertThrows(BaseException.class, () -> service.settleAll(1L));
        verifyNoInteractions(moas, plans, periods);
    }

    private void addPeriod(LocalDate end) {
        SavingsPeriod period = SavingsPeriod.builder().member(member).baseAmount(100L)
                .targetAmount(100L).periodStartDate(end.withDayOfMonth(1)).periodEndDate(end).build();
        ReflectionTestUtils.setField(period, "savingsPeriodId", (long) storedPeriods.size() + 1);
        storedPeriods.add(period);
    }
}
