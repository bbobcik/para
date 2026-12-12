package cz.auderis.para.test.junit;

import org.junit.jupiter.params.converter.ConvertWith;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Decodes one argument into a fresh byte array using the basic Base64
 * alphabet. For example, {@code AQID} yields the bytes 1, 2 and 3.
 *
 * <p>An empty string yields an empty array. Null input, embedded whitespace
 * and invalid encodings fail conversion. The URL-safe alphabet is not used.
 *
 * @see java.util.Base64#getDecoder()
 *
 * @since 1.0.0
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@ConvertWith(Base64BytesConverter.class)
public @interface Base64Bytes {
}
