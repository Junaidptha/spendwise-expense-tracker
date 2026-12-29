package com.spendwise.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import com.spendwise.entity.Category;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import com.spendwise.repository.CategoryRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DefaultCategoryServiceTest {

    @Mock CategoryRepository categoryRepository;
    @InjectMocks DefaultCategoryService service;

    @Test
    @SuppressWarnings("unchecked")
    void createsTheNineDefaultCategories() {
        User user = new User("Asha", "asha@test.com", "hash");

        service.createDefaultCategories(user);

        ArgumentCaptor<List<Category>> captor = ArgumentCaptor.forClass(List.class);
        verify(categoryRepository).saveAll(captor.capture());
        List<Category> saved = captor.getValue();
        assertThat(saved).extracting(Category::getName).containsExactly(
                "Food", "Transport", "Rent", "Bills", "Shopping", "Health", "Entertainment", "Salary", "Other");
        assertThat(saved).allMatch(c -> c.getUser() == user);
        assertThat(saved).filteredOn(c -> c.getType() == TransactionType.INCOME)
                .extracting(Category::getName).containsExactly("Salary");
    }
}
