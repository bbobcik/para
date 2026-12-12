package cz.auderis.para.processor;

import cz.auderis.para.enums.Code;
import cz.auderis.para.test.compiler.Compilation;
import cz.auderis.para.test.compiler.SourceCompiler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class EnumChannelsTest {

    @Test
    void shouldInspectOnlyGeneratedUnitsFromAPackageCompilation(@TempDir Path root) throws Exception {
        // Given
        final SourceCompiler compiler = SourceCompiler.forLibrary(Code.class).withRelease(25);
        Files.writeString(root.resolve("Unrelated.java"), "class Unrelated {}");
        final Map<String, String> units = Map.of(
                "sample/package-info.java", "@cz.auderis.para.enums.CodedEnum(converterPackage=\"wire\") package sample;",
                "sample/Entry.java", "package sample; @cz.auderis.para.enums.CodedEnum public enum Entry { READY }",
                "sample/Other.java", "package sample; public enum Other { HIDDEN }");

        // When
        final Compilation result = compiler.compile(root, units, new EnumProcessor());

        // Then
        assertThat(result.errors()).isEmpty();
        assertThat(result.generatedSources()).containsOnlyKeys("wire/EntryCodec.java");
        assertThat(result.generatedSources().get("wire/EntryCodec.java")).contains("sample.Entry.READY");
        assertThat(root.resolve("wire/EntryCodec.class")).exists();
    }

    private static final String SOURCE = """
            package sample;
            import cz.auderis.para.enums.CodedEnum;
            import cz.auderis.para.enums.DatabaseCode;
            import cz.auderis.para.enums.JsonCode;
            import cz.auderis.para.enums.JsonGenerationMode;
            import cz.auderis.para.enums.PublicCode;
            @CodedEnum(converterPackage = "wire", generateJsonConverter = JsonGenerationMode.LENIENT)
            public enum State {
                @DatabaseCode("P")
                @JsonCode(value = "in-progress", aliases = "working")
                @PublicCode(id = "pending", aliases = "awaiting", name = "Pending", description = "In queue")
                OPEN,
                @DatabaseCode(value = "?", isFallbackDefault = true)
                @PublicCode(omit = true)
                UNKNOWN
            }
            """;

    @Test
    void shouldRoundTripIndependentCodesWithoutRuntimeLibrary(@TempDir Path root) throws Exception {
        // Given
        final String consumer = SOURCE + """
                class Use {
                    String exercise() {
                        return wire.StateCodec.toStorage(State.OPEN) + "/"
                                + wire.StateCodec.toJson(wire.StateCodec.fromJson("WORKING")) + "/"
                                + wire.StateCodec.toExternal(wire.StateCodec.fromExternal("awaiting")) + "/"
                                + wire.StateCodec.fromStorage("unmapped") + "/"
                                + wire.StateCodec.publicDescriptors().size() + "/"
                                + wire.StateCodec.publicDescriptors().getFirst().description();
                    }
                }
                """;

        // When
        final Compilation result = compile(root, consumer);

        // Then
        assertThat(result.errors()).isEmpty();
        final URL[] urls = {root.toUri().toURL()};
        try (var loader = new URLClassLoader(urls, ClassLoader.getPlatformClassLoader())) {
            final Class<?> use = loader.loadClass("sample.Use");
            final java.lang.reflect.Constructor<?> constructor = use.getDeclaredConstructor();
            constructor.setAccessible(true);
            final java.lang.reflect.Method exercise = use.getDeclaredMethod("exercise");
            exercise.setAccessible(true);
            assertThat(exercise.invoke(constructor.newInstance())).isEqualTo("P/in-progress/pending/UNKNOWN/1/In queue");
        }
    }

    @Test
    void shouldPreferPackageAnchorAndDisableOptionalChannels(@TempDir Path root) throws Exception {
        // Given
        final String source = """
                package sample;
                import cz.auderis.para.enums.CodedEnum;
                import cz.auderis.para.enums.GenerationMode;
                import cz.auderis.para.enums.JsonGenerationMode;
                import cz.auderis.para.enums.DescriptorGenerationMode;
                @CodedEnum(converterPackage = "ignored", converterPackageRef = Anchor.class,
                        generateDbConverter = GenerationMode.DISABLED, generateJsonConverter = JsonGenerationMode.NONE,
                        generatePublicDescriptorConverter = DescriptorGenerationMode.NONE)
                public enum State { READY }
                class Anchor {}
                """;

        // When
        final Compilation result = compile(root, source);

        // Then
        assertThat(result.errors()).isEmpty();
        assertThat(Files.readString(root.resolve("sample/StateCodec.java")))
                .contains("fromExternal").doesNotContain("fromStorage", "toJson", "publicDescriptors");
    }

    @Test
    void shouldReusePublicIdAndAliasesForJsonWhenRequested(@TempDir Path root) throws Exception {
        // Given
        final String source = SOURCE.replace("JsonGenerationMode.LENIENT", "JsonGenerationMode.PUBLIC_CODE");

        // When
        final Compilation result = compile(root, source);

        // Then
        assertThat(result.errors()).isEmpty();
        final URL[] urls = {root.toUri().toURL()};
        try (var loader = new URLClassLoader(urls, ClassLoader.getPlatformClassLoader())) {
            final Class<?> codec = loader.loadClass("wire.StateCodec");
            final Object value = codec.getMethod("fromJson", String.class).invoke(null, "awaiting");
            assertThat(codec.getMethod("toJson", value.getClass()).invoke(null, value)).isEqualTo("pending");
        }
    }

    @Test
    void shouldRejectMultipleStorageFallbacks(@TempDir Path root) throws Exception {
        // Given
        final String source = SOURCE.replace("@DatabaseCode(\"P\")",
                "@DatabaseCode(value = \"P\", isFallbackDefault = true)");

        // When
        final Compilation result = compile(root, source);

        // Then
        assertThat(result.errors()).anyMatch(message -> message.contains("Multiple storage fallbacks"));
    }

    @Test
    void shouldDiagnoseAmbiguousFoldedAlias(@TempDir Path root) throws Exception {
        // Given
        final String source = SOURCE.replace("working", "unknown");

        // When
        final Compilation result = compile(root, source);

        // Then
        assertThat(result.errors()).anyMatch(message -> message.contains("Ambiguous JSON"));
    }

    @Test
    void shouldRejectInaccessibleEnum(@TempDir Path root) throws Exception {
        // When
        final Compilation result = compile(root, SOURCE.replace("public enum", "enum"));

        // Then
        assertThat(result.errors()).anyMatch(message -> message.contains("public enum"));
    }

    private static Compilation compile(Path root, String source) throws Exception {
        final SourceCompiler compiler = SourceCompiler.forLibrary(Code.class);
        return compiler.compile(root, "State", source, new EnumProcessor());
    }
}
