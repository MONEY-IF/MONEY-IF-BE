package com.umc.moneyif.domain.finance.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.umc.moneyif.domain.finance.entity.FixedExpense;
import com.umc.moneyif.domain.finance.entity.Income;
import com.umc.moneyif.domain.finance.entity.PlannedExpense;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public record FinanceResponse(
    FinanceProfileResponse profile,
    @Schema(description = "잔액과 하루 생활비가 모두 있어 판정할 수 있으면 true")
    boolean readyToJudge,
    @Schema(description = "아직 없는 필수값. balance, dailyLivingCost 중 해당하는 것")
    List<String> missingFields,
    List<IncomeItem> incomes,
    List<FixedExpenseItem> fixedExpenses,
    @Schema(description = "오늘 이후 예정지출. 날짜가 빠른 순서")
    List<PlannedExpenseItem> plannedExpenses,
    @Schema(description = "저축 목표가 없으면 null")
    SavingPlanItem savingPlan
) {

    public static FinanceResponse of(FinanceProfileResponse profile, List<Income> incomes,
            List<FixedExpense> fixedExpenses, List<PlannedExpense> plannedExpenses,
            SavingPlanItem savingPlan) {
        List<String> missingFields = new ArrayList<>();
        if (profile.balance() == null) {
            missingFields.add("balance");
        }
        if (profile.dailyLivingCost() == null) {
            missingFields.add("dailyLivingCost");
        }
        return new FinanceResponse(profile, missingFields.isEmpty(), missingFields,
                incomes.stream().map(IncomeItem::from).toList(),
                fixedExpenses.stream().map(FixedExpenseItem::from).toList(),
                plannedExpenses.stream().map(PlannedExpenseItem::from).toList(),
                savingPlan);
    }

    public record IncomeItem(
        Long id,
        String name,
        @Schema(description = "금액(원). 온보딩에서 날짜만 받았으면 null")
        Long amount,
        Integer dayOfMonth,
        @Schema(description = "온보딩에서 고른 대표 수입일인지")
        @JsonProperty("isPrimary")
        boolean primary
    ) {

        static IncomeItem from(Income income) {
            return new IncomeItem(income.getIncomeId(), income.getName(), income.getAmount(),
                    income.getDayOfMonth(), income.isPrimary());
        }
    }

    public record FixedExpenseItem(Long id, String name, Long amount, Integer dayOfMonth) {

        static FixedExpenseItem from(FixedExpense expense) {
            return new FixedExpenseItem(expense.getFixedExpenseId(), expense.getName(),
                    expense.getAmount(), expense.getDayOfMonth());
        }
    }

    public record PlannedExpenseItem(Long id, String name, Long amount, LocalDate plannedDate) {

        static PlannedExpenseItem from(PlannedExpense expense) {
            return new PlannedExpenseItem(expense.getPlannedExpenseId(), expense.getName(),
                    expense.getAmount(), expense.getPlannedDate());
        }
    }

    public record SavingPlanItem(
        @Schema(description = "모으는 목적. 입력하지 않았으면 null")
        String name,
        @Schema(description = "월 저축 목표(원)")
        Long monthlyAmount,
        @Schema(description = "매월 저축일. 말일이면 null")
        Integer dayOfMonth,
        @Schema(description = "이번 기간의 저축일(마감일). 오늘이면 저축일 당일")
        LocalDate savingDate,
        @Schema(description = "이번 기간에 남은 저축(원). 목표를 채웠거나 쉬는 기간이면 0")
        Long remainingAmount
    ) {
    }
}
