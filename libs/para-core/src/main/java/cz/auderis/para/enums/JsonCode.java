package cz.auderis.para.enums;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Defines the string value of an enum constant in the generated JSON codec.
 * The input is the text inside a JSON string after a parser has decoded it.
 * The codec does not add or remove quotation marks.
 *
 * <p>For example, {@code @JsonCode(value = "ready", aliases = {"ok", "r"})}
 * accepts all three strings and always writes {@code "ready"}. The processor
 * also recognizes Jackson's {@code JsonProperty} and {@code JsonAlias} on
 * constants when this annotation is absent. Otherwise the constant name is
 * used. The public-code mode uses public identifiers instead.
 *
 * <p>This annotation does not register a serializer with an object mapper.
 * Applications may call the generated methods from their own adapters.
 *
 * @see JsonGenerationMode
 * @since 1.0.0
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.CLASS)
public @interface JsonCode {

    /**
     * Supplies the value emitted by {@code toJson}.
     * @return a nonblank JSON string value
     */
    String value();

    /**
     * Supplies alternative spellings recognized by {@code fromJson}.
     * @return input-only aliases, subject to the selected matching mode
     */
    String[] aliases() default {};
}
