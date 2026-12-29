package com.spendwise.dto;

import com.spendwise.entity.Budget;
import java.math.BigDecimal;

public record BudgetResponse(Long id, Long categoryId, String categoryName, String month, BigDecimal amountLimit) {

    public static BudgetResponse from(Budget b) {
        return new BudgetResponse(b.getId(), b.getCategory().getId(), b.getCategory().getName(),
                b.getMonth(), b.getAmountLimit());
    }
}
