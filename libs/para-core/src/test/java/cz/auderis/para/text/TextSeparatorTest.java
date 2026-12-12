package cz.auderis.para.text;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextSeparatorTest {

    @Test
    void shouldSeparateItemsWithACommaAndSpaceByDefault() {
        // Given
        final var separator = new TextSeparator();

        // When
        final String result = separator.next() + "red" + separator.next() + "blue";

        // Then
        assertThat(result).isEqualTo("red, blue");
    }

    @Test
    void shouldUseAnEmptyPrefixForACustomDelimiter() {
        // Given
        final var separator = new TextSeparator("/");

        // When
        final String result = separator.next() + "a" + separator.next() + "b" + separator.next() + "c";

        // Then
        assertThat(result).isEqualTo("a/b/c");
    }

    @Test
    void shouldRestoreThePrefixOnReset() {
        // Given
        final var separator = new TextSeparator(" WHERE ", " AND ");
        final String clause = separator.next() + "active" + separator.next() + "verified";

        // When
        separator.reset();

        // Then
        assertThat(clause).isEqualTo(" WHERE active AND verified");
        assertThat(separator.next()).isEqualTo(" WHERE ");
    }
}
