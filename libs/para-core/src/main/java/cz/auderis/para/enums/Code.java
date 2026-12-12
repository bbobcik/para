package cz.auderis.para.enums;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Specifies the storage and external representations of an enum constant
 * together. This compact form is useful when a database and an API both need
 * stable names but the API requires no descriptive metadata.
 *
 * <p>For example, {@code @Code(storage = "P", external = "pending",
 * aliases = "old")} writes {@code "P"} to storage and accepts either
 * {@code "pending"} or {@code "old"} as external input. External output
 * always uses {@code "pending"}. An independent {@link JsonCode} may be
 * supplied on the same constant.
 *
 * <p>Use {@link DatabaseCode} and {@link PublicCode} instead when specifying
 * a storage fallback or a public descriptor. Combining either with this
 * annotation on the same constant is a compilation error.
 *
 * @see CodedEnum
 * @since 1.0.0
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.CLASS)
public @interface Code {

    /**
     * Identifies this constant in persistent storage.
     * @return a unique, nonblank, case-sensitive code
     */
    String storage();

    /**
     * Identifies this constant in the public API.
     * @return the canonical, nonblank public ID
     */
    String external();

    /**
     * Supplies additional public IDs for reading older representations.
     * @return input-only spellings distinct from every public ID and alias
     */
    String[] aliases() default {};
}
