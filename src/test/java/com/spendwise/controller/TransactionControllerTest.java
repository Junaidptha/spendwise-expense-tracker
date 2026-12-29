package com.spendwise.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;

class TransactionControllerTest extends AbstractApiTest {

    private Map<String, Object> body(Object amount, String type, long categoryId, String date) {
        return Map.of("amount", amount, "type", type, "categoryId", categoryId, "date", date);
    }

    @Test
    void list_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/transactions")).andExpect(status().isUnauthorized());
    }

    @Test
    void create_returns201WithCategoryName() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");

        mockMvc.perform(withToken(jsonBody(post("/api/transactions"), body(12.5, "EXPENSE", food, "2026-12-01")), token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryName").value("Food"))
                .andExpect(jsonPath("$.amount").value(12.5));
    }

    @Test
    void create_negativeAmount_returns400() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");

        mockMvc.perform(withToken(jsonBody(post("/api/transactions"), body(-5, "EXPENSE", food, "2026-12-01")), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.amount").exists());
    }

    @Test
    void create_zeroAmount_returns400() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");

        mockMvc.perform(withToken(jsonBody(post("/api/transactions"), body(0, "EXPENSE", food, "2026-12-01")), token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_tooManyDecimals_returns400() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");

        mockMvc.perform(withToken(jsonBody(post("/api/transactions"), body(1.234, "EXPENSE", food, "2026-12-01")), token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_missingFields_returns400() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(jsonBody(post("/api/transactions"), Map.of("note", "x")), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.amount").exists())
                .andExpect(jsonPath("$.fieldErrors.categoryId").exists())
                .andExpect(jsonPath("$.fieldErrors.date").exists());
    }

    @Test
    void create_badDateFormat_returns400() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");

        mockMvc.perform(withToken(jsonBody(post("/api/transactions"), body(5, "EXPENSE", food, "01/12/2026")), token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_unknownCategory_returns404() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(jsonBody(post("/api/transactions"), body(5, "EXPENSE", 999999, "2026-12-01")), token))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_usingAnotherUsersCategory_returns404() throws Exception {
        String owner = registerAndGetToken("owner@test.com");
        String intruder = registerAndGetToken("intruder@test.com");
        long ownerFood = categoryId(owner, "Food");

        mockMvc.perform(withToken(jsonBody(post("/api/transactions"), body(5, "EXPENSE", ownerFood, "2026-12-01")), intruder))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_typeNotMatchingCategory_returns400() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");

        mockMvc.perform(withToken(jsonBody(post("/api/transactions"), body(5, "INCOME", food, "2026-12-01")), token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void list_isPaginatedAndNewestFirst() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");
        for (int day = 1; day <= 5; day++) {
            createTransaction(token, day, "EXPENSE", food, "2026-12-0" + day);
        }

        mockMvc.perform(withToken(get("/api/transactions").param("page", "0").param("size", "2"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content[0].date").value("2026-12-05"));
        mockMvc.perform(withToken(get("/api/transactions").param("page", "2").param("size", "2"), token))
                .andExpect(jsonPath("$.content.length()").value(1));
    }

    @Test
    void list_filtersByTypeCategoryAndDates() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");
        long salary = categoryId(token, "Salary");
        createTransaction(token, 10, "EXPENSE", food, "2026-12-01");
        createTransaction(token, 20, "EXPENSE", food, "2026-12-20");
        createTransaction(token, 3000, "INCOME", salary, "2026-12-05");

        mockMvc.perform(withToken(get("/api/transactions").param("type", "INCOME"), token))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(withToken(get("/api/transactions").param("categoryId", String.valueOf(food)), token))
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(withToken(get("/api/transactions").param("from", "2026-12-10").param("to", "2026-12-31"), token))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void list_emptyFilterValues_areIgnored() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");
        createTransaction(token, 10, "EXPENSE", food, "2026-12-01");

        mockMvc.perform(withToken(get("/api/transactions").param("type", "").param("categoryId", "")
                        .param("from", "").param("to", ""), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void list_invalidTypeOrDate_returns400() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(get("/api/transactions").param("type", "FOOD"), token)).andExpect(status().isBadRequest());
        mockMvc.perform(withToken(get("/api/transactions").param("from", "yesterday"), token)).andExpect(status().isBadRequest());
        mockMvc.perform(withToken(get("/api/transactions").param("from", "2026-12-31").param("to", "2026-12-01"), token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void list_showsOnlyOwnTransactions() throws Exception {
        String owner = registerAndGetToken("owner@test.com");
        String other = registerAndGetToken("other@test.com");
        createTransaction(owner, 10, "EXPENSE", categoryId(owner, "Food"), "2026-12-01");

        mockMvc.perform(withToken(get("/api/transactions"), other))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void update_returns200() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");
        long id = createTransaction(token, 10, "EXPENSE", food, "2026-12-01").get("id").asLong();

        mockMvc.perform(withToken(jsonBody(put("/api/transactions/" + id), body(55.25, "EXPENSE", food, "2026-12-02")), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(55.25))
                .andExpect(jsonPath("$.date").value("2026-12-02"));
    }

    @Test
    void update_unknownId_returns404() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");

        mockMvc.perform(withToken(jsonBody(put("/api/transactions/999999"), body(5, "EXPENSE", food, "2026-12-02")), token))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_returns204_thenTransactionIsGone() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long id = createTransaction(token, 10, "EXPENSE", categoryId(token, "Food"), "2026-12-01").get("id").asLong();

        mockMvc.perform(withToken(delete("/api/transactions/" + id), token)).andExpect(status().isNoContent());
        mockMvc.perform(withToken(delete("/api/transactions/" + id), token)).andExpect(status().isNotFound());
    }

    @Test
    void delete_anotherUsersTransaction_returns404_andKeepsIt() throws Exception {
        String owner = registerAndGetToken("owner@test.com");
        String intruder = registerAndGetToken("intruder@test.com");
        long id = createTransaction(owner, 10, "EXPENSE", categoryId(owner, "Food"), "2026-12-01").get("id").asLong();

        mockMvc.perform(withToken(delete("/api/transactions/" + id), intruder)).andExpect(status().isNotFound());
        mockMvc.perform(withToken(get("/api/transactions"), owner)).andExpect(jsonPath("$.totalElements").value(1));
    }
}
