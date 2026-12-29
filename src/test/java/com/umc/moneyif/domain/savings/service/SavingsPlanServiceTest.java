package com.umc.moneyif.domain.savings.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.savings.dto.SavingsPlanCreateRequest;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.exception.SavingsErrorCode;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SavingsPlanServiceTest {

    private final MemberRepository members = mock(MemberRepository.class);
    private final SavingsPlanRepository plans = mock(SavingsPlanRepository.class);
    private final SavingsPeriodRepository periods = mock(SavingsPeriodRepository.class);
    private SavingsPlanService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-28T15:30:00Z"),
                ZoneId.of("Asia/Seoul"));
        service = new SavingsPlanService(members, plans, periods,
                new SavingsPeriodCalculator(), clock);
    }

    @Test
    void createsFullTargetAndBothEntities() {
        when(members.findByMemberIdForUpdate(1L)).thenReturn(Optional.of(mock(Member.class)));

        var response = service.create(1L, request(25, false));

        assertEquals(300000L, response.targetAmount());
        assertEquals(LocalDate.of(2026, 12, 26), response.periodStartDate());
        assertEquals(LocalDate.of(2027, 1, 25), response.periodEndDate());
        verify(members).findByMemberIdForUpdate(1L);
        verify(members, never()).findByMemberId(any());
        verify(plans).save(any(SavingsPlan.class));
        verify(periods).save(any(SavingsPeriod.class));
    }

    @Test
    void normalizesMonthEnd() {
        when(members.findByMemberIdForUpdate(1L)).thenReturn(Optional.of(mock(Member.class)));

        var response = service.create(1L, request(28, true));

        assertNull(response.savingDay());
        assertEquals(LocalDate.of(2026, 12, 1), response.periodStartDate());
        assertEquals(LocalDate.of(2026, 12, 31), response.periodEndDate());
    }

    @Test
    void usesKoreanDateAfterMidnight() {
        when(members.findByMemberIdForUpdate(1L)).thenReturn(Optional.of(mock(Member.class)));

        var response = service.create(1L, request(28, false));

        assertEquals(LocalDate.of(2026, 12, 29), response.periodStartDate());
        assertEquals(LocalDate.of(2027, 1, 28), response.periodEndDate());
    }

    @Test
    void rejectsDuplicateWithoutSaving() {
        when(members.findByMemberIdForUpdate(1L)).thenReturn(Optional.of(mock(Member.class)));
        when(plans.existsByMember_MemberId(1L)).thenReturn(true);

        BaseException exception = assertThrows(BaseException.class,
                () -> service.create(1L, request(25, false)));

        assertEquals(SavingsErrorCode.PLAN_ALREADY_EXISTS, exception.getBaseResponseCode());
        assertEquals("SAVINGS_409_1", exception.getBaseResponseCode().getCode());
        assertEquals(409, exception.getBaseResponseCode().getHttpStatus());
        verify(plans, never()).save(any());
        verify(periods, never()).save(any());
    }

    @Test
    void rejectsMissingMember() {
        when(members.findByMemberIdForUpdate(1L)).thenReturn(Optional.empty());

        BaseException exception = assertThrows(BaseException.class,
                () -> service.create(1L, request(25, false)));

        assertEquals(ErrorResponseCode.UNAUTHORIZED_REQUEST, exception.getBaseResponseCode());
        verify(plans, never()).save(any());
        verify(periods, never()).save(any());
    }

    private SavingsPlanCreateRequest request(Integer savingDay, boolean monthEnd) {
        return new SavingsPlanCreateRequest(300000L, savingDay, monthEnd, "여행", 3000000L);
    }
}
