package com.spendwise.dto;

import java.math.BigDecimal;

/** Raw result row of the "group by category" query (category name + total). */
public record CategorySpend(String category, BigDecimal total) {
}
