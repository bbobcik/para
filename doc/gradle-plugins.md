# Gradle plugins

## Resolve the plugins

Gradle resolves plugin IDs separately from Java dependencies.
Add Maven Central at the start of the consuming project's `settings.gradle`.

```groovy
pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}
```

For [local builds](../README.md#try-para-locally), add the staged repository before `mavenCentral()` in this block and use the checkout version for every Para plugin.

## Integration tests

```groovy
plugins {
    id 'cz.auderis.para.integration-tests' version '1.0.1'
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
    id 'cz.auderis.para.pki' version '1.0.1'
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
    id 'cz.auderis.para.pki-fixtures' version '1.0.1'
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

### Choosing an algorithm

Structured profiles and additional output formats are available since 1.0.1.
Use the existing plugin IDs and replace the producer recipe with a public test recipe such as this one.

```yaml
seed: example
algorithm: RSA
rsaBits: 3072
rsaDigest: SHA-384
formats: [JKS, PEM, BASE64]
identities:
  - {name: sender, purpose: signing, rsaBits: 2048}
  - {name: caller, purpose: client}
  - {name: service, purpose: server, hosts: [localhost, 127.0.0.1]}
  - {name: stale, purpose: client, validity: expired, certificateOnly: true}
```

Choose one algorithm for the entire recipe, either `RSA` or `Ed25519`.
RSA defaults to 3072 bits and SHA-256 certificate signatures.
Set `rsaBits` to an integer divisible by eight between 2048 and 8192 inclusive.
The recipe value applies to both authorities and all identities unless a leaf supplies its own size.
In the example, the sender uses a 2048-bit key and all other keys use 3072 bits.
Set `rsaDigest` once per recipe to `SHA-256`, `SHA-384` or `SHA-512`.
This example signs every certificate with SHA-384 while the sender can still sign XML with SHA-256.
Ed25519 rejects both RSA settings.
Only the simple list of labels can omit the algorithm, in which case it retains the 1.0.0 Ed25519 behavior.
An unsupported algorithm fails before the archive is opened.
Keep the JDK and provider fixed when comparing generated RSA certificate fingerprints.
The generator uses a publicly seeded test random stream, so anyone can regenerate these private keys.

Every leaf permits digital signatures.
A signing leaf has no extended key usage restriction, so consumers must select it by alias.
Client and server leaves have the corresponding TLS extended key usage.
Only a server profile accepts `hosts`, which defaults to the identity name and supports lowercase DNS labels beginning with a letter and literal IP addresses.
The default `normal` validity runs from 2025-01-01 to 2045-01-01 at midnight UTC.
Use `expired` to end validity on 2025-01-02 or `future` to start it on 2044-01-01.
Use a fixed validation date such as 2030-01-01 for negative tests.
With `certificateOnly: true`, the ZIP contains only the public PEM for that leaf even when additional formats are selected.

The optional `formats` list adds files alongside the standard PKCS#12 stores and `root.pem`.

| Value | Output | Contents |
| --- | --- | --- |
| `JKS` | `sender.jks` and peers, `trust.jks` | Each identity has a private key and chain, while trust contains only the root |
| `PEM` | `sender.pem` and peers | One public leaf certificate per identity |
| `BASE64` | `sender.p12.base64` and peers, `trust.p12.base64` | The exact corresponding PKCS#12 bytes in unwrapped Base64 |

#### Rehearsing a replacement

Inventory recipes that omit the algorithm and any pinned fingerprints in test consumers.
Set the new algorithm explicitly, regenerate the whole chain and replace the test truststore and identities together.
Run `./gradlew :para-gradle-pki:test` in Para and rerun signing, hostname verification, mutual TLS and rejection tests in each consumer.
Stop if any provider cannot load the keys or if a peer still expects the prior trust anchor.
To roll back, restore the previous recipe and matching test trust and identities together.
Keep the previous implementation available until consumer checks pass.

RSA supports existing peers and shares the quantum migration risk of Ed25519.
[NIST IR 8547, Table 2](https://nvlpubs.nist.gov/nistpubs/ir/2026/NIST.IR.8547.pdf#page=22) schedules deprecation of both under NIST guidance after 2030 and disallowance after 2035.
Before adopting a replacement such as ML-DSA, verify support for key generation, certificate issuance, store round trips and application signatures in the target providers.
Check TLS negotiation separately with the actual peer stacks before advertising mutual TLS support.
Para currently supports neither ML-DSA recipes nor automatic algorithm fallback.

### Assembling a local identity

Use the producer's `assembleLocalPki` task separately from synthetic generation.
Use an isolated, trusted Gradle invocation with these environment variables scoped to that invocation.
Keep passwords out of command arguments, recipes, Gradle properties and build logs.

| Variable | Required value |
| --- | --- |
| `PARA_PKI_SOURCE` | Absolute path to a JKS or PKCS#12 store |
| `PARA_PKI_SOURCE_PASSWORD` | Shared input store and key password |
| `PARA_PKI_ALIAS` | A private key alias with a complete chain including the CA |
| `PARA_PKI_ROOT` | Absolute path to the separately trusted X.509 CA certificate in PEM or DER |
| `PARA_PKI_DESTINATION` | New absolute directory outside the checkout under an existing access-controlled parent |
| `PARA_PKI_OUTPUT_PASSWORD` | Password for both output stores and the identity key |

Run `./gradlew :test-ca:assembleLocalPki` for the producer above.
The task checks issuer names, CA basic constraints and certificate signatures up to the supplied CA before creating the destination.
It repackages the identity as `identity.p12` and the public CA as `trust.jks`.
This conversion does not establish certificate validity, revocation status or authorization for an application.
Treat the destination as private and remove incomplete output after any write failure before choosing a fresh destination.
No test task depends on this untracked task and it exposes no Gradle artifact.
