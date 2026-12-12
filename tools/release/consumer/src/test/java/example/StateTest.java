package example;

import example.generated.StateCodec;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StateTest {

    @Test
    void shouldDecodeStorageCode() {
        // When
        final State state = StateCodec.fromStorage("P");

        // Then
        assertThat(state).isSameAs(State.WAITING);
    }
}
