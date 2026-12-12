package cz.auderis.para.test.id;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TestIdsTest {

    @Test
    void shouldReplayTheSameSequenceAfterReset() {
        // Given
        final var ids = new TestIds(42);
        final UUID first = ids.next();
        final UUID second = ids.next();

        // When
        ids.reset();

        // Then
        assertThat(ids.next()).isEqualTo(first);
        assertThat(ids.next()).isEqualTo(second).isNotEqualTo(first);
    }
}
