package com.spendwise.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.spendwise.dto.CategoryRequest;
import com.spendwise.dto.CategoryResponse;
import com.spendwise.entity.Category;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import com.spendwise.exception.DuplicateResourceException;
import com.spendwise.exception.ResourceNotFoundException;
import com.spendwise.repository.BudgetRepository;
import com.spendwise.repository.CategoryRepository;
import com.spendwise.repository.TransactionRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock CategoryRepository categoryRepository;
    @Mock TransactionRepository transactionRepository;
    @Mock BudgetRepository budgetRepository;
    @InjectMocks CategoryService service;

    private User user;
    private Category food;

    @BeforeEach
    void setUp() {
        user = new User("Asha", "asha@test.com", "hash");
        user.setId(1L);
        food = new Category("Food", TransactionType.EXPENSE, user);
        food.setId(10L);
    }

    @Test
    void list_returnsOnlyThisUsersCategories() {
        when(categoryRepository.findByUserIdOrderByNameAsc(1L)).thenReturn(List.of(food));

        List<CategoryResponse> result = service.list(user);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).name()).isEqualTo("Food");
    }

    @Test
    void create_savesTrimmedName() {
        when(categoryRepository.existsByUserIdAndNameIgnoreCase(1L, "Pets")).thenReturn(false);
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

        CategoryResponse result = service.create(user, new CategoryRequest("  Pets ", TransactionType.EXPENSE));

        assertThat(result.name()).isEqualTo("Pets");
        assertThat(result.type()).isEqualTo(TransactionType.EXPENSE);
    }

    @Test
    void create_duplicateName_throwsConflict() {
        when(categoryRepository.existsByUserIdAndNameIgnoreCase(1L, "Food")).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> service.create(user, new CategoryRequest("Food", TransactionType.EXPENSE)));
        verify(categoryRepository, never()).save(any());
    }

    @Test
    void update_changesNameAndType() {
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));
        when(categoryRepository.existsByUserIdAndNameIgnoreCase(1L, "Groceries")).thenReturn(false);
        when(categoryRepository.save(food)).thenReturn(food);

        CategoryResponse result = service.update(user, 10L, new CategoryRequest("Groceries", TransactionType.EXPENSE));

        assertThat(result.name()).isEqualTo("Groceries");
    }

    @Test
    void update_onlyChangingLetterCase_isAllowed() {
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));
        when(categoryRepository.save(food)).thenReturn(food);

        CategoryResponse result = service.update(user, 10L, new CategoryRequest("FOOD", TransactionType.EXPENSE));

        assertThat(result.name()).isEqualTo("FOOD");
        verify(categoryRepository, never()).existsByUserIdAndNameIgnoreCase(any(), any());
    }

    @Test
    void update_toNameOfAnotherCategory_throwsConflict() {
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));
        when(categoryRepository.existsByUserIdAndNameIgnoreCase(1L, "Rent")).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> service.update(user, 10L, new CategoryRequest("Rent", TransactionType.EXPENSE)));
    }

    @Test
    void update_categoryOfAnotherUser_throwsNotFound() {
        when(categoryRepository.findByIdAndUserId(99L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.update(user, 99L, new CategoryRequest("X", TransactionType.EXPENSE)));
    }

    @Test
    void delete_unusedCategory_isDeleted() {
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));

        service.delete(user, 10L);

        verify(categoryRepository).delete(food);
    }

    @Test
    void delete_categoryWithTransactions_throwsConflict() {
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));
        when(transactionRepository.existsByCategoryId(10L)).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> service.delete(user, 10L));
        verify(categoryRepository, never()).delete(any());
    }

    @Test
    void delete_categoryWithBudget_throwsConflict() {
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(food));
        when(budgetRepository.existsByCategoryId(10L)).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> service.delete(user, 10L));
    }

    @Test
    void delete_categoryOfAnotherUser_throwsNotFoundAndDeletesNothing() {
        when(categoryRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.delete(user, 10L));
        verify(categoryRepository, never()).delete(any());
    }
}
