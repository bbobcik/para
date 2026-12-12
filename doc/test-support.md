# Para test support

Configure [Maven Central](../README.md#use-para-from-maven-central) and add `testImplementation 'cz.auderis.para:para-test:1.0.1'` to a Java 25 project.
All packages below start with `cz.auderis.para.test`.
The artifact declares no runtime dependencies.
The adapters are tested with Jupiter 6.1.3 and Spring 7.1.0.

| Package | Consumer supplies | Use |
| --- | --- | --- |
| `time`, `id`, `resource`, `pki` | JDK | Controlled time, repeatable UUIDs, resources and test certificates |
| `compiler` | JDK including javac | Compile sources and inspect diagnostics and generated text |
| `junit` | JUnit Jupiter, including Params for converters | Argument conversion, fixture injection and lifecycle control |
| `spring` | Spring Context, plus Spring Test and Jupiter for `@IntegrationTestCases` | Test clocks, scheduling and integration profiles |

## Parameterized tests

The following example assumes that `sample.txt` resides in the test package on the test resource path.
Jupiter resolves the CSV arguments first and Para supplies the trailing fixture parameter.

```java
@ExtendWith(ParaExtension.class)
class MessageTest {

    @ParameterizedTest
    @CsvSource(textBlock = """
            sample.txt, AQID, MTWTF__
            """)
    void shouldReadFixtures(@LocalResource String text,
                            @Base64Bytes byte[] payload,
                            @DayOfWeekSet Set<DayOfWeek> days,
                            MutableClock clock) {
        assertThat(text.strip()).isEqualTo("example");
        assertThat(payload).containsExactly(1, 2, 3);
        assertThat(days).hasSize(5);
        assertThat(clock.instant()).isEqualTo(Instant.EPOCH);
    }
}
```

- `@LocalResource` accepts a path relative to the declaring test class or an absolute path starting with `/`.
  Use `anchor = SharedFixtures.class` to select another base.
  Choose `String` or `Reader` for strict UTF-8, and `byte[]` or `InputStream` for unmodified data.
  Set `stripBom = true` to drop a single leading UTF-8 byte-order mark from text.
  Resources are read eagerly and the underlying streams closed before the test runs.
- `@Base64Bytes` uses the basic Base64 alphabet.
  Empty text decodes to an empty array.
- `@DayOfWeekSet` uses seven positions from Monday through Sunday.
  A matching letter selects the day and an underscore excludes it.
- `@EnumSetSpec(DayOfWeek.class)` accepts `*`, `-`, `MONDAY+FRIDAY` or `~SATURDAY+SUNDAY`.
  Use this form when listing constants is clearer than a mask.

The converters work without registering `ParaExtension`.
Outside Jupiter, use `TestResources.bytes(anchor, path)` and `TestResources.utf8(bytes, stripBom)`.

## Choose a fixture lifetime

| Lifetime | Entry point | Behavior |
| --- | --- | --- |
| One test invocation | `@ExtendWith(ParaExtension.class)` | Supplies method parameters of exact type `MutableClock`, `TestIds` or `PkiFixtures` on demand. Repeated and parameterized invocations start fresh. |
| One Spring context | `@Import(TestClockConfiguration.class)` | Creates a primary mutable UTC clock. A cached context retains its state. |
| One launcher session | `@RegisterExtension` with `SessionResource<T>` | Lazily creates one closeable resource per extension instance in the session. Jupiter closes it with the store. |

Para's Jupiter extension starts time at the Unix epoch and uses seed zero for IDs.
Use `new TestIds(seed)` for a different sequence and `reset()` to repeat it.
Keep predictable identifiers in test data.

To share a test server, register one extension instance in a common base class and request the exact server type as a test method parameter.
The example assumes a consumer-owned `TestServer` implementing `AutoCloseable` and a zero-argument factory.

```java
@RegisterExtension
static final SessionResource<TestServer> SERVER =
        new SessionResource<>(TestServer.class, TestServer::start);
```

Keep Jupiter store auto-closing enabled.
Separate Gradle workers own separate sessions.
Tests using a shared server still own cleanup of their application data.
Para installs no global launcher listener and starts no services automatically.

Use `@WithSystemProperty(name = "example.mode", value = "offline")` on a method to scope a property to that invocation.
After teardown, Para restores the previous value or clears a previously absent key, including on failure.
Coordinate other writers through Jupiter's system-properties resource lock.
Use `@OrderedExecution` and distinct `@Order` values for deliberate method or nested-class sequences.

## Spring scheduling

`@IntegrationTestCases` enables the Spring extension and activates the `test` and `integrationTest` profiles.
Choose the application context explicitly, for example with `@ContextConfiguration(classes = TestSchedulingConfiguration.class)`.
Container startup and database settings remain with the consumer.

`TestSchedulingConfiguration` imports the clock configuration and supplies a primary `TestTaskScheduler`.
Advance the context's own clock to drive its scheduler.
A separate Jupiter-injected clock has an independent timeline.

```java
MutableClock clock = new MutableClock(Instant.EPOCH, ZoneOffset.UTC);
TestTaskScheduler scheduler = new TestTaskScheduler(clock);
AtomicInteger ticks = new AtomicInteger();
ScheduledFuture<?> job = scheduler.scheduleAtFixedRate(ticks::incrementAndGet, Duration.ofSeconds(1));
clock.advance(Duration.ofSeconds(3));
job.cancel(false);
assertThat(ticks.get()).isEqualTo(3);
```

One-shot and fixed-rate tasks run synchronously on the advancing thread.
Without an explicit start time the first firing is one period after registration.
Ties follow registration order and callbacks observe the final clock instant.
A single advance runs at most 10,000 callbacks by default.
If that limit is exceeded the clock retains its new instant and pending work can resume with a zero advance.
Trigger and fixed-delay scheduling are unsupported.
Cancel recurring tasks before reusing a test context.

## PKI fixtures

Apply the [Gradle fixture consumer](gradle-plugins.md#synthetic-certificates) and request a `PkiFixtures` method parameter or call `PkiFixtures.fromSystemProperty()`.
For a custom directory property, construct the reader with the extracted directory path.

```java
PkiFixtures pki = PkiFixtures.fromSystemProperty();
List<X509Certificate> chain = pki.chain("localhost");
assertThat(chain.getLast()).isEqualTo(pki.trustStore().getCertificate("root"));
```

Use `identity(name)` to read a fresh PKCS#12 store and `identityPath(name)` for APIs requiring a file.
The keys are reproducible from public inputs and are only for synthetic tests.

## Processor fixtures

Compile several units together to test package-level defaults.
The following example uses Para's enum annotations and processor as test dependencies.

```java
SourceCompiler compiler = SourceCompiler.forLibrary(Code.class).withRelease(25);
Map<String, String> units = Map.of(
        "sample/package-info.java", "@cz.auderis.para.enums.CodedEnum package sample;",
        "sample/Entry.java", "package sample; @cz.auderis.para.enums.CodedEnum public enum Entry { READY }",
        "sample/Other.java", "package sample; public enum Other { HIDDEN }");
Compilation result = compiler.compile(root, units, new EnumProcessor());
assertThat(result.errors()).isEmpty();
assertThat(result.generatedSources()).containsOnlyKeys("sample/EntryCodec.java");
```

Pass a fresh `@TempDir Path root` and a new processor for each compilation.
Use `SourceCompiler.forClasspath(List<Path>)` for explicit dependencies.
The returned source map contains Java files requested through the compiler's Java source output, keyed by slash-separated paths.
The map remains available after the temporary directory is removed.
