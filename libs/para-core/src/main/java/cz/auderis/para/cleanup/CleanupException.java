package cz.auderis.para.cleanup;

import java.io.Serial;

/**
 * Indicates that one or more actions failed while closing a {@link CleanupStack}.
 *
 * <p>Each exception is available through {@link #getSuppressed()} in the
 * order in which the actions failed. When a try-with-resources body also
 * fails, this aggregate is itself suppressed on the exception from the body.
 *
 * @since 1.0.0
 */
public final class CleanupException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    CleanupException() {
        super("One or more cleanup actions failed");
    }

}
