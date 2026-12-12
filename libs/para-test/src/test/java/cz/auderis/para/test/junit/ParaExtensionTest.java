package cz.auderis.para.test.junit;

import cz.auderis.para.test.id.TestIds;
import cz.auderis.para.test.time.MutableClock;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(ParaExtension.class)
class ParaExtensionTest {

    @RepeatedTest(2)
    void shouldResetFixturesBetweenInvocations(MutableClock clock, MutableClock same, TestIds ids) {
        // Given
        final var reference = new TestIds(0);

        // Then
        assertThat(clock).isSameAs(same);
        assertThat(clock.instant()).isEqualTo(Instant.EPOCH);
        assertThat(ids.next()).isEqualTo(reference.next());
        clock.advance(Duration.ofSeconds(1));
    }
}
