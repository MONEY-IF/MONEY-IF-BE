package com.umc.moneyif.domain.savings.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.umc.moneyif.domain.guide.repository.GuideProgressRepository;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.moa.entity.Moa;
import com.umc.moneyif.domain.moa.entity.MoaStatus;
import com.umc.moneyif.domain.moa.repository.MoaRepository;
import com.umc.moneyif.domain.reward.repository.AcornTransactionRepository;
import com.umc.moneyif.domain.reward.repository.RewardGrantRepository;
import com.umc.moneyif.domain.savings.dto.SavingsRecordCancelResponse;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsRecord;
import com.umc.moneyif.domain.savings.entity.SavingsRecordSourceType;
import com.umc.moneyif.domain.savings.exception.SavingsErrorCode;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.domain.savings.repository.SavingsRecordRepository;
import com.umc.moneyif.domain.savings.repository.SavingsSettlementRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.BaseResponseCode;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;

class SavingsRecordCancelServiceTest {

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
    private SavingsRecordService service;
    private Member member;
    private SavingsPeriod period;
    private SavingsRecord record;
    private Moa moa;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-30T03:00:00Z"), ZoneId.of("Asia/Seoul"));
        service = new SavingsRecordService(members, plans, periods, records, settlements,
                rewards, moas, guides, transactions, new SavingsRecordCalculator(20), clock, syncService);
        member = Member.createLocal("cancel@example.com", "test-hash", "cancel");
        ReflectionTestUtils.setField(member, "memberId", 1L);
        period = SavingsPeriod.builder().member(member).baseAmount(300000L).targetAmount(300000L)
                .rest(false).periodStartDate(LocalDate.of(2026, 12, 26))
                .periodEndDate(LocalDate.of(2027, 1, 25)).build();
        ReflectionTestUtils.setField(period, "savingsPeriodId", 10L);
        record = SavingsRecord.builder().savingsPeriod(period).amount(100000L)
                .savedOn(LocalDate.of(2026, 12, 28)).sourceType(SavingsRecordSourceType.MANUAL).build();
        ReflectionTestUtils.setField(record, "savingsRecordId", 100L);
        moa = Moa.builder().member(member).totalExperience(new BigDecimal("150.00"))
                .status(MoaStatus.HEALTHY).acornBalance(100L).build();
        when(members.findByMemberIdForUpdate(1L)).thenReturn(Optional.of(member));
        when(records.findById(100L)).thenReturn(Optional.of(record));
        when(records.findFirstBySavingsPeriod_Member_MemberIdOrderByCreatedAtDescSavingsRecordIdDesc(1L))
                .thenReturn(Optional.of(record));
        when(moas.findByMember_MemberId(1L)).thenReturn(Optional.of(moa));
        when(records.sumAmountByPeriodId(10L)).thenReturn(75000L);
    }

    @Test
    void deletesLatestRecordAndRecalculatesAfterFlushWithoutChangingRewardsOrGuide() {
        SavingsRecordCancelResponse response = service.cancel(1L, 100L);

        assertEquals(100L, response.recordId());
        assertEquals(10L, response.periodId());
        assertEquals(75000L, response.savedAmount());
        assertEquals(new BigDecimal("25"), response.achievementRate());
        assertEquals(100L, response.acornBalance());
        assertEquals(new BigDecimal("150.00"), moa.getTotalExperience());
        assertEquals(MoaStatus.HEALTHY, moa.getStatus());
        InOrder order = inOrder(members, records);
        order.verify(members).findByMemberIdForUpdate(1L);
        order.verify(records).findById(100L);
        order.verify(records)
                .findFirstBySavingsPeriod_Member_MemberIdOrderByCreatedAtDescSavingsRecordIdDesc(1L);
        order.verify(records).delete(record);
        order.verify(records).flush();
        order.verify(records).sumAmountByPeriodId(10L);
        verifyNoInteractions(rewards, guides, transactions);
        verify(moas, never()).save(any());
        verify(members, never()).findByMemberId(any());
    }

    @Test
    void cancellingLastRemainingRecordReturnsZeroAmountAndRate() {
        when(records.sumAmountByPeriodId(10L)).thenReturn(0L);

        SavingsRecordCancelResponse response = service.cancel(1L, 100L);

        assertEquals(0L, response.savedAmount());
        assertEquals(new BigDecimal("0"), response.achievementRate());
        assertEquals(100L, response.acornBalance());
    }

    @Test
    void restPeriodReturnsNullRateAfterCancellation() {
        ReflectionTestUtils.setField(period, "rest", true);
        ReflectionTestUtils.setField(period, "targetAmount", 0L);

        SavingsRecordCancelResponse response = service.cancel(1L, 100L);

        assertNull(response.achievementRate());
        assertEquals(75000L, response.savedAmount());
        verifyNoInteractions(rewards, guides, transactions);
    }

    @Test
    void capsRemainingAchievementRateAtHundred() {
        when(records.sumAmountByPeriodId(10L)).thenReturn(400000L);

        assertEquals(new BigDecimal("100"), service.cancel(1L, 100L).achievementRate());
    }

    @Test
    void rejectsRecordThatIsNotLatest() {
        SavingsRecord latest = SavingsRecord.builder().savingsPeriod(period).build();
        ReflectionTestUtils.setField(latest, "savingsRecordId", 101L);
        when(records.findFirstBySavingsPeriod_Member_MemberIdOrderByCreatedAtDescSavingsRecordIdDesc(1L))
                .thenReturn(Optional.of(latest));

        assertError(1L, 100L, ErrorResponseCode.BAD_REQUEST_ERROR);

        verify(records, never()).delete(any());
        verifyNoInteractions(rewards, guides, transactions, moas);
    }

    @Test
    void rejectsOtherMembersRecordWithForbidden() {
        Member other = Member.createLocal("other@example.com", "test-hash", "other");
        ReflectionTestUtils.setField(other, "memberId", 2L);
        ReflectionTestUtils.setField(period, "member", other);

        assertError(1L, 100L, ErrorResponseCode.ACCESS_DENIED_REQUEST);

        verify(records, never()).delete(any());
        verifyNoInteractions(settlements, moas);
    }

    @Test
    void rejectsSettledPeriodWithoutDeleting() {
        when(settlements.existsBySavingsPeriod_SavingsPeriodId(10L)).thenReturn(true);

        assertError(1L, 100L, SavingsErrorCode.PERIOD_ALREADY_SETTLED);

        verify(records, never()).delete(any());
        verifyNoInteractions(rewards, guides, transactions, moas);
    }

    @Test
    void rejectsMissingRecord() {
        when(records.findById(100L)).thenReturn(Optional.empty());

        assertError(1L, 100L, ErrorResponseCode.BAD_REQUEST_ERROR);

        verify(records, never()).delete(any());
    }

    @Test
    void repeatedCancellationDeletesOnlyOnce() {
        when(records.findById(100L)).thenReturn(Optional.of(record), Optional.empty());

        service.cancel(1L, 100L);
        assertError(1L, 100L, ErrorResponseCode.BAD_REQUEST_ERROR);

        verify(records, times(1)).delete(record);
        verifyNoInteractions(rewards, guides, transactions);
    }

    @Test
    void rejectsInvalidRecordIdsBeforeLocking() {
        assertError(1L, null, ErrorResponseCode.BAD_REQUEST_ERROR);
        assertError(1L, 0L, ErrorResponseCode.BAD_REQUEST_ERROR);
        assertError(1L, -1L, ErrorResponseCode.BAD_REQUEST_ERROR);

        verifyNoInteractions(members, records);
    }

    @Test
    void rejectsMissingMemberIdWithoutQuerying() {
        assertError(null, 100L, ErrorResponseCode.UNAUTHORIZED_REQUEST);

        verifyNoInteractions(members, records);
    }

    @Test
    void rejectsUnknownMember() {
        when(members.findByMemberIdForUpdate(1L)).thenReturn(Optional.empty());

        assertError(1L, 100L, ErrorResponseCode.UNAUTHORIZED_REQUEST);

        verifyNoInteractions(records);
    }

    @Test
    void missingMoaFailsBeforeDeletingRecord() {
        when(moas.findByMember_MemberId(1L)).thenReturn(Optional.empty());

        assertError(1L, 100L, ErrorResponseCode.SERVER_ERROR);

        verify(records, never()).delete(any());
    }

    private void assertError(Long memberId, Long recordId, BaseResponseCode expected) {
        BaseException exception = assertThrows(BaseException.class,
                () -> service.cancel(memberId, recordId));
        assertEquals(expected, exception.getBaseResponseCode());
    }
}
