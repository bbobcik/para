/**
 * Explicit Spring configuration for deterministic tests.
 *
 * <p>Choose {@link cz.auderis.para.test.spring.TestClockConfiguration} to
 * control time alone or {@link cz.auderis.para.test.spring.TestSchedulingConfiguration}
 * to run scheduled tasks with the clock. Each application context owns its
 * own timeline. For Jupiter integration with Spring Test, see
 * {@link cz.auderis.para.test.spring.IntegrationTestCases}.
 *
 * @since 1.0.0
 */
package cz.auderis.para.test.spring;
