# Para changelog

## 1.0.1 - 2026-12-12

- Added synthetic signing and mutual TLS profiles with one algorithm per recipe, configurable RSA key sizes and certificate signature digests, and compatibility with Ed25519 recipes.
- Added expired, future and certificate-only fixtures and optional JKS, PEM and Base64 outputs.
- Added an isolated local task that checks issuer signatures against an explicit trust anchor before repackaging an existing identity.
- Documented how to expose annotated enums to strict Java compilers without adding a runtime dependency on Para.
- Fixed the release tool to show the required arguments when a signing command is incomplete.

## 1.0.0 - 2026-12-12

- Added enum coding, generated converters, map collectors, cleanup and text utilities.
- Added Spring clock configuration and test support for JUnit and Spring.
- Added Gradle plugins for integration tests and synthetic certificate fixtures.
