package com.spendwise.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;

/** A monthly spending limit for one EXPENSE category. */
@Entity
@Table(name = "budgets",
       uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "category_id", "budget_month"}))
public class Budget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * The month as text in the form "2026-12" (easy to store, sort and read).
     * Column is named budget_month because "month" is a reserved word in some databases (H2).
     */
    @Column(name = "budget_month", nullable = false, length = 7)
    private String month;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amountLimit;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    protected Budget() { }

    public Budget(String month, BigDecimal amountLimit, Category category, User user) {
        this.month = month;
        this.amountLimit = amountLimit;
        this.category = category;
        this.user = user;
    }

    public Long getId() { return id; }
    public String getMonth() { return month; }
    public BigDecimal getAmountLimit() { return amountLimit; }
    public Category getCategory() { return category; }
    public User getUser() { return user; }
    public void setId(Long id) { this.id = id; }
    public void setMonth(String month) { this.month = month; }
    public void setAmountLimit(BigDecimal amountLimit) { this.amountLimit = amountLimit; }
    public void setCategory(Category category) { this.category = category; }
}
