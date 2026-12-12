package cz.auderis.para.test.spring;

import cz.auderis.para.test.time.MutableClock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

/**
 * Imports the test clock and registers a primary {@link TestTaskScheduler}
 * driven by that clock. Use this configuration for Spring tests of one-shot
 * and fixed-rate tasks. The application still controls whether annotation-
 * based scheduling is enabled.
 *
 * <p>Clock and scheduled jobs live as long as the test context. Cancel
 * recurring tasks before reusing a context across independent tests.
 * Import only {@link TestClockConfiguration} to keep a real scheduler.
 *
 * @since 1.0.0
 */
@Configuration(proxyBeanMethods = false)
@Import(TestClockConfiguration.class)
public class TestSchedulingConfiguration {

    /** Creates the configuration without advancing the clock. */
    public TestSchedulingConfiguration() {
    }

    @Bean
    @Primary
    TestTaskScheduler paraTestTaskScheduler(MutableClock clock) {
        return new TestTaskScheduler(clock);
    }
}
