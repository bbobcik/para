package cz.auderis.para.test.junit;

import cz.auderis.para.test.id.TestIds;
import cz.auderis.para.test.pki.PkiFixtures;
import cz.auderis.para.test.time.MutableClock;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;

import java.time.Instant;
import java.time.ZoneOffset;

/**
 * Resolves Para fixtures for Jupiter test methods and their per-test
 * lifecycle methods. Register with {@code @ExtendWith(ParaExtension.class)}.
 * Each invocation, including each parameterized row, gets a fresh store.
 * Parameters of the same type share a fixture within that invocation.
 *
 * <p>A {@link MutableClock} starts at the Unix epoch in UTC and
 * {@link TestIds} uses seed zero. A {@link PkiFixtures} parameter requires
 * the Gradle fixture directory property. The directory is consulted only
 * when a test requests that type.
 *
 * <p>The extension does not inject constructor parameters or replace beans
 * in a Spring context. Select one source of time for each test.
 *
 * @since 1.0.0
 */
public final class ParaExtension implements ParameterResolver {

    /** Creates a stateless resolver. All fixture state lives in Jupiter's store. */
    public ParaExtension() {
    }

    /** {@inheritDoc} */
    @Override
    public boolean supportsParameter(ParameterContext parameterContext, ExtensionContext extensionContext) {
        final Class<?> type = parameterContext.getParameter().getType();
        return extensionContext.getTestMethod().isPresent()
                && !(parameterContext.getDeclaringExecutable() instanceof java.lang.reflect.Constructor<?>)
                && (type == MutableClock.class || type == TestIds.class || type == PkiFixtures.class);
    }

    /** {@inheritDoc} */
    @Override
    public Object resolveParameter(ParameterContext parameterContext, ExtensionContext extensionContext) {
        final ExtensionContext.Namespace namespace = ExtensionContext.Namespace.create(
                ParaExtension.class, extensionContext.getUniqueId());
        final ExtensionContext.Store store = extensionContext.getStore(namespace);
        final Class<?> type = parameterContext.getParameter().getType();
        if (type == MutableClock.class) {
            return store.computeIfAbsent(type, ignored -> new MutableClock(Instant.EPOCH, ZoneOffset.UTC), MutableClock.class);
        }
        if (type == TestIds.class) {
            return store.computeIfAbsent(type, ignored -> new TestIds(0), TestIds.class);
        }
        return store.computeIfAbsent(type, ignored -> PkiFixtures.fromSystemProperty(), PkiFixtures.class);
    }
}
