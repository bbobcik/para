package cz.auderis.para.test.junit;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.converter.ArgumentConversionException;
import org.junit.jupiter.params.converter.TypedArgumentConverter;

import java.util.Base64;

class Base64BytesConverter extends TypedArgumentConverter<String, byte[]> {

    Base64BytesConverter() {
        super(String.class, byte[].class);
    }

    @Override
    protected byte[] convert(@Nullable String input) {
        if (input == null) {
            throw new ArgumentConversionException("Expected Base64 text for byte[]");
        }
        try {
            return Base64.getDecoder().decode(input);
        } catch (IllegalArgumentException failure) {
            throw new ArgumentConversionException("Invalid basic Base64 encoding for byte[]", failure);
        }
    }
}
