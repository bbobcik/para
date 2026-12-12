package cz.auderis.para.test.resource;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Reads small fixtures from the class path using the lookup rules of
 * {@link Class#getResourceAsStream(String)}. A leading slash starts at the
 * class path root. Other paths are relative to the anchor's package.
 *
 * <p>Each call opens and closes its own stream. The returned array belongs
 * to the caller. This is useful for data stored inside a JAR, which need
 * not have a corresponding path in the local file system.
 *
 * @since 1.0.0
 */
public final class TestResources {

    private TestResources() {
    }

    /**
     * Reads a fixture without interpreting its contents.
     * @param anchor the class used for resource lookup
     * @param path an absolute or package-relative resource name
     * @return all bytes, possibly an empty array
     * @throws IOException if the resource cannot be found, read or closed
     * @throws NullPointerException if either argument is null
     */
    public static byte[] bytes(Class<?> anchor, String path) throws IOException {
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(path, "path");
        try (InputStream input = anchor.getResourceAsStream(path)) {
            if (input == null) {
                throw new FileNotFoundException("Missing resource " + path + " relative to " + anchor.getName());
            }
            return input.readAllBytes();
        }
    }

    /**
     * Decodes UTF-8 strictly, preserving the original line endings.
     * If requested, removes one leading U+FEFF character. A mark anywhere
     * else remains part of the text.
     *
     * @param data the encoded bytes, left unchanged
     * @param stripBom whether to remove a leading byte-order mark
     * @return the decoded text
     * @throws CharacterCodingException if the input is malformed
     * @throws NullPointerException if the data is null
     */
    public static String utf8(byte[] data, boolean stripBom) throws CharacterCodingException {
        Objects.requireNonNull(data, "data");
        final ByteBuffer buffer = ByteBuffer.wrap(data);
        final String text = StandardCharsets.UTF_8.newDecoder().decode(buffer).toString();
        return stripBom && text.startsWith("\uFEFF") ? text.substring(1) : text;
    }
}
