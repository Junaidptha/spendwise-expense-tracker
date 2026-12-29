package com.spendwise.service;

import com.spendwise.entity.Category;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import com.spendwise.repository.CategoryRepository;
import java.util.List;
import org.springframework.stereotype.Service;

/** Creates the starter categories every new user gets. */
@Service
public class DefaultCategoryService {

    private final CategoryRepository categoryRepository;

    public DefaultCategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public void createDefaultCategories(User user) {
        List<Category> defaults = List.of(
                new Category("Food", TransactionType.EXPENSE, user),
                new Category("Transport", TransactionType.EXPENSE, user),
                new Category("Rent", TransactionType.EXPENSE, user),
                new Category("Bills", TransactionType.EXPENSE, user),
                new Category("Shopping", TransactionType.EXPENSE, user),
                new Category("Health", TransactionType.EXPENSE, user),
                new Category("Entertainment", TransactionType.EXPENSE, user),
                new Category("Salary", TransactionType.INCOME, user),
                new Category("Other", TransactionType.EXPENSE, user));
        categoryRepository.saveAll(defaults);
    }
}
