package cz.auderis.para.test.junit;

import org.junit.jupiter.params.converter.ConvertWith;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Converts a seven-character argument into a fresh set of weekdays,
 * ordered from Monday to Sunday. The pattern is {@code MTWTFSS}.
 * A letter selects its day and an underscore omits it. Case is ignored.
 *
 * <p>For example, {@code MTWTF__} selects the working week and
 * {@code _____SS} selects the weekend. Declare the parameter as
 * {@code Set<DayOfWeek>} or {@code EnumSet<DayOfWeek>}. Missing characters,
 * misplaced letters and non-text arguments fail conversion.
 *
 * @since 1.0.0
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@ConvertWith(DayOfWeekSetConverter.class)
public @interface DayOfWeekSet {
}
