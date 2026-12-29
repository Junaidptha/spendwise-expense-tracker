package com.spendwise.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/**
 * Base class for controller tests. It starts the whole app with an H2 database and gives
 * helpers to register a user and send requests with a JWT.
 * @Transactional: every test is rolled back at the end, so tests never affect each other.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
abstract class AbstractApiTest {

    @Autowired protected MockMvc mockMvc;
    @Autowired protected ObjectMapper objectMapper;

    /** Registers a new user and returns the JWT from the response. */
    protected String registerAndGetToken(String email) throws Exception {
        String body = objectMapper.writeValueAsString(
                Map.of("name", "Test User", "email", email, "password", "Password1"));
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    /** Adds the "Authorization: Bearer ..." header. */
    protected MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, String token) {
        return request.header("Authorization", "Bearer " + token);
    }

    protected MockHttpServletRequestBuilder jsonBody(MockHttpServletRequestBuilder request, Object body) throws Exception {
        return request.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
    }

    /** Looks up the id of one of the default categories (Food, Salary, ...) of the logged-in user. */
    protected long categoryId(String token, String name) throws Exception {
        MvcResult result = mockMvc.perform(withToken(get("/api/categories"), token)).andReturn();
        for (JsonNode category : read(result)) {
            if (category.get("name").asText().equals(name)) {
                return category.get("id").asLong();
            }
        }
        throw new IllegalStateException("No category named " + name);
    }

    /** Creates a transaction through the API and returns the response JSON. */
    protected JsonNode createTransaction(String token, double amount, String type, long categoryId, String date)
            throws Exception {
        Map<String, Object> body = Map.of("amount", amount, "type", type, "categoryId", categoryId,
                "date", date, "note", "test");
        MvcResult result = mockMvc.perform(withToken(jsonBody(post("/api/transactions"), body), token)).andReturn();
        return read(result);
    }

    protected JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
