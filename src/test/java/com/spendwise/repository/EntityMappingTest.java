package com.spendwise.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.spendwise.entity.Category;
import com.spendwise.entity.Transaction;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

/** Checks that our entities map to real tables and the repository methods work (uses H2). */
@DataJpaTest
class EntityMappingTest {

    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired TransactionRepository transactionRepository;

    @Test
    void saveAndReadTransaction_keepsExactMoneyValue() {
        User user = userRepository.save(new User("Asha", "asha@test.com", "hash"));
        Category food = categoryRepository.save(new Category("Food", TransactionType.EXPENSE, user));
        Transaction saved = transactionRepository.saveAndFlush(
                new Transaction(new BigDecimal("12.34"), TransactionType.EXPENSE, LocalDate.of(2026, 12, 1), "lunch", food, user));

        Transaction found = transactionRepository.findByIdAndUserId(saved.getId(), user.getId()).orElseThrow();
        assertThat(found.getAmount()).isEqualByComparingTo("12.34");
        assertThat(found.getNote()).isEqualTo("lunch");
    }

    @Test
    void findByIdAndUserId_otherUser_returnsEmpty() {
        User owner = userRepository.save(new User("Owner", "owner@test.com", "hash"));
        User other = userRepository.save(new User("Other", "other@test.com", "hash"));
        Category food = categoryRepository.save(new Category("Food", TransactionType.EXPENSE, owner));

        assertThat(categoryRepository.findByIdAndUserId(food.getId(), other.getId())).isEmpty();
        assertThat(categoryRepository.findByIdAndUserId(food.getId(), owner.getId())).isPresent();
    }

    @Test
    void duplicateEmail_isRejectedByDatabase() {
        userRepository.saveAndFlush(new User("A", "same@test.com", "hash"));
        User duplicate = new User("B", "same@test.com", "hash");
        org.junit.jupiter.api.Assertions.assertThrows(DataIntegrityViolationException.class,
                () -> userRepository.saveAndFlush(duplicate));
    }

    @Test
    void duplicateCategoryNameForSameUser_isRejectedByDatabase() {
        User user = userRepository.save(new User("A", "a@test.com", "hash"));
        categoryRepository.saveAndFlush(new Category("Food", TransactionType.EXPENSE, user));
        Category duplicate = new Category("Food", TransactionType.EXPENSE, user);
        org.junit.jupiter.api.Assertions.assertThrows(DataIntegrityViolationException.class,
                () -> categoryRepository.saveAndFlush(duplicate));
    }
}
