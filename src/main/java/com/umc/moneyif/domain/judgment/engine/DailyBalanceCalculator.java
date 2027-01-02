package com.umc.moneyif.domain.judgment.engine;

import com.umc.moneyif.domain.finance.entity.FixedExpense;
import com.umc.moneyif.domain.finance.entity.Income;
import com.umc.moneyif.domain.finance.entity.PlannedExpense;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** 오늘 잔액에서 시작해 날짜별 하루 마감 잔액을 계산한다. */
@Component
public class DailyBalanceCalculator {

    /**
     * 오늘의 수입과 지출은 잔액에 이미 반영됐다고 보고 내일부터 더하고 뺀다.
     * 합계가 long 범위를 넘으면 잘못된 값을 돌려주지 않고 ArithmeticException을 던진다.
     *
     * @return 오늘부터 분석 종료일까지의 잔액. 날짜순
     */
    public List<DailyBalance> calculate(LocalDate today, LocalDate endDate,
            long balance, long dailyLivingCost, List<Income> incomes,
            List<FixedExpense> fixedExpenses, List<PlannedExpense> plannedExpenses,
            List<SavingsTransfer> transfers) {
        List<DailyBalance> dailyBalances = new ArrayList<>();
        dailyBalances.add(new DailyBalance(today, balance, balance));

        long stoppingSaving = balance;
        long totalTransferred = 0;
        for (LocalDate date = today.plusDays(1); !date.isAfter(endDate); date = date.plusDays(1)) {
            stoppingSaving = Math.subtractExact(stoppingSaving, dailyLivingCost);
            for (Income income : incomes) {
                // 온보딩에서 날짜만 받은 수입은 금액이 없어 계산에서 제외한다.
                if (income.getAmount() != null && occursOn(income.getDayOfMonth(), date)) {
                    stoppingSaving = Math.addExact(stoppingSaving, income.getAmount());
                }
            }
            for (FixedExpense expense : fixedExpenses) {
                if (occursOn(expense.getDayOfMonth(), date)) {
                    stoppingSaving = Math.subtractExact(stoppingSaving, expense.getAmount());
                }
            }
            for (PlannedExpense expense : plannedExpenses) {
                if (expense.getPlannedDate().equals(date)) {
                    stoppingSaving = Math.subtractExact(stoppingSaving, expense.getAmount());
                }
            }
            for (SavingsTransfer transfer : transfers) {
                if (transfer.savingDate().equals(date)) {
                    totalTransferred = Math.addExact(totalTransferred, transfer.amount());
                }
            }
            dailyBalances.add(new DailyBalance(date, stoppingSaving,
                    Math.subtractExact(stoppingSaving, totalTransferred)));
        }
        return dailyBalances;
    }

    // 29~31일처럼 그 달에 없는 날은 말일로 당긴다.
    private boolean occursOn(int dayOfMonth, LocalDate date) {
        return date.getDayOfMonth() == Math.min(dayOfMonth, date.lengthOfMonth());
    }
}
