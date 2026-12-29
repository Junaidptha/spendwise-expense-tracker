package com.spendwise.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.YearMonth;
import org.junit.jupiter.api.Test;

class ReportControllerTest extends AbstractApiTest {

    @Test
    void allReportEndpoints_requireLogin() throws Exception {
        mockMvc.perform(get("/api/reports/summary").param("month", "2026-12")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/reports/category-breakdown").param("month", "2026-12")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/reports/trend")).andExpect(status().isUnauthorized());
    }

    @Test
    void summary_returnsIncomeExpenseAndSavings() throws Exception {
        String token = registerAndGetToken("a@test.com");
        createTransaction(token, 3000, "INCOME", categoryId(token, "Salary"), "2026-12-01");
        createTransaction(token, 120.25, "EXPENSE", categoryId(token, "Food"), "2026-12-10");
        createTransaction(token, 79.75, "EXPENSE", categoryId(token, "Rent"), "2026-12-11");
        createTransaction(token, 999, "EXPENSE", categoryId(token, "Food"), "2026-11-30"); // other month

        mockMvc.perform(withToken(get("/api/reports/summary").param("month", "2026-12"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2026-12"))
                .andExpect(jsonPath("$.totalIncome").value(3000.0))
                .andExpect(jsonPath("$.totalExpense").value(200.0))
                .andExpect(jsonPath("$.savings").value(2800.0));
    }

    @Test
    void summary_monthWithNoData_returnsZeros() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(get("/api/reports/summary").param("month", "2030-01"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncome").value(0))
                .andExpect(jsonPath("$.savings").value(0));
    }

    @Test
    void summary_invalidOrMissingMonth_returns400() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(get("/api/reports/summary").param("month", "2026-13"), token)).andExpect(status().isBadRequest());
        mockMvc.perform(withToken(get("/api/reports/summary").param("month", "December"), token)).andExpect(status().isBadRequest());
        mockMvc.perform(withToken(get("/api/reports/summary"), token)).andExpect(status().isBadRequest());
    }

    @Test
    void summary_neverIncludesOtherUsersData() throws Exception {
        String owner = registerAndGetToken("owner@test.com");
        String other = registerAndGetToken("other@test.com");
        createTransaction(owner, 500, "EXPENSE", categoryId(owner, "Food"), "2026-12-10");

        mockMvc.perform(withToken(get("/api/reports/summary").param("month", "2026-12"), other))
                .andExpect(jsonPath("$.totalExpense").value(0));
    }

    @Test
    void categoryBreakdown_returnsSharesSortedByAmount() throws Exception {
        String token = registerAndGetToken("a@test.com");
        createTransaction(token, 75, "EXPENSE", categoryId(token, "Rent"), "2026-12-01");
        createTransaction(token, 25, "EXPENSE", categoryId(token, "Food"), "2026-12-02");
        createTransaction(token, 5000, "INCOME", categoryId(token, "Salary"), "2026-12-03"); // income is not in the pie

        mockMvc.perform(withToken(get("/api/reports/category-breakdown").param("month", "2026-12"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].category").value("Rent"))
                .andExpect(jsonPath("$[0].percentage").value(75.0))
                .andExpect(jsonPath("$[1].category").value("Food"))
                .andExpect(jsonPath("$[1].percentage").value(25.0));
    }

    @Test
    void categoryBreakdown_emptyMonth_returnsEmptyArray() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(get("/api/reports/category-breakdown").param("month", "2026-12"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void trend_defaultsToSixMonthsEndingNow() throws Exception {
        String token = registerAndGetToken("a@test.com");
        YearMonth now = YearMonth.now();
        createTransaction(token, 40, "EXPENSE", categoryId(token, "Food"), now.atDay(1).toString());
        createTransaction(token, 1000, "INCOME", categoryId(token, "Salary"), now.minusMonths(5).atDay(15).toString());

        mockMvc.perform(withToken(get("/api/reports/trend"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].month").value(now.minusMonths(5).toString()))
                .andExpect(jsonPath("$[0].income").value(1000.0))
                .andExpect(jsonPath("$[5].month").value(now.toString()))
                .andExpect(jsonPath("$[5].expense").value(40.0));
    }

    @Test
    void trend_customMonths_andInvalidValues() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(get("/api/reports/trend").param("months", "3"), token))
                .andExpect(jsonPath("$.length()").value(3));
        mockMvc.perform(withToken(get("/api/reports/trend").param("months", "0"), token)).andExpect(status().isBadRequest());
        mockMvc.perform(withToken(get("/api/reports/trend").param("months", "100"), token)).andExpect(status().isBadRequest());
        mockMvc.perform(withToken(get("/api/reports/trend").param("months", "abc"), token)).andExpect(status().isBadRequest());
    }
}
