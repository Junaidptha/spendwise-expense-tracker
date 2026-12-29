package com.spendwise.service;

import static com.spendwise.repository.TransactionSpecifications.withFilters;

import com.spendwise.dto.PageResponse;
import com.spendwise.dto.TransactionRequest;
import com.spendwise.dto.TransactionResponse;
import com.spendwise.entity.Category;
import com.spendwise.entity.Transaction;
import com.spendwise.entity.TransactionType;
import com.spendwise.entity.User;
import com.spendwise.exception.BadRequestException;
import com.spendwise.exception.ResourceNotFoundException;
import com.spendwise.repository.CategoryRepository;
import com.spendwise.repository.TransactionRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Business rules for income and expense entries. */
@Service
public class TransactionService {

    static final int DEFAULT_PAGE_SIZE = 10;
    static final int MAX_PAGE_SIZE = 100;

    private final TransactionRepository transactionRepository;
    private final CategoryRepository categoryRepository;
    private final AlertService alertService;

    public TransactionService(TransactionRepository transactionRepository, CategoryRepository categoryRepository,
                              AlertService alertService) {
        this.transactionRepository = transactionRepository;
        this.categoryRepository = categoryRepository;
        this.alertService = alertService;
    }

    /** One page of the user's transactions, newest first, with optional filters. */
    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> list(User user, int page, int size, LocalDate from, LocalDate to,
                                                  TransactionType type, Long categoryId) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BadRequestException("'from' date must not be after 'to' date");
        }
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), safeSize(size),
                Sort.by(Sort.Direction.DESC, "date").and(Sort.by(Sort.Direction.DESC, "id")));
        Page<Transaction> result = transactionRepository.findAll(
                withFilters(user.getId(), from, to, type, categoryId), pageRequest);
        return PageResponse.from(result.map(TransactionResponse::from));
    }

    @Transactional
    public TransactionResponse create(User user, TransactionRequest request) {
        Category category = findCategory(user, request);
        Transaction transaction = new Transaction(money(request.amount()), request.type(), request.date(),
                cleanNote(request.note()), category, user);
        Transaction saved = transactionRepository.save(transaction);
        checkBudgetAlert(user, saved);
        return TransactionResponse.from(saved);
    }

    @Transactional
    public TransactionResponse update(User user, Long id, TransactionRequest request) {
        Transaction transaction = findOwned(user, id);
        Category category = findCategory(user, request);
        transaction.setAmount(money(request.amount()));
        transaction.setType(request.type());
        transaction.setDate(request.date());
        transaction.setNote(cleanNote(request.note()));
        transaction.setCategory(category);
        Transaction saved = transactionRepository.save(transaction);
        checkBudgetAlert(user, saved);
        return TransactionResponse.from(saved);
    }

    @Transactional
    public void delete(User user, Long id) {
        transactionRepository.delete(findOwned(user, id));
    }

    /** A new or changed expense may push a budget over 80% / 100%, so we let AlertService check. */
    private void checkBudgetAlert(User user, Transaction transaction) {
        if (transaction.getType() == TransactionType.EXPENSE) {
            alertService.checkBudgetsFor(user, transaction.getCategory(), transaction.getDate());
        }
    }

    /** The category must exist, belong to this user, and have the same type as the transaction. */
    private Category findCategory(User user, TransactionRequest request) {
        Category category = categoryRepository.findByIdAndUserId(request.categoryId(), user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        if (category.getType() != request.type()) {
            throw new BadRequestException("Category '" + category.getName() + "' is for "
                    + category.getType() + ", but the transaction type is " + request.type());
        }
        return category;
    }

    private Transaction findOwned(User user, Long id) {
        return transactionRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found"));
    }

    private int safeSize(int size) {
        if (size < 1) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(size, MAX_PAGE_SIZE); // never let a client ask for a million rows
    }

    /** Always keep exactly 2 decimals (10 -> 10.00). @Digits already guarantees there are at most 2. */
    private BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private String cleanNote(String note) {
        return (note == null || note.isBlank()) ? null : note.trim();
    }
}
