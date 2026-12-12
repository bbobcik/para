package cz.auderis.para.enums;

/**
 * Determines whether the processor generates an optional part of a coded
 * enum's converter. Each option is resolved separately, starting with the
 * enum declaration and then consulting its enclosing package.
 *
 * <p>For example, a package can enable Jakarta Persistence adapters by
 * default. An enum in that package can opt out with
 * {@code @CodedEnum(generateJpaConverter = GenerationMode.DISABLED)}.
 * Other annotated enums inherit the package choice. Enums without
 * {@link CodedEnum} do not participate in generation.
 *
 * <p>If both declarations leave an option unspecified, its built-in
 * behavior applies. Storage conversion is enabled and Jakarta Persistence
 * adapters are disabled. The processor checks compatibility after it has
 * resolved both options. An enabled persistence adapter requires storage
 * conversion.
 *
 * @see CodedEnum#generateDbConverter()
 * @see CodedEnum#generateJpaConverter()
 * @since 1.0.0
 */
public enum GenerationMode {

    /**
     * Uses the package setting when applied to an enum. On a package, or
     * when the package has no setting, uses the option's built-in behavior.
     * Specifying this value has the same effect as omitting the member.
     */
    INHERIT,

    /** Requests generation regardless of any inherited setting. */
    ENABLED,

    /** Suppresses generation regardless of any inherited setting. */
    DISABLED
}
