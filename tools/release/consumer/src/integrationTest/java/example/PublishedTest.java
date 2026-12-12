package example;

import cz.auderis.para.spring.ParaClockConfiguration;
import cz.auderis.para.test.pki.PkiFixtures;
import cz.auderis.para.text.TextSeparator;
import example.generated.StateCodec;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.time.Clock;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class PublishedTest {

    @Test
    void shouldHonorBothPackageAndTypeSettings() {
        // Given
        final var separator = new TextSeparator();

        // When
        final String text = separator.next() + StateCodec.toStorage(State.WAITING)
                + separator.next() + StateCodec.toExternal(State.WAITING);

        // Then
        assertThat(text).isEqualTo("P, pending");
    }

    @Test
    void shouldLoadSyntheticIdentity() throws Exception {
        // Given
        final PkiFixtures fixtures = PkiFixtures.fromSystemProperty();

        // When / Then
        assertThat(fixtures.chain("localhost")).hasSize(3);
    }

    @Test
    void shouldSupplyDefaultClock() {
        // Given
        try (var context = new AnnotationConfigApplicationContext(ParaClockConfiguration.class)) {
            // When
            final Clock clock = context.getBean(Clock.class);

            // Then
            assertThat(clock.getZone()).isEqualTo(ZoneId.of("UTC"));
        }
    }
}
