package com.spendwise.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/** Tests the handler on its own with a tiny fake controller that throws each exception. */
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new FakeController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void notFound_returns404WithMessage() throws Exception {
        mockMvc.perform(get("/fake/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Category not found"));
    }

    @Test
    void duplicate_returns409() throws Exception {
        mockMvc.perform(get("/fake/duplicate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Email already registered"));
    }

    @Test
    void badRequest_returns400() throws Exception {
        mockMvc.perform(get("/fake/bad-request"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Rule broken"));
    }

    @Test
    void invalidCredentials_returns401() throws Exception {
        mockMvc.perform(get("/fake/credentials"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void validationError_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/fake/validate").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.name").value("Name is required"));
    }

    @Test
    void brokenJson_returns400() throws Exception {
        mockMvc.perform(post("/fake/validate").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void wrongParameterType_returns400() throws Exception {
        mockMvc.perform(get("/fake/number").param("n", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value for parameter 'n'"));
    }

    @Test
    void missingParameter_returns400() throws Exception {
        mockMvc.perform(get("/fake/number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Missing required parameter 'n'"));
    }

    @Test
    void wrongHttpMethod_returns405() throws Exception {
        mockMvc.perform(post("/fake/not-found")).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void databaseConflict_returns409() throws Exception {
        mockMvc.perform(get("/fake/integrity")).andExpect(status().isConflict());
    }

    @Test
    void unexpectedError_returns500WithoutLeakingDetails() throws Exception {
        mockMvc.perform(get("/fake/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Something went wrong on the server"));
    }

    /** Fake controller used only in this test. */
    @RestController
    static class FakeController {
        record Body(@NotBlank(message = "Name is required") String name) { }

        @GetMapping("/fake/not-found") void notFound() { throw new ResourceNotFoundException("Category not found"); }
        @GetMapping("/fake/duplicate") void duplicate() { throw new DuplicateResourceException("Email already registered"); }
        @GetMapping("/fake/bad-request") void badRequest() { throw new BadRequestException("Rule broken"); }
        @GetMapping("/fake/credentials") void credentials() { throw new InvalidCredentialsException(); }
        @GetMapping("/fake/integrity") void integrity() { throw new DataIntegrityViolationException("x"); }
        @GetMapping("/fake/boom") void boom() { throw new IllegalStateException("secret internal detail"); }
        @GetMapping("/fake/number") int number(@RequestParam int n) { return n; }
        @PostMapping("/fake/validate") void validate(@Valid @RequestBody Body body) { }
    }
}
