package com.umc.moneyif.domain.savings.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SavingsSettlementPendingResponseTest {

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void serializesPendingPeriodWithoutIndividualRecords() {
        var period = new SavingsSettlementPendingResponse.Period(
                1L, LocalDate.of(2026, 12, 26), LocalDate.of(2027, 1, 25),
                300000L, 250000L, new BigDecimal("83"));

        JsonNode json = mapper.readTree(mapper.writeValueAsString(
                new SavingsSettlementPendingResponse(period)));

        assertFalse(json.has("hasPendingSettlement"));
        assertEquals(1, json.size());
        assertFalse(json.has("pendingCount"));
        JsonNode actualPeriod = json.get("period");
        assertEquals(1L, actualPeriod.get("periodId").asLong());
        assertEquals("2026-12-26", actualPeriod.get("periodStartDate").asText());
        assertEquals("2027-01-25", actualPeriod.get("periodEndDate").asText());
        assertEquals(300000L, actualPeriod.get("targetAmount").asLong());
        assertEquals(250000L, actualPeriod.get("savedAmount").asLong());
        assertEquals(0, new BigDecimal("83").compareTo(
                actualPeriod.get("achievementRate").decimalValue()));
        assertFalse(actualPeriod.has("isFirstSettlement"));
        assertFalse(actualPeriod.has("firstSettlement"));
        assertFalse(actualPeriod.has("records"));
        assertEquals(6, actualPeriod.size());
    }

    @Test
    void serializesNoPendingSettlementWithExplicitNullPeriod() {
        JsonNode json = mapper.readTree(mapper.writeValueAsString(
                SavingsSettlementPendingResponse.empty()));

        assertFalse(json.has("hasPendingSettlement"));
        assertEquals(1, json.size());
        assertFalse(json.has("pendingCount"));
        assertTrue(json.has("period"));
        assertTrue(json.get("period").isNull());
    }

    @Test
    void retainsZeroSavingsAndAchievementRate() {
        var period = new SavingsSettlementPendingResponse.Period(
                2L, LocalDate.of(2027, 1, 26), LocalDate.of(2027, 2, 25),
                300000L, 0L, new BigDecimal("0"));

        JsonNode json = mapper.readTree(mapper.writeValueAsString(
                new SavingsSettlementPendingResponse(period))).get("period");

        assertEquals(0L, json.get("savedAmount").asLong());
        assertEquals(0, BigDecimal.ZERO.compareTo(json.get("achievementRate").decimalValue()));
    }
}
