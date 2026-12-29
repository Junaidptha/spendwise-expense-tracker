package com.spendwise.dto;

import java.math.BigDecimal;

/** Totals of one month. savings = income - expense (can be negative). */
public record SummaryResponse(String month, BigDecimal totalIncome, BigDecimal totalExpense, BigDecimal savings) {
}
