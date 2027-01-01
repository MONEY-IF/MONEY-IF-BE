package com.umc.moneyif.domain.savings.service;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.moneyif.domain.auth.jwt.JwtProvider;
import com.umc.moneyif.domain.guide.entity.GuideProgress;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.moa.entity.Moa;
import com.umc.moneyif.domain.moa.entity.MoaStatus;
import com.umc.moneyif.domain.savings.dto.SavingsRecordRequest;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(SavingsSettlementPreparationIntegrationTest.FixedClockConfiguration.class)
class SavingsSettlementPreparationIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JwtProvider jwtProvider;
    @Autowired
    private SavingsSettlementService preparationService;
    @Autowired
    private SavingsRecordService recordService;
    @Autowired
    private SavingsSettlementExecutionService executionService;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void preparesMissingPeriodsThenAllowsPreviousPeriodRecordingBeforeBatchSettlement() throws Exception {
        Long memberId = fixture(LocalDate.of(2027, 2, 28), false);

        mvc.perform(post("/api/savings/settlements/pending")
                        .header(HttpHeaders.AUTHORIZATION, token(memberId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasPendingSettlement").doesNotExist())
                .andExpect(jsonPath("$.data.period.periodStartDate").value("2027-04-01"))
                .andExpect(jsonPath("$.data.period.periodEndDate").value("2027-04-30"))
                .andExpect(jsonPath("$.data.period.savedAmount").value(0));
        assertEquals(4, count("savings_period", memberId));
        assertNoSettlementOrRecordsOrRewards(memberId);
        assertEquals(0, BigDecimal.ZERO.compareTo(jdbc.queryForObject(
                "SELECT total_experience FROM moa WHERE member_id = ?", BigDecimal.class, memberId)));
        assertEquals("HEALTHY", jdbc.queryForObject(
                "SELECT status FROM moa WHERE member_id = ?", String.class, memberId));
        assertEquals(0L, jdbc.queryForObject(
                "SELECT acorn_balance FROM moa WHERE member_id = ?", Long.class, memberId));

        var request = new SavingsRecordRequest(100L, LocalDate.of(2027, 4, 30));
        assertEquals(80, recordService.preview(memberId, request).expectedRewardAcorn());
        var created = recordService.create(memberId, request);
        assertEquals(100L, created.savedAmount());
        assertEquals(100L, preparationService.pending(memberId).period().savedAmount());
        assertEquals(4, count("savings_period", memberId));

        var result = executionService.settleAll(memberId);
        assertEquals(3, result.settledCount());
        assertEquals(LocalDate.of(2027, 4, 30), result.periodEndDate());
        assertEquals(0, new BigDecimal("100").compareTo(result.experienceAmount()));
        assertEquals(30, result.achievementRewardAcorn());
        assertEquals(110L, result.acornBalance());
        assertNull(preparationService.pending(memberId).period());
        assertEquals(4, count("savings_period", memberId));
    }

    @Test
    void expiredRestPeriodPreparesCurrentPeriodWithoutRequiringSettlement() throws Exception {
        Long memberId = fixture(LocalDate.of(2027, 4, 30), true);

        mvc.perform(post("/api/savings/settlements/pending")
                        .header(HttpHeaders.AUTHORIZATION, token(memberId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.period").value(nullValue()));
        assertEquals(2, count("savings_period", memberId));
        assertNoSettlementOrRecordsOrRewards(memberId);

        // 정산할 기간은 없지만, 5월 기간이 준비되어 현재 날짜의 기록을 등록할 수 있다.
        assertEquals(0, executionService.settleAll(memberId).settledCount());
        var created = recordService.create(memberId,
                new SavingsRecordRequest(100L, LocalDate.of(2027, 5, 1)));
        assertEquals(100L, created.savedAmount());
        assertEquals(0, new BigDecimal("100").compareTo(created.achievementRate()));
        assertEquals(2, count("savings_period", memberId));
        assertNull(preparationService.pending(memberId).period());
    }

    @Test
    void memberWithoutSavingsPlanCanPrepareRepeatedlyWithoutCreatingData() throws Exception {
        Member member = newMember();
        Long memberId = member.getMemberId();
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/savings/settlements/pending")
                            .header(HttpHeaders.AUTHORIZATION, token(memberId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.period").value(nullValue()));
        }
        assertEquals(0, count("savings_period", memberId));
        assertNoSettlementOrRecordsOrRewards(memberId);
    }

    @Test
    void directRegistrationAfterRestPreparesCurrentPeriodWithoutPendingCall() {
        Long memberId = fixture(LocalDate.of(2027, 4, 30), true);

        var created = recordService.create(memberId,
                new SavingsRecordRequest(100L, LocalDate.of(2027, 5, 1)));

        assertEquals(2, count("savings_period", memberId));
        assertEquals(100L, created.savedAmount());
        assertEquals(80L, created.acornBalance());
        assertEquals(LocalDate.of(2027, 5, 1), jdbc.queryForObject(
                "SELECT period_start_date FROM savings_period WHERE savings_period_id = ?",
                LocalDate.class, created.periodId()));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM savings_settlement s JOIN savings_period p "
                + "ON p.savings_period_id = s.savings_period_id WHERE p.member_id = ?", Integer.class, memberId));
    }

    @Test
    void directPreviewCreatesMissingPeriodButDoesNotRecordOrPayAndKeepsStablePeriodId() {
        Long memberId = fixture(LocalDate.of(2027, 2, 28), false);
        var request = new SavingsRecordRequest(100L, LocalDate.of(2027, 5, 1));

        var preview = recordService.preview(memberId, request);
        assertEquals(LocalDate.of(2027, 5, 1), preview.periodStartDate());
        assertEquals(LocalDate.of(2027, 5, 31), preview.periodEndDate());
        assertEquals(80, preview.expectedRewardAcorn());
        assertEquals(4, count("savings_period", memberId));
        assertNoSettlementOrRecordsOrRewards(memberId);
        assertEquals(0L, jdbc.queryForObject(
                "SELECT acorn_balance FROM moa WHERE member_id = ?", Long.class, memberId));
        assertNull(jdbc.queryForObject("SELECT first_saving_completed_at FROM guide_progress WHERE member_id = ?",
                java.time.LocalDateTime.class, memberId));

        assertEquals(preview.periodId(), recordService.preview(memberId, request).periodId());
        var created = recordService.create(memberId, request);
        assertEquals(preview.periodId(), created.periodId());
        assertEquals(4, count("savings_period", memberId));
        assertEquals(80, created.milestoneRewardAcorn());
    }

    private Long fixture(LocalDate end, boolean rest) {
        Member member = newMember();
        entityManager.persist(SavingsPlan.builder().member(member).monthlyAmount(100L).monthEnd(true).build());
        entityManager.persist(SavingsPeriod.builder().member(member).baseAmount(100L)
                .targetAmount(rest ? 0L : 100L).rest(rest)
                .periodStartDate(end.withDayOfMonth(1)).periodEndDate(end).build());
        entityManager.persist(Moa.builder().member(member).totalExperience(BigDecimal.ZERO)
                .status(MoaStatus.HEALTHY).acornBalance(0L).build());
        entityManager.persist(GuideProgress.builder().member(member).build());
        entityManager.flush();
        return member.getMemberId();
    }

    private Member newMember() {
        Member member = Member.createLocal(UUID.randomUUID() + "@example.com", "test-hash", "prepare");
        entityManager.persist(member);
        entityManager.flush();
        return member;
    }

    private int count(String table, Long memberId) {
        entityManager.flush();
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE member_id = ?",
                Integer.class, memberId);
    }

    private void assertNoSettlementOrRecordsOrRewards(Long memberId) {
        entityManager.flush();
        assertEquals(0, count("reward_grant", memberId));
        assertEquals(0, count("acorn_transaction", memberId));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM savings_record r JOIN savings_period p "
                + "ON p.savings_period_id = r.savings_period_id WHERE p.member_id = ?", Integer.class, memberId));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM savings_settlement s JOIN savings_period p "
                + "ON p.savings_period_id = s.savings_period_id WHERE p.member_id = ?", Integer.class, memberId));
    }

    private String token(Long memberId) {
        return "Bearer " + jwtProvider.issueAccessToken(memberId);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClockConfiguration {
        @Bean
        @Primary
        Clock preparationIntegrationClock() {
            return Clock.fixed(Instant.parse("2027-04-30T15:00:00Z"), ZoneId.of("Asia/Seoul"));
        }
    }
}
