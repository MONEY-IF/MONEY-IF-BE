package com.umc.moneyif.global.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import jakarta.persistence.EntityManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class AuditingTimezoneIntegrationTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    @Test
    @ResourceLock("java.util.TimeZone.default")
    void savesAndUpdatesKoreanAuditTimesWhenJvmUsesUtc() {
        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            LocalDateTime beforeCreate = LocalDateTime.now(clock)
                    .truncatedTo(ChronoUnit.SECONDS);

            // Member 매핑이 완성되기 전이므로 필수 컬럼을 SQL로 준비한다.
            KeyHolder keyHolder = new GeneratedKeyHolder();
            jdbcTemplate.update(connection -> {
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO member (provider, created_at, updated_at) VALUES (?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS);
                statement.setString(1, "LOCAL");
                statement.setObject(2, beforeCreate);
                statement.setObject(3, beforeCreate);
                return statement;
            }, keyHolder);
            Long memberId = keyHolder.getKey().longValue();
            Member member = entityManager.find(Member.class, memberId);

            SavingsPlan plan = SavingsPlan.builder()
                    .member(member)
                    .monthlyAmount(300000L)
                    .savingDay(25)
                    .monthEnd(false)
                    .build();
            entityManager.persist(plan);
            entityManager.flush();
            Long planId = plan.getSavingsPlanId();
            entityManager.clear();

            // 메모리 값이 아니라 DB에서 다시 읽은 값을 확인한다.
            SavingsPlan saved = entityManager.find(SavingsPlan.class, planId);
            LocalDateTime createdAt = saved.getCreatedAt();
            assertInRange(createdAt, beforeCreate, LocalDateTime.now(clock));
            assertInRange(saved.getUpdatedAt(), beforeCreate, LocalDateTime.now(clock));

            LocalDateTime beforeUpdate = LocalDateTime.now(clock)
                    .truncatedTo(ChronoUnit.SECONDS);
            ReflectionTestUtils.setField(saved, "purposeName", "timezone test");
            entityManager.flush();
            entityManager.clear();

            SavingsPlan updated = entityManager.find(SavingsPlan.class, planId);
            assertEquals(createdAt, updated.getCreatedAt());
            assertInRange(updated.getUpdatedAt(), beforeUpdate, LocalDateTime.now(clock));

            System.out.println("JVM zone       : " + TimeZone.getDefault().getID());
            System.out.println("JVM now (UTC)  : " + LocalDateTime.now());
            System.out.println("Clock now (KST): " + LocalDateTime.now(clock));
            System.out.println("Business date  : " + LocalDate.now(clock));
            System.out.println("DB created_at  : " + updated.getCreatedAt());
            System.out.println("DB updated_at  : " + updated.getUpdatedAt());
            System.out.println("Test data is rolled back after this test.");
        } finally {
            TimeZone.setDefault(original);
        }
    }

    private void assertInRange(LocalDateTime actual, LocalDateTime before,
            LocalDateTime after) {
        assertFalse(actual.isBefore(before), "DB timestamp is earlier than Korean time: " + actual);
        assertFalse(actual.isAfter(after), "DB timestamp is later than Korean time: " + actual);
    }
}
