package cz.auderis.para.test.spring;

import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Enables Spring's Jupiter extension and activates the {@code test} and
 * {@code integrationTest} profiles. Supply application configuration with
 * {@link org.springframework.test.context.ContextConfiguration} or the
 * application's usual context bootstrap annotation.
 *
 * <p>The profiles select beans defined by the consumer. Para does not
 * supply database credentials, create a container or choose a shared
 * infrastructure lifecycle. Import {@link TestSchedulingConfiguration}
 * explicitly when the test requires a controlled scheduler.
 *
 * @since 1.0.0
 */
@Inherited
@Target({ElementType.TYPE, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
@ExtendWith(SpringExtension.class)
@ActiveProfiles({"test", "integrationTest"})
public @interface IntegrationTestCases {
}
