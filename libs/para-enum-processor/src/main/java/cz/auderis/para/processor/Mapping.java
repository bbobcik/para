package cz.auderis.para.processor;

import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.tools.Diagnostic;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** One independent input namespace and its canonical output spellings. */
final class Mapping {

    private final ProcessingEnvironment environment;
    private final String channel;
    private final boolean lenient;
    private final Map<String, String> inputs = new LinkedHashMap<>();
    private final Map<String, String> folded = new LinkedHashMap<>();
    private final Map<String, String> outputs = new LinkedHashMap<>();
    private String fallback = "";
    private boolean valid = true;

    Mapping(ProcessingEnvironment environment, String channel, boolean lenient) {
        this.environment = environment;
        this.channel = channel;
        this.lenient = lenient;
    }

    boolean valid() {
        return valid;
    }

    boolean empty() {
        return outputs.isEmpty();
    }

    void fallback(Element field) {
        if (!fallback.isEmpty()) {
            reject(field, "Multiple storage fallbacks");
        }
        fallback = field.getSimpleName().toString();
    }

    void add(Element field, String code, String... aliases) {
        outputs.put(field.getSimpleName().toString(), code);
        accept(field, code);
        for (final String alias : aliases) {
            accept(field, alias);
        }
    }

    private void accept(Element field, String code) {
        final String label = channel.toLowerCase(Locale.ROOT);
        final String name = field.getSimpleName().toString();
        if (code.isBlank()) {
            reject(field, "Blank " + label + " code");
        } else if (inputs.putIfAbsent(code, name) != null) {
            reject(field, "Duplicate " + label + " code: " + code);
        } else if (lenient) {
            final String key = code.toLowerCase(Locale.ROOT);
            final String previous = folded.putIfAbsent(key, name);
            if (previous != null && !previous.equals(name)) {
                reject(field, "Ambiguous JSON spelling: " + code);
            }
        }
    }

    private void reject(Element field, String message) {
        environment.getMessager().printMessage(Diagnostic.Kind.ERROR, message, field);
        valid = false;
    }

    String methods(String type) {
        final String label = channel.toLowerCase(Locale.ROOT);
        final var source = new StringBuilder();
        source.append("""
                    /**
                     * Returns the canonical %1$s code. Input aliases are never emitted.
                     * @param value the enum constant
                     * @return the canonical %1$s spelling
                     * @throws NullPointerException if value is null
                     */
                    public static java.lang.String to%2$s(%3$s value) {
                        return switch (value) {
                """.formatted(label, channel, type));
        outputs.forEach((name, value) -> source.append("            case ").append(name)
                .append(" -> ").append(literal(value)).append(";\n"));
        final String policy = fallback.isEmpty()
                ? "@throws IllegalArgumentException if the code is unknown"
                : "or " + fallback + " if the code is unknown";
        final String matching = lenient ? "Exact matches precede root-locale lowercase lookup." : "Matching is case-sensitive.";
        source.append("""
                        };
                    }

                    /**
                     * Resolves a %1$s code. %2$s
                     * @param code the input spelling, without trimming
                     * @return the corresponding constant
                     * %3$s
                     * @throws NullPointerException if code is null
                     */
                    public static %4$s from%5$s(java.lang.String code) {
                        return switch (code) {
                """.formatted(label, matching, policy, type, channel));
        appendCases(source, type, inputs, "            ");
        if (lenient) {
            source.append("            default -> switch (code.toLowerCase(java.util.Locale.ROOT)) {\n");
            appendCases(source, type, folded, "                ");
            source.append("                default -> throw new java.lang.IllegalArgumentException(\"Unknown JSON code\");\n");
            source.append("            };\n");
        } else if (!fallback.isEmpty()) {
            source.append("            default -> ").append(type).append(".").append(fallback).append(";\n");
        } else {
            source.append("            default -> throw new java.lang.IllegalArgumentException(\"Unknown ")
                    .append(label).append(" code\");\n");
        }
        return source.append("        };\n    }\n\n").toString();
    }

    private void appendCases(StringBuilder source, String type, Map<String, String> entries, String indent) {
        entries.forEach((value, name) -> source.append(indent).append("case ").append(literal(value))
                .append(" -> ").append(type).append(".").append(name).append(";\n"));
    }

    private String literal(String value) {
        return environment.getElementUtils().getConstantExpression(value);
    }
}
