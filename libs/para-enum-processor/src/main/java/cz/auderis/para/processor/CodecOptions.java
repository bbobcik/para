package cz.auderis.para.processor;

import cz.auderis.para.enums.CodedEnum;
import cz.auderis.para.enums.DescriptorGenerationMode;
import cz.auderis.para.enums.GenerationMode;
import cz.auderis.para.enums.JsonGenerationMode;

import javax.annotation.processing.ProcessingEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.MirroredTypeException;
import javax.lang.model.type.TypeKind;
import java.util.Set;
import java.util.stream.Collectors;

/** Resolved configuration for one enum, shared by validation and generation. */
record CodecOptions(
        String targetPackage,
        boolean generateDbConverter,
        boolean generateJpaConverter,
        JsonGenerationMode generateJsonConverter,
        DescriptorGenerationMode generatePublicDescriptorConverter
) {
    static CodecOptions resolve(ProcessingEnvironment environment, TypeElement type, PackageElement owner) {
        final CodedEnum local = type.getAnnotation(CodedEnum.class);
        final CodedEnum packageDefaults = owner.getAnnotation(CodedEnum.class);
        final CodedEnum defaults = packageDefaults == null ? local : packageDefaults;
        final Set<String> explicit = explicitMembers(type);
        final boolean localTarget = explicit.contains("converterPackage") || explicit.contains("converterPackageRef");
        final String origin = owner.getQualifiedName().toString();
        final String target = targetPackage(environment, localTarget ? local : defaults, origin);
        return new CodecOptions(target,
                enabled(local.generateDbConverter(), defaults.generateDbConverter(), true),
                enabled(local.generateJpaConverter(), defaults.generateJpaConverter(), false),
                explicit.contains("generateJsonConverter") ? local.generateJsonConverter() : defaults.generateJsonConverter(),
                explicit.contains("generatePublicDescriptorConverter")
                        ? local.generatePublicDescriptorConverter() : defaults.generatePublicDescriptorConverter());
    }

    private static boolean enabled(GenerationMode local, GenerationMode inherited, boolean builtIn) {
        final GenerationMode effective = local == GenerationMode.INHERIT ? inherited : local;
        return switch (effective) {
            case INHERIT -> builtIn;
            case ENABLED -> true;
            case DISABLED -> false;
        };
    }

    private static Set<String> explicitMembers(TypeElement type) {
        // The proxy alone cannot distinguish an omitted member from a deliberate reset to its default.
        return type.getAnnotationMirrors().stream()
                .filter(annotation -> annotation.getAnnotationType().toString().equals(CodedEnum.class.getName()))
                .flatMap(annotation -> annotation.getElementValues().keySet().stream())
                .map(member -> member.getSimpleName().toString())
                .collect(Collectors.toUnmodifiableSet());
    }

    private static String targetPackage(ProcessingEnvironment processingEnv, CodedEnum options, String origin) {
        // Class-valued annotation members are mirrors while javac is compiling their declarations.
        try {
            final Class<?> anchor = options.converterPackageRef();
            if (anchor != void.class) {
                return anchor.getPackageName();
            }
        } catch (MirroredTypeException mirror) {
            if (mirror.getTypeMirror().getKind() != TypeKind.VOID) {
                final Element anchor = processingEnv.getTypeUtils().asElement(mirror.getTypeMirror());
                if (!(anchor instanceof TypeElement)) {
                    throw new IllegalArgumentException("Expected a declared type for converterPackageRef");
                }
                return processingEnv.getElementUtils().getPackageOf(anchor).getQualifiedName().toString();
            }
        }
        return options.converterPackage().isEmpty() ? origin : options.converterPackage();
    }
}
