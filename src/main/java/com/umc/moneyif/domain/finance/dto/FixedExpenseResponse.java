package com.umc.moneyif.domain.finance.dto;

import com.umc.moneyif.domain.finance.entity.FixedExpense;

public record FixedExpenseResponse(Long id, String name, Long amount, Integer dayOfMonth) {

    public static FixedExpenseResponse from(FixedExpense expense) {
        return new FixedExpenseResponse(expense.getFixedExpenseId(), expense.getName(),
                expense.getAmount(), expense.getDayOfMonth());
    }
}
