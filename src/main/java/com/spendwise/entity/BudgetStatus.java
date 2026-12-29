package com.spendwise.entity;

import java.math.BigDecimal;

/**
 * How healthy a budget is.
 *  OK       : spent is below 80% of the limit
 *  WARNING  : spent is from 80% up to and including 100% of the limit
 *  EXCEEDED : spent is above 100% of the limit
 */
public enum BudgetStatus {
    OK,
    WARNING,
    EXCEEDED;

    private static final BigDecimal WARNING_RATIO = new BigDecimal("0.80");

    /**
     * Decides the status by comparing the exact amounts (no rounding), so
     * exactly 80% is WARNING and exactly 100% is still WARNING (not EXCEEDED).
     */
    public static BudgetStatus of(BigDecimal spent, BigDecimal limit) {
        if (spent.compareTo(limit) > 0) {
            return EXCEEDED;
        }
        if (spent.compareTo(limit.multiply(WARNING_RATIO)) >= 0) {
            return WARNING;
        }
        return OK;
    }
}
