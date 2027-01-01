package com.umc.moneyif.domain.savings.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.reward.entity.RewardGrant;
import com.umc.moneyif.domain.reward.entity.RewardType;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class SavingsRecordSchemaIntegrationTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    private Member member;
    private SavingsPeriod period;

    @BeforeEach
    void setUp() {
        member = Member.createLocal(UUID.randomUUID() + "@example.com", "test-hash", "schema");
        entityManager.persist(member);
        LocalDate today = LocalDate.now(clock);
        period = SavingsPeriod.builder()
                .member(member)
                .baseAmount(300000L)
                .targetAmount(300000L)
                .rest(false)
                .periodStartDate(today.withDayOfMonth(1))
                .periodEndDate(today.withDayOfMonth(today.lengthOfMonth()))
                .build();
        entityManager.persist(period);
        entityManager.flush();
    }

    @Test
    void persistsRecordAndAuditTimes() {
        SavingsRecord record = newRecord();
        entityManager.persist(record);
        entityManager.flush();
        Long recordId = record.getSavingsRecordId();
        entityManager.clear();

        SavingsRecord saved = entityManager.find(SavingsRecord.class, recordId);
        assertEquals(period.getSavingsPeriodId(), saved.getSavingsPeriod().getSavingsPeriodId());
        assertEquals(100000L, saved.getAmount());
        assertEquals(LocalDate.now(clock), saved.getSavedOn());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());
    }

    @Test
    void rejectsDuplicateMilestoneInSamePeriod() {
        insertReward(period.getSavingsPeriodId(), 25, RewardType.SAVINGS_MILESTONE);

        assertThrows(DataIntegrityViolationException.class,
                () -> insertReward(period.getSavingsPeriodId(), 25, RewardType.SAVINGS_MILESTONE));
    }

    @Test
    void allowsDifferentMilestonesAndNullKeysForGuideReward() {
        insertReward(period.getSavingsPeriodId(), 25, RewardType.SAVINGS_MILESTONE);
        insertReward(period.getSavingsPeriodId(), 50, RewardType.SAVINGS_MILESTONE);
        insertReward(null, null, RewardType.GUIDE_COMPLETION);

        assertEquals(3, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM reward_grant WHERE member_id = ?",
                Integer.class, member.getMemberId()));
    }

    @Test
    void deletingRecordPreservesMilestoneGrant() {
        SavingsRecord record = newRecord();
        entityManager.persist(record);
        RewardGrant grant = RewardGrant.builder()
                .member(member)
                .rewardType(RewardType.SAVINGS_MILESTONE)
                .savingsPeriod(period)
                .milestonePercent(25)
                .acornAmount(20L)
                .grantedAt(LocalDateTime.now(clock))
                .build();
        entityManager.persist(grant);
        entityManager.flush();
        Long grantId = grant.getRewardGrantId();

        entityManager.remove(record);
        entityManager.flush();
        entityManager.clear();

        RewardGrant saved = entityManager.find(RewardGrant.class, grantId);
        assertNotNull(saved);
        assertEquals(25, saved.getMilestonePercent());
        assertEquals(20L, saved.getAcornAmount());
    }

    private SavingsRecord newRecord() {
        return SavingsRecord.builder()
                .savingsPeriod(period)
                .amount(100000L)
                .savedOn(LocalDate.now(clock))
                .sourceType(SavingsRecordSourceType.MANUAL)
                .build();
    }

    private void insertReward(Long periodId, Integer milestone, RewardType type) {
        LocalDateTime now = LocalDateTime.now(clock);
        jdbcTemplate.update("""
                INSERT INTO reward_grant
                    (member_id, reward_type, acorn_amount, granted_at,
                     savings_period_id, milestone_percent)
                VALUES (?, ?, ?, ?, ?, ?)
                """, member.getMemberId(), type.name(), 20L, now, periodId, milestone);
    }
}
