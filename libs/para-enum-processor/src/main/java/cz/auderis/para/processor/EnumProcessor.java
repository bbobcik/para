package cz.auderis.para.processor;

import cz.auderis.para.enums.CodedEnum;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.PackageElement;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;
import java.io.IOException;
import java.util.Set;

/**
 * Generates a stateless companion for each top-level enum marked with
 * {@link CodedEnum}. The processor is registered as a service. Putting the
 * processor artifact on the annotation processor path enables discovery
 * without naming the implementation in build scripts.
 *
 * <p>A package annotation supplies defaults for directly annotated enums
 * in that package. The processor never scans the package for other enums.
 * Each enum is processed independently. The processor resolves the target
 * package, validates all enabled mappings, then writes the companion into
 * the compiler's source output. A diagnostic on the offending declaration
 * indicates a conflicting spelling, an inaccessible enum or an invalid
 * target package. A failed validation produces no source for that enum.
 *
 * <p>The ordinary codec has no framework dependency. An explicitly requested
 * JPA converter also needs the Jakarta Persistence API in the compilation.
 * A processor instance belongs to one compilation and must not be shared
 * between compiler tasks.
 *
 * @see CodedEnum#converterPackageRef()
 * @since 1.0.0
 */
@SupportedAnnotationTypes("cz.auderis.para.enums.CodedEnum")
public final class EnumProcessor extends AbstractProcessor {

    /** Creates an uninitialized processor for one compiler invocation. */
    public EnumProcessor() {
    }

    /**
     * Returns the newest language level known to the running compiler.
     * @return the latest supported source version
     */
    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    /**
     * Processes the annotated enums introduced in this round.
     *
     * @param annotations annotation types presented by the compiler
     * @param round declarations and state of the current processing round
     * @return {@code false}, so other processors may inspect the same annotations
     */
    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
        for (final Element element : round.getElementsAnnotatedWith(CodedEnum.class)) {
            if (element instanceof PackageElement) {
                continue;
            }
            if (!(element instanceof TypeElement type) || type.getKind() != ElementKind.ENUM
                    || type.getNestingKind().isNested()) {
                error(element, "Expected a top-level enum");
                continue;
            }
            try {
                generate(type);
            } catch (IOException failure) {
                error(type, "Cannot write codec for " + type.getQualifiedName() + ": " + failure.getMessage());
            } catch (IllegalArgumentException failure) {
                error(type, "Invalid codec configuration: " + failure.getMessage());
            }
        }
        return false;
    }

    private void generate(TypeElement type) throws IOException {
        final PackageElement owner = processingEnv.getElementUtils().getPackageOf(type);
        final CodecOptions options = CodecOptions.resolve(processingEnv, type, owner);
        final String origin = owner.getQualifiedName().toString();
        final String target = options.targetPackage();
        if (!target.isEmpty() && !SourceVersion.isName(target)) {
            error(type, "Invalid converter package: " + target);
            return;
        }
        if (!origin.equals(target) && (origin.isEmpty() || !type.getModifiers().contains(Modifier.PUBLIC))) {
            error(type, "Moving the codec requires a public enum in a named package");
            return;
        }
        if (options.generateJpaConverter() && !options.generateDbConverter()) {
            error(type, "JPA conversion requires storage conversion");
            return;
        }
        final String qualified = type.getQualifiedName().toString();
        final var model = new CodecModel(processingEnv, options);
        for (final Element field : type.getEnclosedElements()) {
            if (field.getKind() == ElementKind.ENUM_CONSTANT) {
                model.collect(field, qualified);
            }
        }
        if (model.empty()) {
            error(type, "A coded enum requires at least one constant");
            return;
        }
        if (!model.valid()) {
            return;
        }
        final String codec = type.getSimpleName() + "Codec";
        final String source = """
                /** Thread-safe string mappings for {@link %1$s}. */
                public final class %2$s {
                    private %2$s() {}

                %3$s}
                """.formatted(qualified, codec, model.body(qualified));
        write(type, target, codec, source);
        if (options.generateJpaConverter()) {
            final String adapter = type.getSimpleName() + "JpaConverter";
            write(type, target, adapter, jpaAdapter(qualified, adapter, codec));
        }
    }

    private void write(TypeElement type, String target, String name, String source) throws IOException {
        final String qualified = target.isEmpty() ? name : target + "." + name;
        final JavaFileObject file = processingEnv.getFiler().createSourceFile(qualified, type);
        try (var writer = file.openWriter()) {
            if (!target.isEmpty()) {
                writer.write("package " + target + ";\n\n");
            }
            writer.write(source);
        }
    }

    private static String jpaAdapter(String type, String adapter, String codec) {
        return """
                /** Maps {@link %1$s} to storage strings, preserving nulls in both directions. */
                @jakarta.persistence.Converter(autoApply = false)
                public final class %2$s implements jakarta.persistence.AttributeConverter<%1$s, java.lang.String> {
                    /** Creates a stateless converter for the persistence provider. */
                    public %2$s() {}

                    /** {@inheritDoc} */
                    @Override
                    public java.lang.String convertToDatabaseColumn(%1$s value) {
                        return value == null ? null : %3$s.toStorage(value);
                    }

                    /** {@inheritDoc} */
                    @Override
                    public %1$s convertToEntityAttribute(java.lang.String code) {
                        return code == null ? null : %3$s.fromStorage(code);
                    }
                }
                """.formatted(type, adapter, codec);
    }

    private void error(Element element, String message) {
        processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, message, element);
    }
}
