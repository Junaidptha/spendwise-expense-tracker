package com.spendwise.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.spendwise.service.DemoDataService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class DemoDataSeederTest {

    private final DemoDataService service = mock(DemoDataService.class);
    private final ApplicationArguments args = mock(ApplicationArguments.class);

    @Test
    void run_callsTheSeedService() {
        when(service.seed()).thenReturn(true);

        new DemoDataSeeder(service).run(args);

        verify(service).seed();
    }

    @Test
    void run_whenDemoUserAlreadyExists_doesNotFail() {
        when(service.seed()).thenReturn(false);

        new DemoDataSeeder(service).run(args);

        verify(service).seed();
    }

    @Test
    void seederIsOnlyActiveWhenTheFlagIsTrue() {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withBean(DemoDataService.class, () -> service)
                .withUserConfiguration(DemoDataSeeder.class);

        runner.withPropertyValues("app.seed-demo-data=true")
                .run(context -> assertThat(context).hasSingleBean(DemoDataSeeder.class));
        runner.withPropertyValues("app.seed-demo-data=false")
                .run(context -> assertThat(context).doesNotHaveBean(DemoDataSeeder.class));
        runner.run(context -> assertThat(context).doesNotHaveBean(DemoDataSeeder.class));
    }
}
