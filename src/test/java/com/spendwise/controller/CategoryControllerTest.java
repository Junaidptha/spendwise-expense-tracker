package com.spendwise.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;

class CategoryControllerTest extends AbstractApiTest {

    @Test
    void list_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/categories")).andExpect(status().isUnauthorized());
    }

    @Test
    void list_returnsTheNineDefaultCategories() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(get("/api/categories"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(9));
    }

    @Test
    void create_returns201() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(jsonBody(post("/api/categories"), Map.of("name", "Pets", "type", "EXPENSE")), token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Pets"));
    }

    @Test
    void create_duplicateName_returns409() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(jsonBody(post("/api/categories"), Map.of("name", "food", "type", "EXPENSE")), token))
                .andExpect(status().isConflict());
    }

    @Test
    void create_blankName_returns400() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(jsonBody(post("/api/categories"), Map.of("name", " ", "type", "EXPENSE")), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());
    }

    @Test
    void create_invalidType_returns400() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(jsonBody(post("/api/categories"), Map.of("name", "Pets", "type", "FOOD")), token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_returns200() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long id = categoryId(token, "Other");

        mockMvc.perform(withToken(jsonBody(put("/api/categories/" + id), Map.of("name", "Misc", "type", "EXPENSE")), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Misc"));
    }

    @Test
    void delete_unusedCategory_returns204() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long id = categoryId(token, "Other");

        mockMvc.perform(withToken(delete("/api/categories/" + id), token)).andExpect(status().isNoContent());
        mockMvc.perform(withToken(get("/api/categories"), token)).andExpect(jsonPath("$.length()").value(8));
    }

    @Test
    void delete_categoryInUse_returns409() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");
        createTransaction(token, 10.0, "EXPENSE", food, "2026-12-01");

        mockMvc.perform(withToken(delete("/api/categories/" + food), token)).andExpect(status().isConflict());
    }

    @Test
    void otherUsersCategory_isInvisible_returns404() throws Exception {
        String owner = registerAndGetToken("owner@test.com");
        String intruder = registerAndGetToken("intruder@test.com");
        long ownerCategory = categoryId(owner, "Food");

        mockMvc.perform(withToken(jsonBody(put("/api/categories/" + ownerCategory),
                Map.of("name", "Hacked", "type", "EXPENSE")), intruder)).andExpect(status().isNotFound());
        mockMvc.perform(withToken(delete("/api/categories/" + ownerCategory), intruder)).andExpect(status().isNotFound());
    }
}
