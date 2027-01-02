package com.umc.moneyif.domain.savings.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class SavingsPeriodSyncServiceTest {

    private final SavingsPlanRepository plans = mock(SavingsPlanRepository.class);
    private final SavingsPeriodRepository periods = mock(SavingsPeriodRepository.class);
    private final SavingsPeriodSyncService service =
            new SavingsPeriodSyncService(plans, periods, new SavingsPeriodCalculator());
    private final List<SavingsPeriod> stored = new ArrayList<>();
    private final LocalDate today = LocalDate.of(2027, 5, 1);
    private Member member;
    private SavingsPlan plan;

    @BeforeEach
    void setUp() {
        member = Member.createLocal("sync@example.com", "hash", "sync");
        ReflectionTestUtils.setField(member, "memberId", 1L);
        plan = SavingsPlan.builder().member(member).monthlyAmount(300000L).monthEnd(true).build();
        when(plans.findByMember_MemberId(1L)).thenReturn(Optional.of(plan));
        when(periods.findFirstByMember_MemberIdOrderByPeriodEndDateDescSavingsPeriodIdDesc(1L))
                .thenAnswer(i -> stored.stream().max(Comparator.comparing(SavingsPeriod::getPeriodEndDate)));
        when(periods.save(any(SavingsPeriod.class))).thenAnswer(i -> {
            SavingsPeriod period = i.getArgument(0);
            stored.add(period);
            return period;
        });
    }

    @Test
    void createsEveryMissingPeriodThroughCurrentPeriodWithoutGaps() {
        addPeriod(LocalDate.of(2027, 2, 28), false);
        service.sync(member, today);

        assertEquals(List.of(LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31),
                LocalDate.of(2027, 4, 30), LocalDate.of(2027, 5, 31)),
                stored.stream().map(SavingsPeriod::getPeriodEndDate).toList());
        for (int i = 1; i < stored.size(); i++) {
            assertEquals(stored.get(i - 1).getPeriodEndDate().plusDays(1),
                    stored.get(i).getPeriodStartDate());
            assertEquals(300000L, stored.get(i).getTargetAmount());
            assertEquals(member, stored.get(i).getMember());
        }

        service.sync(member, today);
        assertEquals(4, stored.size());
        verify(plans, times(2)).findByMember_MemberId(1L);
    }

    @Test
    void reusesProvidedPlanWithoutReadingItAgainAndConsumesReservationOnce() {
        addPeriod(LocalDate.of(2027, 2, 28), false);
        ReflectionTestUtils.setField(plan, "nextRest", true);

        service.sync(member, plan, today);
        service.sync(member, plan, today);

        verifyNoInteractions(plans);
        assertEquals(4, stored.size());
        assertTrue(stored.get(1).isRest());
        assertEquals(0L, stored.get(1).getTargetAmount());
        assertFalse(stored.get(2).isRest());
        assertEquals(300000L, stored.get(2).getTargetAmount());
        assertFalse(plan.isNextRest());
    }

    @Test
    void expiredRestPeriodStillAdvancesToCurrentPeriodWithoutSettlement() {
        addPeriod(LocalDate.of(2027, 4, 30), true);
        service.sync(member, today);
        assertEquals(2, stored.size());
        assertEquals(LocalDate.of(2027, 5, 31), stored.get(1).getPeriodEndDate());
        assertFalse(stored.get(1).isRest());
        assertEquals(300000L, stored.get(1).getTargetAmount());
    }

    @Test
    void consumesRestReservationOnlyForFirstNewPeriod() {
        addPeriod(LocalDate.of(2027, 2, 28), false);
        ReflectionTestUtils.setField(plan, "nextRest", true);
        service.sync(member, today);
        assertTrue(stored.get(1).isRest());
        assertEquals(0L, stored.get(1).getTargetAmount());
        assertEquals(300000L, stored.get(1).getBaseAmount());
        assertFalse(stored.get(2).isRest());
        assertFalse(stored.get(3).isRest());
        assertFalse(plan.isNextRest());
    }

    @Test
    void deadlineTodayDoesNotCreatePeriodOrConsumeRestReservation() {
        addPeriod(LocalDate.of(2027, 4, 30), false);
        ReflectionTestUtils.setField(plan, "nextRest", true);
        service.sync(member, LocalDate.of(2027, 4, 30));
        verify(periods, never()).save(any());
        assertTrue(plan.isNextRest());
    }

    @Test
    void noPlanDoesNotCreatePeriods() {
        when(plans.findByMember_MemberId(1L)).thenReturn(Optional.empty());
        service.sync(member, today);
        verifyNoInteractions(periods);
    }

    @Test
    void missingFirstPeriodIsAnErrorAndDoesNotConsumeReservation() {
        ReflectionTestUtils.setField(plan, "nextRest", true);
        BaseException exception = assertThrows(BaseException.class, () -> service.sync(member, today));
        assertEquals(ErrorResponseCode.SERVER_ERROR, exception.getBaseResponseCode());
        verify(periods, never()).save(any());
        assertTrue(plan.isNextRest());
    }

    private void addPeriod(LocalDate end, boolean rest) {
        stored.add(SavingsPeriod.builder().member(member).baseAmount(300000L)
                .targetAmount(rest ? 0L : 300000L).rest(rest)
                .periodStartDate(end.withDayOfMonth(1)).periodEndDate(end).build());
    }
}
