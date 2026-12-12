---
name: house-java-tests
description: "House style for Java tests. Use for Java test or test-fixture code: should-names, Given/When/Then, parameterized CSV tables, AssertJ only, fixed clocks, fakes before mocks, testFixtures factories and converters."
---

# Write Java tests in the house style

Each test tells one story about observable behavior; the code inside follows `house-java-code`.

## Shape

- Put tests in `src/test/java` in the production type's package, in a package-private class `<Type>Test` with package-private methods.
- Name methods `should<Outcome>` or `should<Outcome>When<Condition>`; they may declare `throws Exception`.
- Mark the phases `// Given`, `// When`, `// Then`, or `// When / Then` for an exception assertion, and create fixtures in Given. Omit an empty Given when parameters supply the entire fixture.
- Test one behavior per method; for a behavior change, write the failing test first.

```java
@Test
void shouldRejectAPriceListWithUnexpectedUnits(@TempDir Path files) throws Exception {
    // Given
    final ImportRequest request = request();
    final Path archive = archive(files.resolve("wrong-units.zip"), "Price[Currency/kg]");
    final var parser = new PriceListParser();

    // When / Then
    assertThatExceptionOfType(IOException.class)
            .isThrownBy(() -> parser.parse(archive, request))
            .withMessageContaining("price units");
}
```

For a regression, demonstrate the pre-fix failure on the observable contract. For example, prove a rejected import leaves storage unchanged as well as checking its exception.

## Parameterized by default

- Use `@ParameterizedTest(name = "{0}")` whenever variants share the action and assertions; keep `@Test` for a behavior with exactly one meaningful case.
- Start each row with a case description, pass behavior variables as parameters, and keep the body independent of the case.
- Write `@CsvSource(textBlock = /* language=CSV */ """...""")`, also for one column, instead of `@ValueSource`.
- An unquoted empty cell is `null` and `""` is an empty string; quote whitespace and set `quoteCharacter = '"'` when values contain commas.
- Use `@EnumSource` to cover every constant deliberately and `@MethodSource` for object graphs or data that CSV would make cryptic.
- Convert one cell with an `ArgumentConverter` and several columns with an `ArgumentsAggregator`; never invent a mini-language inside a cell.

```java
@ParameterizedTest(name = "{0}")
@CsvSource(textBlock = /* language=CSV */ """
        Absent window,  ,         true
        Empty window,   "",       false
        Decimal comma,  "PT0,5S", false
        """, quoteCharacter = '"')
void shouldValidateTheReportingWindow(String scenario, String window, boolean expectedValid) {
    // When
    final boolean valid = WindowValidator.isValid(window);

    // Then
    assertThat(valid).isEqualTo(expectedValid);
}
```

## Assertions

- Assert with AssertJ only (`assertThat`, `assertThatThrownBy`, `assertThatExceptionOfType`), never JUnit `assertEquals`, `assertTrue`, `assertThrows` or Hamcrest.
- Make the domain object the subject and prefer `returns`, `extracting`, tuples, `satisfies` and `Condition<T>` factories to unrelated field assertions.
- Check several properties of one result with injected soft assertions: `@ExtendWith(SoftAssertionsExtension.class)` and an `@InjectSoftAssertions SoftAssertions softly` field.
- Assert the exception type and the forensic part of its message.
- Write expected values independently of the implementation.

## Determinism and doubles

- Use `Clock.fixed` with explicit zones, fixed UUIDs and identifiers, and `@TempDir`; control time, randomness, locale, time zone, network and user preferences explicitly.
- Wait on an observable condition with a bounded timeout instead of sleeping.
- Create mutable fixtures per test, and restore global state such as system properties in `finally`.
- Prefer a small handwritten fake or recording stub when a collaborator needs to be controlled.

## Reusable test support

- Keep a helper used by one test class private in that class.
- Check `libs/para-test` before adding a reusable helper.
  Follow the [fixture wiring guide](references/gradle-project.md) for shared dependencies and the [converter guide](references/param-converter.md) for Jupiter inputs.
- Give reusable fixtures their own tests, including failure and cleanup behavior.

## Architecture tests

- Before writing or changing an ArchUnit rule, load `house-code-checks`.
