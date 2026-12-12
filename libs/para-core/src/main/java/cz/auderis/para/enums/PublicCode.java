package cz.auderis.para.enums;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Identifies an enum constant to clients and optionally describes it in
 * the generated catalogue. The identifier is a protocol value. The name
 * and description are display text and never participate in lookup.
 *
 * <p>Use {@code @PublicCode(id = "active", aliases = "enabled")} to keep
 * accepting a former public identifier. The generated {@code toExternal}
 * method and catalogue both use {@code "active"}.
 *
 * @see CodedEnum#generatePublicDescriptorConverter()
 * @see JsonGenerationMode#PUBLIC_CODE
 * @since 1.0.0
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.CLASS)
public @interface PublicCode {

    /**
     * Specifies the canonical identifier.
     * @return a nonblank identifier, or the empty string for the Java name
     */
    String id() default "";

    /**
     * Adds legacy identifiers to the public lookup table.
     * @return additional nonblank identifiers accepted only on input
     */
    String[] aliases() default {};

    /**
     * Supplies the display name for the catalogue.
     * @return the display name, or the empty string to display the public ID
     */
    String name() default "";

    /**
     * Describes the meaning of this constant to a client.
     * @return descriptive text, possibly empty
     */
    String description() default "";

    /**
     * Excludes this constant from the catalogue under every generation mode.
     * Conversion still works in both directions. Omission is not access control.
     *
     * @return whether the catalogue should omit this constant
     */
    boolean omit() default false;
}
