package cz.auderis.para.processor;

import cz.auderis.para.enums.Code;
import cz.auderis.para.test.compiler.Compilation;
import cz.auderis.para.test.compiler.SourceCompiler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class EnumProcessorTest {

    private static final String SOURCE = """
            package sample;
            import cz.auderis.para.enums.CodedEnum;
            import cz.auderis.para.enums.Code;
            @CodedEnum public enum State {
                @Code(storage = "P", external = "pending", aliases = "old") WAITING,
                DONE
            }
            """;

    @Test
    void shouldCompileGeneratedCodecAlongsideConsumer(@TempDir Path root) throws Exception {
        // Given
        final String consumer = SOURCE + "class Use { State value = StateCodec.fromExternal(\"old\"); }";

        // When
        final SourceCompiler compiler = SourceCompiler.forLibrary(Code.class);
        final Compilation result = compiler.compile(root, "State", consumer, new EnumProcessor());

        // Then
        assertThat(result.errors()).isEmpty();
        assertThat(root.resolve("sample/StateCodec.class")).exists();
    }

    @Test
    void shouldRejectAliasConflictingWithDefaultCode(@TempDir Path root) throws Exception {
        // Given
        final String conflict = SOURCE.replace("old", "DONE");

        // When
        final SourceCompiler compiler = SourceCompiler.forLibrary(Code.class);
        final Compilation result = compiler.compile(root, "State", conflict, new EnumProcessor());

        // Then
        assertThat(result.errors()).anyMatch(message -> message.contains("Duplicate external code"));
    }
}
