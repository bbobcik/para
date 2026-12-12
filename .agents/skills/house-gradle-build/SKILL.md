---
name: house-gradle-build
description: "House rules for Gradle builds. Use when editing build.gradle, settings.gradle, libs.versions.toml or build logic: Groovy DSL, catalog bundles, convention plugins, toolchains, configuration cache."
---

# Maintain Gradle builds

## Layout

- Write `build.gradle` and `settings.gradle` in the Groovy DSL; do not introduce the Kotlin DSL.
- Run builds through the repository's Gradle wrapper, starting with the narrowest task of the touched module.
- Check `settings.gradle` before treating a directory as an active module.
- Declare repositories only in `settings.gradle` with `repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS`, and never add `mavenLocal()`.
- Keep module build files declarative: plugins, dependencies and module-specific configuration, with shared configuration in convention plugins named `para.<role>`.
- Before creating or changing convention plugins, custom tasks or generated sources, read [build logic](references/build-logic.md).

## Version catalog

- Declare every library, platform and plugin with its version in `gradle/libs.versions.toml` or the catalog the repository already uses.
- Share one `[versions]` entry among artifacts released together and reference it with `version.ref`.
- Group libraries that modules always use together in `[bundles]` and use `libs.bundles.<name>`.
- Import BOMs with `platform(libs.<name>.bom)` and omit the versions they manage.
- Use catalog aliases for external dependencies. The [release consumer](../../../tools/release/consumer/build.gradle) resolves Para by its published coordinates to exercise the staged repository.
- Do not upgrade a dependency's major version as a side effect of other work.

## Java configuration and publication

- Use the JDK 25 toolchain from `para.java` and preserve configuration-cache support.
- Keep shared analysis in `para.code-quality` and upgrade analysers separately from other dependencies.
- For publication changes, follow the [local rehearsal](../../../doc/releasing.md#local-rehearsal).
  Check POMs, module metadata and plugin markers through the standalone consumer, including its POM-only pass.
- Keep the unpublished generator and architecture tests out of the list of standalone publications.
