/**
 * Declares stable string representations of enum constants.
 *
 * <p>Start with {@link cz.auderis.para.enums.CodedEnum} on a top-level enum.
 * A companion class provides a pair of methods for each enabled representation.
 * A single constant may have unrelated names in different protocols.
 *
 * <ul>
 * <li>{@link cz.auderis.para.enums.DatabaseCode} defines persisted values and
 *     an optional fallback for unknown rows.</li>
 * <li>{@link cz.auderis.para.enums.JsonCode} defines JSON strings and aliases.</li>
 * <li>{@link cz.auderis.para.enums.PublicCode} defines public identifiers
 *     and descriptions for a catalogue.</li>
 * </ul>
 *
 * <p>Unannotated constants derive their codes from the Java name. Before
 * renaming a published constant, give it explicit codes for every representation
 * that must survive the rename. Compatibility aliases affect reading only.
 *
 * @since 1.0.0
 */
package cz.auderis.para.enums;
