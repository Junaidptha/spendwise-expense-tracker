package com.spendwise.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.spendwise.dto.AlertResponse;
import com.spendwise.entity.Alert;
import com.spendwise.entity.AlertLevel;
import com.spendwise.entity.Budget;
import com.spendwise.entity.Category;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import com.spendwise.exception.ResourceNotFoundException;
import com.spendwise.repository.AlertRepository;
import com.spendwise.repository.BudgetRepository;
import com.spendwise.repository.TransactionRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AlertServiceTest {

    @Mock AlertRepository alertRepository;
    @Mock BudgetRepository budgetRepository;
    @Mock TransactionRepository transactionRepository;
    @InjectMocks AlertService service;

    private User user;
    private Category food;
    private Budget budget; // Food, 2026-12, limit 100.00

    @BeforeEach
    void setUp() {
        user = new User("Asha", "asha@test.com", "hash");
        user.setId(1L);
        food = new Category("Food", TransactionType.EXPENSE, user);
        food.setId(10L);
        budget = new Budget("2026-12", new BigDecimal("100.00"), food, user);
        budget.setId(7L);
    }

    private void spent(String amount) {
        when(transactionRepository.sumByCategory(eq(1L), eq(10L), eq(TransactionType.EXPENSE),
                eq(LocalDate.of(2026, 12, 1)), eq(LocalDate.of(2026, 12, 31)))).thenReturn(new BigDecimal(amount));
    }

    private Alert savedAlert() {
        ArgumentCaptor<Alert> captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void below80Percent_createsNoAlert() {
        spent("79.99");

        service.checkBudget(budget);

        verify(alertRepository, never()).save(any());
    }

    @Test
    void exactly80Percent_createsWarningAlert() {
        spent("80.00");

        service.checkBudget(budget);

        Alert alert = savedAlert();
        assertThat(alert.getLevel()).isEqualTo(AlertLevel.WARNING_80);
        assertThat(alert.getMessage()).contains("Food").contains("2026-12").contains("80.00%");
        assertThat(alert.isRead()).isFalse();
    }

    @Test
    void exactly100Percent_isStillWarning_notExceeded() {
        spent("100.00");

        service.checkBudget(budget);

        assertThat(savedAlert().getLevel()).isEqualTo(AlertLevel.WARNING_80);
    }

    @Test
    void above100Percent_createsExceededAlert() {
        spent("100.01");

        service.checkBudget(budget);

        Alert alert = savedAlert();
        assertThat(alert.getLevel()).isEqualTo(AlertLevel.EXCEEDED_100);
        assertThat(alert.getMessage()).contains("EXCEEDED").contains("100.01%");
    }

    @Test
    void sameLevelAlreadyExists_noDuplicateAlert() {
        spent("90.00");
        when(alertRepository.existsByBudgetIdAndLevel(7L, AlertLevel.WARNING_80)).thenReturn(true);

        service.checkBudget(budget);

        verify(alertRepository, never()).save(any());
    }

    @Test
    void warningAlreadySent_butNowExceeded_createsExceededAlert() {
        spent("130.00");
        when(alertRepository.existsByBudgetIdAndLevel(7L, AlertLevel.EXCEEDED_100)).thenReturn(false);

        service.checkBudget(budget);

        assertThat(savedAlert().getLevel()).isEqualTo(AlertLevel.EXCEEDED_100);
    }

    @Test
    void checkBudgetsFor_looksUpTheBudgetOfThatMonthAndChecksIt() {
        when(budgetRepository.findByUserIdAndCategoryIdAndMonth(1L, 10L, "2026-12")).thenReturn(Optional.of(budget));
        spent("85.00");

        service.checkBudgetsFor(user, food, LocalDate.of(2026, 12, 15));

        assertThat(savedAlert().getLevel()).isEqualTo(AlertLevel.WARNING_80);
    }

    @Test
    void checkBudgetsFor_noBudgetForThatMonth_doesNothing() {
        when(budgetRepository.findByUserIdAndCategoryIdAndMonth(1L, 10L, "2026-11")).thenReturn(Optional.empty());

        service.checkBudgetsFor(user, food, LocalDate.of(2026, 11, 15));

        verify(alertRepository, never()).save(any());
        verify(transactionRepository, never()).sumByCategory(any(), any(), any(), any(), any());
    }

    @Test
    void list_all_usesNewestFirstQuery() {
        Alert alert = new Alert(AlertLevel.WARNING_80, "msg", budget, user);
        when(alertRepository.findByUserIdOrderByCreatedAtDescIdDesc(1L)).thenReturn(List.of(alert));

        List<AlertResponse> result = service.list(user, false);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).categoryName()).isEqualTo("Food");
        assertThat(result.get(0).month()).isEqualTo("2026-12");
    }

    @Test
    void list_unreadOnly_usesUnreadQuery() {
        when(alertRepository.findByUserIdAndReadFalseOrderByCreatedAtDescIdDesc(1L)).thenReturn(List.of());

        assertThat(service.list(user, true)).isEmpty();
        verify(alertRepository, never()).findByUserIdOrderByCreatedAtDescIdDesc(any());
    }

    @Test
    void markAsRead_setsReadFlag() {
        Alert alert = new Alert(AlertLevel.WARNING_80, "msg", budget, user);
        when(alertRepository.findByIdAndUserId(3L, 1L)).thenReturn(Optional.of(alert));
        when(alertRepository.save(alert)).thenReturn(alert);

        AlertResponse response = service.markAsRead(user, 3L);

        assertThat(response.read()).isTrue();
    }

    @Test
    void markAsRead_alertOfAnotherUser_throwsNotFound() {
        when(alertRepository.findByIdAndUserId(3L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.markAsRead(user, 3L));
    }
}
