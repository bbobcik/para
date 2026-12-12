# Rule catalog

Checks configured in Para.

## Java sources (Checkstyle, `config/checkstyle/checkstyle.xml`)

| Rule | Check |
| --- | --- |
| `final` on assigned-once locals and enhanced-for variables | `FinalLocalVariable` with `validateEnhancedForLoopVariable` |
| `var` only for a constructor call or a resource | `MatchXpath` id `RestrictedVar` |
| Braces on every body | `NeedBraces` |
| Single-type imports; order: other, `javax.*` and `java.*`, static | `AvoidStarImport`, `CustomImportOrder`, `UnusedImports` |
| Records instead of `@Data`, `@Value`, `@Builder` | `IllegalImport` id `LombokDataTypes` |
| AssertJ only; `@CsvSource` instead of `@ValueSource` | `IllegalImport` ids `AssertJOnly`, `CsvSourceRows` |
| `package-info.java`; Javadoc on public types and members | `JavadocPackage`, `MissingJavadocType`, `MissingJavadocMethod` (main sources only) |

## Compilation (Error Prone and NullAway, `para.code-quality`)

| Rule | Check |
| --- | --- |
| No `null` in new APIs | NullAway in JSpecify mode over the package root, main sources |
| Explicit locale for case conversion and locale-sensitive formatting, including numeric IDs | `StringCaseLocaleUsage`, `DefaultLocale` at error |
| Explicit zones | `JavaTimeDefaultTimeZone` at error |
| No compiler warnings | `-Xlint:all -Werror`, except annotation-processing notes and `serial` |

Checkstyle and Error Prone skip `build/generated/`; javac lint still covers generated sources, so compile a generator whose output raises warnings in a module of its own.

## Structure (ArchUnit, `ArchitectureTest` per module)

| Rule | Rule field |
| --- | --- |
| Test names start with `should` | `testMethodsNameTheOutcome` |
| Time from an injected `Clock`; only the wiring class creates the system clock | `timeComesFromAnInjectedClock` |
| `Optional` only as a return type | `optionalIsNotAField`, `optionalIsNotAParameter` |
| Constructor injection only | `dependenciesArriveThroughConstructors` |
| No package cycles in production code | `packagesAreFreeOfCycles` |
| Every Java module has an `ArchitectureTest` | `requireArchitectureTest` task in `para.java`, part of `check` |

## Other files

| Rule | Check |
| --- | --- |
| Commit subject format, no Conventional Commit types | `.githooks/commit-msg`; `tools/check-repository.sh --ci <base>` in CI, which also rejects `fixup!` commits |
| No Python, no tracked plan files, LF line endings, executable scripts | `tools/check-repository.sh` |
| Analyser upgrades arrive as one change | `code-analysis` group in `.github/dependabot.yml` |

## Still prose

Given/When/Then markers, naming quality, Javadoc content, the smallest change, design decisions and reports need judgment and stay in the skills.
