# Parameter converters and aggregators

Data-driven tests keep the scenario table visible and the test signature clean; conversion code stays reusable and out of the test.

Contents: choosing a mechanism, converters, aggregators, documentation and tests.

## Choose a mechanism

| Test input | Mechanism |
| --- | --- |
| Value with built-in conversion (number, date, instant, duration, enum) | No custom code |
| One compact, stable token per value (`C-1001`, `EUR 12.50`, `READ+WRITE`) | `ArgumentConverter` |
| One object assembled from several columns | `ArgumentsAggregator` |
| Long text, JSON, XML, regular expressions, generated data, or CSV that would need heavy escaping | `@MethodSource` |

Check `libs/para-test` for an existing converter, such as an enum-set spec, before writing one.

## Converters

- Extend the narrowest base: `TypedArgumentConverter<S, T>` for fixed types, `SimpleArgumentConverter` for target-type conversion, raw `ArgumentConverter` only when annotation metadata from `ParameterContext` is needed.
- Define one canonical, human-readable grammar and add special tokens only when they make the table clearer.
- Define `null`, empty, blank and malformed input explicitly, and throw `ArgumentConversionException` naming the source value, the expected grammar and the target.
- Keep parsing deterministic and free of side effects, locale and time-zone surprises, and business logic.
- Wrap a reused converter in a meta-annotation named for the target meaning, with its grammar and examples in Javadoc.

```java
/**
 * Converts {@code C-<digits>} cells to {@link CustomerId}; an empty cell yields {@code null}.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
@ConvertWith(CustomerIdConverter.class)
public @interface CustomerIdSpec {
}
```

```java
public class CustomerIdConverter extends TypedArgumentConverter<String, CustomerId> {
    private static final Pattern FORMAT = Pattern.compile(/* language=RegExp */ "C-\\d+");

    public CustomerIdConverter() {
        super(String.class, CustomerId.class);
    }

    @Override
    protected CustomerId convert(String source) {
        if (null == source) {
            return null;
        }
        final String spec = source.strip();
        if (!FORMAT.matcher(spec).matches()) {
            throw new ArgumentConversionException("Invalid customer ID '%s'; expected C-<digits>".formatted(source));
        }
        return new CustomerId(spec);
    }
}
```

A converter that reads annotation metadata implements `ArgumentConverter` and finds its annotation through the context:

```java
@Override
public Object convert(Object source, ParameterContext context) {
    final EnumSetSpec spec = context.findAnnotation(EnumSetSpec.class)
            .orElseThrow(() -> new ArgumentConversionException("Missing @EnumSetSpec"));
    return parse((String) source, spec.value());
}
```

Keep such a grammar small and documented, for example `*` for all constants, `-` for none, `A+B` for a selection and `~A+B` for all except the listed ones.

## Aggregators

- Prefer one column per logical field to a packed cell; columns stay scannable and a failing row is easy to read.
- Keep the column order stable, name the test parameters meaningfully, and report the failing column in `ArgumentsAggregationException`.
- Switch to `@MethodSource` when the target has so many fields that the table stops being readable.

```java
public class RequestSpecAggregator implements ArgumentsAggregator {
    @Override
    public Object aggregateArguments(ArgumentsAccessor accessor, ParameterContext context) {
        final String input = accessor.getString(1);
        if (null == input || input.isBlank()) {
            throw new ArgumentsAggregationException("Column 1 'input' must not be blank");
        }
        return new RequestSpec(input, accessor.getInteger(2), accessor.getBoolean(3));
    }
}
```

```java
@ParameterizedTest(name = "{0}")
@CsvSource(textBlock = /* language=CSV */ """
        Strict request,  input1, 1, true
        Lenient request, input2, 2, false
        """)
void shouldProcessTheRequest(String scenario, @AggregateWith(RequestSpecAggregator.class) RequestSpec spec) {
    // When
    final Result result = processor.process(spec);

    // Then
    assertThat(result.suffix()).isEqualTo(spec.expectedSuffix());
}
```

Packing the same fields into one cell (`input=input1|suffix=1|strict=true`) invents a mini-language; use the aggregator.

## Documentation and tests

- Document each reusable annotation: target type, source format, special tokens, null and empty semantics, and examples.
- Test reusable converters and aggregators directly: canonical input, whitespace, null, malformed input, invalid tokens or enum names, and empty values.

## Avoid

- Converters where aggregation is clearer, several equivalent delimiters, silent acceptance of malformed input, ambiguous blank handling, generic annotation names, and parsers that accept unrelated input types.
