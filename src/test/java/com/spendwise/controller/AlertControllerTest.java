package com.spendwise.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;

class AlertControllerTest extends AbstractApiTest {

    private long createBudget(String token, long categoryId, double limit) throws Exception {
        Map<String, Object> body = Map.of("categoryId", categoryId, "month", "2026-12", "amountLimit", limit);
        return read(mockMvc.perform(withToken(jsonBody(post("/api/budgets"), body), token)).andReturn()).get("id").asLong();
    }

    @Test
    void list_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/alerts")).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/alerts/1/read")).andExpect(status().isUnauthorized());
    }

    @Test
    void noBudget_noAlerts() throws Exception {
        String token = registerAndGetToken("a@test.com");
        createTransaction(token, 1000, "EXPENSE", categoryId(token, "Food"), "2026-12-01");

        mockMvc.perform(withToken(get("/api/alerts"), token)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void below80Percent_noAlert() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");
        createBudget(token, food, 100);

        createTransaction(token, 79.99, "EXPENSE", food, "2026-12-01");

        mockMvc.perform(withToken(get("/api/alerts"), token)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void reaching80Percent_createsOneWarningAlert_evenIfMoreExpensesFollow() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");
        createBudget(token, food, 100);

        createTransaction(token, 80, "EXPENSE", food, "2026-12-01");
        createTransaction(token, 10, "EXPENSE", food, "2026-12-02"); // 90%: still the same level

        mockMvc.perform(withToken(get("/api/alerts"), token))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].level").value("WARNING_80"))
                .andExpect(jsonPath("$[0].read").value(false))
                .andExpect(jsonPath("$[0].categoryName").value("Food"));
    }

    @Test
    void goingAbove100Percent_addsExceededAlert() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");
        createBudget(token, food, 100);

        createTransaction(token, 85, "EXPENSE", food, "2026-12-01");
        createTransaction(token, 20, "EXPENSE", food, "2026-12-02"); // 105%

        mockMvc.perform(withToken(get("/api/alerts"), token))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].level").value("EXCEEDED_100"));
    }

    @Test
    void creatingABudgetAfterOverspending_createsAlertImmediately() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");
        createTransaction(token, 150, "EXPENSE", food, "2026-12-01");

        createBudget(token, food, 100);

        mockMvc.perform(withToken(get("/api/alerts"), token))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].level").value("EXCEEDED_100"));
    }

    @Test
    void incomeNeverCreatesAlerts() throws Exception {
        String token = registerAndGetToken("a@test.com");
        createBudget(token, categoryId(token, "Food"), 100);

        createTransaction(token, 5000, "INCOME", categoryId(token, "Salary"), "2026-12-01");

        mockMvc.perform(withToken(get("/api/alerts"), token)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void markAsRead_updatesAlert_andUnreadFilterHidesIt() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");
        createBudget(token, food, 100);
        createTransaction(token, 90, "EXPENSE", food, "2026-12-01");
        long alertId = read(mockMvc.perform(withToken(get("/api/alerts"), token)).andReturn()).get(0).get("id").asLong();

        mockMvc.perform(withToken(get("/api/alerts").param("unreadOnly", "true"), token))
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(withToken(patch("/api/alerts/" + alertId + "/read"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
        mockMvc.perform(withToken(get("/api/alerts").param("unreadOnly", "true"), token))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(withToken(get("/api/alerts"), token))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void markAsRead_anotherUsersAlert_returns404() throws Exception {
        String owner = registerAndGetToken("owner@test.com");
        String intruder = registerAndGetToken("intruder@test.com");
        long food = categoryId(owner, "Food");
        createBudget(owner, food, 100);
        createTransaction(owner, 90, "EXPENSE", food, "2026-12-01");
        long alertId = read(mockMvc.perform(withToken(get("/api/alerts"), owner)).andReturn()).get(0).get("id").asLong();

        mockMvc.perform(withToken(patch("/api/alerts/" + alertId + "/read"), intruder)).andExpect(status().isNotFound());
        mockMvc.perform(withToken(get("/api/alerts"), intruder)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void deletingTheBudget_removesItsAlerts() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");
        long budgetId = createBudget(token, food, 100);
        createTransaction(token, 90, "EXPENSE", food, "2026-12-01");

        mockMvc.perform(withToken(delete("/api/budgets/" + budgetId), token)).andExpect(status().isNoContent());

        mockMvc.perform(withToken(get("/api/alerts"), token)).andExpect(jsonPath("$.length()").value(0));
    }
}
