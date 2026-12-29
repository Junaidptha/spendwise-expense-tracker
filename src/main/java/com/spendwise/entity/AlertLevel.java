package com.spendwise.entity;

/** Which limit a budget alert is about. */
public enum AlertLevel {
    /** 80% (or more) of the budget is used. */
    WARNING_80,
    /** More than 100% of the budget is used. */
    EXCEEDED_100
}
