package cz.auderis.para.collect;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MapCollectorsTest {

    @Test
    void shouldPreserveTheSuppliedMapOrder() {
        // Given
        final Stream<String> words = Stream.of("three", "one");

        // When
        final LinkedHashMap<Integer, String> index = words.collect(
                MapCollectors.mapById(String::length, LinkedHashMap::new));

        // Then
        assertThat(index.keySet()).containsExactly(5, 3);
        assertThat(index.values()).containsExactly("three", "one");
    }

    @Test
    void shouldRejectDuplicateIds() {
        // Given
        final Stream<String> words = Stream.of("one", "two");

        // When / Then
        assertThatIllegalStateException().isThrownBy(() -> words.collect(MapCollectors.mapById(String::length)));
    }

    @Test
    void shouldKeepEncounterOrderWhenMergingInParallel() {
        // Given
        final Stream<String> words = Stream.of("one", "three", "two", "six").parallel();

        // When
        final Map<Integer, String> index = words.collect(
                MapCollectors.mapById(String::length, String::concat, LinkedHashMap::new));

        // Then
        assertThat(index).containsEntry(3, "onetwosix");
        assertThat(index.keySet()).containsExactly(3, 5);
    }

    @Test
    void shouldRejectNullMergeResultsInsteadOfRemovingTheKey() {
        // Given
        final Stream<String> words = Stream.of("one", "two");

        // When / Then
        assertThatNullPointerException().isThrownBy(() -> words.collect(
                MapCollectors.mapById(String::length, (first, next) -> null, LinkedHashMap::new)));
    }

    @Test
    void shouldCollectEntries() {
        // Given
        final Map<String, Integer> source = Map.of("first", 1, "second", 2);

        // When
        final Map<String, Integer> copy = source.entrySet().stream().collect(MapCollectors.entriesToMap());

        // Then
        assertThat(copy).isEqualTo(source);
    }

    @Test
    void shouldProduceAnUnmodifiableIndex() {
        // Given
        final Stream<String> words = Stream.of("one");

        // When
        final Map<Integer, String> index = words.collect(MapCollectors.toUnmodifiableMapById(String::length));

        // Then
        assertThat(index).containsEntry(3, "one");
        assertThatThrownBy(index::clear).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldCollectInDeclarationOrder() {
        // Given
        final Stream<DayOfWeek> days = Stream.of(FRIDAY, MONDAY);

        // When
        final EnumMap<DayOfWeek, String> index = days.collect(
                MapCollectors.toEnumMap(DayOfWeek.class, day -> day, DayOfWeek::name));

        // Then
        assertThat(index.keySet()).containsExactly(MONDAY, FRIDAY);
        assertThat(index.values()).containsExactly("MONDAY", "FRIDAY");
    }

    @Test
    void shouldRejectDuplicateEnumKeysAcrossPartitions() {
        // Given
        final Stream<DayOfWeek> days = Stream.of(FRIDAY, MONDAY, FRIDAY).parallel();

        // When / Then
        assertThatIllegalStateException().isThrownBy(() -> days.collect(
                MapCollectors.toEnumMap(DayOfWeek.class, day -> day, DayOfWeek::name)));
    }

    @Test
    void shouldMergeBeforeFreezingAnEnumMap() {
        // Given
        final Stream<DayOfWeek> days = Stream.of(FRIDAY, MONDAY, FRIDAY).parallel();

        // When
        final Map<DayOfWeek, Integer> counts = days.collect(
                MapCollectors.toUnmodifiableEnumMap(DayOfWeek.class, day -> day, day -> 1, Integer::sum));

        // Then
        assertThat(counts.keySet()).containsExactly(MONDAY, FRIDAY);
        assertThat(counts).containsEntry(FRIDAY, 2);
        assertThatThrownBy(counts::clear).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldAcceptAnEmptyEnumStream() {
        // Given
        final Stream<DayOfWeek> days = Stream.empty();

        // When
        final Map<DayOfWeek, String> index = days.collect(
                MapCollectors.toUnmodifiableEnumMap(DayOfWeek.class, day -> day, DayOfWeek::name));

        // Then
        assertThat(index).isEmpty();
    }
}
