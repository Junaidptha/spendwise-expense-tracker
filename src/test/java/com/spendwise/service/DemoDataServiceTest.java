package com.spendwise.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.spendwise.dto.BudgetStatusResponse;
import com.spendwise.dto.LoginRequest;
import com.spendwise.entity.BudgetStatus;
import com.spendwise.entity.User;
import com.spendwise.repository.AlertRepository;
import com.spendwise.repository.BudgetRepository;
import com.spendwise.repository.CategoryRepository;
import com.spendwise.repository.TransactionRepository;
import com.spendwise.repository.UserRepository;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** Real services + H2: checks the demo data really produces a useful, valid demo account. */
@SpringBootTest
@Transactional
class DemoDataServiceTest {

    @Autowired DemoDataService demoDataService;
    @Autowired AuthService authService;
    @Autowired BudgetService budgetService;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired TransactionRepository transactionRepository;
    @Autowired BudgetRepository budgetRepository;
    @Autowired AlertRepository alertRepository;

    private User seedAndLoadUser(LocalDate today) {
        assertThat(demoDataService.seed(today)).isTrue();
        return userRepository.findByEmail(DemoDataService.DEMO_EMAIL).orElseThrow();
    }

    @Test
    void createsDemoUserWhoCanLogIn() {
        seedAndLoadUser(LocalDate.of(2026, 12, 20));

        assertThat(authService.login(new LoginRequest(DemoDataService.DEMO_EMAIL, DemoDataService.DEMO_PASSWORD)).token())
                .isNotBlank();
    }

    @Test
    void createsCategoriesTransactionsAndBudgets() {
        User user = seedAndLoadUser(LocalDate.of(2026, 12, 20));

        assertThat(categoryRepository.findByUserIdOrderByNameAsc(user.getId())).hasSize(9);
        assertThat(transactionRepository.count()).isGreaterThan(60);
        assertThat(budgetRepository.findByUserIdAndMonthOrderByIdAsc(user.getId(), "2026-12")).hasSize(5);
    }

    @Test
    void transactionsCoverSixMonthsAndNeverLieInTheFuture() {
        LocalDate today = LocalDate.of(2026, 12, 20);
        seedAndLoadUser(today);

        List<LocalDate> dates = transactionRepository.findAll().stream().map(t -> t.getDate()).toList();
        assertThat(dates).allMatch(d -> !d.isAfter(today));
        assertThat(dates.stream().map(YearMonth::from).distinct()).hasSize(6);
    }

    // The 1st of a month is the hardest case: this month has only one day of data.
    @ParameterizedTest(name = "today = {0}")
    @ValueSource(strings = {"2026-12-01", "2026-12-20", "2027-01-31"})
    void budgetsShowOkWarningAndExceeded_onAnyDayOfTheMonth(String date) {
        LocalDate today = LocalDate.parse(date);
        User user = seedAndLoadUser(today);

        List<BudgetStatusResponse> statuses = budgetService.status(user, YearMonth.from(today));

        assertThat(statuses).extracting(BudgetStatusResponse::status)
                .contains(BudgetStatus.OK, BudgetStatus.WARNING, BudgetStatus.EXCEEDED);
    }

    @Test
    void createsBudgetAlerts() {
        User user = seedAndLoadUser(LocalDate.of(2026, 12, 20));

        assertThat(alertRepository.findByUserIdOrderByCreatedAtDescIdDesc(user.getId())).hasSizeGreaterThanOrEqualTo(2);
    }

    @Test
    void runningTwiceDoesNotCreateDuplicates() {
        seedAndLoadUser(LocalDate.of(2026, 12, 20));
        long transactions = transactionRepository.count();

        assertThat(demoDataService.seed(LocalDate.of(2026, 12, 20))).isFalse();

        assertThat(transactionRepository.count()).isEqualTo(transactions);
        assertThat(userRepository.count()).isEqualTo(1);
    }

    @Test
    void publicSeedMethodUsesToday() {
        assertThat(demoDataService.seed()).isTrue();
        assertThat(userRepository.existsByEmail(DemoDataService.DEMO_EMAIL)).isTrue();
    }
}
