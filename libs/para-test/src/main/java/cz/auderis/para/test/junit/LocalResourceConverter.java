package cz.auderis.para.test.junit;

import cz.auderis.para.test.resource.TestResources;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.params.converter.ArgumentConversionException;
import org.junit.jupiter.params.converter.ArgumentConverter;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;

class LocalResourceConverter implements ArgumentConverter {

    @Override
    public Object convert(@Nullable Object source, ParameterContext context) {
        if (!(source instanceof String path) || path.isBlank()) {
            throw new ArgumentConversionException("Expected a nonblank classpath resource name");
        }
        final LocalResource spec = context.findAnnotation(LocalResource.class).orElseThrow();
        final Class<?> anchor = spec.anchor() == void.class
                ? context.getDeclaringExecutable().getDeclaringClass() : spec.anchor();
        final Class<?> target = context.getParameter().getType();
        try {
            final byte[] data = TestResources.bytes(anchor, path);
            if (target == byte[].class) {
                return data;
            }
            if (target == InputStream.class) {
                return new ByteArrayInputStream(data);
            }
            if (target == String.class || target == Reader.class) {
                final String text = TestResources.utf8(data, spec.stripBom());
                return target == Reader.class ? new StringReader(text) : text;
            }
            throw new ArgumentConversionException("Unsupported resource target " + target.getTypeName());
        } catch (IOException failure) {
            throw new ArgumentConversionException("Cannot load " + path + " as " + target.getTypeName(), failure);
        }
    }
}
