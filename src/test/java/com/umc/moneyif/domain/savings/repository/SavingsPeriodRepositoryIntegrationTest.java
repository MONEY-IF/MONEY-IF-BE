package com.umc.moneyif.domain.savings.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.moa.entity.MoaStatus;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsSettlement;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class SavingsPeriodRepositoryIntegrationTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 26);

    @Autowired
    private SavingsPeriodRepository repository;

    @Autowired
    private EntityManager entityManager;

    private Member member;

    @BeforeEach
    void setUp() {
        member = newMember();
    }

    @Test
    void returnsExpiredPeriodsOldestFirstRegardlessOfInsertionOrder() {
        SavingsPeriod newer = period(member, TODAY.minusMonths(1), TODAY.minusDays(1), false, 300000L);
        SavingsPeriod older = period(member, TODAY.minusMonths(2), TODAY.minusMonths(1).minusDays(1),
                false, 300000L);

        assertEquals(List.of(older.getSavingsPeriodId(), newer.getSavingsPeriodId()), pendingIds());
    }

    @Test
    void excludesDeadlineTodayAndFuturePeriods() {
        SavingsPeriod expired = period(member, TODAY.minusMonths(2), TODAY.minusMonths(1), false, 300000L);
        period(member, TODAY.minusMonths(1).plusDays(1), TODAY, false, 300000L);
        period(member, TODAY.plusDays(1), TODAY.plusMonths(1), false, 300000L);

        assertEquals(List.of(expired.getSavingsPeriodId()), pendingIds());
        assertTrue(repository.findPendingSettlementByEndDate(member.getMemberId(), TODAY, TODAY).isEmpty());
        assertTrue(repository.findPendingSettlementByEndDate(
                member.getMemberId(), TODAY.plusMonths(1), TODAY).isEmpty());
    }

    @Test
    void excludesRestAndZeroTargetPeriods() {
        period(member, TODAY.minusMonths(1), TODAY.minusDays(1), true, 300000L);
        period(member, TODAY.minusMonths(2), TODAY.minusMonths(1), false, 0L);

        assertTrue(pendingIds().isEmpty());
        assertTrue(repository.findPendingSettlementByEndDate(
                member.getMemberId(), TODAY.minusDays(1), TODAY).isEmpty());
        assertTrue(repository.findPendingSettlementByEndDate(
                member.getMemberId(), TODAY.minusMonths(1), TODAY).isEmpty());
    }

    @Test
    void excludesSettledPeriodsAndOtherMembers() {
        SavingsPeriod settled = period(member, TODAY.minusMonths(2), TODAY.minusMonths(1), false, 300000L);
        entityManager.persist(SavingsSettlement.builder()
                .savingsPeriod(settled)
                .targetAmount(300000L)
                .savedAmount(300000L)
                .achievementRate(new BigDecimal("100.00"))
                .experienceAmount(new BigDecimal("100.00"))
                .statusBefore(MoaStatus.HEALTHY)
                .statusAfter(MoaStatus.HEALTHY)
                .settledAt(TODAY.atStartOfDay())
                .build());
        period(newMember(), TODAY.minusMonths(1), TODAY.minusDays(1), false, 300000L);
        SavingsPeriod pending = period(member, TODAY.minusMonths(1), TODAY.minusDays(1), false, 300000L);

        assertEquals(List.of(pending.getSavingsPeriodId()), pendingIds());
        assertTrue(repository.findPendingSettlementByEndDate(
                member.getMemberId(), TODAY.minusMonths(1), TODAY).isEmpty());
        assertEquals(pending.getSavingsPeriodId(), repository.findPendingSettlementByEndDate(
                member.getMemberId(), TODAY.minusDays(1), TODAY).orElseThrow().getSavingsPeriodId());
    }

    @Test
    void returnsEmptyWhenMemberHasNoPeriods() {
        assertTrue(pendingIds().isEmpty());
        assertTrue(repository.findPendingSettlementByEndDate(
                member.getMemberId(), TODAY.minusDays(1), TODAY).isEmpty());
    }

    @Test
    void returnsOnlyRequestedDeadlineInsteadOfLoadingOrFallingBackToOlderPeriods() {
        period(member, TODAY.minusMonths(2), TODAY.minusMonths(1), false, 300000L);
        SavingsPeriod previous = period(member, TODAY.minusMonths(1).plusDays(1),
                TODAY.minusDays(1), false, 300000L);
        period(newMember(), TODAY.minusMonths(1), TODAY.minusDays(1), false, 300000L);
        Long memberId = member.getMemberId();
        Long previousId = previous.getSavingsPeriodId();
        entityManager.flush();
        entityManager.clear();

        assertEquals(previousId, repository.findPendingSettlementByEndDate(
                memberId, TODAY.minusDays(1), TODAY).orElseThrow().getSavingsPeriodId());
        assertTrue(repository.findPendingSettlementByEndDate(
                memberId, TODAY.minusDays(2), TODAY).isEmpty());
    }

    @Test
    void doesNotUseOtherMembersMatchingDeadlineWhenOwnerHasOnlyOlderPeriod() {
        period(member, TODAY.minusMonths(2), TODAY.minusMonths(1), false, 300000L);
        period(newMember(), TODAY.minusMonths(1), TODAY.minusDays(1), false, 300000L);
        Long memberId = member.getMemberId();
        entityManager.flush();
        entityManager.clear();

        assertTrue(repository.findPendingSettlementByEndDate(
                memberId, TODAY.minusDays(1), TODAY).isEmpty());
    }

    @Test
    void findsLatestCreatedPeriodForOnlyRequestedMemberIncludingRestPeriod() {
        period(member, TODAY.minusMonths(2), TODAY.minusMonths(1), false, 300000L);
        SavingsPeriod latest = period(member, TODAY.plusDays(1), TODAY.plusMonths(1), true, 0L);
        // 생성 ID가 더 커도 마감일이 과거라면 최신 기간이 아니다.
        period(member, TODAY.minusMonths(1).plusDays(1), TODAY, false, 300000L);
        period(newMember(), TODAY.plusMonths(2), TODAY.plusMonths(3), false, 300000L);
        Long memberId = member.getMemberId();
        Long latestId = latest.getSavingsPeriodId();
        entityManager.flush();
        entityManager.clear();

        assertEquals(latestId, repository
                .findFirstByMember_MemberIdOrderByPeriodEndDateDescSavingsPeriodIdDesc(memberId)
                .orElseThrow().getSavingsPeriodId());
    }

    @Test
    void returnsEmptyLatestPeriodWhenMemberHasNoPeriods() {
        assertTrue(repository.findFirstByMember_MemberIdOrderByPeriodEndDateDescSavingsPeriodIdDesc(
                member.getMemberId()).isEmpty());
    }

    private List<Long> pendingIds() {
        Long memberId = member.getMemberId();
        entityManager.flush();
        entityManager.clear();
        return repository.findPendingSettlements(memberId, TODAY).stream()
                .map(SavingsPeriod::getSavingsPeriodId)
                .toList();
    }

    private Member newMember() {
        Member result = Member.createLocal(UUID.randomUUID() + "@example.com", "test-hash", "pending");
        entityManager.persist(result);
        return result;
    }

    private SavingsPeriod period(Member owner, LocalDate start, LocalDate end, boolean rest, long target) {
        SavingsPeriod result = SavingsPeriod.builder()
                .member(owner)
                .baseAmount(300000L)
                .targetAmount(target)
                .rest(rest)
                .periodStartDate(start)
                .periodEndDate(end)
                .build();
        entityManager.persist(result);
        return result;
    }
}
