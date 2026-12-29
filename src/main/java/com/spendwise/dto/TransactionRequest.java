package com.spendwise.dto;

import com.spendwise.entity.TransactionType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record TransactionRequest(
        @NotNull(message = "Amount is required")
        @Positive(message = "Amount must be greater than 0")
        @Digits(integer = 10, fraction = 2, message = "Amount can have at most 10 digits and 2 decimals")
        BigDecimal amount,

        @NotNull(message = "Type is required (INCOME or EXPENSE)")
        TransactionType type,

        @NotNull(message = "Category is required")
        Long categoryId,

        @NotNull(message = "Date is required (yyyy-MM-dd)")
        LocalDate date,

        @Size(max = 255, message = "Note must be at most 255 characters")
        String note) {
}
