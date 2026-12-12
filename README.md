# Para

Para is a collection of Java libraries and Gradle plugins for tasks that come up across projects.
It helps you keep database codes stable as Java enums evolve, test time-dependent behavior without waiting, and share test certificates across modules.

Each part works independently.
The core utilities need only the JDK, and you can add Spring, JUnit or Gradle support where you use it.

**Java 25 · Apache 2.0**

## Enum coding

Suppose your application calls an order state `WAITING`, your database stores `P`, and your API sends `pending`.
Older clients still send `queued`.
You can keep those choices together on the enum.

```java
package example;

import cz.auderis.para.enums.Code;
import cz.auderis.para.enums.CodedEnum;

@CodedEnum
public enum OrderState {
    @Code(storage = "P", external = "pending", aliases = "queued")
    WAITING,
    SHIPPED
}
```

Para generates `OrderStateCodec` in the same package at compile time.
The old spelling still works on input, and every response uses the current spelling.

```java
OrderState state = OrderStateCodec.fromExternal("queued"); // WAITING
String stored = OrderStateCodec.toStorage(state);          // "P"
String response = OrderStateCodec.toExternal(state);       // "pending"
```

Duplicate codes fail compilation.
The generated codec needs no Para runtime dependency.
The [enum guide](doc/enum-coding.md) covers separate JSON and database mappings, JPA converters and package defaults.

## Choose what you need

| If you want to… | Start with |
| --- | --- |
| Close resources in reverse order, index a stream by key or format a list incrementally | [`para-core`](#core-utilities) |
| Generate enum conversions at compile time | [`para-core` and `para-enum-processor`](doc/enum-coding.md) |
| Advance a clock in a test, inject fixtures or run scheduled work on demand | [`para-test`](doc/test-support.md) |
| Supply a default clock in a Spring Boot application | [`para-spring`](#spring-clock) |
| Run integration tests as part of Gradle’s `check` task | [`para-gradle-plugins`](doc/gradle-plugins.md#integration-tests) |
| Share synthetic certificates between test projects | [`para-gradle-pki`](doc/gradle-plugins.md#synthetic-certificates) |

## Use Para from Maven Central

To try the enum example in a Java 25 application, use this `build.gradle`.

```groovy
plugins {
    id 'java'
}

repositories {
    mavenCentral()
}

dependencies {
    compileOnly 'cz.auderis.para:para-core:1.0.1'
    annotationProcessor 'cz.auderis.para:para-enum-processor:1.0.1'
}
```

Save the enum as `src/main/java/example/OrderState.java` and run `compileJava` in the consuming project.
You can inspect `OrderStateCodec.java` under `build/generated/sources/annotationProcessor/java/main/example/`.

For a library that exposes annotated enums, apply `java-library` and use `compileOnlyApi` for `para-core`.
This lets tests and downstream compilers read the annotations without adding Para to the runtime classpath.
See the [enum guide](doc/enum-coding.md#set-up-the-processor) for strict compilation and test dependencies.
For a working example that also uses tests and plugins, explore the [standalone consumer](tools/release/consumer/).

## Try Para locally

To test unreleased changes, run `./gradlew build stageCandidate` from this checkout with JDK 25.
On Windows, use `.\gradlew.bat` in place of `./gradlew`.
This creates a local Maven repository without uploading anything.
In a sibling project, add `maven { url = uri('../para/build/release/repository') }` before `mavenCentral()` and use the version from [gradle.properties](gradle.properties) for all Para dependencies and plugins.
For plugins, add the repository under [pluginManagement](doc/gradle-plugins.md#resolve-the-plugins).

## Core utilities

Use `implementation 'cz.auderis.para:para-core:1.0.1'` instead of `compileOnly` when calling these utilities at runtime.

- [`CleanupStack`](libs/para-core/src/main/java/cz/auderis/para/cleanup/CleanupStack.java) closes resources and runs deferred actions in reverse order, collecting failures as it goes.
- [`MapCollectors`](libs/para-core/src/main/java/cz/auderis/para/collect/MapCollectors.java) builds indexes and enum maps from streams, with explicit handling for duplicate keys.
- [`TextSeparator`](libs/para-core/src/main/java/cz/auderis/para/text/TextSeparator.java) supplies a prefix for the first item and a delimiter for the rest, even when you decide which items to include as you write.

## Spring clock

Add `implementation 'cz.auderis.para:para-spring:1.0.1'` and register [`ParaClockConfiguration`](libs/para-spring/src/main/java/cz/auderis/para/spring/ParaClockConfiguration.java) after your application’s clock definitions.
If no `Clock` bean exists, Para supplies one using `para.clock.zone`, which defaults to UTC.
For tests, [`para-test`](doc/test-support.md#spring-scheduling) provides a clock you can advance yourself.

## Explore the project

- [Architecture](doc/architecture.md) explains the module boundaries, source layout and dependency choices.
- [Changelog](CHANGELOG.md) lists changes by version.
- [Release procedure](doc/releasing.md) describes how maintainers verify, sign and deliver the artifacts.

Para is licensed under the [Apache License, Version 2.0](LICENSE).
