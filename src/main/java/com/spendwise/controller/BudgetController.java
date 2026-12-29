package com.spendwise.controller;

import com.spendwise.dto.BudgetRequest;
import com.spendwise.dto.BudgetResponse;
import com.spendwise.dto.BudgetStatusResponse;
import com.spendwise.entity.User;
import com.spendwise.service.BudgetService;
import jakarta.validation.Valid;
import java.time.YearMonth;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/budgets")
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @GetMapping
    public List<BudgetResponse> list(@AuthenticationPrincipal User user) {
        return budgetService.list(user);
    }

    /** Example: GET /api/budgets/status?month=2026-12 */
    @GetMapping("/status")
    public List<BudgetStatusResponse> status(@AuthenticationPrincipal User user,
                                             @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return budgetService.status(user, month);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BudgetResponse create(@AuthenticationPrincipal User user, @Valid @RequestBody BudgetRequest request) {
        return budgetService.create(user, request);
    }

    @PutMapping("/{id}")
    public BudgetResponse update(@AuthenticationPrincipal User user, @PathVariable Long id,
                                 @Valid @RequestBody BudgetRequest request) {
        return budgetService.update(user, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal User user, @PathVariable Long id) {
        budgetService.delete(user, id);
    }
}
