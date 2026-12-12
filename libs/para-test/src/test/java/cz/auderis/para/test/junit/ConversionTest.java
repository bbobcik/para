package cz.auderis.para.test.junit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.Reader;
import java.io.InputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConversionTest {

    @ParameterizedTest
    @CsvSource(textBlock = """
            message.txt, /cz/auderis/para/test/junit/message.txt
            """)
    void shouldLoadRelativeAndAbsolutePaths(@LocalResource String relative,
                                            @LocalResource Reader absolute) throws Exception {
        // Then
        assertThat(relative.strip()).isEqualTo("Příliš žluťoučký");
        final var copy = new StringWriter();
        absolute.transferTo(copy);
        assertThat(copy.toString()).isEqualTo(relative);
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            message.txt, message.txt
            """)
    void shouldPreserveBinaryResources(@LocalResource(anchor = ConversionTest.class) byte[] data,
                                       @LocalResource InputStream stream) throws Exception {
        // Then
        assertThat(stream.readAllBytes()).isEqualTo(data);
        final String text = new String(data, StandardCharsets.UTF_8);
        assertThat(text.strip()).isEqualTo("Příliš žluťoučký");
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            AQID, MTWTF__, 5
            AQID, _____ss, 2
            """)
    void shouldDecodeBinaryAndWeekdayInputs(@Base64Bytes byte[] bytes, @DayOfWeekSet Set<DayOfWeek> days, int count) {
        // Then
        assertThat(bytes).containsExactly(1, 2, 3);
        assertThat(days).hasSize(count);
    }

    @Test
    void shouldRejectInvalidWeekdayPosition() {
        // Given
        final var converter = new DayOfWeekSetConverter();

        // When / Then
        assertThatThrownBy(() -> converter.convert("T______", Set.class))
                .hasMessageContaining("position 1");
    }
}
