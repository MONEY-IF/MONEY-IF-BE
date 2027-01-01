package com.umc.moneyif.domain.savings.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.savings.dto.SavingsSettlementPendingResponse;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsRecordRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class SavingsSettlementServiceTest {

    private final MemberRepository members = mock(MemberRepository.class);
    private final SavingsPeriodRepository periods = mock(SavingsPeriodRepository.class);
    private final SavingsRecordRepository records = mock(SavingsRecordRepository.class);
    private final SavingsPlanRepository plans = mock(SavingsPlanRepository.class);
    private final SavingsPeriodSyncService syncService = mock(SavingsPeriodSyncService.class);
    private final Clock clock = Clock.fixed(
            Instant.parse("2027-01-25T15:00:00Z"), ZoneId.of("Asia/Seoul"));
    private final LocalDate today = LocalDate.of(2027, 1, 26);
    private final SavingsSettlementService service = new SavingsSettlementService(
            members, periods, records, new SavingsRecordCalculator(20), clock, plans,
            new SavingsPeriodCalculator(), syncService);

    @BeforeEach
    void setUp() {
        when(plans.findByMember_MemberId(1L)).thenReturn(Optional.of(
                SavingsPlan.builder().monthlyAmount(300000L).savingDay(25).monthEnd(false).build()));
        when(members.findByMemberIdForUpdate(1L)).thenReturn(Optional.of(
                Member.createLocal("pending@example.com", "test-hash", "pending")));
    }

    @Test
    void locksAndPreparesPeriodsBeforeReturningPreviousPeriodTotal() {
        SavingsPeriod oldest = period(10L, LocalDate.of(2026, 11, 26));
        SavingsPeriod newer = period(11L, LocalDate.of(2026, 12, 26));
        when(periods.findPendingSettlements(1L, today)).thenReturn(List.of(oldest, newer));
        when(records.sumAmountByPeriodId(11L)).thenReturn(250000L);

        SavingsSettlementPendingResponse response = service.pending(1L);

        assertEquals(11L, response.period().periodId());
        assertEquals(newer.getPeriodStartDate(), response.period().periodStartDate());
        assertEquals(newer.getPeriodEndDate(), response.period().periodEndDate());
        assertEquals(300000L, response.period().targetAmount());
        assertEquals(250000L, response.period().savedAmount());
        assertEquals(new BigDecimal("83"), response.period().achievementRate());
        var order = inOrder(members, syncService, periods);
        order.verify(members).findByMemberIdForUpdate(1L);
        order.verify(syncService).sync(org.mockito.ArgumentMatchers.any(Member.class),
                org.mockito.ArgumentMatchers.eq(today));
        order.verify(periods).findPendingSettlements(1L, today);
        verify(periods).findPendingSettlements(1L, today);
        verify(records).sumAmountByPeriodId(11L);
        verify(plans).findByMember_MemberId(1L);
        verifyNoMoreInteractions(members, periods, records, plans, syncService);
    }

    @Test
    void returnsEmptyWithoutReadingSavingsWhenNoPendingPeriods() {
        when(periods.findPendingSettlements(1L, today)).thenReturn(List.of());

        SavingsSettlementPendingResponse response = service.pending(1L);

        assertNull(response.period());
        verifyNoInteractions(records);
    }

    @Test
    void returnsZeroSavingsAndRateWhenNoRecords() {
        when(periods.findPendingSettlements(1L, today))
                .thenReturn(List.of(period(10L, LocalDate.of(2026, 12, 26))));
        when(records.sumAmountByPeriodId(10L)).thenReturn(0L);

        SavingsSettlementPendingResponse response = service.pending(1L);

        assertEquals(0L, response.period().savedAmount());
        assertEquals(new BigDecimal("0"), response.period().achievementRate());
    }

    @Test
    void capsRateAt100ButPreservesExcessSavings() {
        when(periods.findPendingSettlements(1L, today))
                .thenReturn(List.of(period(10L, LocalDate.of(2026, 12, 26))));
        when(records.sumAmountByPeriodId(10L)).thenReturn(330000L);

        SavingsSettlementPendingResponse response = service.pending(1L);

        assertEquals(330000L, response.period().savedAmount());
        assertEquals(new BigDecimal("100"), response.period().achievementRate());
    }

    @Test
    void usesKoreanDateAtMidnightWhileUtcIsPreviousDay() {
        when(periods.findPendingSettlements(1L, today)).thenReturn(List.of());

        service.pending(1L);

        verify(periods).findPendingSettlements(1L, LocalDate.of(2027, 1, 26));
    }

    @Test
    void returnsNullWithoutFallingBackWhenPreviousPeriodIsNotPending() {
        // 직전 기간이 쉬는 기간·목표 없음·정산 완료이면 Repository 결과에 포함되지 않는다.
        when(periods.findPendingSettlements(1L, today))
                .thenReturn(List.of(period(10L, LocalDate.of(2026, 11, 26))));

        SavingsSettlementPendingResponse response = service.pending(1L);

        assertNull(response.period());
        verifyNoInteractions(records);
    }

    @Test
    void doesNotTreatOldFirstPeriodAsPreviousPeriodAfterSeveralMissedMonths() {
        when(periods.findPendingSettlements(1L, today))
                .thenReturn(List.of(period(10L, LocalDate.of(2026, 9, 26))));

        SavingsSettlementPendingResponse response = service.pending(1L);

        assertNull(response.period());
        verifyNoInteractions(records);
    }

    @Test
    void usesEarlierDeadlineOnSavingDayItself() {
        LocalDate savingDay = LocalDate.of(2027, 1, 25);
        Clock savingDayClock = Clock.fixed(savingDay.atStartOfDay(ZoneId.of("Asia/Seoul")).toInstant(),
                ZoneId.of("Asia/Seoul"));
        var savingDayService = new SavingsSettlementService(members, periods, records,
                new SavingsRecordCalculator(20), savingDayClock, plans, new SavingsPeriodCalculator(), syncService);
        when(periods.findPendingSettlements(1L, savingDay))
                .thenReturn(List.of(period(10L, LocalDate.of(2026, 11, 26))));

        SavingsSettlementPendingResponse response = savingDayService.pending(1L);

        assertEquals(LocalDate.of(2026, 12, 25), response.period().periodEndDate());
    }

    @Test
    void identifiesFebruaryMonthEndForDay31Schedule() {
        LocalDate marchFirst = LocalDate.of(2027, 3, 1);
        Clock marchClock = Clock.fixed(marchFirst.atStartOfDay(ZoneId.of("Asia/Seoul")).toInstant(),
                ZoneId.of("Asia/Seoul"));
        var marchService = new SavingsSettlementService(members, periods, records,
                new SavingsRecordCalculator(20), marchClock, plans, new SavingsPeriodCalculator(), syncService);
        when(plans.findByMember_MemberId(1L)).thenReturn(Optional.of(
                SavingsPlan.builder().monthlyAmount(300000L).savingDay(31).monthEnd(false).build()));
        SavingsPeriod february = period(12L, LocalDate.of(2027, 2, 1));
        when(periods.findPendingSettlements(1L, marchFirst)).thenReturn(List.of(february));

        assertEquals(LocalDate.of(2027, 2, 28), marchService.pending(1L).period().periodEndDate());
    }

    @Test
    void identifiesPreviousMonthEndWhenSavingDayIsNull() {
        LocalDate februaryFirst = LocalDate.of(2027, 2, 1);
        Clock februaryClock = Clock.fixed(februaryFirst.atStartOfDay(ZoneId.of("Asia/Seoul")).toInstant(),
                ZoneId.of("Asia/Seoul"));
        var februaryService = new SavingsSettlementService(members, periods, records,
                new SavingsRecordCalculator(20), februaryClock, plans, new SavingsPeriodCalculator(), syncService);
        when(plans.findByMember_MemberId(1L)).thenReturn(Optional.of(
                SavingsPlan.builder().monthlyAmount(300000L).monthEnd(true).build()));
        SavingsPeriod january = period(12L, LocalDate.of(2027, 1, 1));
        when(periods.findPendingSettlements(1L, februaryFirst)).thenReturn(List.of(january));

        assertEquals(LocalDate.of(2027, 1, 31), februaryService.pending(1L).period().periodEndDate());
    }

    @Test
    void rejectsMissingMemberIdBeforeQueryingRepositories() {
        BaseException exception = assertThrows(BaseException.class, () -> service.pending(null));

        assertEquals(ErrorResponseCode.UNAUTHORIZED_REQUEST, exception.getBaseResponseCode());
        verifyNoInteractions(members, periods, records, plans, syncService);
    }

    @Test
    void rejectsUnknownMemberBeforeQueryingSavings() {
        when(members.findByMemberIdForUpdate(2L)).thenReturn(Optional.empty());

        BaseException exception = assertThrows(BaseException.class, () -> service.pending(2L));

        assertEquals(ErrorResponseCode.UNAUTHORIZED_REQUEST, exception.getBaseResponseCode());
        verifyNoInteractions(periods, records, plans, syncService);
    }

    @Test
    void preparationFailureStopsPendingQueries() {
        BaseException failure = new BaseException(ErrorResponseCode.SERVER_ERROR);
        doThrow(failure).when(syncService).sync(org.mockito.ArgumentMatchers.any(Member.class),
                org.mockito.ArgumentMatchers.eq(today));

        BaseException exception = assertThrows(BaseException.class, () -> service.pending(1L));
        assertEquals(ErrorResponseCode.SERVER_ERROR, exception.getBaseResponseCode());
        verifyNoInteractions(periods, records, plans);
    }

    private SavingsPeriod period(Long id, LocalDate start) {
        SavingsPeriod result = SavingsPeriod.builder()
                .baseAmount(300000L)
                .targetAmount(300000L)
                .rest(false)
                .periodStartDate(start)
                .periodEndDate(start.plusMonths(1).minusDays(1))
                .build();
        ReflectionTestUtils.setField(result, "savingsPeriodId", id);
        return result;
    }
}
