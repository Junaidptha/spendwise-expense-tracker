package com.spendwise.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.spendwise.dto.PageResponse;
import com.spendwise.dto.TransactionRequest;
import com.spendwise.dto.TransactionResponse;
import com.spendwise.entity.Category;
import com.spendwise.entity.Transaction;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import com.spendwise.exception.BadRequestException;
import com.spendwise.exception.ResourceNotFoundException;
import com.spendwise.repository.CategoryRepository;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock TransactionRepository transactionRepository;
    @Mock CategoryRepository categoryRepository;
    @Mock AlertService alertService;
    @InjectMocks TransactionService service;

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

    private TransactionRequest request(String amount, TransactionType type, Long categoryId, String note) {
        return new TransactionRequest(new BigDecimal(amount), type, categoryId, LocalDate.of(2026, 12, 5), note);
    }

    private Transaction existing() {
        Transaction t = new Transaction(new BigDecimal("20.00"), TransactionType.EXPENSE,
                LocalDate.of(2026, 12, 1), "old", food, user);
        t.setId(5L);
        return t;
    }

    // ---------- create ----------

    @Test
    void create_validExpense_savesAndReturnsResponse() {
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        TransactionResponse response = service.create(user, request("12.50", TransactionType.EXPENSE, 10L, "  lunch "));

        assertThat(response.amount()).isEqualByComparingTo("12.50");
        assertThat(response.categoryName()).isEqualTo("Food");
        assertThat(response.note()).isEqualTo("lunch");
    }

    @Test
    void create_amountWithoutDecimals_isStoredWithTwoDecimals() {
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        TransactionResponse response = service.create(user, request("10", TransactionType.EXPENSE, 10L, null));

        assertThat(response.amount().toPlainString()).isEqualTo("10.00");
    }

    @Test
    void create_blankNote_isStoredAsNull() {
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        TransactionResponse response = service.create(user, request("5.00", TransactionType.EXPENSE, 10L, "   "));

        assertThat(response.note()).isNull();
    }

    @Test
    void create_categoryDoesNotExistOrBelongsToSomeoneElse_throwsNotFound() {
        when(categoryRepository.findByIdAndUserId(999L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.create(user, request("5.00", TransactionType.EXPENSE, 999L, null)));
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void create_typeDoesNotMatchCategoryType_throwsBadRequest() {
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food)); // Food is EXPENSE

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.create(user, request("5.00", TransactionType.INCOME, 10L, null)));
        assertThat(ex.getMessage()).contains("Food").contains("EXPENSE");
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void create_income_isAllowedForIncomeCategory() {
        when(categoryRepository.findByIdAndUserId(11L, 1L)).thenReturn(Optional.of(salary));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        TransactionResponse response = service.create(user, request("3000.00", TransactionType.INCOME, 11L, null));

        assertThat(response.type()).isEqualTo(TransactionType.INCOME);
    }

    @Test
    void create_expense_checksBudgetAlerts() {
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(user, request("12.50", TransactionType.EXPENSE, 10L, null));

        verify(alertService).checkBudgetsFor(user, food, LocalDate.of(2026, 12, 5));
    }

    @Test
    void create_income_doesNotCheckBudgetAlerts() {
        when(categoryRepository.findByIdAndUserId(11L, 1L)).thenReturn(Optional.of(salary));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> inv.getArgument(0));

        service.create(user, request("3000.00", TransactionType.INCOME, 11L, null));

        verify(alertService, never()).checkBudgetsFor(any(), any(), any());
    }

    // ---------- update ----------

    @Test
    void update_changesAllFields() {
        Transaction tx = existing();
        when(transactionRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(tx));
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));
        when(transactionRepository.save(tx)).thenReturn(tx);

        TransactionResponse response = service.update(user, 5L, request("99.99", TransactionType.EXPENSE, 10L, "new"));

        assertThat(response.amount()).isEqualByComparingTo("99.99");
        assertThat(response.date()).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(response.note()).isEqualTo("new");
        verify(alertService).checkBudgetsFor(user, food, LocalDate.of(2026, 12, 5));
    }

    @Test
    void update_transactionOfAnotherUser_throwsNotFound() {
        when(transactionRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.update(user, 5L, request("1.00", TransactionType.EXPENSE, 10L, null)));
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void update_withInvalidCategory_throwsNotFound() {
        when(transactionRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(existing()));
        when(categoryRepository.findByIdAndUserId(999L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.update(user, 5L, request("1.00", TransactionType.EXPENSE, 999L, null)));
    }

    // ---------- delete ----------

    @Test
    void delete_ownTransaction_isDeleted() {
        Transaction tx = existing();
        when(transactionRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(tx));

        service.delete(user, 5L);

        verify(transactionRepository).delete(tx);
    }

    @Test
    void delete_transactionOfAnotherUser_throwsNotFoundAndDeletesNothing() {
        when(transactionRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.delete(user, 5L));
        verify(transactionRepository, never()).delete(any(Transaction.class));
    }

    // ---------- list ----------

    private Pageable listAndCapturePageable(int page, int size) {
        when(transactionRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(existing())));
        service.list(user, page, size, null, null, null, null);
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(transactionRepository).findAll(any(Specification.class), captor.capture());
        return captor.getValue();
    }

    @Test
    void list_mapsPageToResponse() {
        Page<Transaction> page = new PageImpl<>(List.of(existing()));
        when(transactionRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        PageResponse<TransactionResponse> result = service.list(user, 0, 10, null, null, null, null);

        assertThat(result.content()).hasSize(1);
        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.content().get(0).categoryName()).isEqualTo("Food");
    }

    @Test
    void list_sizeAbove100_isCappedAt100() {
        assertThat(listAndCapturePageable(0, 5000).getPageSize()).isEqualTo(100);
    }

    @Test
    void list_sizeZeroOrNegative_usesDefault10() {
        assertThat(listAndCapturePageable(0, 0).getPageSize()).isEqualTo(10);
    }

    @Test
    void list_negativePage_becomesFirstPage() {
        assertThat(listAndCapturePageable(-3, 10).getPageNumber()).isZero();
    }

    @Test
    void list_sortsNewestFirst() {
        Pageable pageable = listAndCapturePageable(0, 10);
        assertThat(pageable.getSort().getOrderFor("date").isDescending()).isTrue();
    }

    @Test
    void list_fromAfterTo_throwsBadRequest() {
        assertThrows(BadRequestException.class, () -> service.list(user, 0, 10,
                LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 1), null, null));
    }
}
