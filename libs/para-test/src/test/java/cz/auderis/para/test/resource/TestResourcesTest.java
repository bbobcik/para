package cz.auderis.para.test.resource;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.MalformedInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TestResourcesTest {

    @Test
    void shouldOnlyStripTheLeadingByteOrderMark() throws IOException {
        // Given
        final byte[] data = {(byte) 0xef, (byte) 0xbb, (byte) 0xbf, 65};

        // Then
        assertThat(TestResources.utf8(data, true)).isEqualTo("A");
        assertThat(TestResources.utf8(data, false)).isEqualTo("\uFEFFA");
    }

    @Test
    void shouldRejectMalformedText() {
        // Given
        final byte[] data = {(byte) 0xff};

        // When / Then
        assertThatThrownBy(() -> TestResources.utf8(data, true)).isInstanceOf(MalformedInputException.class);
    }

    @Test
    void shouldIdentifyMissingFixture() {
        // When / Then
        assertThatThrownBy(() -> TestResources.bytes(getClass(), "missing.txt"))
                .isInstanceOf(IOException.class).hasMessageContaining("missing.txt");
    }
}
