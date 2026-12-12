package cz.auderis.para.enums;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Assigns a stable storage key to an enum constant. The generated
 * {@code toStorage} method returns the key verbatim. The inverse lookup is
 * case-sensitive and does not consult JSON or public aliases.
 *
 * <p>For example, {@code @DatabaseCode("R")} on {@code READY} allows the
 * constant to be renamed without rewriting existing rows. Leave the fallback
 * disabled if an unexpected key indicates damaged or incompatible data.
 *
 * @see CodedEnum#generateDbConverter()
 * @since 1.0.0
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.CLASS)
public @interface DatabaseCode {

    /**
     * Specifies the representation used in both directions.
     * @return the nonblank key, unique among storage keys of this enum
     */
    String value();

    /**
     * Selects this constant when a non-null input has no storage mapping.
     * At most one constant may be selected. Writing the selected constant
     * emits its declared key, so the original unknown key is lost.
     *
     * @return whether this constant represents unknown storage keys
     */
    boolean isFallbackDefault() default false;
}
