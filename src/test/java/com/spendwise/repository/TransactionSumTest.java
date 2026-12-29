package com.spendwise.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.spendwise.entity.Category;
import com.spendwise.entity.Transaction;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

/** Checks the SUM query used for budgets against a real (H2) database. */
@DataJpaTest
class TransactionSumTest {

    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired TransactionRepository transactionRepository;

    private User user;
    private Category food;

    @BeforeEach
    void setUp() {
        user = userRepository.save(new User("Asha", "asha@test.com", "hash"));
        food = categoryRepository.save(new Category("Food", TransactionType.EXPENSE, user));
    }

    private void save(Category category, String amount, LocalDate date, TransactionType type) {
        transactionRepository.save(new Transaction(new BigDecimal(amount), type, date, null, category, category.getUser()));
    }

    private BigDecimal december(Category category) {
        return transactionRepository.sumByCategory(user.getId(), category.getId(), TransactionType.EXPENSE,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
    }

    @Test
    void noTransactions_returnsZeroNotNull() {
        assertThat(december(food)).isEqualByComparingTo("0");
    }

    @Test
    void sumsOnlyTheRequestedMonthAndCategory() {
        Category rent = categoryRepository.save(new Category("Rent", TransactionType.EXPENSE, user));
        save(food, "10.10", LocalDate.of(2026, 12, 1), TransactionType.EXPENSE);   // first day: included
        save(food, "20.20", LocalDate.of(2026, 12, 31), TransactionType.EXPENSE);  // last day: included
        save(food, "99.00", LocalDate.of(2026, 11, 30), TransactionType.EXPENSE);  // other month
        save(food, "99.00", LocalDate.of(2027, 1, 1), TransactionType.EXPENSE);    // other month
        save(rent, "500.00", LocalDate.of(2026, 12, 10), TransactionType.EXPENSE); // other category

        assertThat(december(food)).isEqualByComparingTo("30.30");
    }

    @Test
    void doesNotAddUpOtherUsersTransactions() {
        User other = userRepository.save(new User("Other", "other@test.com", "hash"));
        Category otherFood = categoryRepository.save(new Category("Food", TransactionType.EXPENSE, other));
        save(otherFood, "400.00", LocalDate.of(2026, 12, 10), TransactionType.EXPENSE);
        save(food, "5.00", LocalDate.of(2026, 12, 10), TransactionType.EXPENSE);

        assertThat(december(food)).isEqualByComparingTo("5.00");
    }
}
