package cz.auderis.para.spring;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class ParaClockConfigurationTest {

    @Test
    void shouldRespectExistingClock() {
        // Given
        final Clock fixed = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC);
        try (var context = new AnnotationConfigApplicationContext()) {
            context.registerBean(Clock.class, () -> fixed);
            context.register(ParaClockConfiguration.class);

            // When
            context.refresh();

            // Then
            assertThat(context.getBean(Clock.class)).isSameAs(fixed);
        }
    }

    @Test
    void shouldDefaultToUtc() {
        // When
        try (var context = new AnnotationConfigApplicationContext(ParaClockConfiguration.class)) {
            // Then
            assertThat(context.getBean(Clock.class).getZone().normalized()).isEqualTo(ZoneOffset.UTC);
        }
    }
}
