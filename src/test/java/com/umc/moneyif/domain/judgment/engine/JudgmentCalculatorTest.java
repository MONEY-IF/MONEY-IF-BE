package com.umc.moneyif.domain.judgment.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.BalanceSource;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.PurchaseDailyBalance;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.Trough;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class JudgmentCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 12);
    private static final BalanceSource SOURCE = new BalanceSource(1_000, TODAY);

    private final JudgmentCalculator calculator = new JudgmentCalculator();

    @ParameterizedTest
    @DisplayName("금액이 한도와 같으면 그 한도 안이고 1원 넘으면 다음 상태다")
    @CsvSource({
            "200, SAFE, 0", "201, SAVING_BREACH, 1",
            "400, SAVING_BREACH, 200", "401, FLOOR_BREACH, 201",
            "500, FLOOR_BREACH, 300", "501, INSUFFICIENT, 301"})
    void judgesAtLimits(long amount, JudgmentStatus status, long adjustment) {
        JudgmentResult result = judge(List.of(day(0, 1_000, 1_000), day(1, 500, 300)),
                100, amount, TODAY);

        assertEquals(200, result.limitC1());
        assertEquals(400, result.limitC2());
        assertEquals(500, result.limitC3());
        assertEquals(status, result.status());
        assertEquals(adjustment, result.requiredAdjustment());
        if (status == JudgmentStatus.SAFE) {
            assertEquals(0L, result.detail().margin());
        } else {
            assertNull(result.detail().margin());
        }
    }

    @Test
    @DisplayName("구매일 전의 낮은 잔액은 한도에 넣지 않고 그래프에서도 줄이지 않는다")
    void ignoresDaysBeforePurchase() {
        JudgmentResult result = judge(
                List.of(day(0, 10, 10), day(1, 900, 800), day(2, 700, 600)), 0, 50,
                TODAY.plusDays(1));

        assertEquals(600, result.limitC1());
        assertEquals(700, result.limitC2());
        assertEquals(new Trough(TODAY.plusDays(2), 600, 550), result.detail().trough());
        assertEquals(List.of(
                new PurchaseDailyBalance(TODAY, 10, 10),
                new PurchaseDailyBalance(TODAY.plusDays(1), 800, 750),
                new PurchaseDailyBalance(TODAY.plusDays(2), 600, 550)),
                result.detail().dailyBalances());
    }

    @Test
    @DisplayName("저축을 지킬 때와 멈출 때의 가장 낮은 날이 다르면 각각의 최저 잔액을 쓴다")
    void usesSeparateLowestDays() {
        JudgmentResult result = judge(List.of(day(0, 300, 300), day(1, 400, 100)), 0, 1, TODAY);

        assertEquals(100, result.limitC1());
        assertEquals(300, result.limitC2());
        assertEquals(TODAY.plusDays(1), result.detail().trough().date());
    }

    @Test
    @DisplayName("저축이 없으면 저축 침범 없이 안전에서 마지노선 침범으로 넘어간다")
    void hasNoSavingBreachWithoutSaving() {
        List<DailyBalance> balances = List.of(day(0, 1_000, 1_000), day(1, 500, 500));

        assertEquals(JudgmentStatus.SAFE, judge(balances, 100, 400, TODAY).status());
        assertEquals(JudgmentStatus.FLOOR_BREACH, judge(balances, 100, 401, TODAY).status());
    }

    @Test
    @DisplayName("한도가 음수여도 그대로 돌려준다")
    void keepsNegativeLimits() {
        JudgmentResult result = judge(List.of(day(0, 50, 50), day(1, -20, -70)), 100, 30, TODAY);

        assertEquals(-170, result.limitC1());
        assertEquals(-120, result.limitC2());
        assertEquals(-20, result.limitC3());
        assertEquals(JudgmentStatus.INSUFFICIENT, result.status());
        assertEquals(200, result.requiredAdjustment());
    }

    @Test
    @DisplayName("가장 낮은 잔액이 여러 번이면 가장 이른 날을 돌려준다")
    void picksEarliestLowestDay() {
        JudgmentResult result = judge(
                List.of(day(0, 900, 900), day(1, 500, 500), day(2, 500, 500)), 0, 1, TODAY);

        assertEquals(TODAY.plusDays(1), result.detail().trough().date());
    }

    @Test
    @DisplayName("날짜별 잔액에 구매일이 없거나 금액이 long 범위를 넘으면 예외를 던진다")
    void rejectsUncomputableInput() {
        List<DailyBalance> balances = List.of(day(0, -10, -10));

        assertThrows(IllegalArgumentException.class,
                () -> judge(balances, 0, 1, TODAY.plusDays(1)));
        assertThrows(ArithmeticException.class,
                () -> judge(balances, 0, Long.MAX_VALUE, TODAY));
    }

    private JudgmentResult judge(List<DailyBalance> balances, long floorAmount, long amount,
            LocalDate purchaseDate) {
        return calculator.calculate(balances, SOURCE, floorAmount, amount, purchaseDate);
    }

    private DailyBalance day(int offset, long stoppingSaving, long keepingSaving) {
        return new DailyBalance(TODAY.plusDays(offset), stoppingSaving, keepingSaving);
    }
}
