package cz.auderis.para.test.junit;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.DayOfWeek;
import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

class EnumSetSourceTest {

    @ParameterizedTest
    @CsvSource(textBlock = """
            *,                  7
            -,                  0
            MONDAY+WEDNESDAY,   2
            ~SATURDAY+SUNDAY,   5
            """)
    void shouldDecodeSets(@EnumSetSpec(DayOfWeek.class) EnumSet<DayOfWeek> days, int count) {
        // Then
        assertThat(days).hasSize(count);
    }
}
