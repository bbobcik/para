# Shared test code

Para modules inherit JUnit Jupiter, AssertJ and the launcher from `para.java`.
Add the Para test library only where a module needs its fixtures.

```groovy
dependencies {
    testImplementation project(':para-test')
}
```

Keep assertions and helpers private when only one test class needs them.
For reusable consumer-facing fixtures, check the existing packages in `libs/para-test` and document the contract in `doc/test-support.md`.
Do not add a dependency from `para-test` to itself.

Architecture rules are a separate case.
The convention plugin compiles the shared sources in `libs/architecture` into every module's tests.
The PKI plugin also compiles generator tests from `libs/pki-fixtures`.
Neither directory is a published test-fixture variant.
