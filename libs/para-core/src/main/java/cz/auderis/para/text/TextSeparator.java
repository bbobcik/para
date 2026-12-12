package cz.auderis.para.text;

import java.util.Objects;

/**
 * Supplies a prefix for the first item of a sequence and a delimiter for
 * each subsequent item.
 *
 * <p>Call {@link #next()} immediately before appending each item. This is
 * useful when the decision to include an item is made while writing the
 * output. If no item is written, even the prefix is omitted.
 *
 * <pre>{@code
 * TextSeparator separator = new TextSeparator(" WHERE ", " AND ");
 * StringBuilder sql = new StringBuilder("SELECT id FROM account");
 * if (activeOnly) {
 *     sql.append(separator.next()).append("active");
 * }
 * if (verifiedOnly) {
 *     sql.append(separator.next()).append("verified");
 * }
 * }</pre>
 *
 * <p>Either condition can supply the first item. If both are true the
 * clause is {@code " WHERE active AND verified"}. Use {@link #reset()}
 * before starting another sequence with the same separator.
 *
 * <p>Instances are mutable and intended for use by a single thread.
 *
 * @see java.util.StringJoiner
 * @since 1.0.0
 */
public final class TextSeparator {

    private final String prefix;
    private final String delimiter;
    private boolean started;

    /**
     * Creates a separator with an empty prefix and a comma followed by
     * one space between items.
     */
    public TextSeparator() {
        this(", ");
    }

    /**
     * Creates a separator with an empty prefix.
     *
     * @param delimiter the string to insert between consecutive items
     * @throws NullPointerException if {@code delimiter} is null
     */
    public TextSeparator(String delimiter) {
        this("", delimiter);
    }

    /**
     * Creates a separator with the given prefix and delimiter.
     * Each string is returned verbatim, including any surrounding spaces.
     * Either string may be empty.
     *
     * @param prefix the string to precede the first item
     * @param delimiter the string to precede each remaining item
     * @throws NullPointerException if either argument is null
     */
    public TextSeparator(String prefix, String delimiter) {
        this.prefix = Objects.requireNonNull(prefix, "prefix");
        this.delimiter = Objects.requireNonNull(delimiter, "delimiter");
    }

    /**
     * Returns the string to write before the next item and advances the
     * sequence. Calling this method consumes the prefix even if the caller
     * discards the returned string.
     *
     * @return the prefix on the first call after construction or reset,
     *         otherwise the delimiter
     */
    public String next() {
        if (started) {
            return delimiter;
        }
        started = true;
        return prefix;
    }

    /**
     * Starts a new sequence. The next call to {@link #next()} returns the
     * original prefix. Repeated resets have the same effect as a single reset.
     */
    public void reset() {
        started = false;
    }

}
