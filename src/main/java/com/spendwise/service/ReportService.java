package com.spendwise.service;

import com.spendwise.dto.CategoryBreakdownItem;
import com.spendwise.dto.CategorySpend;
import com.spendwise.dto.SummaryResponse;
import com.spendwise.dto.TrendPoint;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import com.spendwise.exception.BadRequestException;
import com.spendwise.repository.TransactionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Numbers for the dashboard: monthly summary, spending per category, and a multi-month trend. */
@Service
@Transactional(readOnly = true)
public class ReportService {

    static final int MAX_TREND_MONTHS = 24;

    private final TransactionRepository transactionRepository;

    public ReportService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    public SummaryResponse getSummary(User user, YearMonth month) {
        BigDecimal income = total(user, TransactionType.INCOME, month);
        BigDecimal expense = total(user, TransactionType.EXPENSE, month);
        return new SummaryResponse(month.toString(), income, expense, income.subtract(expense));
    }

    /** Expenses of the month grouped by category, each with its percentage of all expenses. */
    public List<CategoryBreakdownItem> getCategoryBreakdown(User user, YearMonth month) {
        List<CategorySpend> rows = transactionRepository.sumGroupedByCategory(
                user.getId(), TransactionType.EXPENSE, month.atDay(1), month.atEndOfMonth());
        BigDecimal totalExpense = rows.stream().map(CategorySpend::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalExpense.signum() == 0) {
            return List.of(); // avoids dividing by zero
        }
        return rows.stream()
                .map(row -> new CategoryBreakdownItem(row.category(), row.total(), percentOf(row.total(), totalExpense)))
                .toList();
    }

    /** Income and expense of the last N months, ending with the current month (oldest first). */
    public List<TrendPoint> getTrend(User user, int months) {
        return getTrend(user, months, YearMonth.now());
    }

    /** Same as above but with a chosen last month, which makes it easy to test. */
    public List<TrendPoint> getTrend(User user, int months, YearMonth lastMonth) {
        if (months < 1 || months > MAX_TREND_MONTHS) {
            throw new BadRequestException("months must be between 1 and " + MAX_TREND_MONTHS);
        }
        List<TrendPoint> points = new ArrayList<>();
        for (int i = months - 1; i >= 0; i--) {
            YearMonth month = lastMonth.minusMonths(i);
            points.add(new TrendPoint(month.toString(),
                    total(user, TransactionType.INCOME, month), total(user, TransactionType.EXPENSE, month)));
        }
        return points;
    }

    private BigDecimal total(User user, TransactionType type, YearMonth month) {
        return transactionRepository.sumByType(user.getId(), type, month.atDay(1), month.atEndOfMonth());
    }

    private BigDecimal percentOf(BigDecimal part, BigDecimal whole) {
        return part.multiply(BigDecimal.valueOf(100)).divide(whole, 2, RoundingMode.HALF_UP);
    }
}
