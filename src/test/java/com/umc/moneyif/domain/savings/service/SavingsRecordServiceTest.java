package com.umc.moneyif.domain.savings.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.umc.moneyif.domain.guide.repository.GuideProgressRepository;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.moa.repository.MoaRepository;
import com.umc.moneyif.domain.reward.repository.AcornTransactionRepository;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.reward.repository.RewardGrantRepository;
import com.umc.moneyif.domain.savings.dto.SavingsRecordPreviewResponse;
import com.umc.moneyif.domain.savings.dto.SavingsRecordRequest;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.exception.SavingsErrorCode;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.domain.savings.repository.SavingsRecordRepository;
import com.umc.moneyif.domain.savings.repository.SavingsSettlementRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.BaseResponseCode;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class SavingsRecordServiceTest {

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

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-28T15:30:00Z"), ZoneId.of("Asia/Seoul"));
        service = new SavingsRecordService(members, plans, periods, records, settlements,
                rewards, moas, guides, transactions, new SavingsRecordCalculator(20), clock, syncService);
        Member member = Member.createLocal("preview@example.com", "test-hash", "preview");
        ReflectionTestUtils.setField(member, "memberId", 1L);
        ReflectionTestUtils.setField(member, "createdAt", LocalDateTime.of(2026, 12, 29, 0, 0));
        when(members.findByMemberIdForUpdate(1L)).thenReturn(Optional.of(member));
        when(plans.findByMember_MemberId(1L)).thenReturn(Optional.of(
                SavingsPlan.builder().member(member).monthlyAmount(300000L).savingDay(25).build()));
        SavingsPeriod period = period(LocalDate.of(2026, 12, 26), LocalDate.of(2027, 1, 25));
        when(periods.findByMemberAndSavedOn(eq(1L), any())).thenReturn(Optional.of(period));
        when(rewards.findGrantedMilestones(10L)).thenReturn(Set.of(25, 50));
        when(records.sumAmountByPeriodId(10L)).thenReturn(150000L);
    }

    @Test
    void locksAndPreparesPeriodForPreviewWithoutSavingRecordOrRewards() {
        LocalDate savedOn = LocalDate.of(2026, 12, 28);
        SavingsRecordPreviewResponse response = service.preview(1L, request(savedOn));

        assertEquals(10L, response.periodId());
        assertEquals(250000L, response.savedAmountAfter());
        assertEquals(20, response.expectedRewardAcorn());
        assertEquals(50000L, response.amountToNextReward());
        verify(periods).findByMemberAndSavedOn(1L, savedOn);
        var order = inOrder(members, plans, syncService, periods);
        order.verify(members).findByMemberIdForUpdate(1L);
        order.verify(plans).findByMember_MemberId(1L);
        order.verify(syncService).sync(any(Member.class), any(SavingsPlan.class), eq(today));
        order.verify(periods).findByMemberAndSavedOn(1L, savedOn);
        verify(plans, never()).existsByMember_MemberId(any());
        org.mockito.Mockito.verifyNoMoreInteractions(plans);
        verify(records, never()).save(any());
        verify(rewards, never()).save(any());
        verify(periods, never()).save(any());
        verifyNoInteractions(moas, guides, transactions);
    }

    @Test
    void acceptsTodayUsingKoreanClockEvenWhenUtcDateIsYesterday() {
        service.preview(1L, request(today));

        verify(periods).findByMemberAndSavedOn(1L, today);
    }

    @Test
    void usesSavedOnPeriodRatherThanCurrentPeriod() {
        LocalDate oldDate = LocalDate.of(2026, 11, 28);
        SavingsPeriod older = period(LocalDate.of(2026, 11, 26), LocalDate.of(2026, 12, 25));
        ReflectionTestUtils.setField(older, "savingsPeriodId", 9L);
        when(periods.findByMemberAndSavedOn(1L, oldDate)).thenReturn(Optional.of(older));

        SavingsRecordPreviewResponse response = service.preview(1L, request(oldDate));

        assertEquals(9L, response.periodId());
        assertEquals(LocalDate.of(2026, 11, 26), response.periodStartDate());
        verify(records).sumAmountByPeriodId(9L);
    }

    @Test
    void rejectsNullMemberWithoutQueryingRepositories() {
        assertError(null, request(today), ErrorResponseCode.UNAUTHORIZED_REQUEST);

        verifyNoInteractions(records, settlements, rewards);
    }

    @Test
    void rejectsUnknownMember() {
        when(members.findByMemberIdForUpdate(1L)).thenReturn(Optional.empty());

        assertError(1L, request(today), ErrorResponseCode.UNAUTHORIZED_REQUEST);
    }

    @Test
    void rejectsInvalidAmountAndMissingDateForDirectServiceCalls() {
        assertError(1L, new SavingsRecordRequest(0L, today),
                ErrorResponseCode.INVALID_HTTP_MESSAGE_BODY);
        assertError(1L, new SavingsRecordRequest(null, today),
                ErrorResponseCode.INVALID_HTTP_MESSAGE_BODY);
        assertError(1L, new SavingsRecordRequest(1L, null),
                ErrorResponseCode.INVALID_HTTP_MESSAGE_BODY);
        verifyNoInteractions(records, rewards);
        verifyNoInteractions(syncService);
    }

    @Test
    void rejectsFutureDate() {
        assertError(1L, request(today.plusDays(1)), ErrorResponseCode.BAD_REQUEST_ERROR);

        verifyNoInteractions(records, rewards);
        verifyNoInteractions(syncService);
    }

    @Test
    void rejectsMissingPlan() {
        when(plans.findByMember_MemberId(1L)).thenReturn(Optional.empty());

        assertError(1L, request(today), SavingsErrorCode.PLAN_NOT_FOUND);
        verifyNoInteractions(syncService);
    }

    @Test
    void rejectsDateOutsideExistingPeriods() {
        when(periods.findByMemberAndSavedOn(1L, today)).thenReturn(Optional.empty());

        assertError(1L, request(today), ErrorResponseCode.BAD_REQUEST_ERROR);
    }

    @Test
    void rejectsSettledPeriodBeforeCalculatingRewards() {
        when(settlements.existsBySavingsPeriod_SavingsPeriodId(10L)).thenReturn(true);

        assertError(1L, request(today), SavingsErrorCode.PERIOD_ALREADY_SETTLED);
        verifyNoInteractions(records, rewards);
    }

    private void assertError(Long memberId, SavingsRecordRequest request, BaseResponseCode code) {
        BaseException exception = assertThrows(BaseException.class,
                () -> service.preview(memberId, request));
        assertEquals(code, exception.getBaseResponseCode());
    }

    private SavingsRecordRequest request(LocalDate savedOn) {
        return new SavingsRecordRequest(100000L, savedOn);
    }

    private SavingsPeriod period(LocalDate start, LocalDate end) {
        SavingsPeriod period = SavingsPeriod.builder()
                .targetAmount(300000L).rest(false).periodStartDate(start).periodEndDate(end).build();
        ReflectionTestUtils.setField(period, "savingsPeriodId", 10L);
        return period;
    }
}
