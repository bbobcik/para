package cz.auderis.para.collect;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collector;
import java.util.stream.Collectors;

/**
 * Factory methods for collectors that index elements by a derived key,
 * collect map entries or accumulate values in enum declaration order.
 *
 * <p>For example, the following index preserves the order in which the
 * words occur in the stream.
 *
 * <pre>{@code
 * LinkedHashMap<Integer, String> words = Stream.of("three", "one")
 *         .collect(MapCollectors.mapById(String::length, LinkedHashMap::new));
 * }</pre>
 *
 * <p>By default, two elements with the same key cause an
 * {@link IllegalStateException}, even if their values are equal. A merge
 * function can resolve collisions. For example, the following collector
 * counts occurrences and returns an unmodifiable map with Monday first.
 *
 * <pre>{@code
 * Map<DayOfWeek, Integer> counts = Stream.of(FRIDAY, MONDAY, FRIDAY)
 *         .collect(MapCollectors.toUnmodifiableEnumMap(
 *                 DayOfWeek.class, day -> day, day -> 1, Integer::sum));
 * }</pre>
 *
 * <p>Merge functions must be associative and return a non-null value.
 * On ordered streams the left operand represents the earlier elements.
 * The same rule applies when partial maps are combined in parallel.
 * The collectors do not accumulate concurrently into a shared map.
 *
 * <p>All arguments, keys and values must be non-null. A null function or
 * supplier is rejected when the collector is created. A null key, value
 * or merge result causes a {@link NullPointerException} during collection.
 * Unmodifiable maps prevent structural changes but do not copy their values.
 *
 * @see Collectors#toMap(Function, Function)
 * @since 1.0.0
 */
public final class MapCollectors {

    private MapCollectors() {
    }

    /**
     * Indexes the original elements by unique keys in a mutable map.
     * The iteration order of the result is unspecified.
     *
     * @param <T> the element type
     * @param <K> the key type
     * @param keyMapper the function extracting the key of each element
     * @return a collector that rejects duplicate keys
     * @throws NullPointerException if {@code keyMapper} is null
     */
    public static <T, K> Collector<T, ?, Map<K, T>> mapById(Function<? super T, ? extends K> keyMapper) {
        return mapById(keyMapper, HashMap::new);
    }

    /**
     * Indexes elements by unique keys in maps created by the given supplier.
     * The map determines key equivalence and iteration order. For example,
     * a sorted map compares keys using its comparator.
     *
     * @param <T> the element type
     * @param <K> the key type
     * @param <M> the result map type
     * @param keyMapper the function extracting the key of each element
     * @param mapSupplier a factory producing a fresh, empty mutable map on each call
     * @return a collector that rejects duplicate keys
     * @throws NullPointerException if either argument is null
     */
    public static <T, K, M extends Map<K, T>> Collector<T, ?, M> mapById(
            Function<? super T, ? extends K> keyMapper, Supplier<M> mapSupplier) {
        return mapById(keyMapper, MapCollectors::rejectDuplicate, mapSupplier);
    }

    /**
     * Indexes elements by key, merging elements with equivalent keys.
     * For example, {@code (first, next) -> first} retains the first
     * occurrence of each key in an ordered stream.
     *
     * @param <T> the element type
     * @param <K> the key type
     * @param <M> the result map type
     * @param keyMapper the function extracting the key of each element
     * @param merge the associative function combining values for the same key
     * @param mapSupplier a factory producing a fresh, empty mutable map on each call
     * @return a collector producing the supplied kind of map
     * @throws NullPointerException if any argument is null
     */
    public static <T, K, M extends Map<K, T>> Collector<T, ?, M> mapById(
            Function<? super T, ? extends K> keyMapper, BinaryOperator<T> merge, Supplier<M> mapSupplier) {
        return collectMap(keyMapper, Function.identity(), merge, mapSupplier);
    }

    /**
     * Indexes elements by unique keys in an unmodifiable map.
     * The iteration order is unspecified. The original elements are
     * retained as values, so changes to those objects remain visible.
     *
     * @param <T> the element type
     * @param <K> the key type
     * @param keyMapper the function extracting the key of each element
     * @return a collector producing an unmodifiable index with unique keys
     * @throws NullPointerException if {@code keyMapper} is null
     */
    public static <T, K> Collector<T, ?, Map<K, T>> toUnmodifiableMapById(
            Function<? super T, ? extends K> keyMapper) {
        return Collectors.collectingAndThen(mapById(keyMapper), Collections::unmodifiableMap);
    }

    /**
     * Collects entries into a new mutable map with unspecified iteration
     * order. Each entry contributes its current key and value. The entry
     * object itself is never stored in the result.
     *
     * @param <K> the key type
     * @param <V> the value type
     * @return a collector that rejects duplicate keys
     */
    public static <K, V> Collector<Map.Entry<K, V>, ?, Map<K, V>> entriesToMap() {
        return collectMap(Map.Entry::getKey, Map.Entry::getValue, MapCollectors::rejectDuplicate, HashMap::new);
    }

    /**
     * Collects mapped values into a mutable enum map with unique keys.
     * The explicit key type permits collection of an empty stream.
     * Only constants selected by the key mapper appear in the result.
     * Iteration follows the declaration order of the keys.
     *
     * @param <T> the element type
     * @param <K> the enum key type
     * @param <V> the mapped value type
     * @param keyType the class of the enum declaring the keys
     * @param keyMapper the function selecting a constant for each element
     * @param valueMapper the function producing a value for each element
     * @return a collector that rejects duplicate keys
     * @throws NullPointerException if any argument is null
     */
    public static <T, K extends Enum<K>, V> Collector<T, ?, EnumMap<K, V>> toEnumMap(
            Class<K> keyType, Function<? super T, ? extends K> keyMapper,
            Function<? super T, ? extends V> valueMapper) {
        return toEnumMap(keyType, keyMapper, valueMapper, MapCollectors::rejectDuplicate);
    }

    /**
     * Collects mapped values into a mutable enum map, merging values
     * for the same constant.
     * For example, mapping each element to one and merging with
     * {@code Integer::sum} counts the elements assigned to each key.
     * Iteration follows the declaration order of the keys.
     *
     * @param <T> the element type
     * @param <K> the enum key type
     * @param <V> the mapped value type
     * @param keyType the class of the enum declaring the keys
     * @param keyMapper the function selecting a constant for each element
     * @param valueMapper the function producing a value for each element
     * @param merge the associative function combining values for the same key
     * @return a collector producing a mutable enum map with merged values
     * @throws NullPointerException if any argument is null
     */
    public static <T, K extends Enum<K>, V> Collector<T, ?, EnumMap<K, V>> toEnumMap(
            Class<K> keyType, Function<? super T, ? extends K> keyMapper,
            Function<? super T, ? extends V> valueMapper, BinaryOperator<V> merge) {
        Objects.requireNonNull(keyType, "keyType");
        return collectMap(keyMapper, valueMapper, merge, () -> new EnumMap<>(keyType));
    }

    /**
     * Collects mapped values into an unmodifiable map with unique keys.
     * The explicit key type permits collection of an empty stream.
     * Only constants selected by the key mapper appear in the result.
     * The resulting view preserves the declaration order of the keys.
     *
     * @param <T> the element type
     * @param <K> the enum key type
     * @param <V> the mapped value type
     * @param keyType the class of the enum declaring the keys
     * @param keyMapper the function selecting a constant for each element
     * @param valueMapper the function producing a value for each element
     * @return a collector that rejects duplicate keys
     * @throws NullPointerException if any argument is null
     */
    public static <T, K extends Enum<K>, V> Collector<T, ?, Map<K, V>> toUnmodifiableEnumMap(
            Class<K> keyType, Function<? super T, ? extends K> keyMapper,
            Function<? super T, ? extends V> valueMapper) {
        return toUnmodifiableEnumMap(keyType, keyMapper, valueMapper, MapCollectors::rejectDuplicate);
    }

    /**
     * Collects mapped values into an unmodifiable map, merging values
     * for the same constant.
     * For example, mapping each element to one and merging with
     * {@code Integer::sum} counts the elements assigned to each key.
     * The resulting view preserves the declaration order of the keys.
     *
     * @param <T> the element type
     * @param <K> the enum key type
     * @param <V> the mapped value type
     * @param keyType the class of the enum declaring the keys
     * @param keyMapper the function selecting a constant for each element
     * @param valueMapper the function producing a value for each element
     * @param merge the associative function combining values for the same key
     * @return a collector producing an unmodifiable enum map with merged values
     * @throws NullPointerException if any argument is null
     */
    public static <T, K extends Enum<K>, V> Collector<T, ?, Map<K, V>> toUnmodifiableEnumMap(
            Class<K> keyType, Function<? super T, ? extends K> keyMapper,
            Function<? super T, ? extends V> valueMapper, BinaryOperator<V> merge) {
        final Collector<T, ?, EnumMap<K, V>> collector = toEnumMap(keyType, keyMapper, valueMapper, merge);
        return Collectors.collectingAndThen(collector, Collections::unmodifiableMap);
    }

    private static <T, K, V, M extends Map<K, V>> Collector<T, ?, M> collectMap(
            Function<? super T, ? extends K> keyMapper, Function<? super T, ? extends V> valueMapper,
            BinaryOperator<V> merge, Supplier<M> mapSupplier) {
        Objects.requireNonNull(keyMapper, "keyMapper");
        Objects.requireNonNull(valueMapper, "valueMapper");
        Objects.requireNonNull(merge, "merge");
        Objects.requireNonNull(mapSupplier, "mapSupplier");
        // Map.merge treats a null result as deletion, which would silently discard a key.
        return Collectors.toMap(
                item -> Objects.requireNonNull(keyMapper.apply(item), "key"),
                item -> Objects.requireNonNull(valueMapper.apply(item), "value"),
                (left, right) -> Objects.requireNonNull(merge.apply(left, right), "merge result"),
                mapSupplier);
    }

    private static <V> V rejectDuplicate(V left, V right) {
        throw new IllegalStateException("Cannot collect multiple values for the same key");
    }

}
