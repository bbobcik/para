package cz.auderis.para.test.spring;

import cz.auderis.para.test.time.MutableClock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ContextConfiguration;

import java.time.Duration;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTestCases
@ContextConfiguration(classes = TestSchedulingConfiguration.class)
class IntegrationTestCasesTest {

    @Test
    void shouldWireSchedulerToTheContextClock(@Autowired ApplicationContext context) {
        // Given
        final TestTaskScheduler scheduler = context.getBean(TestTaskScheduler.class);
        final var ticks = new AtomicInteger();
        final ScheduledFuture<?> future = scheduler.scheduleAtFixedRate(ticks::incrementAndGet, Duration.ofSeconds(1));

        // When
        context.getBean(MutableClock.class).advance(Duration.ofSeconds(3));
        future.cancel(false);

        // Then
        assertThat(ticks.get()).isEqualTo(3);
        assertThat(context.getEnvironment().getActiveProfiles()).contains("test", "integrationTest");
    }
}
