package com.spendwise.controller;

import com.spendwise.dto.AlertResponse;
import com.spendwise.entity.User;
import com.spendwise.service.AlertService;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final AlertService alertService;

    public AlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    /** GET /api/alerts  or  GET /api/alerts?unreadOnly=true */
    @GetMapping
    public List<AlertResponse> list(@AuthenticationPrincipal User user,
                                    @RequestParam(defaultValue = "false") boolean unreadOnly) {
        return alertService.list(user, unreadOnly);
    }

    @PatchMapping("/{id}/read")
    public AlertResponse markAsRead(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return alertService.markAsRead(user, id);
    }
}
