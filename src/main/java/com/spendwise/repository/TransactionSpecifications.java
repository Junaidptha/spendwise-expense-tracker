package com.spendwise.repository;

import com.spendwise.entity.Transaction;
import com.spendwise.entity.TransactionType;
import java.time.LocalDate;
import org.springframework.data.jpa.domain.Specification;

/**
 * Small building blocks for a dynamic WHERE clause.
 * Each method returns one condition; the service combines only the filters the user actually sent.
 * (Writing one big query with "param IS NULL OR ..." is fragile on PostgreSQL, so we build it piece by piece.)
 */
public final class TransactionSpecifications {

    private TransactionSpecifications() { }

    public static Specification<Transaction> belongsToUser(Long userId) {
        return (root, query, cb) -> cb.equal(root.get("user").get("id"), userId);
    }

    public static Specification<Transaction> dateFrom(LocalDate from) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("date"), from);
    }

    public static Specification<Transaction> dateTo(LocalDate to) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("date"), to);
    }

    public static Specification<Transaction> hasType(TransactionType type) {
        return (root, query, cb) -> cb.equal(root.get("type"), type);
    }

    public static Specification<Transaction> hasCategory(Long categoryId) {
        return (root, query, cb) -> cb.equal(root.get("category").get("id"), categoryId);
    }

    /** Combines the user condition with only those filters that are not null. */
    public static Specification<Transaction> withFilters(Long userId, LocalDate from, LocalDate to,
                                                         TransactionType type, Long categoryId) {
        Specification<Transaction> spec = belongsToUser(userId);
        if (from != null) {
            spec = spec.and(dateFrom(from));
        }
        if (to != null) {
            spec = spec.and(dateTo(to));
        }
        if (type != null) {
            spec = spec.and(hasType(type));
        }
        if (categoryId != null) {
            spec = spec.and(hasCategory(categoryId));
        }
        return spec;
    }
}
