package cz.auderis.para.test.time;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * A clock whose instant changes only when a test advances it.
 * Use this clock to exercise time-dependent code without waiting for wall
 * time to elapse. A clock remains at its initial instant until the first
 * call to {@link #advance(Duration)}.
 *
 * <p>Each clock created by the public constructor owns an independent
 * timeline. A clock obtained from {@link #withZone(ZoneId)} views that same
 * timeline in another time zone. For example, a test of a deadline can
 * advance time through either view:
 *
 * <pre>{@code
 * MutableClock utc = new MutableClock(Instant.EPOCH, ZoneOffset.UTC);
 * Clock local = utc.withZone(ZoneId.of("Europe/Prague"));
 * Instant deadline = local.instant().plusSeconds(60);
 * utc.advance(Duration.ofMinutes(1));
 * boolean due = !local.instant().isBefore(deadline);  // true
 * }</pre>
 *
 * <p>The clock measures elapsed time. Advancing by one hour adds exactly
 * 3,600 seconds to the instant, even if a daylight-saving transition
 * causes the local time to skip or repeat an hour.
 *
 * <p>Other threads can read the current instant. Confine advances and
 * listener registration on all views to one controlling thread. Give
 * independent tests separate timelines. Listeners remain registered for
 * the lifetime of the timeline.
 *
 * @see Clock#fixed(Instant, ZoneId)
 * @since 1.0.0
 */
public final class MutableClock extends Clock {

    private final AtomicReference<Instant> current;
    private final ZoneId zone;
    private final List<Consumer<Instant>> listeners;

    /**
     * Creates a clock at the specified instant with no listeners.
     * The zone determines how local dates and times are derived from the
     * instant. It has no effect on the duration of an advance.
     *
     * @param initial the first instant the clock returns
     * @param zone the time zone used to interpret the instant
     * @throws NullPointerException if either argument is null
     */
    public MutableClock(Instant initial, ZoneId zone) {
        this.current = new AtomicReference<>(Objects.requireNonNull(initial, "initial"));
        this.zone = Objects.requireNonNull(zone, "zone");
        this.listeners = new ArrayList<>();
    }

    private MutableClock(MutableClock source, ZoneId zone) {
        this.current = source.current;
        this.zone = Objects.requireNonNull(zone, "zone");
        this.listeners = source.listeners;
    }

    /**
     * Reads the current instant without advancing the timeline.
     * @return the instant shared by all zone views
     */
    @Override
    public Instant instant() {
        return current.get();
    }

    /**
     * Returns the zone used to convert instants into local date-time values.
     * @return this view's time zone
     */
    @Override
    public ZoneId getZone() {
        return zone;
    }

    /**
     * Creates a view with a different time zone. Advances and callbacks
     * are shared with this clock. To take a snapshot instead, pass the
     * current instant and the desired zone to {@link Clock#fixed}.
     *
     * @param newZone the zone of the returned view
     * @return a clock sharing the current timeline
     * @throws NullPointerException if the zone is null
     */
    @Override
    public MutableClock withZone(ZoneId newZone) {
        return new MutableClock(this, newZone);
    }

    /**
     * Registers a callback to run after each successful change of time.
     * The callback receives the new instant, regardless of which view was
     * used to advance the clock.
     *
     * <p>Callbacks run synchronously in registration order. Registering the
     * same callback twice causes two invocations. A callback added during
     * notification first participates in the next advance. Callbacks should
     * not themselves advance the clock.
     *
     * @param listener the callback to register
     * @throws NullPointerException if the callback is null
     * @see #advance(Duration)
     */
    public void onChange(Consumer<Instant> listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    /**
     * Advances this timeline by the specified duration and notifies its
     * listeners. A zero duration triggers notification at the current
     * instant. A negative duration is rejected before the timeline changes.
     *
     * <p>The new instant is visible before the first callback runs. If a
     * callback throws, the exception propagates, the remaining callbacks
     * are skipped and the clock retains the new instant.
     *
     * @param duration the non-negative amount of elapsed time to add
     * @throws NullPointerException if the duration is null
     * @throws IllegalArgumentException if the duration is negative
     * @throws java.time.DateTimeException if the result exceeds the instant range
     * @throws ArithmeticException if the calculation overflows
     * @see #onChange(Consumer)
     */
    public void advance(Duration duration) {
        Objects.requireNonNull(duration, "duration");
        if (duration.isNegative()) {
            throw new IllegalArgumentException("Cannot advance by a negative duration");
        }
        final Instant next = instant().plus(duration);
        current.set(next);
        for (final Consumer<Instant> listener : List.copyOf(listeners)) {
            listener.accept(next);
        }
    }
}
