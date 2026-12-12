package cz.auderis.para.enums;

/**
 * Selects the constants included in the public catalogue generated for a
 * coded enum. The catalogue follows declaration order and does not include
 * separate entries for aliases.
 *
 * <p>Use {@link #EXPLICIT} when new constants require an explicit decision
 * before they are listed, or {@link #ALL} when publication is the default.
 * Neither mode restricts which identifiers the codec can decode.
 *
 * @see CodedEnum#generatePublicDescriptorConverter()
 * @see PublicCode#omit()
 * @since 1.0.0
 */
public enum DescriptorGenerationMode {

    /** Omits the descriptor type and the catalogue method. */
    NONE,

    /**
     * Lists only constants annotated with {@link PublicCode} and not
     * omitted. The resulting list may be empty.
     */
    EXPLICIT,

    /**
     * Lists every constant except those explicitly omitted. For a constant
     * without display metadata, its public ID serves as the display name.
     */
    ALL
}
