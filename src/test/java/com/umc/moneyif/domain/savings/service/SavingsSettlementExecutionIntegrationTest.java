package com.umc.moneyif.domain.savings.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.umc.moneyif.domain.guide.entity.GuideProgress;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.moa.entity.Moa;
import com.umc.moneyif.domain.moa.entity.MoaStatus;
import com.umc.moneyif.domain.savings.dto.SavingsRecordRequest;
import com.umc.moneyif.domain.savings.dto.SavingsSettlementResponse;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.entity.SavingsRecord;
import com.umc.moneyif.domain.savings.entity.SavingsRecordSourceType;
import com.umc.moneyif.domain.savings.exception.SavingsErrorCode;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 서비스 프록시가 실제로 커밋·롤백하도록 테스트 자체에는 @Transactional을 붙이지 않는다. */
@SpringBootTest
@Import(SavingsSettlementExecutionIntegrationTest.FixedClockConfiguration.class)
class SavingsSettlementExecutionIntegrationTest {

    @Autowired
    private SavingsSettlementExecutionService service;
    @Autowired
    private SavingsRecordService recordService;
    @Autowired
    private MemberRepository members;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private final List<Long> fixtureMemberIds = new ArrayList<>();

    @Test
    void commitsBacklogAndRunningRewardBalancesThenReturnsZeroOnRetry() {
        Fixture fixture = fixture(80L, false);
        SavingsSettlementResponse response = service.settleAll(fixture.memberId());

        assertEquals(3, response.settledCount());
        assertEquals(LocalDate.of(2027, 3, 31), response.periodEndDate());
        assertEquals(0L, response.savedAmount());
        assertEquals(0, new BigDecimal("200").compareTo(response.experienceAmount()));
        assertEquals(60, response.achievementRewardAcorn());
        assertEquals(20, response.excessRewardAcorn());
        assertEquals(160L, response.acornBalance());
        assertTrue(response.isFirstSettlement());
        assertEquals(MoaStatus.HEALTHY, response.statusBefore());
        assertEquals(MoaStatus.TIRED, response.statusAfter());
        assertEquals(4, count("savings_period", fixture.memberId()));
        assertEquals(3, settlementCount(fixture.memberId()));
        assertEquals(3, count("reward_grant", fixture.memberId()));
        assertEquals(3, count("acorn_transaction", fixture.memberId()));
        assertEquals(List.of(110L, 140L, 160L), jdbc.queryForList(
                "SELECT balance_after FROM acorn_transaction WHERE member_id = ? "
                        + "ORDER BY acorn_transaction_id", Long.class, fixture.memberId()));
        assertEquals(List.of("SAVINGS_ACHIEVEMENT", "SAVINGS_ACHIEVEMENT", "SAVINGS_EXCESS"),
                jdbc.queryForList("SELECT reward_type FROM reward_grant WHERE member_id = ? "
                        + "ORDER BY reward_grant_id", String.class, fixture.memberId()));
        assertEquals(List.of("HEALTHY", "HEALTHY", "TIRED"), jdbc.queryForList(
                "SELECT s.status_after FROM savings_settlement s JOIN savings_period p "
                        + "ON p.savings_period_id = s.savings_period_id WHERE p.member_id = ? "
                        + "ORDER BY p.period_start_date", String.class, fixture.memberId()));
        assertMoa(fixture.memberId(), "200", "TIRED", 160L);

        SavingsSettlementResponse retry = service.settleAll(fixture.memberId());
        assertEquals(0, retry.settledCount());
        assertNull(retry.settlementId());
        assertNull(retry.periodId());
        assertNull(retry.settledAt());
        assertFalse(retry.isFirstSettlement());
        assertFalse(retry.hasGrown());
        assertEquals(retry.statusBefore(), retry.statusAfter());
        assertEquals(3, settlementCount(fixture.memberId()));
        assertEquals(3, count("reward_grant", fixture.memberId()));
        assertEquals(3, count("acorn_transaction", fixture.memberId()));
        assertEquals(4, count("savings_period", fixture.memberId()));
        assertMoa(fixture.memberId(), "200", "TIRED", 160L);
    }

    @Test
    void secondPeriodRewardFailureRollsBackEarlierSettlementAndNewPeriodsAndRestConsumption() {
        long initialBalance = Long.MAX_VALUE - 30;
        Fixture fixture = fixture(initialBalance, true);

        // 1월의 30개 지급은 가능하지만 2월 지급 시 잔액 오버플로가 발생한다.
        BaseException exception = assertThrows(BaseException.class,
                () -> service.settleAll(fixture.memberId()));
        assertEquals(ErrorResponseCode.BAD_REQUEST_ERROR, exception.getBaseResponseCode());
        assertEquals(0, settlementCount(fixture.memberId()));
        assertEquals(0, count("reward_grant", fixture.memberId()));
        assertEquals(0, count("acorn_transaction", fixture.memberId()));
        assertEquals(2, count("savings_period", fixture.memberId()));
        assertEquals(Boolean.TRUE, jdbc.queryForObject(
                "SELECT next_is_rest FROM savings_plan WHERE member_id = ?",
                Boolean.class, fixture.memberId()));
        assertMoa(fixture.memberId(), "0", "HEALTHY", initialBalance);
        assertEquals(2, recordCount(fixture.memberId()));
    }

    @Test
    void concurrentRequestsCommitOneBatchWithoutDuplicatePeriodsOrRewards() throws Exception {
        Fixture fixture = fixture(80L, false);
        var executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<SavingsSettlementResponse>> futures = new ArrayList<>();
        try {
            // 별도 트랜잭션으로 회원 행을 먼저 잠가 두 요청이 같은 잠금 경로로 진입하게 한다.
            transaction().executeWithoutResult(status -> {
                members.findByMemberIdForUpdate(fixture.memberId()).orElseThrow();
                for (int i = 0; i < 2; i++) {
                    futures.add(executor.submit(() -> {
                        ready.countDown();
                        if (!start.await(10, TimeUnit.SECONDS)) {
                            throw new IllegalStateException("동시 정산 시작 대기 시간 초과");
                        }
                        return service.settleAll(fixture.memberId());
                    }));
                }
                await(ready);
                start.countDown();
            });
            List<Integer> counts = List.of(futures.get(0).get(20, TimeUnit.SECONDS).settledCount(),
                    futures.get(1).get(20, TimeUnit.SECONDS).settledCount());
            assertEquals(List.of(0, 3), counts.stream().sorted().toList());
            assertEquals(3, settlementCount(fixture.memberId()));
            assertEquals(3, count("reward_grant", fixture.memberId()));
            assertEquals(3, count("acorn_transaction", fixture.memberId()));
            assertEquals(4, count("savings_period", fixture.memberId()));
            assertMoa(fixture.memberId(), "200", "TIRED", 160L);
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(30, TimeUnit.SECONDS), "정산 작업 스레드 종료 실패");
        }
    }

    @Test
    void settledPeriodsRejectPreviewRegistrationAndCancellationWithoutChangingPersistedData() {
        Fixture fixture = fixture(80L, false);
        service.settleAll(fixture.memberId());
        SavingsRecordRequest request = new SavingsRecordRequest(10L, LocalDate.of(2027, 2, 20));

        assertSettled(() -> recordService.preview(fixture.memberId(), request));
        assertSettled(() -> recordService.create(fixture.memberId(), request));
        assertSettled(() -> recordService.cancel(fixture.memberId(), fixture.latestRecordId()));

        assertEquals(2, recordCount(fixture.memberId()));
        assertEquals(3, settlementCount(fixture.memberId()));
        assertEquals(3, count("reward_grant", fixture.memberId()));
        assertEquals(3, count("acorn_transaction", fixture.memberId()));
        assertMoa(fixture.memberId(), "200", "TIRED", 160L);
    }

    @Test
    void restReservationIsConsumedOnceAndOtherMembersRemainUntouched() {
        Fixture fixture = fixture(80L, true);
        Fixture other = fixture(80L, false);
        SavingsSettlementResponse response = service.settleAll(fixture.memberId());

        assertEquals(2, response.settledCount());
        assertEquals(MoaStatus.HEALTHY, response.statusAfter());
        assertEquals(Boolean.FALSE, jdbc.queryForObject(
                "SELECT next_is_rest FROM savings_plan WHERE member_id = ?",
                Boolean.class, fixture.memberId()));
        assertEquals(List.of(false, false, true, false), jdbc.queryForList(
                "SELECT is_rest FROM savings_period WHERE member_id = ? ORDER BY period_start_date",
                Boolean.class, fixture.memberId()));
        assertEquals(List.of(100L, 100L, 0L, 100L), jdbc.queryForList(
                "SELECT target_amount FROM savings_period WHERE member_id = ? ORDER BY period_start_date",
                Long.class, fixture.memberId()));
        assertEquals(0, settlementCount(other.memberId()));
        assertEquals(2, count("savings_period", other.memberId()));
        assertMoa(other.memberId(), "0", "HEALTHY", 80L);
    }

    @Test
    void registrationRewardFailureRollsBackNewPeriodsAndRestReservation() {
        long initialBalance = Long.MAX_VALUE - 10;
        Fixture fixture = fixture(initialBalance, true);

        BaseException exception = assertThrows(BaseException.class,
                () -> recordService.create(fixture.memberId(),
                        new SavingsRecordRequest(100L, LocalDate.of(2027, 4, 1))));

        assertEquals(ErrorResponseCode.BAD_REQUEST_ERROR, exception.getBaseResponseCode());
        assertEquals(2, count("savings_period", fixture.memberId()));
        assertEquals(2, recordCount(fixture.memberId()));
        assertEquals(0, count("reward_grant", fixture.memberId()));
        assertEquals(0, count("acorn_transaction", fixture.memberId()));
        assertEquals(0, settlementCount(fixture.memberId()));
        assertEquals(Boolean.TRUE, jdbc.queryForObject(
                "SELECT next_is_rest FROM savings_plan WHERE member_id = ?",
                Boolean.class, fixture.memberId()));
        assertMoa(fixture.memberId(), "0", "HEALTHY", initialBalance);
    }

    private Fixture fixture(long balance, boolean nextRest) {
        return transaction().execute(status -> {
            Member member = Member.createLocal(UUID.randomUUID() + "@example.com", "test-hash", "settledb");
            entityManager.persist(member);
            fixtureMemberIds.add(member.getMemberId());
            SavingsPlan plan = SavingsPlan.builder().member(member).monthlyAmount(100L).monthEnd(true).build();
            ReflectionTestUtils.setField(plan, "nextRest", nextRest);
            entityManager.persist(plan);
            entityManager.persist(Moa.builder().member(member).totalExperience(BigDecimal.ZERO)
                    .status(MoaStatus.HEALTHY).acornBalance(balance).build());
            entityManager.persist(GuideProgress.builder().member(member).build());
            periodWithRecord(member, LocalDate.of(2027, 1, 31), 100L);
            SavingsRecord latest = periodWithRecord(member, LocalDate.of(2027, 2, 28), 140L);
            entityManager.flush();
            return new Fixture(member.getMemberId(), latest.getSavingsRecordId());
        });
    }

    private SavingsRecord periodWithRecord(Member member, LocalDate end, long amount) {
        SavingsPeriod period = SavingsPeriod.builder().member(member).baseAmount(100L).targetAmount(100L)
                .periodStartDate(end.withDayOfMonth(1)).periodEndDate(end).build();
        entityManager.persist(period);
        SavingsRecord record = SavingsRecord.builder().savingsPeriod(period).amount(amount)
                .savedOn(end).sourceType(SavingsRecordSourceType.MANUAL).build();
        entityManager.persist(record);
        return record;
    }

    private TransactionTemplate transaction() {
        return new TransactionTemplate(transactionManager);
    }

    private void assertMoa(Long memberId, String experience, String status, long balance) {
        assertEquals(0, new BigDecimal(experience).compareTo(jdbc.queryForObject(
                "SELECT total_experience FROM moa WHERE member_id = ?", BigDecimal.class, memberId)));
        assertEquals(status, jdbc.queryForObject(
                "SELECT status FROM moa WHERE member_id = ?", String.class, memberId));
        assertEquals(balance, jdbc.queryForObject(
                "SELECT acorn_balance FROM moa WHERE member_id = ?", Long.class, memberId));
    }

    private int count(String table, Long memberId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE member_id = ?",
                Integer.class, memberId);
    }

    private int settlementCount(Long memberId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM savings_settlement s JOIN savings_period p "
                + "ON p.savings_period_id = s.savings_period_id WHERE p.member_id = ?", Integer.class, memberId);
    }

    private int recordCount(Long memberId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM savings_record r JOIN savings_period p "
                + "ON p.savings_period_id = r.savings_period_id WHERE p.member_id = ?", Integer.class, memberId);
    }

    private void assertSettled(Runnable action) {
        BaseException exception = assertThrows(BaseException.class, action::run);
        assertEquals(SavingsErrorCode.PERIOD_ALREADY_SETTLED, exception.getBaseResponseCode());
    }

    private void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(10, TimeUnit.SECONDS), "동시 요청 준비 시간 초과");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }

    @AfterEach
    void removeOnlyFixturesCreatedByThisTest() {
        transaction().executeWithoutResult(status -> {
            for (Long memberId : fixtureMemberIds) {
                jdbc.update("DELETE FROM acorn_transaction WHERE member_id = ?", memberId);
                jdbc.update("DELETE FROM reward_grant WHERE member_id = ?", memberId);
                jdbc.update("DELETE FROM savings_settlement WHERE savings_period_id IN "
                        + "(SELECT savings_period_id FROM savings_period WHERE member_id = ?)", memberId);
                jdbc.update("DELETE FROM savings_record WHERE savings_period_id IN "
                        + "(SELECT savings_period_id FROM savings_period WHERE member_id = ?)", memberId);
                jdbc.update("DELETE FROM savings_period WHERE member_id = ?", memberId);
                jdbc.update("DELETE FROM savings_plan WHERE member_id = ?", memberId);
                jdbc.update("DELETE FROM guide_progress WHERE member_id = ?", memberId);
                jdbc.update("DELETE FROM moa WHERE member_id = ?", memberId);
                jdbc.update("DELETE FROM member WHERE member_id = ?", memberId);
            }
        });
    }

    private record Fixture(Long memberId, Long latestRecordId) {
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClockConfiguration {
        @Bean
        @Primary
        Clock settlementIntegrationClock() {
            return Clock.fixed(Instant.parse("2027-03-31T15:00:00Z"), ZoneId.of("Asia/Seoul"));
        }
    }
}
