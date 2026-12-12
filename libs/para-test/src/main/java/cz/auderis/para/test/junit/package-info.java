/**
 * Jupiter adapters for parameterized input and test fixture lifetimes.
 *
 * <p>Parameter annotations such as {@link cz.auderis.para.test.junit.LocalResource}
 * convert a single supplied argument. Register
 * {@link cz.auderis.para.test.junit.ParaExtension} for additional parameters
 * created independently for each invocation, or register a
 * {@link cz.auderis.para.test.junit.SessionResource} for an explicitly shared
 * closeable resource. These extensions are opt-in.
 *
 * @since 1.0.0
 */
package cz.auderis.para.test.junit;
