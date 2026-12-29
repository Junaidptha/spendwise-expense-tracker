package com.spendwise.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.spendwise.entity.Category;
import com.spendwise.entity.Transaction;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

/** Runs the dynamic filters against a real (H2) database to prove the generated SQL is right. */
@DataJpaTest
class TransactionSpecificationsTest {

    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired TransactionRepository transactionRepository;

    private User asha;
    private Category food;
    private Category salary;

    @BeforeEach
    void setUp() {
        asha = userRepository.save(new User("Asha", "asha@test.com", "hash"));
        User other = userRepository.save(new User("Other", "other@test.com", "hash"));
        food = categoryRepository.save(new Category("Food", TransactionType.EXPENSE, asha));
        salary = categoryRepository.save(new Category("Salary", TransactionType.INCOME, asha));
        Category otherFood = categoryRepository.save(new Category("Food", TransactionType.EXPENSE, other));

        save(asha, food, "10.00", TransactionType.EXPENSE, LocalDate.of(2026, 11, 30));
        save(asha, food, "20.00", TransactionType.EXPENSE, LocalDate.of(2026, 12, 1));
        save(asha, food, "30.00", TransactionType.EXPENSE, LocalDate.of(2026, 12, 31));
        save(asha, salary, "1000.00", TransactionType.INCOME, LocalDate.of(2026, 12, 15));
        save(other, otherFood, "999.00", TransactionType.EXPENSE, LocalDate.of(2026, 12, 15)); // must never appear
    }

    private void save(User user, Category category, String amount, TransactionType type, LocalDate date) {
        transactionRepository.save(new Transaction(new BigDecimal(amount), type, date, null, category, user));
    }

    private List<Transaction> find(LocalDate from, LocalDate to, TransactionType type, Long categoryId) {
        return transactionRepository.findAll(
                TransactionSpecifications.withFilters(asha.getId(), from, to, type, categoryId));
    }

    @Test
    void noFilters_returnsAllOfThisUsersTransactionsOnly() {
        assertThat(find(null, null, null, null)).hasSize(4);
    }

    @Test
    void dateRange_isInclusiveOnBothEnds() {
        List<Transaction> result = find(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), null, null);
        assertThat(result).hasSize(3);
    }

    @Test
    void onlyFrom_filtersLowerBound() {
        assertThat(find(LocalDate.of(2026, 12, 15), null, null, null)).hasSize(2);
    }

    @Test
    void onlyTo_filtersUpperBound() {
        assertThat(find(null, LocalDate.of(2026, 11, 30), null, null)).hasSize(1);
    }

    @Test
    void typeFilter_works() {
        assertThat(find(null, null, TransactionType.INCOME, null)).hasSize(1);
        assertThat(find(null, null, TransactionType.EXPENSE, null)).hasSize(3);
    }

    @Test
    void categoryFilter_works() {
        assertThat(find(null, null, null, food.getId())).hasSize(3);
    }

    @Test
    void allFiltersTogether_areCombinedWithAnd() {
        List<Transaction> result = find(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 20),
                TransactionType.EXPENSE, food.getId());
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getAmount()).isEqualByComparingTo("20.00");
    }
}
