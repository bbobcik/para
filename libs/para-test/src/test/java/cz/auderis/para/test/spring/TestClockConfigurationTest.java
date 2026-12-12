package cz.auderis.para.test.spring;

import cz.auderis.para.test.time.MutableClock;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TestClockConfigurationTest {

    @Test
    void shouldAdvanceTheInjectedClock() {
        // Given
        try (var context = new AnnotationConfigApplicationContext(TestClockConfiguration.class)) {
            final Clock injected = context.getBean(Clock.class);

            // When
            context.getBean(MutableClock.class).advance(Duration.ofMinutes(2));

            // Then
            assertThat(injected.instant()).isEqualTo(Instant.EPOCH.plusSeconds(120));
        }
    }
}
