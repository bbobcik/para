package cz.auderis.para.enums;

/**
 * Selects the source of the string values used by a generated JSON codec
 * and the matching rule applied when decoding them.
 *
 * <p>For example, given {@code @JsonCode(value = "Ready", aliases = "ok")},
 * both {@link #EXACT} and {@link #LENIENT} accept {@code "ok"} and emit
 * {@code "Ready"}. Only the lenient mode accepts {@code "OK"} unless that
 * spelling is also declared explicitly.
 *
 * @see CodedEnum#generateJsonConverter()
 * @see JsonCode
 * @since 1.0.0
 */
public enum JsonGenerationMode {

    /** Omits both JSON conversion methods from the codec. */
    NONE,

    /**
     * Matches JSON values and aliases case-sensitively. The processor
     * rejects duplicate input spellings, including aliases.
     */
    EXACT,

    /**
     * Tries an exact match first, then compares strings lowercased with
     * {@link java.util.Locale#ROOT}. The processor rejects spellings that
     * identify different constants after this transformation.
     */
    LENIENT,

    /**
     * Uses the same canonical IDs and input aliases as the external
     * representation. This mode ignores JSON-specific annotations and
     * always matches case-sensitively.
     *
     * @see PublicCode
     */
    PUBLIC_CODE
}
