package com.spendwise.service;

import com.spendwise.dto.CategoryBreakdownItem;
import com.spendwise.dto.SummaryResponse;
import com.spendwise.entity.User;
import com.spendwise.repository.UserRepository;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Builds and sends each user's "last month" email. */
@Service
public class MonthlySummaryService {

    private static final Logger log = LoggerFactory.getLogger(MonthlySummaryService.class);
    private static final int TOP_CATEGORIES = 3;

    private final UserRepository userRepository;
    private final ReportService reportService;
    private final EmailService emailService;

    public MonthlySummaryService(UserRepository userRepository, ReportService reportService, EmailService emailService) {
        this.userRepository = userRepository;
        this.reportService = reportService;
        this.emailService = emailService;
    }

    /** Called by the scheduler on the 1st of the month: summarises the month that just ended. */
    public int sendLastMonthSummaries() {
        return sendSummaries(YearMonth.now().minusMonths(1));
    }

    /** @return how many emails were sent */
    public int sendSummaries(YearMonth month) {
        int sent = 0;
        for (User user : userRepository.findAll()) {
            try {
                if (sendTo(user, month)) {
                    sent++;
                }
            } catch (RuntimeException e) {
                // One broken address must not stop the emails of all other users
                log.error("Could not send the {} summary to user id {}", month, user.getId(), e);
            }
        }
        log.info("Monthly summary for {}: {} email(s) sent", month, sent);
        return sent;
    }

    private boolean sendTo(User user, YearMonth month) {
        SummaryResponse summary = reportService.getSummary(user, month);
        if (summary.totalIncome().signum() == 0 && summary.totalExpense().signum() == 0) {
            return false; // nothing happened that month, so no email
        }
        List<CategoryBreakdownItem> breakdown = reportService.getCategoryBreakdown(user, month);
        String monthName = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));
        String subject = "Your SpendWise summary for " + monthName;
        return emailService.send(user.getEmail(), subject, buildBody(user, monthName, summary, breakdown));
    }

    private String buildBody(User user, String monthName, SummaryResponse summary, List<CategoryBreakdownItem> breakdown) {
        StringBuilder body = new StringBuilder();
        body.append("Hi ").append(user.getName()).append(",\n\n");
        body.append("Here is your summary for ").append(monthName).append(":\n\n");
        body.append("  Income:   ").append(summary.totalIncome().toPlainString()).append('\n');
        body.append("  Expenses: ").append(summary.totalExpense().toPlainString()).append('\n');
        body.append("  Savings:  ").append(summary.savings().toPlainString()).append("\n\n");
        if (breakdown.isEmpty()) {
            body.append("You had no expenses this month.\n");
        } else {
            body.append("Top spending categories:\n");
            for (int i = 0; i < Math.min(TOP_CATEGORIES, breakdown.size()); i++) {
                CategoryBreakdownItem item = breakdown.get(i);
                body.append("  ").append(i + 1).append(". ").append(item.category()).append(" - ")
                        .append(item.total().toPlainString()).append(" (").append(item.percentage().toPlainString()).append("%)\n");
            }
        }
        body.append("\nLog in to SpendWise to see the full report.\n");
        return body.toString();
    }
}
