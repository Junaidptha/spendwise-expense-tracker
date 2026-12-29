package com.spendwise.service;

import static com.spendwise.repository.TransactionSpecifications.withFilters;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.spendwise.dto.CategoryBreakdownItem;
import com.spendwise.dto.SummaryResponse;
import com.spendwise.entity.Transaction;
import com.spendwise.entity.User;
import com.spendwise.exception.BadRequestException;
import com.spendwise.repository.TransactionRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creates the CSV file (transactions) and the PDF file (monthly report) as byte arrays. */
@Service
public class ExportService {

    private static final String[] CSV_HEADER = {"Date", "Type", "Category", "Amount", "Note"};

    private final TransactionRepository transactionRepository;
    private final ReportService reportService;

    public ExportService(TransactionRepository transactionRepository, ReportService reportService) {
        this.transactionRepository = transactionRepository;
        this.reportService = reportService;
    }

    /** All of the user's transactions between from and to (either can be null = no limit), oldest first. */
    @Transactional(readOnly = true)
    public byte[] exportCsv(User user, LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BadRequestException("'from' date must not be after 'to' date");
        }
        List<Transaction> transactions = transactionRepository.findAll(
                withFilters(user.getId(), from, to, null, null),
                Sort.by(Sort.Direction.ASC, "date").and(Sort.by(Sort.Direction.ASC, "id")));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (CSVPrinter printer = new CSVPrinter(new OutputStreamWriter(out, StandardCharsets.UTF_8),
                CSVFormat.DEFAULT.builder().setHeader(CSV_HEADER).get())) {
            for (Transaction t : transactions) {
                printer.printRecord(t.getDate(), t.getType(), safe(t.getCategory().getName()),
                        t.getAmount().toPlainString(), safe(t.getNote()));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not create the CSV file", e);
        }
        return out.toByteArray();
    }

    /** One-page-style report: totals, spending per category, and the month's transactions. */
    @Transactional(readOnly = true)
    public byte[] exportMonthlyPdf(User user, YearMonth month) {
        SummaryResponse summary = reportService.getSummary(user, month);
        List<CategoryBreakdownItem> breakdown = reportService.getCategoryBreakdown(user, month);
        List<Transaction> transactions = transactionRepository.findAll(
                withFilters(user.getId(), month.atDay(1), month.atEndOfMonth(), null, null),
                Sort.by(Sort.Direction.ASC, "date").and(Sort.by(Sort.Direction.ASC, "id")));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        try {
            PdfWriter.getInstance(document, out);
            document.open();
            addTitle(document, user, month);
            addSummary(document, summary);
            addBreakdown(document, breakdown);
            addTransactions(document, transactions);
        } catch (DocumentException e) {
            throw new IllegalStateException("Could not create the PDF file", e);
        } finally {
            document.close(); // writes the PDF to "out"
        }
        return out.toByteArray();
    }

    // ---------- PDF helpers ----------

    private void addTitle(Document document, User user, YearMonth month) throws DocumentException {
        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20);
        document.add(new Paragraph("SpendWise Monthly Report", titleFont));
        String monthName = month.format(DateTimeFormatter.ofPattern("MMMM yyyy"));
        document.add(new Paragraph(monthName + "  |  " + user.getName()));
        document.add(new Paragraph(" "));
    }

    private void addSummary(Document document, SummaryResponse summary) throws DocumentException {
        document.add(heading("Summary"));
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(60);
        table.setHorizontalAlignment(Element.ALIGN_LEFT);
        addRow(table, "Total income", summary.totalIncome().toPlainString());
        addRow(table, "Total expense", summary.totalExpense().toPlainString());
        addRow(table, "Savings", summary.savings().toPlainString());
        document.add(table);
    }

    private void addBreakdown(Document document, List<CategoryBreakdownItem> breakdown) throws DocumentException {
        document.add(heading("Spending by category"));
        if (breakdown.isEmpty()) {
            document.add(new Paragraph("No expenses this month."));
            return;
        }
        PdfPTable table = new PdfPTable(3);
        table.setWidthPercentage(100);
        addHeaderRow(table, "Category", "Total", "Share");
        for (CategoryBreakdownItem item : breakdown) {
            addRow(table, item.category(), item.total().toPlainString(), item.percentage().toPlainString() + "%");
        }
        document.add(table);
    }

    private void addTransactions(Document document, List<Transaction> transactions) throws DocumentException {
        document.add(heading("Transactions"));
        if (transactions.isEmpty()) {
            document.add(new Paragraph("No transactions this month."));
            return;
        }
        PdfPTable table = new PdfPTable(new float[] {2, 2, 3, 2, 4});
        table.setWidthPercentage(100);
        addHeaderRow(table, "Date", "Type", "Category", "Amount", "Note");
        for (Transaction t : transactions) {
            addRow(table, t.getDate().toString(), t.getType().name(), t.getCategory().getName(),
                    t.getAmount().toPlainString(), t.getNote() == null ? "" : t.getNote());
        }
        document.add(table);
    }

    private Paragraph heading(String text) {
        Paragraph paragraph = new Paragraph(text, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14));
        paragraph.setSpacingBefore(14);
        paragraph.setSpacingAfter(6);
        return paragraph;
    }

    private void addHeaderRow(PdfPTable table, String... headers) {
        Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
        for (String header : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(header, bold));
            cell.setBackgroundColor(new java.awt.Color(230, 235, 245));
            table.addCell(cell);
        }
    }

    private void addRow(PdfPTable table, String... values) {
        Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10);
        for (String value : values) {
            table.addCell(new PdfPCell(new Phrase(value, normal)));
        }
    }

    /**
     * CSV injection protection: if text starts with = + - or @, Excel may run it as a formula.
     * Adding a leading apostrophe makes Excel treat it as plain text.
     */
    static String safe(String text) {
        if (text == null) {
            return "";
        }
        if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) {
            return "'" + text;
        }
        return text;
    }
}
