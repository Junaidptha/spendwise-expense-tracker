package com.spendwise.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BudgetServiceTest {

    @Mock BudgetRepository budgetRepository;
    @Mock CategoryRepository categoryRepository;
    @Mock TransactionRepository transactionRepository;
    @Mock AlertRepository alertRepository;
    @Mock AlertService alertService;
    @InjectMocks BudgetService service;

    private User user;
    private Category food;
    private Category salary;

    @BeforeEach
    void setUp() {
        user = new User("Asha", "asha@test.com", "hash");
        user.setId(1L);
        food = new Category("Food", TransactionType.EXPENSE, user);
        food.setId(10L);
        salary = new Category("Salary", TransactionType.INCOME, user);
        salary.setId(11L);
    }

    private BudgetRequest request(long categoryId, String month, String limit) {
        return new BudgetRequest(categoryId, month, new BigDecimal(limit));
    }

    private Budget budget(long id, String limit) {
        Budget b = new Budget("2026-12", new BigDecimal(limit), food, user);
        b.setId(id);
        return b;
    }

    // ---------- create ----------

    @Test
    void create_savesBudgetAndChecksAlerts() {
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));
        when(budgetRepository.findByUserIdAndCategoryIdAndMonth(1L, 10L, "2026-12")).thenReturn(Optional.empty());
        when(budgetRepository.save(any(Budget.class))).thenAnswer(inv -> inv.getArgument(0));

        BudgetResponse response = service.create(user, request(10L, "2026-12", "500.00"));

        assertThat(response.categoryName()).isEqualTo("Food");
        assertThat(response.amountLimit()).isEqualByComparingTo("500.00");
        verify(alertService).checkBudget(any(Budget.class));
    }

    @Test
    void create_limitIsStoredWithTwoDecimals() {
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));
        when(budgetRepository.findByUserIdAndCategoryIdAndMonth(1L, 10L, "2026-12")).thenReturn(Optional.empty());
        when(budgetRepository.save(any(Budget.class))).thenAnswer(inv -> inv.getArgument(0));

        BudgetResponse response = service.create(user, request(10L, "2026-12", "500"));

        assertThat(response.amountLimit().toPlainString()).isEqualTo("500.00");
    }

    @Test
    void create_invalidCategory_throwsNotFound() {
        when(categoryRepository.findByIdAndUserId(999L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.create(user, request(999L, "2026-12", "500.00")));
        verify(budgetRepository, never()).save(any());
    }

    @Test
    void create_incomeCategory_throwsBadRequest() {
        when(categoryRepository.findByIdAndUserId(11L, 1L)).thenReturn(Optional.of(salary));

        assertThrows(BadRequestException.class, () -> service.create(user, request(11L, "2026-12", "500.00")));
    }

    @Test
    void create_secondBudgetForSameCategoryAndMonth_throwsConflict() {
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));
        when(budgetRepository.findByUserIdAndCategoryIdAndMonth(1L, 10L, "2026-12"))
                .thenReturn(Optional.of(budget(5L, "100.00")));

        assertThrows(DuplicateResourceException.class, () -> service.create(user, request(10L, "2026-12", "500.00")));
        verify(budgetRepository, never()).save(any());
    }

    // ---------- update ----------

    @Test
    void update_changesLimit_andRechecksAlerts() {
        Budget existing = budget(5L, "100.00");
        when(budgetRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(existing));
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));
        when(budgetRepository.findByUserIdAndCategoryIdAndMonth(1L, 10L, "2026-12")).thenReturn(Optional.of(existing));
        when(budgetRepository.save(existing)).thenReturn(existing);

        BudgetResponse response = service.update(user, 5L, request(10L, "2026-12", "250.00")); // same budget: not a duplicate

        assertThat(response.amountLimit()).isEqualByComparingTo("250.00");
        verify(alertService).checkBudget(existing);
    }

    @Test
    void update_movingToAMonthThatAlreadyHasABudget_throwsConflict() {
        Budget existing = budget(5L, "100.00");
        Budget other = new Budget("2027-01", new BigDecimal("50.00"), food, user);
        other.setId(6L);
        when(budgetRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(existing));
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));
        when(budgetRepository.findByUserIdAndCategoryIdAndMonth(1L, 10L, "2027-01")).thenReturn(Optional.of(other));

        assertThrows(DuplicateResourceException.class, () -> service.update(user, 5L, request(10L, "2027-01", "100.00")));
    }

    @Test
    void update_budgetOfAnotherUser_throwsNotFound() {
        when(budgetRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.update(user, 5L, request(10L, "2026-12", "10.00")));
    }

    // ---------- delete ----------

    @Test
    void delete_removesAlertsFirst_thenBudget() {
        Budget existing = budget(5L, "100.00");
        when(budgetRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(existing));

        service.delete(user, 5L);

        InOrder order = inOrder(alertRepository, budgetRepository);
        order.verify(alertRepository).deleteByBudgetId(5L);
        order.verify(budgetRepository).delete(existing);
    }

    @Test
    void delete_budgetOfAnotherUser_throwsNotFoundAndDeletesNothing() {
        when(budgetRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.delete(user, 5L));
        verify(budgetRepository, never()).delete(any());
        verify(alertRepository, never()).deleteByBudgetId(any());
    }

    // ---------- list ----------

    @Test
    void list_returnsBudgetsOfTheUser() {
        when(budgetRepository.findByUserIdOrderByMonthDescIdAsc(1L)).thenReturn(List.of(budget(5L, "100.00")));

        assertThat(service.list(user)).hasSize(1);
    }

    // ---------- status ----------

    private BudgetStatusResponse statusWithSpent(String spent) {
        Budget b = budget(5L, "100.00");
        when(budgetRepository.findByUserIdAndMonthOrderByIdAsc(1L, "2026-12")).thenReturn(List.of(b));
        when(transactionRepository.sumByCategory(1L, 10L, TransactionType.EXPENSE,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))).thenReturn(new BigDecimal(spent));
        return service.status(user, YearMonth.of(2026, 12)).get(0);
    }

    @Test
    void status_nothingSpent_isOkWith0Percent() {
        BudgetStatusResponse s = statusWithSpent("0");

        assertThat(s.status()).isEqualTo(BudgetStatus.OK);
        assertThat(s.percentUsed()).isEqualByComparingTo("0");
        assertThat(s.remaining()).isEqualByComparingTo("100.00");
    }

    @Test
    void status_justBelow80Percent_isOk() {
        BudgetStatusResponse s = statusWithSpent("79.99");

        assertThat(s.status()).isEqualTo(BudgetStatus.OK);
        assertThat(s.percentUsed()).isEqualByComparingTo("79.99");
    }

    @Test
    void status_exactly80Percent_isWarning() {
        BudgetStatusResponse s = statusWithSpent("80.00");

        assertThat(s.status()).isEqualTo(BudgetStatus.WARNING);
        assertThat(s.percentUsed()).isEqualByComparingTo("80");
        assertThat(s.remaining()).isEqualByComparingTo("20.00");
    }

    @Test
    void status_exactly100Percent_isWarning_withNothingRemaining() {
        BudgetStatusResponse s = statusWithSpent("100.00");

        assertThat(s.status()).isEqualTo(BudgetStatus.WARNING);
        assertThat(s.remaining()).isEqualByComparingTo("0");
    }

    @Test
    void status_above100Percent_isExceeded_withNegativeRemaining() {
        BudgetStatusResponse s = statusWithSpent("125.50");

        assertThat(s.status()).isEqualTo(BudgetStatus.EXCEEDED);
        assertThat(s.percentUsed()).isEqualByComparingTo("125.50");
        assertThat(s.remaining()).isEqualByComparingTo("-25.50");
    }

    @Test
    void status_percentIsRoundedToTwoDecimals() {
        Budget b = new Budget("2026-12", new BigDecimal("3.00"), food, user);
        b.setId(9L);
        when(budgetRepository.findByUserIdAndMonthOrderByIdAsc(1L, "2026-12")).thenReturn(List.of(b));
        when(transactionRepository.sumByCategory(any(), any(), any(), any(), any())).thenReturn(new BigDecimal("1.00"));

        assertThat(service.status(user, YearMonth.of(2026, 12)).get(0).percentUsed()).isEqualByComparingTo("33.33");
    }

    @Test
    void status_monthWithoutBudgets_returnsEmptyList() {
        when(budgetRepository.findByUserIdAndMonthOrderByIdAsc(1L, "2026-12")).thenReturn(List.of());

        assertThat(service.status(user, YearMonth.of(2026, 12))).isEmpty();
    }
}
