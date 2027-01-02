package com.umc.moneyif.domain.judgment.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.umc.moneyif.domain.finance.entity.FixedExpense;
import com.umc.moneyif.domain.finance.entity.Income;
import com.umc.moneyif.domain.finance.entity.PlannedExpense;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DailyBalanceCalculatorTest {

    private static final LocalDate TODAY = LocalDate.of(2027, 1, 10);

    private final DailyBalanceCalculator calculator = new DailyBalanceCalculator();

    @Test
    @DisplayName("오늘 일정은 잔액에 반영된 것으로 보고 내일부터 더하고 뺀다")
    void startsFromTomorrow() {
        List<DailyBalance> result = calculator.calculate(TODAY, TODAY.plusDays(2), 100_000, 1_000,
                List.of(income(50_000L, 10), income(30_000L, 11)),
                List.of(fixedExpense(20_000, 10), fixedExpense(5_000, 12)),
                List.of(plannedExpense(7_000, TODAY), plannedExpense(3_000, TODAY.plusDays(1))),
                List.of());

        assertEquals(List.of(
                new DailyBalance(TODAY, 100_000, 100_000),
                new DailyBalance(TODAY.plusDays(1), 126_000, 126_000),
                new DailyBalance(TODAY.plusDays(2), 120_000, 120_000)), result);
    }

    @Test
    @DisplayName("저축은 계획대로 할 때의 잔액에서만 빠지고 그 뒤로도 빠진 채 이어진다")
    void subtractsTransfersOnlyWhenKeepingSaving() {
        List<DailyBalance> result = calculator.calculate(TODAY, TODAY.plusDays(3), 10_000, 0,
                List.of(), List.of(), List.of(),
                List.of(new SavingsTransfer(TODAY.plusDays(1), 4_000),
                        new SavingsTransfer(TODAY.plusDays(3), 8_000)));

        assertEquals(List.of(10_000L, 10_000L, 10_000L, 10_000L),
                result.stream().map(DailyBalance::stoppingSaving).toList());
        assertEquals(List.of(10_000L, 6_000L, 6_000L, -2_000L),
                result.stream().map(DailyBalance::keepingSaving).toList());
    }

    @Test
    @DisplayName("31일 수입과 고정지출은 짧은 달에는 말일에 한 번만 반영된다")
    void movesMissingDayToMonthEnd() {
        List<DailyBalance> result = calculator.calculate(LocalDate.of(2027, 2, 26),
                LocalDate.of(2027, 3, 31), 0, 0,
                List.of(income(100L, 31)), List.of(fixedExpense(10, 30)), List.of(), List.of());

        assertEquals(0, balanceOn(result, "2027-02-27"));
        assertEquals(90, balanceOn(result, "2027-02-28"));
        assertEquals(90, balanceOn(result, "2027-03-29"));
        assertEquals(80, balanceOn(result, "2027-03-30"));
        assertEquals(180, balanceOn(result, "2027-03-31"));
    }

    @Test
    @DisplayName("윤년 2월에는 29일에 들어온다")
    void usesLeapDay() {
        List<DailyBalance> result = calculator.calculate(LocalDate.of(2028, 2, 27),
                LocalDate.of(2028, 2, 29), 0, 0,
                List.of(income(100L, 31)), List.of(), List.of(), List.of());

        assertEquals(0, balanceOn(result, "2028-02-28"));
        assertEquals(100, balanceOn(result, "2028-02-29"));
    }

    @Test
    @DisplayName("금액이 없는 수입은 제외한다")
    void ignoresIncomeWithoutAmount() {
        List<DailyBalance> result = calculator.calculate(TODAY, TODAY.plusDays(1), 1_000, 0,
                List.of(income(null, 11)), List.of(), List.of(), List.of());

        assertEquals(1_000, result.get(1).stoppingSaving());
    }

    @Test
    @DisplayName("합계가 long 범위를 넘으면 잘못된 잔액 대신 예외를 던진다")
    void rejectsOverflow() {
        assertThrows(ArithmeticException.class, () -> calculator.calculate(
                TODAY, TODAY.plusDays(1), Long.MAX_VALUE, 0,
                List.of(income(1L, 11)), List.of(), List.of(), List.of()));
    }

    private long balanceOn(List<DailyBalance> balances, String date) {
        return balances.stream().filter(b -> b.date().equals(LocalDate.parse(date)))
                .findFirst().orElseThrow().stoppingSaving();
    }

    private Income income(Long amount, int day) {
        return Income.builder().amount(amount).dayOfMonth(day).build();
    }

    private FixedExpense fixedExpense(long amount, int day) {
        return FixedExpense.builder().amount(amount).dayOfMonth(day).build();
    }

    private PlannedExpense plannedExpense(long amount, LocalDate date) {
        return PlannedExpense.builder().amount(amount).plannedDate(date).build();
    }
}
