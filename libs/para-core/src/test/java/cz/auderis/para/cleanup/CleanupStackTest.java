package cz.auderis.para.cleanup;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class CleanupStackTest {

    @Test
    void shouldCloseResourcesAndRunActionsInReverseOrderOnce() {
        // Given
        final var events = new ArrayList<String>();
        final var stack = new CleanupStack();
        final AutoCloseable resource = () -> events.add("close");
        stack.defer(() -> events.add("delete"));
        final AutoCloseable registered = stack.register(resource);

        // When
        stack.close();
        stack.close();

        // Then
        assertThat(registered).isSameAs(resource);
        assertThat(events).containsExactly("close", "delete");
    }

    @Test
    void shouldRetainEveryFailureAndFinishCleanup() {
        // Given
        final var events = new ArrayList<String>();
        final var first = new IOException("close");
        final var second = new IllegalStateException("delete");
        final var stack = new CleanupStack();
        stack.defer(() -> events.add("last"));
        stack.defer(() -> {
            throw second;
        });
        stack.defer(() -> {
            throw first;
        });

        // When / Then
        assertThatExceptionOfType(CleanupException.class)
                .isThrownBy(stack::close)
                .satisfies(failure -> assertThat(failure.getSuppressed()).containsExactly(first, second));
        stack.close();
        assertThat(events).containsExactly("last");
    }

    @Test
    void shouldRejectRegistrationAfterClose() {
        // Given
        final var stack = new CleanupStack();

        // When
        stack.close();

        // Then
        assertThatIllegalStateException().isThrownBy(() -> stack.register(stack));
        assertThatIllegalStateException().isThrownBy(() -> stack.defer(stack));
    }

    @Test
    void shouldPreserveTheOriginalFailureWhenCleanupAlsoFails() {
        // Given
        final var original = new IOException("write");
        final var cleanup = new IOException("close");

        // When / Then
        assertThatExceptionOfType(IOException.class).isThrownBy(() -> {
            try (var stack = new CleanupStack()) {
                stack.defer(() -> {
                    throw cleanup;
                });
                throw original;
            }
        }).isSameAs(original);
        assertThat(original.getSuppressed()).singleElement().isInstanceOf(CleanupException.class);
        assertThat(original.getSuppressed()[0].getSuppressed()).containsExactly(cleanup);
    }

    @Test
    void shouldCloseTheWriterBeforeDeletingItsFile(@TempDir Path directory) throws Exception {
        // Given
        final Path file = Files.createTempFile(directory, "report", ".txt");

        // When
        try (var cleanup = new CleanupStack()) {
            cleanup.defer(() -> Files.deleteIfExists(file));
            final Writer writer = cleanup.register(Files.newBufferedWriter(file));
            writer.write("temporary report");
        }

        // Then
        assertThat(file).doesNotExist();
    }
}
