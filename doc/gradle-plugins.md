# Gradle plugins

## Resolve the plugins

[Stage Para locally](../README.md#try-para-locally) first.
For a project next to the Para checkout, add the following block at the start of the consuming project's `settings.gradle`.
Gradle resolves plugin IDs separately from Java dependencies.

```groovy
pluginManagement {
    repositories {
        maven { url = uri('../para/build/release/repository') }
        mavenCentral()
        gradlePluginPortal()
    }
}
```

## Integration tests

```groovy
plugins {
    id 'cz.auderis.para.integration-tests' version '1.0.0'
}
```

Place tests in `src/integrationTest/java` and resources in `src/integrationTest/resources`.
The suite inherits the Java project's test dependencies.
Supply a JUnit engine and the JUnit Platform launcher.
Run `./gradlew integrationTest` to execute just the suite or `./gradlew check` to include it in normal verification.

## Synthetic certificates

Use this setup when multiple projects need test certificates issued by the same authority.
The [standalone consumer](../tools/release/consumer/build.gradle) demonstrates the complete arrangement.

In the producer project, such as `:test-ca`, apply the following plugin.

```groovy
plugins {
    id 'cz.auderis.para.pki' version '1.0.0'
}
```

Create `src/test/pki/fixtures.yaml` in that project.

```yaml
seed: public-demo
identities: [localhost, client]
```

Configure each consuming Java project as follows.

```groovy
plugins {
    id 'cz.auderis.para.pki-fixtures' version '1.0.0'
}

dependencies {
    pkiTestFixtures project(path: ':test-ca', configuration: 'pkiFixtures')
}
```

The producer's `packagePkiFixtures` task creates `build/pki/fixtures.zip`.
The consumer's `extractPkiFixtures` task provides the directory to all Gradle `Test` tasks through `System.getProperty("para.test.pki.dir")`.
Set the Gradle property `para.pki.property` to change the system property name.
Each lowercase DNS label becomes a PKCS#12 filename and alias, with a leaf, intermediate and root chain.
The ZIP also contains `root.pem` and a public-only `trust.p12`.
The password is `fixture`.
**Use these publicly reproducible Ed25519 keys only for synthetic tests.**
The certificate dates are fixed from 2025-01-01 to 2045-01-01 UTC.
PKCS#12 container bytes may vary across runs.
