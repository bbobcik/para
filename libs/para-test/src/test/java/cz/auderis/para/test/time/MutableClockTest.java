package cz.auderis.para.test.time;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MutableClockTest {

    @Test
    void shouldShareAdvancesAcrossViewsAndNotifyOnce() {
        // Given
        final var clock = new MutableClock(Instant.EPOCH, ZoneOffset.UTC);
        final var events = new ArrayList<Instant>();
        clock.onChange(events::add);
        final ZoneId zone = ZoneId.of("Europe/Prague");
        final MutableClock view = clock.withZone(zone);

        // When
        view.advance(Duration.ofHours(1));

        // Then
        assertThat(clock.instant()).isEqualTo(Instant.ofEpochSecond(3600));
        assertThat(view.getZone()).isEqualTo(zone);
        assertThat(events).containsExactly(clock.instant());
    }

    @Test
    void shouldRejectBackwardsMovement() {
        // Given
        final var clock = new MutableClock(Instant.EPOCH, ZoneOffset.UTC);

        // When / Then
        assertThatThrownBy(() -> clock.advance(Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
