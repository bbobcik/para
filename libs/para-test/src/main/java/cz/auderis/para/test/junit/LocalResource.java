package cz.auderis.para.test.junit;

import org.junit.jupiter.params.converter.ConvertWith;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Loads a classpath fixture named by a JUnit argument. For example,
 * {@code @LocalResource String document} converts a CSV cell containing
 * {@code order.xml} into the contents of that file in the test package.
 * Prefix the path with {@code /} for an absolute lookup.
 *
 * <p>Use {@code String} or {@link java.io.Reader} for strict UTF-8 text,
 * and {@code byte[]} or {@link java.io.InputStream} for the original bytes.
 * Each argument owns an independent in-memory copy. Missing files, invalid
 * text, blank names and unsupported parameter types fail conversion.
 *
 * @see cz.auderis.para.test.resource.TestResources
 *
 * @since 1.0.0
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@ConvertWith(LocalResourceConverter.class)
public @interface LocalResource {

    /**
     * Selects the class used to resolve the resource.
     * @return the anchor or {@code void.class} to use the declaring test class
     */
    Class<?> anchor() default void.class;

    /**
     * Controls whether a single leading UTF-8 byte-order mark is removed.
     * @return whether to strip the mark from text arguments
     */
    boolean stripBom() default false;
}
