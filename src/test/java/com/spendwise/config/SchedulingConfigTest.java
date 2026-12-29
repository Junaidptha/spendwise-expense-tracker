package com.spendwise.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** The scheduler can be switched off with app.scheduler.enabled=false. */
class SchedulingConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(SchedulingConfig.class);

    @Test
    void enabledByDefault() {
        runner.run(context -> assertThat(context).hasSingleBean(SchedulingConfig.class));
    }

    @Test
    void enabledWhenPropertyIsTrue() {
        runner.withPropertyValues("app.scheduler.enabled=true")
                .run(context -> assertThat(context).hasSingleBean(SchedulingConfig.class));
    }

    @Test
    void disabledWhenPropertyIsFalse() {
        runner.withPropertyValues("app.scheduler.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(SchedulingConfig.class));
    }
}
