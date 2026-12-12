package cz.auderis.para.processor;

import cz.auderis.para.enums.Code;
import cz.auderis.para.enums.DatabaseCode;
import cz.auderis.para.enums.DescriptorGenerationMode;
import cz.auderis.para.enums.JsonCode;
import cz.auderis.para.enums.JsonGenerationMode;
import cz.auderis.para.enums.PublicCode;

import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.tools.Diagnostic;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Collects and validates the three namespaces before any file is opened. */
final class CodecModel {

    static final String[] EMPTY_ALIASES = new String[0];

    private final ProcessingEnvironment environment;
    private final CodecOptions options;
    private final Mapping storage;
    private final Mapping external;
    private final Mapping json;
    private final List<String> descriptors = new ArrayList<>();
    private boolean valid = true;

    CodecModel(ProcessingEnvironment environment, CodecOptions options) {
        this.environment = environment;
        this.options = options;
        storage = new Mapping(environment, "Storage", false);
        external = new Mapping(environment, "External", false);
        final boolean lenient = options.generateJsonConverter() == JsonGenerationMode.LENIENT;
        json = new Mapping(environment, "Json", lenient);
    }

    boolean valid() {
        return valid && storage.valid() && external.valid() && json.valid();
    }

    boolean empty() {
        return external.empty();
    }

    void collect(Element field, String type) {
        final String name = field.getSimpleName().toString();
        final Code pair = field.getAnnotation(Code.class);
        final DatabaseCode database = field.getAnnotation(DatabaseCode.class);
        final PublicCode published = field.getAnnotation(PublicCode.class);
        if (pair != null && (database != null || published != null)) {
            environment.getMessager().printMessage(Diagnostic.Kind.ERROR,
                    "Use @Code alone or separate @DatabaseCode and @PublicCode annotations", field);
            valid = false;
        }
        if (options.generateDbConverter()) {
            if (database != null) {
                storage.add(field, database.value());
                if (database.isFallbackDefault()) {
                    storage.fallback(field);
                }
            } else {
                storage.add(field, pair == null ? name : pair.storage());
            }
        }
        String id = pair == null ? name : pair.external();
        String[] aliases = pair == null ? EMPTY_ALIASES : pair.aliases();
        if (published != null) {
            id = published.id().isEmpty() ? name : published.id();
            aliases = published.aliases();
        }
        external.add(field, id, aliases);
        switch (options.generateJsonConverter()) {
            case NONE -> { }
            case PUBLIC_CODE -> json.add(field, id, aliases);
            case EXACT, LENIENT -> collectJson(field, name);
        }
        final DescriptorGenerationMode mode = options.generatePublicDescriptorConverter();
        if (mode == DescriptorGenerationMode.NONE || (published != null && published.omit())
                || (published == null && mode == DescriptorGenerationMode.EXPLICIT)) {
            return;
        }
        final String display = published == null || published.name().isEmpty() ? id : published.name();
        final String description = published == null ? "" : published.description();
        final String entry = "new Descriptor(%s.%s, %s, %s, %s)".formatted(
                type, name, literal(id), literal(display), literal(description));
        descriptors.add(entry);
    }

    private String literal(String text) {
        return environment.getElementUtils().getConstantExpression(text);
    }

    private void collectJson(Element field, String name) {
        final JsonCode explicit = field.getAnnotation(JsonCode.class);
        if (explicit != null) {
            json.add(field, explicit.value(), explicit.aliases());
            return;
        }

        // Reading mirrors keeps Jackson off the processor and core classpaths.
        String value = name;
        final var aliases = new ArrayList<String>();
        for (final AnnotationMirror annotation : field.getAnnotationMirrors()) {
            final String type = annotation.getAnnotationType().toString();
            for (final Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> entry : annotation.getElementValues().entrySet()) {
                if (!entry.getKey().getSimpleName().contentEquals("value")) {
                    continue;
                }
                final Object argument = entry.getValue().getValue();
                if (type.equals("com.fasterxml.jackson.annotation.JsonProperty")
                        && argument instanceof String property && !property.isEmpty()) {
                    value = property;
                }
                if (type.equals("com.fasterxml.jackson.annotation.JsonAlias") && argument instanceof List<?> values) {
                    for (final Object item : values) {
                        final AnnotationValue alias = (AnnotationValue) item;
                        aliases.add((String) alias.getValue());
                    }
                }
            }
        }
        json.add(field, value, aliases.toArray(String[]::new));
    }

    String body(String type) {
        final var source = new StringBuilder();
        if (options.generateDbConverter()) {
            source.append(storage.methods(type));
        }
        source.append(external.methods(type));
        if (options.generateJsonConverter() != JsonGenerationMode.NONE) {
            source.append(json.methods(type));
        }
        if (options.generatePublicDescriptorConverter() != DescriptorGenerationMode.NONE) {
            final String entries = String.join(",\n            ", descriptors);
            source.append("""
                        /**
                         * Describes one publicly listed value.
                         * @param value the enum constant
                         * @param id the canonical external spelling
                         * @param name display text
                         * @param description explanatory text, possibly empty
                         */
                        public record Descriptor(%s value, java.lang.String id,
                                java.lang.String name, java.lang.String description) {}

                        /**
                         * Lists visible constants in declaration order. Aliases do not create extra entries.
                         * @return an immutable list, possibly empty
                         */
                        public static java.util.List<Descriptor> publicDescriptors() {
                            return java.util.List.of(
                                    %s);
                        }
                    """.formatted(type, entries));
        }
        return source.toString();
    }
}
