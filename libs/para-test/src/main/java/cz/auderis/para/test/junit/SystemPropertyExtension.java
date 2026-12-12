package cz.auderis.para.test.junit;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

class SystemPropertyExtension implements BeforeEachCallback, AfterEachCallback {

    private static final ExtensionContext.Namespace NAMESPACE =
            ExtensionContext.Namespace.create(SystemPropertyExtension.class);

    @Override
    public void beforeEach(ExtensionContext context) {
        final WithSystemProperty spec = context.getRequiredTestMethod().getAnnotation(WithSystemProperty.class);
        final String key = spec.name();
        final String previous = System.setProperty(key, spec.value());
        final Runnable restore = () -> {
            if (previous == null) {
                System.clearProperty(key);
            } else {
                System.setProperty(key, previous);
            }
        };
        context.getStore(NAMESPACE).put(context.getUniqueId(), restore);
    }

    @Override
    public void afterEach(ExtensionContext context) {
        final Runnable restore = context.getStore(NAMESPACE).remove(context.getUniqueId(), Runnable.class);
        if (restore != null) {
            restore.run();
        }
    }
}
