package cz.auderis.para.spring;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Supplies a system {@link Clock} when an application has not defined one.
 * Register this configuration after the application's own clock definitions
 * so that Spring Boot can evaluate the missing-bean condition against them.
 *
 * <p>The fallback uses UTC unless the Spring environment supplies
 * {@code para.clock.zone}. For example, the following property makes local
 * dates derived from the clock follow the rules for Prague:
 *
 * <pre>{@code
 * para.clock.zone=Europe/Prague
 * }</pre>
 *
 * <p>The zone is resolved by {@link ZoneId#of(String)} when the bean is
 * created. An invalid zone prevents creation of the fallback. The selected
 * zone affects local date and time calculations without changing the JVM
 * default zone or the instant represented by the clock.
 *
 * <p>Registering this class is explicit. Merely adding the dependency does
 * not install the bean. A consumer can inject {@code Clock} into a service
 * and substitute a fixed clock in tests.
 *
 * @see Clock#system(ZoneId)
 * @since 1.0.0
 */
@Configuration(proxyBeanMethods = false)
public class ParaClockConfiguration {

    /**
     * Creates the configuration. Zone resolution is deferred until the
     * fallback bean is requested by the application context.
     */
    public ParaClockConfiguration() {
    }

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    Clock paraClock(@Value("${para.clock.zone:UTC}") String zone) {
        final ZoneId zoneId = ZoneId.of(zone);
        return Clock.system(zoneId);
    }
}
