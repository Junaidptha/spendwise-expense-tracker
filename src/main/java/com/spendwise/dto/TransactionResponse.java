package com.spendwise.dto;

import com.spendwise.entity.Transaction;
import com.spendwise.entity.TransactionType;
import java.math.BigDecimal;
import java.time.LocalDate;

public record TransactionResponse(
        Long id,
        BigDecimal amount,
        TransactionType type,
        Long categoryId,
        String categoryName,
        LocalDate date,
        String note) {

    public static TransactionResponse from(Transaction t) {
        return new TransactionResponse(t.getId(), t.getAmount(), t.getType(),
                t.getCategory().getId(), t.getCategory().getName(), t.getDate(), t.getNote());
    }
}
