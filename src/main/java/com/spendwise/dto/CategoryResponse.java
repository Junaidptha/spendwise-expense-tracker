package com.spendwise.dto;

import com.spendwise.entity.Category;
import com.spendwise.entity.TransactionType;

public record CategoryResponse(Long id, String name, TransactionType type) {

    /** Converts an entity to the object we send to the client. */
    public static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getType());
    }
}
