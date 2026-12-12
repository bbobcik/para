package cz.auderis.para.test.id;

import java.util.Random;
import java.util.UUID;

/**
 * A repeatable source of UUIDs for synthetic test data.
 * Two instances with the same seed produce the same sequence. Resetting
 * one does not affect the other. The identifiers are predictable and
 * unsuitable for credentials or production use.
 *
 * <p>Each call consumes two consecutive values from a seeded
 * {@link Random}. The bits are left unchanged, so no particular UUID
 * version is implied. Concurrent callers are serialized but their order
 * is unspecified. Prefer one instance per test.
 *
 * @since 1.0.0
 */
public final class TestIds {

    private final long seed;
    private final Random sequence;

    /**
     * Creates a new sequence at its first position.
     * @param seed the initial seed
     */
    public TestIds(long seed) {
        this.seed = seed;
        sequence = new Random(seed);
    }

    /**
     * Advances this sequence by one identifier.
     * @return the next reproducible UUID
     */
    public synchronized UUID next() {
        final long high = sequence.nextLong();
        final long low = sequence.nextLong();
        return new UUID(high, low);
    }

    /**
     * Rewinds this sequence to its original seed. The next call to
     * {@link #next()} repeats the first identifier.
     */
    public synchronized void reset() {
        sequence.setSeed(seed);
    }
}
