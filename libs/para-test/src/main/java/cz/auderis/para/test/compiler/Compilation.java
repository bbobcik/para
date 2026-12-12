package cz.auderis.para.test.compiler;

import java.util.List;
import java.util.Map;

/**
 * The error diagnostics from a single invocation of {@link SourceCompiler}.
 * An empty list indicates successful compilation. Notes and warnings are
 * excluded, so the absence of errors does not imply the absence of warnings.
 *
 * <p>Messages use the root locale and retain compiler order. Their exact
 * wording can vary between compiler versions. When checking a processor
 * diagnostic, prefer the portion of the message owned by the processor.
 *
 * @param errors the immutable list of error messages
 * @param generatedSources generated Java text keyed by slash-separated paths relative to the output root
 * @since 1.0.0
 */
public record Compilation(
        List<String> errors,
        Map<String, String> generatedSources
) {
    /**
     * Creates a diagnostic-only result.
     * @param errors the messages to retain
     * @throws NullPointerException if the list or any message is null
     */
    public Compilation(List<String> errors) {
        this(errors, Map.of());
    }

    /**
     * Creates a result by copying the supplied messages in iteration order.
     * Subsequent modifications to the supplied list do not affect this result.
     *
     * @param errors the messages to retain
     * @param generatedSources a snapshot of generated sources, excluding input units
     * @throws NullPointerException if any argument, message, path or source is null
     */
    public Compilation {
        generatedSources = Map.copyOf(generatedSources);
        errors = List.copyOf(errors);
    }
}
