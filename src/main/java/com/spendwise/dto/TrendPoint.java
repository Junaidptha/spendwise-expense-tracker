package com.spendwise.dto;

import java.math.BigDecimal;

/** One bar group of the income-vs-expense chart. */
public record TrendPoint(String month, BigDecimal income, BigDecimal expense) {
}
