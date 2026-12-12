package cz.auderis.para.test.spring;

import cz.auderis.para.test.time.MutableClock;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.concurrent.ScheduledFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TestTaskSchedulerTest {

    private final MutableClock clock = new MutableClock(Instant.EPOCH, ZoneOffset.UTC);

    @Test
    void shouldInterleaveCatchUpByDeadlineAndRegistrationOrder() {
        // Given
        final var scheduler = new TestTaskScheduler(clock);
        final var calls = new ArrayList<String>();
        final ScheduledFuture<?> periodic = scheduler.scheduleAtFixedRate(() -> calls.add("tick"), Duration.ofSeconds(1));
        final ScheduledFuture<?> once = scheduler.schedule(() -> calls.add("once"), Instant.ofEpochSecond(2));

        // When
        clock.advance(Duration.ofMillis(999));
        assertThat(calls).isEmpty();
        clock.advance(Duration.ofMillis(2001));
        periodic.cancel(false);
        clock.advance(Duration.ofSeconds(1));

        // Then
        assertThat(calls).containsExactly("tick", "tick", "once", "tick");
        assertThat(periodic.isCancelled()).isTrue();
        assertThat(once.isDone()).isTrue();
    }

    @Test
    void shouldStopFailedPeriodicTasksAndContinueOtherWork() {
        // Given
        final var scheduler = new TestTaskScheduler(clock);
        final ScheduledFuture<?> failed = scheduler.scheduleAtFixedRate(() -> {
            throw new IllegalStateException("test failure");
        }, Duration.ofSeconds(1));
        final ScheduledFuture<?> other = scheduler.schedule(() -> { }, Instant.ofEpochSecond(2));

        // When
        clock.advance(Duration.ofSeconds(3));

        // Then
        assertThat(failed.exceptionNow()).hasMessage("test failure");
        assertThat(other.isDone()).isTrue();
    }

    @Test
    void shouldBoundCatchUpAndAllowCancellation() {
        // Given
        final var scheduler = new TestTaskScheduler(clock, 2);
        final ScheduledFuture<?> task = scheduler.scheduleAtFixedRate(() -> { }, Duration.ofSeconds(1));

        // When / Then
        assertThatThrownBy(() -> clock.advance(Duration.ofSeconds(3)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("limit");
        assertThat(task.cancel(false)).isTrue();
    }
}
