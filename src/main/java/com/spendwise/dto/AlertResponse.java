package com.spendwise.dto;

import com.spendwise.entity.Alert;
import com.spendwise.entity.AlertLevel;
import java.time.LocalDateTime;

public record AlertResponse(Long id, String message, AlertLevel level, boolean read, LocalDateTime createdAt,
                            String categoryName, String month) {

    public static AlertResponse from(Alert a) {
        return new AlertResponse(a.getId(), a.getMessage(), a.getLevel(), a.isRead(), a.getCreatedAt(),
                a.getBudget().getCategory().getName(), a.getBudget().getMonth());
    }
}
