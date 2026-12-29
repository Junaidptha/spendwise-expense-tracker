package com.spendwise.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The 80% / 100% boundaries are the most important rule of the budget feature, so test them closely. */
class BudgetStatusTest {

    @ParameterizedTest(name = "spent {0} of limit {1} -> {2}")
    @CsvSource({
            "0.00,      100.00, OK",
            "50.00,     100.00, OK",
            "79.99,     100.00, OK",        // just below 80%
            "80.00,     100.00, WARNING",   // exactly 80%
            "80.01,     100.00, WARNING",
            "99.99,     100.00, WARNING",
            "100.00,    100.00, WARNING",   // exactly 100% is still WARNING (not above the limit)
            "100.01,    100.00, EXCEEDED",  // one paisa above the limit
            "250.00,    100.00, EXCEEDED",
            "26.66,     33.33,  OK",        // 80% of 33.33 is 26.664
            "26.67,     33.33,  WARNING",
            "0.00,      0.01,   OK",
            "8000000.00, 10000000.00, WARNING"
    })
    void statusFollowsTheRules(String spent, String limit, BudgetStatus expected) {
        assertThat(BudgetStatus.of(new BigDecimal(spent), new BigDecimal(limit))).isEqualTo(expected);
    }
}
