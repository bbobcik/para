package cz.auderis.para.test.spring;

import cz.auderis.para.test.time.MutableClock;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.Trigger;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.concurrent.Delayed;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * A synchronous Spring scheduler driven by a {@link MutableClock}.
 * Register tasks and advance the clock on one test thread. No worker
 * threads are created and no task is invoked merely by registering it.
 *
 * <p>On each advance, tasks with deadlines at or before the new instant
 * run in deadline order. Registration order breaks ties. A periodic
 * task runs once for every elapsed period. Callbacks see the clock's
 * final instant, even when processing earlier deadlines.
 *
 * <pre>{@code
 * MutableClock clock = new MutableClock(Instant.EPOCH, ZoneOffset.UTC);
 * TestTaskScheduler scheduler = new TestTaskScheduler(clock);
 * AtomicInteger ticks = new AtomicInteger();
 * scheduler.scheduleAtFixedRate(ticks::incrementAndGet, Duration.ofSeconds(1));
 * clock.advance(Duration.ofSeconds(3));  // three invocations
 * }</pre>
 *
 * <p>Cancel a future to prevent further invocations. A failed task stops
 * recurring and records its exception in the future. Do not block on a
 * pending future from the advancing thread. Advancing the clock from a
 * callback is unsupported. Fixed delay and trigger scheduling are outside
 * this scheduler's contract.
 *
 * @since 1.0.0
 */
public final class TestTaskScheduler implements TaskScheduler {

    private final MutableClock clock;
    private final int limit;
    private final PriorityQueue<Job> jobs = new PriorityQueue<>();
    private long sequence;
    private boolean running;

    /**
     * Attaches a scheduler with a limit of 10,000 invocations per advance.
     * @param clock the timeline that drives execution
     * @throws NullPointerException if the clock is null
     */
    public TestTaskScheduler(MutableClock clock) {
        this(clock, 10_000);
    }

    /**
     * Attaches a scheduler for the lifetime of the clock. If more work
     * becomes due than the limit permits, the advance throws
     * {@link IllegalStateException} and unprocessed jobs remain queued.
     * Advance by zero to continue, or cancel the offending task.
     *
     * @param clock the timeline that drives execution
     * @param limit maximum callbacks per advance across all tasks
     * @throws IllegalArgumentException if the limit is not positive
     * @throws NullPointerException if the clock is null
     */
    public TestTaskScheduler(MutableClock clock, int limit) {
        this.clock = Objects.requireNonNull(clock, "clock");
        if (limit < 1) {
            throw new IllegalArgumentException("Expected a positive invocation limit");
        }
        this.limit = limit;
        clock.onChange(this::runDue);
    }

    /** {@inheritDoc} */
    @Override
    public MutableClock getClock() {
        return clock;
    }

    /** {@inheritDoc} A past deadline fires on the next advance, including a zero advance. */
    @Override
    public ScheduledFuture<?> schedule(Runnable task, Instant startTime) {
        return enqueue(task, startTime, Duration.ZERO);
    }

    /** {@inheritDoc} The first deadline is exactly one period after registration. */
    @Override
    public ScheduledFuture<?> scheduleAtFixedRate(Runnable task, Duration period) {
        final Instant first = clock.instant().plus(period);
        return scheduleAtFixedRate(task, first, period);
    }

    /**
     * {@inheritDoc}
     * @throws IllegalArgumentException if the period is zero or negative
     */
    @Override
    public ScheduledFuture<?> scheduleAtFixedRate(Runnable task, Instant startTime, Duration period) {
        if (!Objects.requireNonNull(period, "period").isPositive()) {
            throw new IllegalArgumentException("Expected a positive scheduling period");
        }
        return enqueue(task, startTime, period);
    }

    private Job enqueue(Runnable task, Instant deadline, Duration period) {
        Objects.requireNonNull(task, "task");
        Objects.requireNonNull(deadline, "deadline");
        final var job = new Job(task, deadline, period, sequence++);
        jobs.add(job);
        return job;
    }

    private void runDue(Instant now) {
        if (running) {
            throw new IllegalStateException("Cannot recursively advance a scheduler");
        }
        running = true;
        try {
            int calls = 0;
            while (!jobs.isEmpty() && !jobs.element().deadline.isAfter(now)) {
                if (calls >= limit) {
                    throw new IllegalStateException("Scheduled invocation limit reached: " + limit);
                }
                final Job job = jobs.remove();
                job.fire();
                calls++;
            }
        } finally {
            running = false;
        }
    }

    /**
     * Trigger-based scheduling is unsupported.
     * @throws UnsupportedOperationException always
     */
    @Override
    public ScheduledFuture<?> schedule(Runnable task, Trigger trigger) {
        throw new UnsupportedOperationException("Trigger scheduling requires a real scheduler");
    }

    /**
     * Fixed-delay scheduling is unsupported.
     * @throws UnsupportedOperationException always
     */
    @Override
    public ScheduledFuture<?> scheduleWithFixedDelay(Runnable task, Instant startTime, Duration delay) {
        throw new UnsupportedOperationException("Fixed-delay scheduling requires a real scheduler");
    }

    /**
     * Fixed-delay scheduling is unsupported.
     * @throws UnsupportedOperationException always
     */
    @Override
    public ScheduledFuture<?> scheduleWithFixedDelay(Runnable task, Duration delay) {
        throw new UnsupportedOperationException("Fixed-delay scheduling requires a real scheduler");
    }

    private final class Job extends FutureTask<Void> implements ScheduledFuture<Void> {

        private Instant deadline;
        private final Duration period;
        private final long order;

        private Job(Runnable task, Instant deadline, Duration period, long order) {
            super(task, null);
            this.deadline = deadline;
            this.period = period;
            this.order = order;
        }

        private void fire() {
            if (period.isZero()) {
                run();
            } else if (runAndReset()) {
                try {
                    deadline = deadline.plus(period);
                    jobs.add(this);
                } catch (java.time.DateTimeException | ArithmeticException overflow) {
                    setException(overflow);
                }
            }
        }

        @Override
        public boolean cancel(boolean mayInterruptIfRunning) {
            jobs.remove(this);
            return super.cancel(false);
        }

        @Override
        public long getDelay(TimeUnit unit) {
            final Duration remaining = Duration.between(clock.instant(), deadline);
            return unit.convert(remaining);
        }

        @Override
        public int compareTo(Delayed other) {
            if (other instanceof Job job) {
                final int result = deadline.compareTo(job.deadline);
                return result == 0 ? Long.compare(order, job.order) : result;
            }
            return Long.compare(getDelay(TimeUnit.NANOSECONDS), other.getDelay(TimeUnit.NANOSECONDS));
        }
    }
}
