package com.umc.moneyif.domain.savings.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SavingsPeriodCalculatorTest {

    private final SavingsPeriodCalculator calculator = new SavingsPeriodCalculator();

    @ParameterizedTest
    @CsvSource({
            "2026-12-28, 25, false, 2026-12-26, 2027-01-25",
            "2026-12-24, 25, false, 2026-11-26, 2026-12-25",
            "2026-12-25, 25, false, 2026-11-26, 2026-12-25",
            "2027-02-28, 31, false, 2027-02-01, 2027-02-28",
            "2027-03-01, 31, false, 2027-03-01, 2027-03-31",
            "2028-02-29, 29, false, 2028-01-30, 2028-02-29",
            "2027-02-28, 29, false, 2027-01-30, 2027-02-28",
            "2026-12-28, , true, 2026-12-01, 2026-12-31",
            "2027-02-28, , true, 2027-02-01, 2027-02-28",
            "2027-01-01, 1, false, 2026-12-02, 2027-01-01"
    })
    void calculatesFirstPeriod(LocalDate today, Integer savingDay, boolean monthEnd,
            LocalDate expectedStart, LocalDate expectedEnd) {
        var result = calculator.calculateFirstPeriod(today, savingDay, monthEnd);

        assertEquals(expectedStart, result.startDate());
        assertEquals(expectedEnd, result.endDate());
    }
}
