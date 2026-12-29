package com.spendwise.scheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.spendwise.service.MonthlySummaryService;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;

class MonthlySummarySchedulerTest {

    @Test
    void job_callsTheSummaryService() {
        MonthlySummaryService service = mock(MonthlySummaryService.class);

        new MonthlySummaryScheduler(service).sendMonthlySummaries();

        verify(service).sendLastMonthSummaries();
    }

    @Test
    void job_isScheduledWithTheCronFromTheProperties() throws Exception {
        Scheduled scheduled = MonthlySummaryScheduler.class.getMethod("sendMonthlySummaries").getAnnotation(Scheduled.class);

        assertThat(scheduled).isNotNull();
        assertThat(scheduled.cron()).isEqualTo("${app.scheduler.monthly-summary-cron}");
    }

    @Test
    void defaultCron_firesAt8amOnTheFirstOfEveryMonth() {
        CronExpression cron = CronExpression.parse("0 0 8 1 * *");

        assertThat(cron.next(LocalDateTime.of(2026, 12, 13, 10, 0))).isEqualTo(LocalDateTime.of(2027, 1, 1, 8, 0));
        assertThat(cron.next(LocalDateTime.of(2027, 1, 1, 8, 0))).isEqualTo(LocalDateTime.of(2027, 2, 1, 8, 0));
        assertThat(cron.next(LocalDateTime.of(2027, 2, 1, 7, 59))).isEqualTo(LocalDateTime.of(2027, 2, 1, 8, 0));
    }
}
