package com.spendwise.scheduler;

import com.spendwise.service.MonthlySummaryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Runs by itself on a timer. The cron text comes from the properties file:
 * "0 0 8 1 * *" = at second 0, minute 0, hour 8, on day 1 of every month, any weekday (server time zone).
 */
@Component
public class MonthlySummaryScheduler {

    private static final Logger log = LoggerFactory.getLogger(MonthlySummaryScheduler.class);

    private final MonthlySummaryService monthlySummaryService;

    public MonthlySummaryScheduler(MonthlySummaryService monthlySummaryService) {
        this.monthlySummaryService = monthlySummaryService;
    }

    @Scheduled(cron = "${app.scheduler.monthly-summary-cron}")
    public void sendMonthlySummaries() {
        log.info("Monthly summary job started");
        monthlySummaryService.sendLastMonthSummaries();
    }
}
