package cz.auderis.para.test.junit;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.platform.engine.discovery.DiscoverySelectors;
import org.junit.platform.launcher.LauncherDiscoveryRequest;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class SessionResourceTest {

    private static final String PROPERTY = "para.tests.scoped.property";
    private static final String FAILURE = "para.tests.simulate.failure";

    @Test
    void shouldReleaseOnlyAtSessionCloseAndRestorePropertiesAfterFailure() {
        // Given
        final String original = System.getProperty(PROPERTY);
        final var listener = new SummaryGeneratingListener();
        final LauncherDiscoveryRequest request = LauncherDiscoveryRequestBuilder.request()
                .selectors(DiscoverySelectors.selectClass(Example.class))
                .configurationParameter(FAILURE, "true")
                .build();
        Example.started.set(0);
        Example.closed.set(0);

        // When
        try (var session = LauncherFactory.openSession()) {
            session.getLauncher().execute(request, listener);
            assertThat(listener.getSummary().getTestsSucceededCount()).isOne();
            assertThat(listener.getSummary().getFailures()).hasSize(1);
            assertThat(listener.getSummary().getFailures().getFirst().getException()).hasMessage("intentional");
            assertThat(Example.started.get()).isOne();
            assertThat(Example.closed.get()).isZero();
        }

        // Then
        assertThat(Example.closed.get()).isOne();
        assertThat(System.getProperty(PROPERTY)).isEqualTo(original);
    }

    @OrderedExecution
    static class Example {
        private static final AtomicInteger started = new AtomicInteger();
        private static final AtomicInteger closed = new AtomicInteger();

        @RegisterExtension
        static final SessionResource<Fixture> RESOURCE = new SessionResource<>(Fixture.class, Fixture::new);

        // Gradle also discovers this class on its own. Only the nested launcher requests a failure.
        @RegisterExtension
        static final AfterTestExecutionCallback FAULT = context -> {
            if (context.getConfigurationParameter(FAILURE).isPresent()
                    && context.getRequiredTestMethod().isAnnotationPresent(WithSystemProperty.class)) {
                throw new IllegalStateException("intentional");
            }
        };

        @Test
        @Order(1)
        @WithSystemProperty(name = PROPERTY, value = "temporary")
        void shouldApplyTemporaryValue(Fixture fixture) {
            fixture.visited = true;
            assertThat(System.getProperty(PROPERTY)).isEqualTo("temporary");
        }

        @Test
        @Order(2)
        void shouldReuseResource(Fixture fixture) {
            assertThat(fixture.visited).isTrue();
        }
    }

    static class Fixture implements AutoCloseable {
        private boolean visited;

        Fixture() {
            Example.started.incrementAndGet();
        }

        @Override
        public void close() {
            Example.closed.incrementAndGet();
        }
    }
}
