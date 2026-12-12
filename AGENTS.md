# Para agent contract

Para provides Java utilities, enum annotation processing, Spring and JUnit support, and Gradle plugins.

## Design and documentation

- Read [the architecture guide](doc/architecture.md) before changing dependency boundaries or publication layout.
  Keep Java libraries under `libs/`, publishable Gradle plugins under `plugins/` and internal conventions under `build-logic/`.
  Add an optional module with its first concrete use case and architecture test.
- Maintain current decisions by topic in the architecture guide.
  Update the relevant section in place and explain the constraint, choice and effect on consumers.
  Group related decisions together. Keep release history in `CHANGELOG.md` and operating steps in [the release guide](doc/releasing.md).
- Write Markdown one sentence per line and check relative links, commands and examples against the checkout.
  Keep local plans, logs and private reference paths out of tracked files.
- Keep project skills specific to recurring Para tasks.
  Prefer a short rule here for guidance that needs no separate procedure.
  When refreshing house conventions, reconcile local edits and preserve the selected scope.

## Java contracts

- Keep core independent of Spring and annotation processors.
  Put processor implementations on the compiler path and keep JUnit and Spring dependencies compile-only in `para-test`.
- Declare public enums as top-level types in their own files, including options used by interfaces and annotations.
- Write public Javadoc in the style and depth of the JDK.
  Start with a concise summary, then explain defaults, edge cases, failure behavior and caller obligations.
  Include a worked example for interacting options and link related operations.
  See [CodedEnum](libs/para-core/src/main/java/cz/auderis/para/enums/CodedEnum.java) and [MutableClock](libs/para-test/src/main/java/cz/auderis/para/test/time/MutableClock.java).
- Review rendered Javadoc for public API changes and check examples against executable tests, including generated APIs.
- Attach processor diagnostics to the relevant declaration or annotation value.
  Test the message and location with a failing compilation.
  Preserve causes when translating failures and keep secrets and raw payloads out of diagnostics.

## Verification

- Inspect callers, contracts and generated output before changing behavior.
  Fix generators at their source and preserve published contracts unless the change includes a migration.
- Start with the narrowest applicable Gradle wrapper task, such as `./gradlew :para-core:test`, and finish with `./gradlew build`.
  The build includes Checkstyle, Error Prone, NullAway and architecture tests.
  Never suppress, baseline or weaken a check to obtain a pass.
- Reproduce defects where feasible and test the changed behavior.
  For reviews, identify each material finding by location, consequence and smallest useful correction.
  Report evidence and any verification gaps.
- Follow the release guide for candidate checks.
  Use only synthetic PKI inputs and keep generated fixture archives out of publications.
  Keep signing keys and Central credentials local.

## Git and execution

- Preserve unrelated work and confirm authority before changing Git state, accessing a desktop or sharing material externally.
  Keep machine-specific settings in ignored files.
  Reconcile uncertain external writes before retrying.
- Before committing, verify the checkout, branch, author, committer and index.
  Review the staged diff for secrets and unintended files, run both staged and unstaged whitespace checks, and run `tools/check-repository.sh`.
- Commit one logical change at a time.
  Use a capitalized imperative subject of at most 72 characters without a trailing period, for example `Validate generated enum aliases`.
  Use the same format for pull request titles.
  Preserve existing hook configuration.

## Task guidance

| Work | Local instructions |
| --- | --- |
| Java implementation | [house-java-code](.agents/skills/house-java-code/SKILL.md) |
| Java tests and fixtures | [house-java-tests](.agents/skills/house-java-tests/SKILL.md) |
| Gradle builds and packaging | [house-gradle-build](.agents/skills/house-gradle-build/SKILL.md) |
| Lint failures and rule changes | [house-code-checks](.agents/skills/house-code-checks/SKILL.md) |
| Repository and release scripts | [house-scripts](.agents/skills/house-scripts/SKILL.md) |
