package com.umc.moneyif.domain.judgment.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class JudgmentResultTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    static Stream<JudgmentResult> results() {
        return Stream.of(JudgmentResultFixture.safe(), JudgmentResultFixture.savingBreach(),
                JudgmentResultFixture.floorBreach());
    }

    @ParameterizedTest
    @MethodSource("results")
    void detailSurvivesJsonRoundTrip(JudgmentResult result) {
        String json = jsonMapper.writeValueAsString(result.detail());

        assertEquals(result.detail(), jsonMapper.readValue(json, JudgmentDetail.class));
    }

    @Test
    void writesDatesAsTextAndMissingValuesAsNull() {
        JsonNode detail = jsonMapper.valueToTree(JudgmentResultFixture.savingBreach().detail());

        assertTrue(detail.get("margin").isNull());
        assertTrue(detail.get("goalImpact").isNull());
        assertEquals("2026-12-09", detail.get("trough").get("date").asString());
        assertEquals("2027-01-10", detail.get("alternatives").get("postponement")
                .get("earliestDate").asString());
    }

    @Test
    void statusNamesMatchJudgmentTable() {
        assertEquals(List.of("SAFE", "SAVING_BREACH", "FLOOR_BREACH", "INSUFFICIENT"),
                Arrays.stream(JudgmentStatus.values()).map(Enum::name).toList());
    }
}
