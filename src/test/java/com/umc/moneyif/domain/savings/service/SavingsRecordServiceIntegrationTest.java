package com.umc.moneyif.domain.savings.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.umc.moneyif.domain.guide.entity.GuideProgress;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.moa.entity.Moa;
import com.umc.moneyif.domain.moa.entity.MoaStatus;
import com.umc.moneyif.domain.savings.dto.SavingsRecordCancelResponse;
import com.umc.moneyif.domain.savings.dto.SavingsRecordCreateResponse;
import com.umc.moneyif.domain.savings.dto.SavingsRecordPreviewResponse;
import com.umc.moneyif.domain.savings.dto.SavingsRecordRequest;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.entity.SavingsSettlement;
import com.umc.moneyif.domain.savings.exception.SavingsErrorCode;
import com.umc.moneyif.domain.savings.repository.SavingsRecordRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@Transactional
class SavingsRecordServiceIntegrationTest {

    @Autowired
    private SavingsRecordService service;

    @Autowired
    private SavingsRecordRepository records;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private Fixture fixture;

    @BeforeEach
    void setUp() {
        fixture = createFixture(0L);
    }

    @Test
    void previewDoesNotPersistRecordsRewardsOrGuideCompletion() {
        SavingsRecordPreviewResponse response = service.preview(memberId(), request(300000L));

        assertEquals(80, response.expectedRewardAcorn());
        assertEquals(0, count("savings_record", "savings_period_id", periodId()));
        assertEquals(0, count("reward_grant", "member_id", memberId()));
        assertEquals(0, count("acorn_transaction", "member_id", memberId()));
        assertEquals(0L, fixture.moa().getAcornBalance());
        assertNull(fixture.guide().getFirstSavingCompletedAt());
    }

    @Test
    void registrationPersistsFourMilestonesAndRunningBalances() {
        SavingsRecordCreateResponse response = service.create(memberId(), request(300000L));
        entityManager.flush();
        entityManager.clear();

        assertEquals(80, response.milestoneRewardAcorn());
        assertEquals(80L, response.acornBalance());
        assertEquals(1, count("savings_record", "savings_period_id", periodId()));
        assertEquals(4, count("reward_grant", "member_id", memberId()));
        assertEquals(4, count("acorn_transaction", "member_id", memberId()));
        assertEquals(java.util.List.of(20L, 40L, 60L, 80L), jdbc.queryForList(
                "SELECT balance_after FROM acorn_transaction WHERE member_id = ? ORDER BY acorn_transaction_id",
                Long.class, memberId()));
        Moa savedMoa = entityManager.find(Moa.class, fixture.moa().getMoaId());
        assertEquals(80L, savedMoa.getAcornBalance());
        assertEquals(0, BigDecimal.ZERO.compareTo(savedMoa.getTotalExperience()));
        assertEquals(MoaStatus.HEALTHY, savedMoa.getStatus());
        assertEquals("MANUAL", jdbc.queryForObject(
                "SELECT source_type FROM savings_record WHERE savings_record_id = ?",
                String.class, response.recordId()));
        assertNotNull(entityManager.find(GuideProgress.class,
                fixture.guide().getGuideProgressId()).getFirstSavingCompletedAt());
    }

    @Test
    void cancellationAndReregistrationPreserveRewardsAndCompletedGuide() {
        ReflectionTestUtils.setField(fixture.guide(), "firstConsultationCompletedAt",
                LocalDateTime.now(clock).minusHours(1));
        SavingsRecordCreateResponse first = service.create(memberId(), request(300000L));
        assertEquals(100L, first.acornBalance());

        SavingsRecordCancelResponse cancelled = service.cancel(memberId(), first.recordId());
        assertEquals(0L, cancelled.savedAmount());
        assertEquals(BigDecimal.ZERO, cancelled.achievementRate());
        assertEquals(100L, cancelled.acornBalance());
        entityManager.flush();
        entityManager.clear();
        assertTrue(entityManager.find(GuideProgress.class,
                fixture.guide().getGuideProgressId()).isCompleted());

        SavingsRecordCreateResponse second = service.create(memberId(), request(300000L));
        entityManager.flush();
        assertEquals(0, second.milestoneRewardAcorn());
        assertEquals(0, second.guideRewardAcorn());
        assertEquals(100L, second.acornBalance());
        assertEquals(5, count("reward_grant", "member_id", memberId()));
        assertEquals(5, count("acorn_transaction", "member_id", memberId()));
    }

    @Test
    void latestRecordUsesRegistrationOrderInsteadOfSavedOnAndBreaksTimestampTiesById() {
        SavingsRecordCreateResponse first = service.create(memberId(), request(10000L));
        SavingsRecordCreateResponse second = service.create(memberId(),
                new SavingsRecordRequest(10000L, LocalDate.now(clock).minusDays(1)));
        entityManager.flush();
        jdbc.update("UPDATE savings_record SET created_at = ? WHERE savings_period_id = ?",
                LocalDateTime.now(clock), periodId());
        entityManager.clear();
        assertEquals(second.recordId(), records
                .findFirstBySavingsPeriod_Member_MemberIdOrderByCreatedAtDescSavingsRecordIdDesc(memberId())
                .orElseThrow().getSavingsRecordId());

        BaseException exception = assertThrows(BaseException.class,
                () -> service.cancel(memberId(), first.recordId()));

        assertEquals(ErrorResponseCode.BAD_REQUEST_ERROR, exception.getBaseResponseCode());
        assertEquals(2, count("savings_record", "savings_period_id", periodId()));
    }

    @Test
    void settledPeriodRejectsPreviewRegistrationAndCancellation() {
        SavingsRecordCreateResponse response = service.create(memberId(), request(10000L));
        entityManager.persist(SavingsSettlement.builder()
                .savingsPeriod(fixture.period()).targetAmount(300000L).savedAmount(10000L)
                .achievementRate(new BigDecimal("3.33")).experienceAmount(new BigDecimal("3.33"))
                .statusBefore(MoaStatus.HEALTHY).statusAfter(MoaStatus.HEALTHY)
                .settledAt(LocalDateTime.now(clock)).build());
        entityManager.flush();

        assertSettled(() -> service.preview(memberId(), request(10000L)));
        assertSettled(() -> service.create(memberId(), request(10000L)));
        assertSettled(() -> service.cancel(memberId(), response.recordId()));
        assertEquals(1, count("savings_record", "savings_period_id", periodId()));
    }

    @Test
    void restPeriodPersistsRecordButNoMilestoneAndReturnsNullRates() {
        ReflectionTestUtils.setField(fixture.period(), "rest", true);
        ReflectionTestUtils.setField(fixture.period(), "targetAmount", 0L);

        SavingsRecordCreateResponse created = service.create(memberId(), request(300000L));
        assertNull(created.achievementRate());
        assertEquals(0, created.milestoneRewardAcorn());
        SavingsRecordCancelResponse cancelled = service.cancel(memberId(), created.recordId());
        assertNull(cancelled.achievementRate());
        assertEquals(0L, cancelled.acornBalance());
        assertEquals(0, count("reward_grant", "member_id", memberId()));
    }

    @Test
    void laterRewardFailureRollsBackRecordAndEarlierRewardPayments() {
        AtomicReference<Fixture> failed = new AtomicReference<>();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        BaseException exception = assertThrows(BaseException.class,
                () -> transaction.executeWithoutResult(status -> {
                    Fixture initial = createFixture(Long.MAX_VALUE - 30);
                    failed.set(initial);
                    service.create(initial.member().getMemberId(), request(300000L));
                }));

        assertEquals(ErrorResponseCode.BAD_REQUEST_ERROR, exception.getBaseResponseCode());
        Long failedMemberId = failed.get().member().getMemberId();
        assertEquals(0, count("member", "member_id", failedMemberId));
        assertEquals(0, count("savings_plan", "member_id", failedMemberId));
        assertEquals(0, count("moa", "member_id", failedMemberId));
        assertEquals(0, count("guide_progress", "member_id", failedMemberId));
        assertEquals(0, count("savings_record", "savings_period_id",
                failed.get().period().getSavingsPeriodId()));
        assertEquals(0, count("reward_grant", "member_id", failedMemberId));
        assertEquals(0, count("acorn_transaction", "member_id", failedMemberId));
    }

    private Fixture createFixture(long balance) {
        Member member = Member.createLocal(UUID.randomUUID() + "@example.com", "test-hash", "dbtest");
        entityManager.persist(member);
        SavingsPlan plan = SavingsPlan.builder().member(member)
                .monthlyAmount(300000L).savingDay(25).monthEnd(false).build();
        entityManager.persist(plan);
        LocalDate today = LocalDate.now(clock);
        SavingsPeriod period = SavingsPeriod.builder().member(member)
                .baseAmount(300000L).targetAmount(300000L).rest(false)
                .periodStartDate(today.minusDays(2)).periodEndDate(today.plusDays(28)).build();
        entityManager.persist(period);
        Moa moa = Moa.builder().member(member).totalExperience(BigDecimal.ZERO)
                .status(MoaStatus.HEALTHY).acornBalance(balance).build();
        entityManager.persist(moa);
        GuideProgress guide = GuideProgress.builder().member(member).build();
        entityManager.persist(guide);
        entityManager.flush();
        return new Fixture(member, period, moa, guide);
    }

    private SavingsRecordRequest request(long amount) {
        return new SavingsRecordRequest(amount, LocalDate.now(clock));
    }

    private Long memberId() {
        return fixture.member().getMemberId();
    }

    private Long periodId() {
        return fixture.period().getSavingsPeriodId();
    }

    private int count(String table, String column, Long id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?",
                Integer.class, id);
    }

    private void assertSettled(Runnable action) {
        BaseException exception = assertThrows(BaseException.class, action::run);
        assertEquals(SavingsErrorCode.PERIOD_ALREADY_SETTLED, exception.getBaseResponseCode());
    }

    private record Fixture(Member member, SavingsPeriod period, Moa moa, GuideProgress guide) {
    }
}
