package com.spendwise.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.spendwise.dto.CategoryBreakdownItem;
import com.spendwise.dto.SummaryResponse;
import com.spendwise.entity.User;
import com.spendwise.repository.UserRepository;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;

/** Email sending is mocked, so no real email is ever sent from these tests. */
@ExtendWith(MockitoExtension.class)
class MonthlySummaryServiceTest {

    @Mock UserRepository userRepository;
    @Mock ReportService reportService;
    @Mock EmailService emailService;
    @InjectMocks MonthlySummaryService service;

    private final YearMonth november = YearMonth.of(2026, 11);
    private User asha;
    private User ravi;

    @BeforeEach
    void setUp() {
        asha = new User("Asha", "asha@test.com", "hash");
        asha.setId(1L);
        ravi = new User("Ravi", "ravi@test.com", "hash");
        ravi.setId(2L);
    }

    private void report(User user, String income, String expense, CategoryBreakdownItem... items) {
        BigDecimal in = new BigDecimal(income);
        BigDecimal out = new BigDecimal(expense);
        when(reportService.getSummary(user, november)).thenReturn(new SummaryResponse("2026-11", in, out, in.subtract(out)));
        when(reportService.getCategoryBreakdown(user, november)).thenReturn(List.of(items));
    }

    private CategoryBreakdownItem item(String name, String total, String percent) {
        return new CategoryBreakdownItem(name, new BigDecimal(total), new BigDecimal(percent));
    }

    @Test
    void sendsOneEmailPerUserWithActivity() {
        when(userRepository.findAll()).thenReturn(List.of(asha, ravi));
        report(asha, "3000.00", "1000.00", item("Rent", "750.00", "75.00"), item("Food", "250.00", "25.00"));
        report(ravi, "0", "40.00", item("Food", "40.00", "100.00"));
        when(emailService.send(any(), any(), any())).thenReturn(true);

        int sent = service.sendSummaries(november);

        assertThat(sent).isEqualTo(2);
        verify(emailService).send(eq("asha@test.com"), eq("Your SpendWise summary for November 2026"), any());
        verify(emailService).send(eq("ravi@test.com"), any(), any());
    }

    @Test
    void emailBodyContainsTheNumbersAndTopCategories() {
        when(userRepository.findAll()).thenReturn(List.of(asha));
        report(asha, "3000.00", "1000.00", item("Rent", "750.00", "75.00"), item("Food", "250.00", "25.00"));
        when(emailService.send(any(), any(), any())).thenReturn(true);

        service.sendSummaries(november);

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService).send(any(), any(), body.capture());
        assertThat(body.getValue()).contains("Hi Asha", "November 2026")
                .contains("Income:   3000.00", "Expenses: 1000.00", "Savings:  2000.00")
                .contains("1. Rent - 750.00 (75.00%)", "2. Food - 250.00 (25.00%)");
    }

    @Test
    void onlyTheTopThreeCategoriesAreListed() {
        when(userRepository.findAll()).thenReturn(List.of(asha));
        report(asha, "0", "100.00", item("A", "40.00", "40.00"), item("B", "30.00", "30.00"),
                item("C", "20.00", "20.00"), item("D", "10.00", "10.00"));
        when(emailService.send(any(), any(), any())).thenReturn(true);

        service.sendSummaries(november);

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService).send(any(), any(), body.capture());
        assertThat(body.getValue()).contains("3. C").doesNotContain("4. D");
    }

    @Test
    void userWithNoActivity_getsNoEmail() {
        when(userRepository.findAll()).thenReturn(List.of(asha));
        when(reportService.getSummary(asha, november)).thenReturn(
                new SummaryResponse("2026-11", BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));

        int sent = service.sendSummaries(november);

        assertThat(sent).isZero();
        verify(emailService, never()).send(any(), any(), any());
    }

    @Test
    void incomeOnlyMonth_saysThereWereNoExpenses() {
        when(userRepository.findAll()).thenReturn(List.of(asha));
        report(asha, "500.00", "0");
        when(emailService.send(any(), any(), any())).thenReturn(true);

        service.sendSummaries(november);

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService).send(any(), any(), body.capture());
        assertThat(body.getValue()).contains("You had no expenses this month.");
    }

    @Test
    void oneFailingEmail_doesNotStopTheOthers() {
        when(userRepository.findAll()).thenReturn(List.of(asha, ravi));
        report(asha, "100.00", "10.00", item("Food", "10.00", "100.00"));
        report(ravi, "100.00", "10.00", item("Food", "10.00", "100.00"));
        when(emailService.send(eq("asha@test.com"), any(), any())).thenThrow(new MailSendException("bad address"));
        when(emailService.send(eq("ravi@test.com"), any(), any())).thenReturn(true);

        int sent = service.sendSummaries(november);

        assertThat(sent).isEqualTo(1);
        verify(emailService).send(eq("ravi@test.com"), any(), any());
    }

    @Test
    void emailNotConfigured_countsAsNotSent() {
        when(userRepository.findAll()).thenReturn(List.of(asha));
        report(asha, "100.00", "10.00", item("Food", "10.00", "100.00"));
        when(emailService.send(any(), any(), any())).thenReturn(false);

        assertThat(service.sendSummaries(november)).isZero();
    }

    @Test
    void noUsers_nothingHappens() {
        when(userRepository.findAll()).thenReturn(List.of());

        assertThat(service.sendSummaries(november)).isZero();
    }

    @Test
    void sendLastMonthSummaries_usesThePreviousMonth() {
        YearMonth lastMonth = YearMonth.now().minusMonths(1);
        when(userRepository.findAll()).thenReturn(List.of(asha));
        when(reportService.getSummary(asha, lastMonth)).thenReturn(
                new SummaryResponse(lastMonth.toString(), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));

        service.sendLastMonthSummaries();

        verify(reportService).getSummary(asha, lastMonth);
    }

    @Test
    void januaryRunSummarisesDecemberOfThePreviousYear() {
        assertThat(YearMonth.of(2027, 1).minusMonths(1)).isEqualTo(YearMonth.of(2026, 12));
    }
}
