package com.spendwise.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

class ExportControllerTest extends AbstractApiTest {

    @Test
    void exports_requireLogin() throws Exception {
        mockMvc.perform(get("/api/export/csv")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/export/pdf").param("month", "2026-12")).andExpect(status().isUnauthorized());
    }

    @Test
    void csv_downloadsOnlyOwnTransactionsInTheDateRange() throws Exception {
        String owner = registerAndGetToken("owner@test.com");
        String other = registerAndGetToken("other@test.com");
        long food = categoryId(owner, "Food");
        createTransaction(owner, 10, "EXPENSE", food, "2026-12-01");
        createTransaction(owner, 20, "EXPENSE", food, "2026-12-15");
        createTransaction(owner, 30, "EXPENSE", food, "2027-02-01");
        createTransaction(other, 999, "EXPENSE", categoryId(other, "Food"), "2026-12-10");

        MvcResult result = mockMvc.perform(withToken(get("/api/export/csv").param("from", "2026-12-01").param("to", "2026-12-31"), owner))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("transactions.csv")))
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.startsWith("text/csv")))
                .andReturn();

        String[] lines = result.getResponse().getContentAsString(StandardCharsets.UTF_8).trim().split("\\r?\\n");
        assertThat(lines).hasSize(3); // header + 2 transactions
        assertThat(lines[1]).startsWith("2026-12-01,EXPENSE,Food,10.00");
        assertThat(lines[2]).startsWith("2026-12-15,EXPENSE,Food,20.00");
    }

    @Test
    void csv_withoutDates_exportsEverything_andEmptyDatesAreIgnored() throws Exception {
        String token = registerAndGetToken("a@test.com");
        long food = categoryId(token, "Food");
        createTransaction(token, 10, "EXPENSE", food, "2025-01-01");
        createTransaction(token, 20, "EXPENSE", food, "2026-12-15");

        MvcResult result = mockMvc.perform(withToken(get("/api/export/csv").param("from", "").param("to", ""), token))
                .andExpect(status().isOk()).andReturn();

        assertThat(result.getResponse().getContentAsString().trim().split("\\r?\\n")).hasSize(3);
    }

    @Test
    void csv_invalidDates_return400() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(get("/api/export/csv").param("from", "tomorrow"), token)).andExpect(status().isBadRequest());
        mockMvc.perform(withToken(get("/api/export/csv").param("from", "2026-12-31").param("to", "2026-12-01"), token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void pdf_downloadsARealPdfFile() throws Exception {
        String token = registerAndGetToken("a@test.com");
        createTransaction(token, 10, "EXPENSE", categoryId(token, "Food"), "2026-12-01");

        MvcResult result = mockMvc.perform(withToken(get("/api/export/pdf").param("month", "2026-12"), token))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("spendwise-report-2026-12.pdf")))
                .andReturn();

        byte[] pdf = result.getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(pdf.length).isGreaterThan(500);
    }

    @Test
    void pdf_invalidOrMissingMonth_returns400() throws Exception {
        String token = registerAndGetToken("a@test.com");

        mockMvc.perform(withToken(get("/api/export/pdf").param("month", "nope"), token)).andExpect(status().isBadRequest());
        mockMvc.perform(withToken(get("/api/export/pdf"), token)).andExpect(status().isBadRequest());
    }
}
