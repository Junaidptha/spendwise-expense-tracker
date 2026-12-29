package com.spendwise.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record BudgetRequest(
        @NotNull(message = "Category is required")
        Long categoryId,

        // yyyy-MM, month 01..12, for example 2026-12
        @NotNull(message = "Month is required (yyyy-MM)")
        @Pattern(regexp = "^\\d{4}-(0[1-9]|1[0-2])$", message = "Month must look like 2026-12")
        String month,

        @NotNull(message = "Limit is required")
        @Positive(message = "Limit must be greater than 0")
        @Digits(integer = 10, fraction = 2, message = "Limit can have at most 10 digits and 2 decimals")
        BigDecimal amountLimit) {
}
