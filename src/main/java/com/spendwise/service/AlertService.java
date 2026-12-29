package com.spendwise.service;

import com.spendwise.dto.AlertResponse;
import com.spendwise.entity.Alert;
import com.spendwise.entity.AlertLevel;
import com.spendwise.entity.Budget;
import com.spendwise.entity.BudgetStatus;
import com.spendwise.entity.Category;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import com.spendwise.exception.ResourceNotFoundException;
import com.spendwise.repository.AlertRepository;
import com.spendwise.repository.BudgetRepository;
import com.spendwise.repository.TransactionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates and reads budget alerts.
 * An alert is created the first time a budget reaches 80% (WARNING_80) and the first time it
 * goes above 100% (EXCEEDED_100). Each level is created only once per budget, so users are not spammed.
 */
@Service
public class AlertService {

    private final AlertRepository alertRepository;
    private final BudgetRepository budgetRepository;
    private final TransactionRepository transactionRepository;

    public AlertService(AlertRepository alertRepository, BudgetRepository budgetRepository,
                        TransactionRepository transactionRepository) {
        this.alertRepository = alertRepository;
        this.budgetRepository = budgetRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional(readOnly = true)
    public List<AlertResponse> list(User user, boolean unreadOnly) {
        List<Alert> alerts = unreadOnly
                ? alertRepository.findByUserIdAndReadFalseOrderByCreatedAtDescIdDesc(user.getId())
                : alertRepository.findByUserIdOrderByCreatedAtDescIdDesc(user.getId());
        return alerts.stream().map(AlertResponse::from).toList();
    }

    @Transactional
    public AlertResponse markAsRead(User user, Long id) {
        Alert alert = alertRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Alert not found"));
        alert.setRead(true);
        return AlertResponse.from(alertRepository.save(alert));
    }

    /** Called after an expense is saved: checks the budget (if any) for that category and month. */
    @Transactional
    public void checkBudgetsFor(User user, Category category, LocalDate date) {
        String month = YearMonth.from(date).toString(); // "2026-12"
        budgetRepository.findByUserIdAndCategoryIdAndMonth(user.getId(), category.getId(), month)
                .ifPresent(this::checkBudget);
    }

    /** Compares spending with the limit and creates an alert if a new level was reached. */
    @Transactional
    public void checkBudget(Budget budget) {
        YearMonth month = YearMonth.parse(budget.getMonth());
        BigDecimal spent = transactionRepository.sumByCategory(budget.getUser().getId(), budget.getCategory().getId(),
                TransactionType.EXPENSE, month.atDay(1), month.atEndOfMonth());
        BudgetStatus status = BudgetStatus.of(spent, budget.getAmountLimit());

        AlertLevel level = switch (status) {
            case OK -> null;
            case WARNING -> AlertLevel.WARNING_80;
            case EXCEEDED -> AlertLevel.EXCEEDED_100;
        };
        if (level == null || alertRepository.existsByBudgetIdAndLevel(budget.getId(), level)) {
            return; // nothing to report, or the user was already told
        }
        alertRepository.save(new Alert(level, buildMessage(budget, spent, level), budget, budget.getUser()));
    }

    private String buildMessage(Budget budget, BigDecimal spent, AlertLevel level) {
        BigDecimal percent = spent.multiply(BigDecimal.valueOf(100))
                .divide(budget.getAmountLimit(), 2, RoundingMode.HALF_UP);
        String category = budget.getCategory().getName();
        String amounts = "spent " + spent.setScale(2, RoundingMode.HALF_UP).toPlainString()
                + " of " + budget.getAmountLimit().setScale(2, RoundingMode.HALF_UP).toPlainString();
        if (level == AlertLevel.WARNING_80) {
            return category + " budget for " + budget.getMonth() + " is at " + percent + "% (" + amounts + ")";
        }
        return category + " budget for " + budget.getMonth() + " is EXCEEDED: " + percent + "% (" + amounts + ")";
    }
}
