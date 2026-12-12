package cz.auderis.para.test.spring;

import cz.auderis.para.test.time.MutableClock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.time.Instant;
import java.time.ZoneOffset;

/**
 * Supplies a primary {@link MutableClock} for a Spring test context.
 * Import this configuration into the test context when application code
 * obtains the time through an injected {@link java.time.Clock}.
 *
 * <p>The bean starts at {@link Instant#EPOCH} in UTC. A test may obtain it
 * by its concrete type and call {@link MutableClock#advance}. Components
 * that receive the same clock through the abstract type observe the change.
 * Calls to the system clock and real schedulers are unaffected.
 *
 * <pre>{@code
 * try (var context = new AnnotationConfigApplicationContext(TestClockConfiguration.class)) {
 *     Clock clock = context.getBean(Clock.class);
 *     context.getBean(MutableClock.class).advance(Duration.ofMinutes(2));
 *     assertThat(clock.instant()).isEqualTo(Instant.EPOCH.plusSeconds(120));
 * }
 * }</pre>
 *
 * <p>One clock is created per application context. Reusing the context
 * also reuses the instant and registered listeners. Use separate contexts
 * when tests require independent timelines. Avoid registering another
 * primary clock in the same context.
 *
 * @since 1.0.0
 */
@Configuration(proxyBeanMethods = false)
public class TestClockConfiguration {

    /**
     * Creates the configuration. Spring constructs the clock when it
     * creates the singleton bean in the application context.
     */
    public TestClockConfiguration() {
    }

    @Bean
    @Primary
    MutableClock paraTestClock() {
        return new MutableClock(Instant.EPOCH, ZoneOffset.UTC);
    }
}
