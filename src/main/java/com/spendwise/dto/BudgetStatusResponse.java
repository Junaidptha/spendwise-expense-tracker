package com.spendwise.dto;

import com.spendwise.entity.BudgetStatus;
import java.math.BigDecimal;

/** One budget with its progress: limit, spent, remaining (negative when over budget), % used and status. */
public record BudgetStatusResponse(
        Long budgetId,
        Long categoryId,
        String categoryName,
        String month,
        BigDecimal amountLimit,
        BigDecimal spent,
        BigDecimal remaining,
        BigDecimal percentUsed,
        BudgetStatus status) {
}
