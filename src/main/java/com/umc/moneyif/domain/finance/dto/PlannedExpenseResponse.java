package com.umc.moneyif.domain.finance.dto;

import com.umc.moneyif.domain.finance.entity.PlannedExpense;
import java.time.LocalDate;

public record PlannedExpenseResponse(Long id, String name, Long amount, LocalDate plannedDate) {

    public static PlannedExpenseResponse from(PlannedExpense expense) {
        return new PlannedExpenseResponse(expense.getPlannedExpenseId(), expense.getName(),
                expense.getAmount(), expense.getPlannedDate());
    }
}
