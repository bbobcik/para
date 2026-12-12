package cz.auderis.para.test.junit;

import org.junit.jupiter.params.converter.ConvertWith;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Converts a text argument of a JUnit Jupiter parameterized test to an
 * {@link java.util.EnumSet}. Place this annotation on the parameter that
 * receives the set. The test supplies the enum class because the element
 * type is erased at run time.
 *
 * <p>The following forms are supported:
 * <ul>
 * <li>{@code *} selects all constants.</li>
 * <li>{@code -} selects the empty set.</li>
 * <li>{@code A+B} selects the two named constants.</li>
 * <li>{@code ~A+B} selects all constants except the two named constants.</li>
 * </ul>
 *
 * <p>Names are case-sensitive Java constant names. Surrounding whitespace
 * is ignored. Repeating a name has no effect. Each invocation receives
 * a fresh mutable set in enum declaration order.
 *
 * <pre>{@code
 * @ParameterizedTest
 * @CsvSource({"~SATURDAY+SUNDAY, 5", "MONDAY+FRIDAY, 2", "-, 0"})
 * void shouldCountDays(@EnumSetSpec(DayOfWeek.class) EnumSet<DayOfWeek> days,
 *                      int count) {
 *     assertThat(days).hasSize(count);
 * }
 * }</pre>
 *
 * <p>Conversion fails before the test runs if the argument is null, is
 * not text, contains an empty or unknown name, or names an empty enum.
 *
 * @since 1.0.0
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
@ConvertWith(EnumSetConverter.class)
public @interface EnumSetSpec {

    /**
     * Specifies the constants that form the universe of the set.
     * @return the nonempty enum type matching the parameter's element type
     */
    Class<? extends Enum<?>> value();
}
