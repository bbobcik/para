package cz.auderis.para.test.junit;

import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Provides one lazily created, closeable resource per Jupiter launcher
 * session and extension instance. Register a shared instance in a common
 * test base class when several classes use the same resource:
 *
 * <pre>{@code
 * @RegisterExtension
 * static final SessionResource<TestServer> SERVER =
 *         new SessionResource<>(TestServer.class, TestServer::start);
 * }</pre>
 *
 * <p>A test method requesting {@code TestServer} receives the same instance
 * until the launcher session closes. Jupiter 6 manages closing the resource
 * through its store. Leave automatic closing of store values enabled.
 * No global listener is installed. A new Gradle test worker owns a separate
 * session and therefore a separate instance.
 *
 * <p>The resource must tolerate concurrent access if tests run in parallel.
 * The caller remains responsible for isolating mutable data between tests.
 * Register only one resolver per parameter type in a test.
 *
 * @param <T> the exact parameter type supplied by this resolver
 * @since 1.0.0
 */
public final class SessionResource<T extends AutoCloseable> implements ParameterResolver {

    private final Class<T> type;
    private final Supplier<? extends T> factory;
    private final ExtensionContext.Namespace namespace = ExtensionContext.Namespace.create(SessionResource.class, this);

    /**
     * Registers a resource factory without invoking it.
     * @param type exact parameter class to resolve
     * @param factory supplier of a newly initialized, non-null resource
     * @throws NullPointerException if either argument is null
     */
    public SessionResource(Class<T> type, Supplier<? extends T> factory) {
        this.type = Objects.requireNonNull(type, "type");
        this.factory = Objects.requireNonNull(factory, "factory");
    }

    /** {@inheritDoc} */
    @Override
    public boolean supportsParameter(ParameterContext parameterContext, ExtensionContext extensionContext) {
        return parameterContext.getParameter().getType() == type;
    }

    /** {@inheritDoc} */
    @Override
    public T resolveParameter(ParameterContext parameterContext, ExtensionContext extensionContext) {
        final ExtensionContext.Store store = extensionContext.getStore(
                ExtensionContext.StoreScope.LAUNCHER_SESSION, namespace);
        return store.computeIfAbsent(type, ignored -> Objects.requireNonNull(factory.get(), "resource"), type);
    }
}
