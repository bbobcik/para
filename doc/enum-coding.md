# Enum coding

An enum can have separate names in Java, a database and an API.
Para generates a companion class at compile time so callers can convert between those representations without reflection.
The examples below are independent.

## Set up the processor

Use [Maven Central](../README.md#use-para-from-maven-central) and match the annotation and processor versions.
For a library that exposes annotated enums, apply the Gradle `java-library` plugin.

```groovy
dependencies {
    compileOnlyApi 'cz.auderis.para:para-core:1.0.1'
    annotationProcessor 'cz.auderis.para:para-enum-processor:1.0.1'
}
```

The compiler retains `@CodedEnum` and `@Code` in class files.
When javac reads an annotated enum, it may warn about missing annotation methods such as `Code.storage()` if the annotation types are absent.
With `-Werror` these warnings fail compilation.
The `compileOnlyApi` dependency supplies those types to the library’s tests and downstream Gradle projects without putting them on the runtime classpath.
Keep the processor on the declaring project's `annotationProcessor` path.

In an application, use `compileOnly` for `para-core` and add `testCompileOnly` at the same version if tests compile against annotated enums.
Consumers that resolve only Maven POMs may also need to declare the annotation dependency explicitly.
Use `implementation` if the application calls Para utilities at runtime.

## Storage codes and external names

```java
import cz.auderis.para.enums.Code;
import cz.auderis.para.enums.CodedEnum;

@CodedEnum
public enum State {
    @Code(storage = "P", external = "pending", aliases = "old")
    WAITING,
    DONE
}
```

The processor generates `StateCodec` in the same package as the top-level enum.
`fromExternal("old")` returns `State.WAITING`, `toExternal(State.WAITING)` returns `"pending"`, and `toStorage(State.WAITING)` returns `"P"`.
Unannotated constants use their names in both directions.
Duplicate codes within either channel fail compilation.
Generated classes have no Para runtime dependency.
See the [annotation contract](../libs/para-core/src/main/java/cz/auderis/para/enums/CodedEnum.java) for all generation options.

## Separate database, JSON and public representations

Use the individual annotations when a single external spelling would conflate two protocols.

```java
package example.domain;

import cz.auderis.para.enums.CodedEnum;
import cz.auderis.para.enums.DatabaseCode;
import cz.auderis.para.enums.DescriptorGenerationMode;
import cz.auderis.para.enums.JsonCode;
import cz.auderis.para.enums.JsonGenerationMode;
import cz.auderis.para.enums.PublicCode;

@CodedEnum(converterPackage = "example.wire",
        generateJsonConverter = JsonGenerationMode.LENIENT,
        generatePublicDescriptorConverter = DescriptorGenerationMode.EXPLICIT)
public enum State {
    @DatabaseCode("P")
    @JsonCode(value = "in-progress", aliases = "working")
    @PublicCode(id = "pending", name = "Pending", description = "In queue")
    OPEN,

    @DatabaseCode(value = "?", isFallbackDefault = true)
    @PublicCode(omit = true)
    UNKNOWN
}
```

| Call on `example.wire.StateCodec` | Result |
| --- | --- |
| `toStorage(State.OPEN)` | `"P"` |
| `fromStorage("unmapped")` | `State.UNKNOWN` |
| `fromJson("WORKING")` | `State.OPEN` |
| `toJson(State.OPEN)` | `"in-progress"` |
| `toExternal(State.OPEN)` | `"pending"` |
| `publicDescriptors()` | One entry for `OPEN` |

Set `converterPackageRef = WireTypes.class` to follow the package of a reference type in preference to a literal package name.
The default JSON mode is `EXACT`.
When `@JsonCode` is absent, exact and lenient modes recognize Jackson's `@JsonProperty` and `@JsonAlias` on constants.
`PUBLIC_CODE` reuses external identifiers and aliases, while `NONE` omits JSON methods.
These methods convert decoded strings and do not register Jackson serializers.
Set `generateJpaConverter = GenerationMode.ENABLED` and supply the Jakarta Persistence API to generate a null-preserving `StateJpaConverter` for explicit use with `@Convert`.

## Package defaults for annotated enums

Place the following in `example/domain/package-info.java` to share conversion settings.

```java
@CodedEnum(generateDbConverter = GenerationMode.DISABLED,
        generateJsonConverter = JsonGenerationMode.LENIENT)
package example.domain;

import cz.auderis.para.enums.CodedEnum;
import cz.auderis.para.enums.GenerationMode;
import cz.auderis.para.enums.JsonGenerationMode;
```

Only enums with their own `@CodedEnum` participate.
Subpackages have independent settings.

| Enum declaration | Storage methods | JSON matching |
| --- | --- | --- |
| `enum Internal { A }` | No codec | No codec |
| `@CodedEnum enum Priority { HIGH }` | Disabled | Lenient |
| `@CodedEnum(generateDbConverter = GenerationMode.ENABLED) enum State { OPEN }` | Enabled | Lenient |
| `@CodedEnum(generateJsonConverter = JsonGenerationMode.EXACT) enum Flag { ON }` | Disabled | Exact |

For `generateDbConverter` and `generateJpaConverter`, omission and `GenerationMode.INHERIT` both defer to the package.
If the package also defers, storage defaults to enabled and JPA defaults to disabled.
Setting either destination option on an enum replaces the package's destination choice.
Use `converterPackage = ""` to generate beside the enum.
