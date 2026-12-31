package com.umc.moneyif.domain.judgment.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.service.SavingsPeriodCalculator;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

class SavingsTransferSchedulerTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 12);
    private static final LocalDate END = LocalDate.of(2027, 2, 12);

    private final SavingsTransferScheduler scheduler =
            new SavingsTransferScheduler(new SavingsPeriodCalculator());

    @Test
    @DisplayName("이번 기간은 남은 저축이, 다음 기간부터는 목표 전액이 빠진다")
    void schedulesRemainingThenFullAmount() {
        List<SavingsTransfer> transfers = scheduler.schedule(
                plan(15), period("2026-11-15", 300_000, false), 180_000, TODAY, END);

        assertEquals(List.of(transfer("2026-11-15", 120_000), transfer("2026-12-15", 300_000),
                transfer("2027-01-15", 300_000)), transfers);
    }

    @Test
    @DisplayName("이번 기간의 남은 저축은 설정 금액이 아니라 그 기간의 목표로 구한다")
    void usesPeriodTargetForCurrentPeriod() {
        List<SavingsTransfer> transfers = scheduler.schedule(
                plan(15), period("2026-11-15", 200_000, false), 50_000, TODAY,
                LocalDate.of(2026, 12, 15));

        assertEquals(List.of(transfer("2026-11-15", 150_000), transfer("2026-12-15", 300_000)),
                transfers);
    }

    @Test
    @DisplayName("목표를 채웠거나 넘겼으면 이번 저축일에는 빠지지 않는다")
    void skipsCurrentPeriodWhenTargetReached() {
        List<SavingsTransfer> expected =
                List.of(transfer("2026-12-15", 300_000), transfer("2027-01-15", 300_000));

        for (long saved : new long[] {300_000, 350_000}) {
            assertEquals(expected, scheduler.schedule(
                    plan(15), period("2026-11-15", 300_000, false), saved, TODAY, END));
        }
    }

    @Test
    @DisplayName("오늘이 저축일이면 남은 저축을 빼지 않고 다음 저축일부터 뺀다")
    void skipsTransferOnSavingDate() {
        List<SavingsTransfer> transfers = scheduler.schedule(plan(12),
                period("2026-11-12", 300_000, false), 100_000, TODAY, LocalDate.of(2026, 12, 12));

        assertEquals(List.of(transfer("2026-12-12", 300_000)), transfers);
    }

    @Test
    @DisplayName("쉬는 기간에는 빠지지 않고 다음 기간부터 빠진다")
    void skipsRestPeriod() {
        List<SavingsTransfer> transfers = scheduler.schedule(plan(15),
                period("2026-11-15", 300_000, true), 0, TODAY, LocalDate.of(2026, 12, 15));

        assertEquals(List.of(transfer("2026-12-15", 300_000)), transfers);
    }

    @Test
    @DisplayName("다음 기간 쉬기를 예약했으면 다음 기간만 건너뛴다")
    void skipsReservedRestPeriodOnly() {
        SavingsPlan plan = plan(15);
        ReflectionTestUtils.setField(plan, "nextRest", true);

        List<SavingsTransfer> transfers = scheduler.schedule(
                plan, period("2026-11-15", 300_000, false), 0, TODAY, END);

        assertEquals(List.of(transfer("2026-11-15", 300_000), transfer("2027-01-15", 300_000)),
                transfers);
    }

    @Test
    @DisplayName("오늘이 속한 기간이 없으면 다음 저축일에 목표 전액이 빠진다")
    void usesFullAmountWithoutCurrentPeriod() {
        List<SavingsTransfer> transfers = scheduler.schedule(
                plan(15), null, 0, TODAY, LocalDate.of(2026, 12, 15));

        assertEquals(List.of(transfer("2026-11-15", 300_000), transfer("2026-12-15", 300_000)),
                transfers);
    }

    @Test
    @DisplayName("오늘이 속한 기간이 없어도 오늘이 저축일이면 오늘은 빼지 않는다")
    void skipsTodayWithoutCurrentPeriod() {
        List<SavingsTransfer> transfers = scheduler.schedule(
                plan(12), null, 0, TODAY, LocalDate.of(2026, 12, 12));

        assertEquals(List.of(transfer("2026-12-12", 300_000)), transfers);
    }

    @Test
    @DisplayName("31일 저축은 짧은 달에는 말일에, 긴 달에는 다시 31일에 빠진다")
    void movesMissingDayToMonthEnd() {
        List<SavingsTransfer> transfers = scheduler.schedule(plan(31),
                period("2027-01-31", 300_000, false), 0,
                LocalDate.of(2027, 1, 30), LocalDate.of(2027, 3, 31));

        assertEquals(List.of(transfer("2027-01-31", 300_000), transfer("2027-02-28", 300_000),
                transfer("2027-03-31", 300_000)), transfers);
    }

    @ParameterizedTest
    @CsvSource({"2027-01-10, 25, 2027-02-25", "2027-01-25, 10, 2027-02-10"})
    @DisplayName("저축일을 바꾸면 이번 마감은 그대로 두고 다음 달의 새 저축일에 빠진다")
    void appliesChangedSavingDayFromNextMonth(String periodEnd, int newDay, String nextSaving) {
        List<SavingsTransfer> transfers = scheduler.schedule(plan(newDay),
                period(periodEnd, 300_000, false), 0,
                LocalDate.of(2027, 1, 5), LocalDate.of(2027, 2, 28));

        assertEquals(List.of(transfer(periodEnd, 300_000), transfer(nextSaving, 300_000)),
                transfers);
    }

    @Test
    @DisplayName("저축일을 고르지 않았으면 말일마다 빠진다")
    void usesMonthEnd() {
        SavingsPlan plan = SavingsPlan.builder().monthlyAmount(300_000L).monthEnd(true).build();

        List<SavingsTransfer> transfers = scheduler.schedule(plan,
                period("2026-11-30", 300_000, false), 0, TODAY, LocalDate.of(2026, 12, 31));

        assertEquals(List.of(transfer("2026-11-30", 300_000), transfer("2026-12-31", 300_000)),
                transfers);
    }

    @Test
    @DisplayName("저축 목표가 없으면 빠질 저축이 없다")
    void returnsNothingWithoutPlan() {
        assertEquals(List.of(), scheduler.schedule(null, null, 0, TODAY, END));
    }

    private SavingsPlan plan(int savingDay) {
        return SavingsPlan.builder().monthlyAmount(300_000L).savingDay(savingDay).build();
    }

    private SavingsPeriod period(String endDate, long target, boolean rest) {
        return SavingsPeriod.builder().baseAmount(300_000L).targetAmount(target).rest(rest)
                .periodEndDate(LocalDate.parse(endDate)).build();
    }

    private SavingsTransfer transfer(String date, long amount) {
        return new SavingsTransfer(LocalDate.parse(date), amount);
    }
}
