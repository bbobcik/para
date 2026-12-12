package cz.auderis.para.test.junit;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.params.converter.ArgumentConversionException;
import org.junit.jupiter.params.converter.ArgumentConverter;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

class EnumSetConverter implements ArgumentConverter {

    @Override
    public Object convert(@Nullable Object source, ParameterContext context) {
        final EnumSetSpec spec = context.findAnnotation(EnumSetSpec.class).orElseThrow();
        if (!(source instanceof String input)) {
            throw new ArgumentConversionException("Expected a text enum-set specification");
        }
        final String text = input.strip();
        final EnumSet<?> all = completeSet(spec.value().getEnumConstants());
        if (text.equals("*")) {
            return all;
        }
        if (text.equals("-")) {
            all.clear();
            return all;
        }
        final boolean exclude = text.startsWith("~");
        final String names = exclude ? text.substring(1) : text;
        final Set<String> selected = new HashSet<>();
        for (final String part : names.split("[+]", -1)) {
            selected.add(part.strip());
        }
        all.removeIf(item -> selected.remove(item.name()) == exclude);
        if (!selected.isEmpty()) {
            throw new ArgumentConversionException("Unknown enum constants: " + selected);
        }
        return all;
    }

    private static EnumSet<?> completeSet(Enum<?>[] constants) {
        if (constants.length == 0) {
            throw new ArgumentConversionException("Expected a nonempty enum");
        }
        return EnumSet.allOf(constants[0].getDeclaringClass());
    }
}
