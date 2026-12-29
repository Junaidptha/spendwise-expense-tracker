package com.spendwise.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.spendwise.dto.CategoryBreakdownItem;
import com.spendwise.dto.CategorySpend;
import com.spendwise.dto.SummaryResponse;
import com.spendwise.dto.TrendPoint;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import com.spendwise.exception.BadRequestException;
import com.spendwise.repository.TransactionRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock TransactionRepository transactionRepository;
    @InjectMocks ReportService service;

    private User user;
    private final YearMonth december = YearMonth.of(2026, 12);

    @BeforeEach
    void setUp() {
        user = new User("Asha", "asha@test.com", "hash");
        user.setId(1L);
    }

    private void totals(YearMonth month, String income, String expense) {
        when(transactionRepository.sumByType(1L, TransactionType.INCOME, month.atDay(1), month.atEndOfMonth()))
                .thenReturn(new BigDecimal(income));
        when(transactionRepository.sumByType(1L, TransactionType.EXPENSE, month.atDay(1), month.atEndOfMonth()))
                .thenReturn(new BigDecimal(expense));
    }

    // ---------- summary ----------

    @Test
    void summary_savingsIsIncomeMinusExpense() {
        totals(december, "5000.00", "1800.50");

        SummaryResponse summary = service.getSummary(user, december);

        assertThat(summary.month()).isEqualTo("2026-12");
        assertThat(summary.totalIncome()).isEqualByComparingTo("5000.00");
        assertThat(summary.totalExpense()).isEqualByComparingTo("1800.50");
        assertThat(summary.savings()).isEqualByComparingTo("3199.50");
    }

    @Test
    void summary_spendingMoreThanEarning_givesNegativeSavings() {
        totals(december, "1000.00", "1250.75");

        assertThat(service.getSummary(user, december).savings()).isEqualByComparingTo("-250.75");
    }

    @Test
    void summary_emptyMonth_isAllZero() {
        totals(december, "0", "0");

        SummaryResponse summary = service.getSummary(user, december);

        assertThat(summary.totalIncome()).isEqualByComparingTo("0");
        assertThat(summary.savings()).isEqualByComparingTo("0");
    }

    @Test
    void summary_usesFirstAndLastDayOfTheMonth_includingLeapYearFebruary() {
        YearMonth february = YearMonth.of(2028, 2);
        totals(february, "10", "5");

        service.getSummary(user, february);

        verify(transactionRepository).sumByType(1L, TransactionType.INCOME, LocalDate.of(2028, 2, 1), LocalDate.of(2028, 2, 29));
    }

    // ---------- category breakdown ----------

    @Test
    void breakdown_calculatesPercentageOfTotalExpense() {
        when(transactionRepository.sumGroupedByCategory(1L, TransactionType.EXPENSE, december.atDay(1), december.atEndOfMonth()))
                .thenReturn(List.of(new CategorySpend("Rent", new BigDecimal("750.00")),
                        new CategorySpend("Food", new BigDecimal("200.00")),
                        new CategorySpend("Bills", new BigDecimal("50.00"))));

        List<CategoryBreakdownItem> result = service.getCategoryBreakdown(user, december);

        assertThat(result).extracting(CategoryBreakdownItem::category).containsExactly("Rent", "Food", "Bills");
        assertThat(result.get(0).percentage()).isEqualByComparingTo("75.00");
        assertThat(result.get(1).percentage()).isEqualByComparingTo("20.00");
        assertThat(result.get(2).percentage()).isEqualByComparingTo("5.00");
    }

    @Test
    void breakdown_singleCategoryIs100Percent() {
        when(transactionRepository.sumGroupedByCategory(any(), any(), any(), any()))
                .thenReturn(List.of(new CategorySpend("Food", new BigDecimal("42.00"))));

        assertThat(service.getCategoryBreakdown(user, december).get(0).percentage()).isEqualByComparingTo("100.00");
    }

    @Test
    void breakdown_roundsPercentagesToTwoDecimals() {
        when(transactionRepository.sumGroupedByCategory(any(), any(), any(), any()))
                .thenReturn(List.of(new CategorySpend("A", new BigDecimal("1.00")), new CategorySpend("B", new BigDecimal("2.00"))));

        List<CategoryBreakdownItem> result = service.getCategoryBreakdown(user, december);

        assertThat(result.get(0).percentage()).isEqualByComparingTo("33.33");
        assertThat(result.get(1).percentage()).isEqualByComparingTo("66.67");
    }

    @Test
    void breakdown_noExpenses_returnsEmptyListWithoutDividingByZero() {
        when(transactionRepository.sumGroupedByCategory(any(), any(), any(), any())).thenReturn(List.of());

        assertThat(service.getCategoryBreakdown(user, december)).isEmpty();
    }

    // ---------- trend ----------

    @Test
    void trend_returnsSixMonthsOldestFirst() {
        for (int i = 0; i < 6; i++) {
            totals(december.minusMonths(i), String.valueOf(1000 + i), String.valueOf(500 + i));
        }

        List<TrendPoint> trend = service.getTrend(user, 6, december);

        assertThat(trend).extracting(TrendPoint::month)
                .containsExactly("2026-07", "2026-08", "2026-09", "2026-10", "2026-11", "2026-12");
        assertThat(trend.get(5).income()).isEqualByComparingTo("1000"); // current month is last
        assertThat(trend.get(0).expense()).isEqualByComparingTo("505");  // oldest month is first
    }

    @Test
    void trend_crossesTheYearBoundary() {
        YearMonth february = YearMonth.of(2027, 2);
        for (int i = 0; i < 4; i++) {
            totals(february.minusMonths(i), "1", "1");
        }

        assertThat(service.getTrend(user, 4, february)).extracting(TrendPoint::month)
                .containsExactly("2026-11", "2026-12", "2027-01", "2027-02");
    }

    @Test
    void trend_monthWithoutData_isZeroNotMissing() {
        for (int i = 0; i < 3; i++) {
            totals(december.minusMonths(i), "0", "0");
        }

        List<TrendPoint> trend = service.getTrend(user, 3, december);

        assertThat(trend).hasSize(3);
        assertThat(trend).allMatch(p -> p.income().signum() == 0 && p.expense().signum() == 0);
    }

    @Test
    void trend_singleMonth_isAllowed() {
        totals(december, "10", "5");

        assertThat(service.getTrend(user, 1, december)).hasSize(1);
    }

    @Test
    void trend_invalidNumberOfMonths_throwsBadRequest() {
        assertThrows(BadRequestException.class, () -> service.getTrend(user, 0, december));
        assertThrows(BadRequestException.class, () -> service.getTrend(user, -5, december));
        assertThrows(BadRequestException.class, () -> service.getTrend(user, 25, december));
        verify(transactionRepository, never()).sumByType(any(), any(), any(), any());
    }

    @Test
    void trend_withoutExplicitMonth_endsWithTheCurrentMonth() {
        when(transactionRepository.sumByType(any(), any(), any(), any())).thenReturn(BigDecimal.ZERO);

        List<TrendPoint> trend = service.getTrend(user, 2);

        assertThat(trend.get(1).month()).isEqualTo(YearMonth.now().toString());
    }
}
