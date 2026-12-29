package com.spendwise.dto;

import java.math.BigDecimal;

/** One slice of the pie chart: how much was spent in a category and its share of all expenses. */
public record CategoryBreakdownItem(String category, BigDecimal total, BigDecimal percentage) {
}
