package com.spendwise.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.spendwise.entity.Category;
import com.spendwise.entity.Transaction;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import com.spendwise.repository.CategoryRepository;
import com.spendwise.repository.TransactionRepository;
import com.spendwise.repository.UserRepository;
import java.math.BigDecimal;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

/**
 * Real services + real (H2) database; only the mail server is replaced by a mock.
 * Proves that the whole chain "users -> reports -> email text" works together.
 */
@SpringBootTest
@Transactional
class MonthlySummaryIntegrationTest {

    @Autowired MonthlySummaryService monthlySummaryService;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired TransactionRepository transactionRepository;
    @MockitoBean JavaMailSender mailSender;

    @Test
    void lastMonthEmailIsSentWithTheRealNumbers() {
        User user = userRepository.save(new User("Asha", "asha@test.com", "hash"));
        Category salary = categoryRepository.save(new Category("Salary", TransactionType.INCOME, user));
        Category food = categoryRepository.save(new Category("Food", TransactionType.EXPENSE, user));
        YearMonth lastMonth = YearMonth.now().minusMonths(1);
        transactionRepository.save(new Transaction(new BigDecimal("2500.00"), TransactionType.INCOME, lastMonth.atDay(1), null, salary, user));
        transactionRepository.save(new Transaction(new BigDecimal("100.00"), TransactionType.EXPENSE, lastMonth.atDay(5), null, food, user));
        // this month's spending must NOT be in last month's email
        transactionRepository.save(new Transaction(new BigDecimal("77.00"), TransactionType.EXPENSE, YearMonth.now().atDay(1), null, food, user));

        int sent = monthlySummaryService.sendLastMonthSummaries();

        assertThat(sent).isEqualTo(1);
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage mail = captor.getValue();
        assertThat(mail.getTo()).containsExactly("asha@test.com");
        assertThat(mail.getText()).contains("Income:   2500.00", "Expenses: 100.00", "Savings:  2400.00", "Food");
        assertThat(mail.getText()).doesNotContain("77.00");
    }

    @Test
    void userWithoutLastMonthActivity_receivesNothing() {
        userRepository.save(new User("Quiet", "quiet@test.com", "hash"));

        assertThat(monthlySummaryService.sendLastMonthSummaries()).isZero();
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }
}
