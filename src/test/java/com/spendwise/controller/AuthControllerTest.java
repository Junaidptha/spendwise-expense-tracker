package com.spendwise.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.spendwise.entity.User;
import com.spendwise.repository.CategoryRepository;
import com.spendwise.repository.UserRepository;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AuthControllerTest extends AbstractApiTest {

    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;

    private Map<String, String> registerBody(String email) {
        return Map.of("name", "Asha", "email", email, "password", "Password1");
    }

    @Test
    void register_returns201WithToken_andStoresHashedPassword() throws Exception {
        mockMvc.perform(jsonBody(post("/api/auth/register"), registerBody("asha@test.com")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.email").value("asha@test.com"));

        User saved = userRepository.findByEmail("asha@test.com").orElseThrow();
        assertThat(saved.getPassword()).startsWith("$2").isNotEqualTo("Password1"); // BCrypt hash
    }

    @Test
    void register_createsNineDefaultCategories() throws Exception {
        mockMvc.perform(jsonBody(post("/api/auth/register"), registerBody("asha@test.com")))
                .andExpect(status().isCreated());

        User saved = userRepository.findByEmail("asha@test.com").orElseThrow();
        assertThat(categoryRepository.findByUserIdOrderByNameAsc(saved.getId())).hasSize(9);
    }

    @Test
    void register_duplicateEmail_returns409() throws Exception {
        mockMvc.perform(jsonBody(post("/api/auth/register"), registerBody("asha@test.com")));

        mockMvc.perform(jsonBody(post("/api/auth/register"), registerBody("ASHA@test.com")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email is already registered"));
    }

    @Test
    void register_invalidInput_returns400WithFieldErrors() throws Exception {
        Map<String, String> bad = Map.of("name", "", "email", "not-an-email", "password", "short");

        mockMvc.perform(jsonBody(post("/api/auth/register"), bad))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void login_correctCredentials_returns200WithToken() throws Exception {
        mockMvc.perform(jsonBody(post("/api/auth/register"), registerBody("asha@test.com")));

        mockMvc.perform(jsonBody(post("/api/auth/login"), Map.of("email", "asha@test.com", "password", "Password1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.name").value("Asha"));
    }

    @Test
    void login_wrongPassword_returns401() throws Exception {
        mockMvc.perform(jsonBody(post("/api/auth/register"), registerBody("asha@test.com")));

        mockMvc.perform(jsonBody(post("/api/auth/login"), Map.of("email", "asha@test.com", "password", "WrongPass1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void login_unknownEmail_returnsSame401Message() throws Exception {
        mockMvc.perform(jsonBody(post("/api/auth/login"), Map.of("email", "ghost@test.com", "password", "Password1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void login_missingFields_returns400() throws Exception {
        mockMvc.perform(jsonBody(post("/api/auth/login"), Map.of("email", "")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void protectedEndpoint_withoutToken_returns401Json() throws Exception {
        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                // same ISO text format as every other error (not an array like [2026,12,13,...])
                .andExpect(jsonPath("$.timestamp").value(org.hamcrest.Matchers.matchesPattern("\\d{4}-\\d{2}-\\d{2}T.*")));
    }

    @Test
    void protectedEndpoint_withFakeToken_returns401() throws Exception {
        mockMvc.perform(get("/api/categories").header("Authorization", "Bearer fake.token.value"))
                .andExpect(status().isUnauthorized());
    }
}
