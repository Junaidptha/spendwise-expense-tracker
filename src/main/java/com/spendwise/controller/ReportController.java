package com.spendwise.controller;

import com.spendwise.dto.CategoryBreakdownItem;
import com.spendwise.dto.SummaryResponse;
import com.spendwise.dto.TrendPoint;
import com.spendwise.entity.User;
import com.spendwise.service.ReportService;
import java.time.YearMonth;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/summary")
    public SummaryResponse summary(@AuthenticationPrincipal User user,
                                   @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return reportService.getSummary(user, month);
    }

    @GetMapping("/category-breakdown")
    public List<CategoryBreakdownItem> categoryBreakdown(@AuthenticationPrincipal User user,
                                                         @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return reportService.getCategoryBreakdown(user, month);
    }

    @GetMapping("/trend")
    public List<TrendPoint> trend(@AuthenticationPrincipal User user, @RequestParam(defaultValue = "6") int months) {
        return reportService.getTrend(user, months);
    }
}
