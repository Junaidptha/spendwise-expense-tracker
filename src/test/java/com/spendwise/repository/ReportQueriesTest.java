package com.spendwise.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.spendwise.dto.CategorySpend;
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

/** Checks the report queries (SUM and GROUP BY) against a real H2 database. */
@DataJpaTest
class ReportQueriesTest {

    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired TransactionRepository transactionRepository;

    private User user;
    private Category food;
    private Category rent;
    private Category salary;
    private static final LocalDate FROM = LocalDate.of(2026, 12, 1);
    private static final LocalDate TO = LocalDate.of(2026, 12, 31);

    @BeforeEach
    void setUp() {
        user = userRepository.save(new User("Asha", "asha@test.com", "hash"));
        food = categoryRepository.save(new Category("Food", TransactionType.EXPENSE, user));
        rent = categoryRepository.save(new Category("Rent", TransactionType.EXPENSE, user));
        salary = categoryRepository.save(new Category("Salary", TransactionType.INCOME, user));

        save(user, food, "10.50", TransactionType.EXPENSE, LocalDate.of(2026, 12, 2));
        save(user, food, "4.50", TransactionType.EXPENSE, LocalDate.of(2026, 12, 20));
        save(user, rent, "300.00", TransactionType.EXPENSE, LocalDate.of(2026, 12, 1));
        save(user, salary, "2000.00", TransactionType.INCOME, LocalDate.of(2026, 12, 25));
        save(user, food, "77.00", TransactionType.EXPENSE, LocalDate.of(2026, 11, 30)); // other month

        User other = userRepository.save(new User("Other", "other@test.com", "hash"));
        Category otherFood = categoryRepository.save(new Category("Food", TransactionType.EXPENSE, other));
        save(other, otherFood, "999.00", TransactionType.EXPENSE, LocalDate.of(2026, 12, 2)); // other user
    }

    private void save(User owner, Category category, String amount, TransactionType type, LocalDate date) {
        transactionRepository.save(new Transaction(new BigDecimal(amount), type, date, null, category, owner));
    }

    @Test
    void sumByType_addsOnlyThisUsersTransactionsOfThatTypeAndMonth() {
        assertThat(transactionRepository.sumByType(user.getId(), TransactionType.EXPENSE, FROM, TO)).isEqualByComparingTo("315.00");
        assertThat(transactionRepository.sumByType(user.getId(), TransactionType.INCOME, FROM, TO)).isEqualByComparingTo("2000.00");
    }

    @Test
    void sumByType_emptyRange_returnsZero() {
        assertThat(transactionRepository.sumByType(user.getId(), TransactionType.INCOME,
                LocalDate.of(2020, 1, 1), LocalDate.of(2020, 1, 31))).isEqualByComparingTo("0");
    }

    @Test
    void groupedByCategory_isSortedByBiggestFirst_andExcludesIncome() {
        List<CategorySpend> rows = transactionRepository.sumGroupedByCategory(user.getId(), TransactionType.EXPENSE, FROM, TO);

        assertThat(rows).extracting(CategorySpend::category).containsExactly("Rent", "Food");
        assertThat(rows.get(0).total()).isEqualByComparingTo("300.00");
        assertThat(rows.get(1).total()).isEqualByComparingTo("15.00");
    }

    @Test
    void groupedByCategory_noData_returnsEmptyList() {
        assertThat(transactionRepository.sumGroupedByCategory(user.getId(), TransactionType.EXPENSE,
                LocalDate.of(2020, 1, 1), LocalDate.of(2020, 1, 31))).isEmpty();
    }
}
