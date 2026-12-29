package com.spendwise.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BudgetControllerTest extends AbstractApiTest {

    private Map<String, Object> body(long categoryId, String month, Object limit) {
        return Map.of("categoryId", categoryId, "month", month, "amountLimit", limit);
    }

    private long createBudget(String token, long categoryId, String month, double limit) throws Exception {
        return read(mockMvc.perform(withToken(jsonBody(post("/api/budgets"), body(categoryId, month, limit)), token))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
    }

    @Test
    void list_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/budgets")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/budgets/status").param("month", "2026-12")).andExpect(status().isUnauthorized());
    }

    @Test
    void create_returns201() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");

        mockMvc.perform(withToken(jsonBody(post("/api/budgets"), body(food, "2026-12", 500)), token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryName").value("Food"))
                .andExpect(jsonPath("$.month").value("2026-12"));
    }

    @Test
    void create_invalidMonthFormat_returns400() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");

        for (String badMonth : new String[] {"2026-13", "2026-1", "Dec 2026", "2026-12-01"}) {
            mockMvc.perform(withToken(jsonBody(post("/api/budgets"), body(food, badMonth, 500)), token))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.month").exists());
        }
    }

    @Test
    void create_zeroOrNegativeLimit_returns400() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");

        mockMvc.perform(withToken(jsonBody(post("/api/budgets"), body(food, "2026-12", 0)), token))
                .andExpect(status().isBadRequest());
        mockMvc.perform(withToken(jsonBody(post("/api/budgets"), body(food, "2026-12", -10)), token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_incomeCategory_returns400() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(jsonBody(post("/api/budgets"), body(categoryId(token, "Salary"), "2026-12", 500)), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Budgets can only be set for EXPENSE categories"));
    }

    @Test
    void create_unknownCategory_returns404() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(jsonBody(post("/api/budgets"), body(999999, "2026-12", 500)), token))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_duplicateForSameCategoryAndMonth_returns409() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");
        createBudget(token, food, "2026-12", 500);

        mockMvc.perform(withToken(jsonBody(post("/api/budgets"), body(food, "2026-12", 700)), token))
                .andExpect(status().isConflict());
        // a different month is fine
        createBudget(token, food, "2027-01", 700);
    }

    @Test
    void list_showsOnlyOwnBudgets() throws Exception {
        String owner = registerAndGetToken("owner@test.com");
        String other = registerAndGetToken("other@test.com");
        createBudget(owner, categoryId(owner, "Food"), "2026-12", 500);

        mockMvc.perform(withToken(get("/api/budgets"), owner)).andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(withToken(get("/api/budgets"), other)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void update_returns200_andOtherUserGets404() throws Exception {
        String owner = registerAndGetToken("owner@test.com");
        String intruder = registerAndGetToken("intruder@test.com");
        long food = categoryId(owner, "Food");
        long id = createBudget(owner, food, "2026-12", 500);

        mockMvc.perform(withToken(jsonBody(put("/api/budgets/" + id), body(food, "2026-12", 650)), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amountLimit").value(650));
        mockMvc.perform(withToken(jsonBody(put("/api/budgets/" + id), body(categoryId(intruder, "Food"), "2026-12", 1)), intruder))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_returns204_andOtherUserGets404() throws Exception {
        String owner = registerAndGetToken("owner@test.com");
        String intruder = registerAndGetToken("intruder@test.com");
        long id = createBudget(owner, categoryId(owner, "Food"), "2026-12", 500);

        mockMvc.perform(withToken(delete("/api/budgets/" + id), intruder)).andExpect(status().isNotFound());
        mockMvc.perform(withToken(delete("/api/budgets/" + id), owner)).andExpect(status().isNoContent());
        mockMvc.perform(withToken(get("/api/budgets"), owner)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void status_followsSpending_okThenWarningThenExceeded() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");
        createBudget(token, food, "2026-12", 100);

        // nothing spent yet
        mockMvc.perform(withToken(get("/api/budgets/status").param("month", "2026-12"), token))
                .andExpect(jsonPath("$[0].status").value("OK"))
                .andExpect(jsonPath("$[0].spent").value(0));

        createTransaction(token, 79.99, "EXPENSE", food, "2026-12-03");
        mockMvc.perform(withToken(get("/api/budgets/status").param("month", "2026-12"), token))
                .andExpect(jsonPath("$[0].status").value("OK"));

        createTransaction(token, 0.01, "EXPENSE", food, "2026-12-04"); // total exactly 80.00
        mockMvc.perform(withToken(get("/api/budgets/status").param("month", "2026-12"), token))
                .andExpect(jsonPath("$[0].status").value("WARNING"))
                .andExpect(jsonPath("$[0].percentUsed").value(80.0))
                .andExpect(jsonPath("$[0].remaining").value(20.0));

        createTransaction(token, 20, "EXPENSE", food, "2026-12-05"); // total exactly 100.00
        mockMvc.perform(withToken(get("/api/budgets/status").param("month", "2026-12"), token))
                .andExpect(jsonPath("$[0].status").value("WARNING"));

        createTransaction(token, 0.01, "EXPENSE", food, "2026-12-06"); // 100.01
        mockMvc.perform(withToken(get("/api/budgets/status").param("month", "2026-12"), token))
                .andExpect(jsonPath("$[0].status").value("EXCEEDED"));
    }

    @Test
    void status_ignoresIncomeAndOtherMonths() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");
        createBudget(token, food, "2026-12", 100);
        createTransaction(token, 90, "EXPENSE", food, "2026-11-30");
        createTransaction(token, 90, "EXPENSE", food, "2027-01-01");
        createTransaction(token, 5000, "INCOME", categoryId(token, "Salary"), "2026-12-01");

        JsonNode status = read(mockMvc.perform(withToken(get("/api/budgets/status").param("month", "2026-12"), token))
                .andReturn()).get(0);
        org.assertj.core.api.Assertions.assertThat(status.get("spent").decimalValue()).isEqualByComparingTo("0");
    }

    @Test
    void status_badOrMissingMonth_returns400() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(get("/api/budgets/status").param("month", "hello"), token)).andExpect(status().isBadRequest());
        mockMvc.perform(withToken(get("/api/budgets/status"), token)).andExpect(status().isBadRequest());
    }
}
