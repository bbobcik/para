package cz.auderis.para.test.junit;

import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Sets one system property for a Jupiter test invocation, including its
 * user-defined setup and teardown methods. The previous value is restored
 * even if the test fails. An absent value is cleared on exit.
 *
 * <p>For example, {@code @WithSystemProperty(name = "example.mode", value = "offline")}
 * selects a mode for one test. The annotation requests Jupiter's system
 * properties resource lock. Other tests touching global properties must
 * participate in the same locking protocol. The lock cannot isolate
 * unrelated application threads or independent launcher sessions.
 *
 * @since 1.0.0
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ResourceLock(Resources.SYSTEM_PROPERTIES)
@ExtendWith(SystemPropertyExtension.class)
public @interface WithSystemProperty {

    /** {@return the nonempty property key} */
    String name();

    /** {@return the temporary value, possibly empty} */
    String value();
}
