# Convention plugins and custom tasks

## Convention plugins

- Put shared configuration in precompiled Groovy script plugins under `build-logic/src/main/groovy/`, such as `para.java` and `para.publication`.
- Use an included `build-logic` build in new repositories (`pluginManagement { includeBuild('build-logic') }`) and keep `buildSrc` where it already exists.
- Implement non-trivial task logic as Java classes in the convention build, not inline script code.
- Apply plugins explicitly in each module; limit any root `allprojects` or `subprojects` block to trivial metadata such as `group`.
- Set the toolchain in the Java convention plugin: `java { toolchain { languageVersion = JavaLanguageVersion.of(25) } }`.

## Tasks and generated sources

- Declare task inputs and outputs with providers so Gradle infers producer dependencies instead of explicit `dependsOn`.
- Generate sources into `build/` and register the directory as a source set input; never write into another task's output.
- Keep tasks configuration-cache compatible: no `project` access at execution time and no mutable shared state.
- Validate build-logic changes with `--configuration-cache-problems=fail`, then run again and confirm that the cache is reused.
