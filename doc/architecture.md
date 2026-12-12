# Para architecture

## Dependency boundaries

Para separates code by the classpath that loads it.
The four Java libraries and two Gradle plugin implementations use the Maven group `cz.auderis.para` and share one version.
A consumer can adopt any one of them independently.

| Consumer need | Artifact | Where it runs |
| --- | --- | --- |
| Cleanup, collection and text utilities | `para-core` | Application runtime |
| Enum declarations and code annotations | `para-core` | Compile classpath only when using annotations alone |
| Enum validation and codec generation | `para-enum-processor` | Compiler processor path |
| Fallback clock | `para-spring` | Application runtime, explicitly registered |
| Fixtures, Jupiter extensions and Spring test adapters | `para-test` | Test classpath |
| Integration test suite | `para-gradle-plugins` | Gradle plugin classpath |
| Synthetic certificate production and consumption | `para-gradle-pki` | Gradle plugin classpath |

### Application and compiler

Core utilities work with the JDK alone.
The processor carries its own dependency on core so the compiler can load it independently of the application's dependencies.
Use matching core and processor versions.
Consumers supply optional APIs referenced by generated code, such as Jakarta Persistence for a requested JPA converter.

Generated class names, method signatures, annotation defaults and encoded values are consumer contracts.
Package settings apply only to enums explicitly annotated with `@CodedEnum`.
An enum constant named `IN_PROGRESS` can be stored as `P`, emitted as `in-progress` and accept the old input `running`.
Test persisted codes and accepted aliases alongside new output when changing a declaration.
See the [enum examples](../README.md#enum-coding).

### Spring and tests

Applications register the Spring clock configuration explicitly so they retain control over existing clock beans.
Test projects commonly combine JUnit and Spring, so one test artifact contains the JDK fixtures and both sets of adapters.
Its framework dependencies are compile-only.
Consumers choose their framework versions and can use standalone fixtures without starting Spring.
See [test support](test-support.md) for fixture lifetimes and dependencies.

### Gradle plugins

The integration test plugin runs its suite as part of `check`.
Verify discovery counts when adopting it in a build with an existing suite.

Both certificate plugins share one implementation so that the certificate and YAML libraries stay off the integration test plugin's classpath.
Use one producer per set of synthetic identities.
Consumers receive the archive through a Gradle project dependency.
Generated stores are test inputs and must stay out of application resources and publications.

The fixture recipe selects one algorithm for the root, intermediate and all leaves.
An RSA recipe selects a single certificate signature digest and default key size.
A leaf may override its key size independently so tests can model peers with different requirements under one issuer.
This keeps a replacement chain independent of the old signing algorithm.
The original list syntax defaults to Ed25519 for compatibility and structured identities require an explicit choice.
The [certificate guide](gradle-plugins.md#choosing-an-algorithm) describes rotation and compatibility checks.

Only the synthetic generator writes the outgoing ZIP.
It serializes generated entries directly and accepts no imports or user-selected output paths.
The producer also registers a separate untracked task for local store conversion.
It reads local settings only during execution and creates a new directory outside the checkout.
It has no outgoing artifact and no dependency relationship with packaging or tests.
Keep deployment policy, provider-specific profiles and private inputs in the consuming system.

## Build layout

[Settings](../settings.gradle) maps flat Gradle project names to directories under `libs/` and `plugins/`.
This keeps task paths and artifact names independent of directory layout.
Reserve `plugins/` for Gradle plugins that consumers can apply.
The included `build-logic/` build owns Para's internal conventions so a clean checkout can build before any Para release exists.

Two source trees under `libs/` have no standalone coordinates.
Each published project compiles the shared architecture tests from `libs/architecture/`.
The PKI plugin compiles the Java generator from `libs/pki-fixtures/` directly into its implementation.

The Java toolchain targets JDK 25.
Verify the compiler and Gradle runtime separately before advertising support for another JDK.
A lower library bytecode target alone establishes neither.

## Publication and verification

Maven Central receives all six artifacts and three Gradle plugin marker POMs in one deployment.
Each marker resolves its plugin ID to the corresponding implementation at the same version.
The [Apache 2.0 license](../LICENSE) accompanies the published JARs.

GitHub Actions builds an unsigned candidate from a reviewed commit on main.
An independent [consumer build](../tools/release/consumer/build.gradle) exercises the staged artifacts using both Gradle metadata and Maven POMs alone.
This catches classpath and plugin resolution failures that project dependencies can hide.

The maintainer verifies the candidate digest and signs the same payloads locally.
Signing keys and Portal credentials stay off GitHub.
Staging and promotion are separate operations so the maintainer can inspect validation results before publication.
The annotated tag identifies the verified commit.
The [release procedure](releasing.md) covers rehearsal, promotion, delivery checks and recovery.
