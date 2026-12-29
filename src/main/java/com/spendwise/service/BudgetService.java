package com.spendwise.service;

import com.spendwise.dto.BudgetRequest;
import com.spendwise.dto.BudgetResponse;
import com.spendwise.dto.BudgetStatusResponse;
import com.spendwise.entity.Budget;
import com.spendwise.entity.BudgetStatus;
import com.spendwise.entity.Category;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import com.spendwise.exception.BadRequestException;
import com.spendwise.exception.DuplicateResourceException;
import com.spendwise.exception.ResourceNotFoundException;
import com.spendwise.repository.AlertRepository;
import com.spendwise.repository.BudgetRepository;
import com.spendwise.repository.CategoryRepository;
import com.spendwise.repository.TransactionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Monthly budgets per expense category, and how much of each is used. */
@Service
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final AlertRepository alertRepository;
    private final AlertService alertService;

    public BudgetService(BudgetRepository budgetRepository, CategoryRepository categoryRepository,
                         TransactionRepository transactionRepository, AlertRepository alertRepository,
                         AlertService alertService) {
        this.budgetRepository = budgetRepository;
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.alertRepository = alertRepository;
        this.alertService = alertService;
    }

    @Transactional(readOnly = true)
    public List<BudgetResponse> list(User user) {
        return budgetRepository.findByUserIdOrderByMonthDescIdAsc(user.getId()).stream()
                .map(BudgetResponse::from).toList();
    }

    @Transactional
    public BudgetResponse create(User user, BudgetRequest request) {
        Category category = findExpenseCategory(user, request.categoryId());
        ensureNoDuplicate(user, category.getId(), request.month(), null);
        Budget budget = budgetRepository.save(new Budget(request.month(), request.amountLimit().setScale(2, RoundingMode.HALF_UP), category, user));
        alertService.checkBudget(budget); // spending may already be above the new limit
        return BudgetResponse.from(budget);
    }

    @Transactional
    public BudgetResponse update(User user, Long id, BudgetRequest request) {
        Budget budget = findOwned(user, id);
        Category category = findExpenseCategory(user, request.categoryId());
        ensureNoDuplicate(user, category.getId(), request.month(), id);
        budget.setCategory(category);
        budget.setMonth(request.month());
        budget.setAmountLimit(request.amountLimit().setScale(2, RoundingMode.HALF_UP));
        Budget saved = budgetRepository.save(budget);
        alertService.checkBudget(saved);
        return BudgetResponse.from(saved);
    }

    @Transactional
    public void delete(User user, Long id) {
        Budget budget = findOwned(user, id);
        alertRepository.deleteByBudgetId(id); // alerts of this budget go with it
        budgetRepository.delete(budget);
    }

    /** Progress of every budget of the given month. */
    @Transactional(readOnly = true)
    public List<BudgetStatusResponse> status(User user, YearMonth month) {
        return budgetRepository.findByUserIdAndMonthOrderByIdAsc(user.getId(), month.toString()).stream()
                .map(this::toStatus)
                .toList();
    }

    private BudgetStatusResponse toStatus(Budget budget) {
        YearMonth month = YearMonth.parse(budget.getMonth());
        BigDecimal limit = budget.getAmountLimit();
        BigDecimal spent = transactionRepository.sumByCategory(budget.getUser().getId(), budget.getCategory().getId(),
                TransactionType.EXPENSE, month.atDay(1), month.atEndOfMonth());
        BigDecimal percent = spent.multiply(BigDecimal.valueOf(100)).divide(limit, 2, RoundingMode.HALF_UP);
        return new BudgetStatusResponse(budget.getId(), budget.getCategory().getId(), budget.getCategory().getName(),
                budget.getMonth(), limit, spent, limit.subtract(spent), percent, BudgetStatus.of(spent, limit));
    }

    /** A budget only makes sense for money going out, so the category must be an EXPENSE category. */
    private Category findExpenseCategory(User user, Long categoryId) {
        Category category = categoryRepository.findByIdAndUserId(categoryId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        if (category.getType() != TransactionType.EXPENSE) {
            throw new BadRequestException("Budgets can only be set for EXPENSE categories");
        }
        return category;
    }

    private void ensureNoDuplicate(User user, Long categoryId, String month, Long ignoreBudgetId) {
        budgetRepository.findByUserIdAndCategoryIdAndMonth(user.getId(), categoryId, month)
                .filter(existing -> !existing.getId().equals(ignoreBudgetId))
                .ifPresent(existing -> {
                    throw new DuplicateResourceException("A budget for this category and month already exists");
                });
    }

    private Budget findOwned(User user, Long id) {
        return budgetRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found"));
    }
}
