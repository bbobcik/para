package cz.auderis.para.cleanup;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/**
 * Closes a dynamically assembled group of resources in reverse order of
 * registration. Each registration schedules one invocation, even when the
 * same object is registered more than once.
 *
 * <p>Register each resource immediately after acquiring it. If acquisition
 * of a later resource fails, a try-with-resources statement still releases
 * the resources acquired so far. A deferred action participates in the
 * same ordering as a registered resource.
 *
 * <pre>{@code
 * try (CleanupStack cleanup = new CleanupStack()) {
 *     Path file = Files.createTempFile("report", ".txt");
 *     cleanup.defer(() -> Files.deleteIfExists(file));
 *     Writer writer = cleanup.register(Files.newBufferedWriter(file));
 *     writer.write("temporary report");
 * }
 * }</pre>
 *
 * <p>The writer closes before the file is deleted. If closing the writer
 * throws an exception, the stack still attempts deletion. See {@link #close()}
 * for the reporting of failures.
 *
 * <p>A stack is intended for use by a single thread. Once closing starts,
 * the stack cannot be reused.
 *
 * @since 1.0.0
 */
public final class CleanupStack implements AutoCloseable {

    private final Deque<AutoCloseable> actions = new ArrayDeque<>();
    private boolean closed;

    /**
     * Creates an open stack with no pending actions.
     */
    public CleanupStack() {
    }

    /**
     * Schedules a resource for closing and returns it for immediate use.
     * The caller remains responsible for the resource if registration fails.
     *
     * @param <T> the resource type
     * @param resource the resource to close
     * @return the supplied resource
     * @throws NullPointerException if {@code resource} is null
     * @throws IllegalStateException if closing has started
     * @see #defer(AutoCloseable)
     */
    public <T extends AutoCloseable> T register(T resource) {
        defer(resource);
        return resource;
    }

    /**
     * Schedules an action to run when this stack closes. The action may
     * throw a checked exception. For example, {@code defer(() -> Files.delete(path))}
     * schedules deletion without requiring an exception handler in the lambda.
     *
     * @param action the action whose {@link AutoCloseable#close()} method to invoke
     * @throws NullPointerException if {@code action} is null
     * @throws IllegalStateException if closing has started
     */
    public void defer(AutoCloseable action) {
        Objects.requireNonNull(action, "action");
        if (closed) {
            throw new IllegalStateException("Cannot register cleanup after closing has started");
        }
        actions.push(action);
    }

    /**
     * Runs the pending actions, starting with the most recently registered.
     * Further calls, including calls made by an action, have no effect.
     *
     * <p>If an action throws an {@link Exception}, processing continues.
     * After the last action, all such exceptions are reported together
     * as suppressed exceptions of a single {@link CleanupException}.
     * An {@link Error} interrupts cleanup and propagates immediately.
     *
     * @throws CleanupException if one or more actions threw an exception
     */
    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        CleanupException failure = null;
        while (!actions.isEmpty()) {
            try {
                actions.pop().close();
            } catch (Exception exception) {
                if (failure == null) {
                    failure = new CleanupException();
                }
                failure.addSuppressed(exception);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

}
