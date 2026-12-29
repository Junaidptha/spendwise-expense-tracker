package com.spendwise.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.spendwise.dto.CategoryBreakdownItem;
import com.spendwise.dto.SummaryResponse;
import com.spendwise.entity.Category;
import com.spendwise.entity.Transaction;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import com.spendwise.exception.BadRequestException;
import com.spendwise.repository.TransactionRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class ExportServiceTest {

    @Mock TransactionRepository transactionRepository;
    @Mock ReportService reportService;
    @InjectMocks ExportService service;

    private User user;
    private Category food;
    private Category salary;

    @BeforeEach
    void setUp() {
        user = new User("Asha", "asha@test.com", "hash");
        user.setId(1L);
        food = new Category("Food", TransactionType.EXPENSE, user);
        food.setId(10L);
        salary = new Category("Salary", TransactionType.INCOME, user);
        salary.setId(11L);
    }

    private Transaction tx(String amount, TransactionType type, String date, String note, Category category) {
        return new Transaction(new BigDecimal(amount), type, LocalDate.parse(date), note, category, user);
    }

    private void repositoryReturns(Transaction... transactions) {
        when(transactionRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of(transactions));
    }

    private String csv(LocalDate from, LocalDate to) {
        return new String(service.exportCsv(user, from, to), StandardCharsets.UTF_8);
    }

    // ---------- CSV ----------

    @Test
    void csv_hasHeaderAndOneLinePerTransaction() {
        repositoryReturns(tx("12.50", TransactionType.EXPENSE, "2026-12-01", "lunch", food),
                tx("3000.00", TransactionType.INCOME, "2026-12-02", null, salary));

        String[] lines = csv(null, null).trim().split("\\r?\\n");

        assertThat(lines).hasSize(3);
        assertThat(lines[0]).isEqualTo("Date,Type,Category,Amount,Note");
        assertThat(lines[1]).isEqualTo("2026-12-01,EXPENSE,Food,12.50,lunch");
        assertThat(lines[2]).isEqualTo("2026-12-02,INCOME,Salary,3000.00,");
    }

    @Test
    void csv_noTransactions_containsOnlyTheHeader() {
        repositoryReturns();

        assertThat(csv(null, null).trim()).isEqualTo("Date,Type,Category,Amount,Note");
    }

    @Test
    void csv_notesWithCommasAndQuotes_areEscaped() {
        repositoryReturns(tx("5.00", TransactionType.EXPENSE, "2026-12-01", "tea, \"special\" blend", food));

        assertThat(csv(null, null)).contains("\"tea, \"\"special\"\" blend\"");
    }

    @Test
    void csv_noteStartingWithFormulaCharacter_isNeutralised() {
        repositoryReturns(tx("5.00", TransactionType.EXPENSE, "2026-12-01", "=SUM(A1:A9)", food));

        assertThat(csv(null, null)).contains(",'=SUM(A1:A9)").doesNotContain(",=SUM");
    }

    @Test
    void csv_unicodeIsPreserved() {
        repositoryReturns(tx("5.00", TransactionType.EXPENSE, "2026-12-01", "चाय ☕", food));

        assertThat(csv(null, null)).contains("चाय ☕");
    }

    @Test
    void csv_fromAfterTo_throwsBadRequest() {
        assertThrows(BadRequestException.class,
                () -> service.exportCsv(user, LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 1)));
    }

    @Test
    void safe_handlesAllDangerousFirstCharactersAndNull() {
        assertThat(ExportService.safe("=1+1")).isEqualTo("'=1+1");
        assertThat(ExportService.safe("+1")).isEqualTo("'+1");
        assertThat(ExportService.safe("-1")).isEqualTo("'-1");
        assertThat(ExportService.safe("@cmd")).isEqualTo("'@cmd");
        assertThat(ExportService.safe("normal")).isEqualTo("normal");
        assertThat(ExportService.safe("")).isEmpty();
        assertThat(ExportService.safe(null)).isEmpty();
    }

    // ---------- PDF ----------

    private String pdfText(byte[] pdf) throws Exception {
        PdfReader reader = new PdfReader(pdf);
        try {
            StringBuilder text = new StringBuilder();
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                text.append(extractor.getTextFromPage(page)).append('\n');
            }
            return text.toString();
        } finally {
            reader.close();
        }
    }

    @Test
    void pdf_isAValidPdfContainingSummaryCategoriesAndTransactions() throws Exception {
        YearMonth december = YearMonth.of(2026, 12);
        when(reportService.getSummary(user, december)).thenReturn(
                new SummaryResponse("2026-12", new BigDecimal("3000.00"), new BigDecimal("12.50"), new BigDecimal("2987.50")));
        when(reportService.getCategoryBreakdown(user, december)).thenReturn(
                List.of(new CategoryBreakdownItem("Food", new BigDecimal("12.50"), new BigDecimal("100.00"))));
        repositoryReturns(tx("12.50", TransactionType.EXPENSE, "2026-12-01", "lunch", food));

        byte[] pdf = service.exportMonthlyPdf(user, december);

        assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-"); // real PDF signature
        String text = pdfText(pdf);
        assertThat(text).contains("SpendWise Monthly Report", "December 2026", "Asha")
                .contains("Total income", "3000.00", "Savings", "2987.50")
                .contains("Food", "100.00%", "lunch", "2026-12-01");
    }

    @Test
    void pdf_emptyMonth_showsFriendlyMessagesInsteadOfEmptyTables() throws Exception {
        YearMonth december = YearMonth.of(2026, 12);
        when(reportService.getSummary(user, december)).thenReturn(
                new SummaryResponse("2026-12", BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
        when(reportService.getCategoryBreakdown(user, december)).thenReturn(List.of());
        repositoryReturns();

        String text = pdfText(service.exportMonthlyPdf(user, december));

        assertThat(text).contains("No expenses this month.", "No transactions this month.");
    }
}
