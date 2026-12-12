package cz.auderis.para.enums;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Requests a companion class for an enum or supplies defaults for the
 * annotated enums in a package. For a nonempty top-level enum named
 * {@code State}, the processor generates {@code StateCodec}.
 *
 * <h2>Package defaults</h2>
 *
 * <p>Place this annotation on the package declaration in
 * {@code package-info.java} to share a configuration. For example, a
 * package of wire types might use case-insensitive JSON input and require
 * no database conversion:
 *
 * <pre>{@code
 * @CodedEnum(generateDbConverter = GenerationMode.DISABLED,
 *            generateJsonConverter = JsonGenerationMode.LENIENT)
 * package example.wire;
 *
 * import cz.auderis.para.enums.CodedEnum;
 * import cz.auderis.para.enums.GenerationMode;
 * import cz.auderis.para.enums.JsonGenerationMode;
 * }</pre>
 *
 * <p>Only enums explicitly annotated with {@code @CodedEnum} participate.
 * An enum with a bare annotation inherits both settings in this example.
 * An enum annotated with {@code @CodedEnum(generateDbConverter = GenerationMode.ENABLED)}
 * restores storage conversion and keeps lenient JSON input. Unannotated
 * enums are ignored. Subpackages do not inherit their parent's settings.
 *
 * <p>For storage and persistence, {@link GenerationMode#INHERIT} has
 * the same effect as omitting the member. For JSON and descriptor modes,
 * an explicit value overrides the package even if that value is the
 * built-in default. The two destination members form a
 * single choice. Specifying either on an enum replaces both package
 * settings. Use {@code converterPackage = ""} to generate the companion
 * beside the enum. If both members occur at the same level, a non-void
 * {@link #converterPackageRef()} takes precedence.
 *
 * <h2>Representations</h2>
 *
 * <p>A constant can have a stable database representation, a JSON string
 * value and a public identifier. Each representation has its own namespace.
 * For example, an application can retain an old database key while changing
 * the spelling accepted by a new client:
 *
 * <pre>{@code
 * @CodedEnum(converterPackage = "example.wire",
 *            generateJsonConverter = JsonGenerationMode.LENIENT)
 * public enum State {
 *     @DatabaseCode("P")
 *     @JsonCode(value = "in-progress", aliases = "working")
 *     @PublicCode(id = "pending", name = "Pending")
 *     OPEN,
 *     CLOSED
 * }
 * }</pre>
 *
 * <p>In this example, {@code StateCodec.fromJson("WORKING")} returns
 * {@code State.OPEN}. Passing that constant to {@code toJson} yields
 * {@code "in-progress"}, to {@code toStorage} yields {@code "P"}, and to
 * {@code toExternal} yields {@code "pending"}. Aliases are accepted only on
 * input. An unannotated constant such as {@code CLOSED} uses its Java name.
 *
 * <p>The generated methods are static and thread-safe. They reject null
 * arguments with {@link NullPointerException} and unknown input strings with
 * {@link IllegalArgumentException}, except for a configured database fallback.
 * Codes are never trimmed. The processor diagnoses blank or ambiguous codes
 * during compilation, before writing the companion.
 *
 * <p>Place {@code para-core} on the compilation class path and
 * {@code para-enum-processor} on the processor path. Ordinary codecs refer
 * only to the enum and JDK classes. JSON conversion operates on the decoded
 * string value, without quoting, escaping or parsing JSON documents.
 *
 * @see Code
 * @see DatabaseCode
 * @see JsonCode
 * @see PublicCode
 * @since 1.0.0
 */
@Target({ElementType.TYPE, ElementType.PACKAGE})
@Retention(RetentionPolicy.CLASS)
public @interface CodedEnum {

    /**
     * Selects the package containing the generated classes.
     *
     * <p>An empty string selects the enum's package. A different package
     * requires a public enum in a named package. A package reference, when
     * present, takes precedence over this name.
     *
     * @return the fully qualified package name, or the empty string
     * @see #converterPackageRef()
     */
    String converterPackage() default "";

    /**
     * Selects the package by a type declared in it. This is useful when an
     * IDE should update the reference as part of a package refactoring.
     * The processor examines the type without loading or initializing it.
     *
     * @return a declared type, or {@code void.class} to use the package name
     * @see #converterPackage()
     */
    Class<?> converterPackageRef() default void.class;

    /**
     * Controls generation of {@code toStorage} and {@code fromStorage}.
     * Disabling storage conversion leaves JSON and external codes available.
     *
     * <p>If neither declaration makes a choice, storage conversion is enabled.
     *
     * @return the mode for generating the storage methods
     * @see DatabaseCode
     */
    GenerationMode generateDbConverter() default GenerationMode.INHERIT;

    /**
     * Requests a separate Jakarta Persistence attribute converter named
     * {@code StateJpaConverter} for an enum named {@code State}.
     * It delegates non-null values to the storage methods and preserves SQL
     * nulls in both directions. Applications select the converter explicitly.
     *
     * <p>This option requires storage conversion and the Jakarta Persistence
     * API on the consumer's compilation class path.
     *
     * <p>If neither declaration makes a choice, no adapter is generated.
     *
     * @return the mode for generating the persistence adapter
     */
    GenerationMode generateJpaConverter() default GenerationMode.INHERIT;

    /**
     * Determines how {@code toJson} and {@code fromJson} translate strings.
     * The default uses exact spelling, so introducing a new lowercase value
     * cannot change the interpretation of an existing uppercase value.
     *
     * @return the JSON generation mode
     * @see JsonCode
     */
    JsonGenerationMode generateJsonConverter() default JsonGenerationMode.EXACT;

    /**
     * Controls the immutable list returned by {@code publicDescriptors()}.
     * Each descriptor records the enum value, public ID, name and description.
     * Entries follow declaration order. Hiding a descriptor does not prevent
     * conversion of the corresponding constant.
     *
     * @return the descriptor inclusion mode
     * @see PublicCode#omit()
     */
    DescriptorGenerationMode generatePublicDescriptorConverter() default DescriptorGenerationMode.EXPLICIT;
}
