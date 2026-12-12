package cz.auderis.para.test.junit;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.converter.ArgumentConversionException;
import org.junit.jupiter.params.converter.SimpleArgumentConverter;

import java.time.DayOfWeek;
import java.util.EnumSet;
import java.util.Set;

class DayOfWeekSetConverter extends SimpleArgumentConverter {

    private static final String PATTERN = "MTWTFSS";

    @Override
    protected Object convert(@Nullable Object source, Class<?> targetType) {
        if (targetType != Set.class && targetType != EnumSet.class) {
            throw new ArgumentConversionException("Expected Set<DayOfWeek> or EnumSet<DayOfWeek>");
        }
        if (!(source instanceof String input) || input.length() != PATTERN.length()) {
            throw new ArgumentConversionException("Expected seven weekday positions MTWTFSS with _ for omissions");
        }
        final EnumSet<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        for (int index = 0; index < PATTERN.length(); index++) {
            final char letter = input.charAt(index);
            if (letter == '_') {
                continue;
            }
            if (Character.toUpperCase(letter) != PATTERN.charAt(index)) {
                throw new ArgumentConversionException("Invalid weekday at position " + (index + 1) + " in " + input);
            }
            days.add(DayOfWeek.of(index + 1));
        }
        return days;
    }
}
