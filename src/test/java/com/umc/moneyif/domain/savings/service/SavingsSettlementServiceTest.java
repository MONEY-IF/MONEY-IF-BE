package com.umc.moneyif.domain.savings.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.savings.dto.SavingsSettlementPendingResponse;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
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
    private final Clock clock = Clock.fixed(
            Instant.parse("2027-01-25T15:00:00Z"), ZoneId.of("Asia/Seoul"));
    private final LocalDate today = LocalDate.of(2027, 1, 26);
    private final SavingsSettlementService service = new SavingsSettlementService(
            members, periods, records, new SavingsRecordCalculator(20), clock);

    @BeforeEach
    void setUp() {
        when(members.findByMemberId(1L)).thenReturn(Optional.of(
                Member.createLocal("pending@example.com", "test-hash", "pending")));
    }

    @Test
    void returnsOldestPeriodTotalAndFullPendingCountWithoutWritingOrLocking() {
        SavingsPeriod oldest = period(10L, LocalDate.of(2026, 11, 26));
        SavingsPeriod newer = period(11L, LocalDate.of(2026, 12, 26));
        when(periods.findPendingSettlements(1L, today)).thenReturn(List.of(oldest, newer));
        when(records.sumAmountByPeriodId(10L)).thenReturn(250000L);

        SavingsSettlementPendingResponse response = service.pending(1L);

        assertTrue(response.hasPendingSettlement());
        assertEquals(2, response.pendingCount());
        assertEquals(10L, response.period().periodId());
        assertEquals(oldest.getPeriodStartDate(), response.period().periodStartDate());
        assertEquals(oldest.getPeriodEndDate(), response.period().periodEndDate());
        assertEquals(300000L, response.period().targetAmount());
        assertEquals(250000L, response.period().savedAmount());
        assertEquals(new BigDecimal("83.33"), response.period().achievementRate());
        verify(members).findByMemberId(1L);
        verify(periods).findPendingSettlements(1L, today);
        verify(records).sumAmountByPeriodId(10L);
        verifyNoMoreInteractions(members, periods, records);
    }

    @Test
    void returnsEmptyWithoutReadingSavingsWhenNoPendingPeriods() {
        when(periods.findPendingSettlements(1L, today)).thenReturn(List.of());

        SavingsSettlementPendingResponse response = service.pending(1L);

        assertFalse(response.hasPendingSettlement());
        assertEquals(0, response.pendingCount());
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
        assertEquals(new BigDecimal("0.00"), response.period().achievementRate());
    }

    @Test
    void capsRateAt100ButPreservesExcessSavings() {
        when(periods.findPendingSettlements(1L, today))
                .thenReturn(List.of(period(10L, LocalDate.of(2026, 12, 26))));
        when(records.sumAmountByPeriodId(10L)).thenReturn(330000L);

        SavingsSettlementPendingResponse response = service.pending(1L);

        assertEquals(330000L, response.period().savedAmount());
        assertEquals(new BigDecimal("100.00"), response.period().achievementRate());
    }

    @Test
    void usesKoreanDateAtMidnightWhileUtcIsPreviousDay() {
        when(periods.findPendingSettlements(1L, today)).thenReturn(List.of());

        service.pending(1L);

        verify(periods).findPendingSettlements(1L, LocalDate.of(2027, 1, 26));
    }

    @Test
    void rejectsMissingMemberIdBeforeQueryingRepositories() {
        BaseException exception = assertThrows(BaseException.class, () -> service.pending(null));

        assertEquals(ErrorResponseCode.UNAUTHORIZED_REQUEST, exception.getBaseResponseCode());
        verifyNoInteractions(members, periods, records);
    }

    @Test
    void rejectsUnknownMemberBeforeQueryingSavings() {
        when(members.findByMemberId(2L)).thenReturn(Optional.empty());

        BaseException exception = assertThrows(BaseException.class, () -> service.pending(2L));

        assertEquals(ErrorResponseCode.UNAUTHORIZED_REQUEST, exception.getBaseResponseCode());
        verifyNoInteractions(periods, records);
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
