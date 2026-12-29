package com.spendwise.controller;

import com.spendwise.entity.User;
import com.spendwise.service.ExportService;
import java.time.LocalDate;
import java.time.YearMonth;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** File downloads. The browser must call these with the JWT header (see js/api.js downloadFile). */
@RestController
@RequestMapping("/api/export")
public class ExportController {

    private final ExportService exportService;

    public ExportController(ExportService exportService) {
        this.exportService = exportService;
    }

    /** GET /api/export/csv?from=2026-12-01&to=2026-12-31 (both optional) */
    @GetMapping("/csv")
    public ResponseEntity<byte[]> csv(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        byte[] file = exportService.exportCsv(user, from, to);
        return download(file, "transactions.csv", MediaType.parseMediaType("text/csv; charset=UTF-8"));
    }

    /** GET /api/export/pdf?month=2026-12 */
    @GetMapping("/pdf")
    public ResponseEntity<byte[]> pdf(@AuthenticationPrincipal User user,
                                      @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        byte[] file = exportService.exportMonthlyPdf(user, month);
        return download(file, "spendwise-report-" + month + ".pdf", MediaType.APPLICATION_PDF);
    }

    private ResponseEntity<byte[]> download(byte[] file, String filename, MediaType type) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .contentType(type)
                .body(file);
    }
}
