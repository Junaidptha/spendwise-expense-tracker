package com.spendwise.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The frontend files and the API docs are public; only /api/** data needs a token. */
class StaticPagesAndDocsTest extends AbstractApiTest {

    @ParameterizedTest
    @ValueSource(strings = {"/", "/index.html", "/login.html", "/register.html", "/dashboard.html",
            "/transactions.html", "/budgets.html", "/favicon.svg", "/css/style.css", "/js/api.js", "/js/vendor/chart.umd.js"})
    void frontendFiles_areServedWithoutLogin(String path) throws Exception {
        mockMvc.perform(get(path)).andExpect(status().isOk());
    }

    @Test
    void loginPage_isHtml() throws Exception {
        mockMvc.perform(get("/login.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("SpendWise")));
    }

    @Test
    void openApiDocument_listsOurEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("SpendWise API"))
                .andExpect(jsonPath("$.paths['/api/transactions']").exists())
                .andExpect(jsonPath("$.paths['/api/budgets/status']").exists())
                .andExpect(jsonPath("$.paths['/api/export/pdf']").exists());
    }

    @Test
    void swaggerUi_isReachable() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void unknownPath_withoutLogin_isNotAHiddenPage() throws Exception {
        mockMvc.perform(get("/secret.txt")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownApiPath_withLogin_returnsJson404() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(get("/api/does-not-exist"), token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Resource not found"));
    }
}
