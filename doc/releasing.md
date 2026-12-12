# Releasing Para

All [six publications and three Gradle plugin markers](architecture.md#publication-and-verification) share one version.
GitHub Actions verifies the candidate.
The maintainer signs and publishes it locally.

## Local rehearsal

Use JDK 25, PowerShell 7.4 or newer and GnuPG 2.4 or newer with `gpg` and `gpgconf` on PATH.
Run the examples from the repository root.
The rehearsal uses the release version in `gradle.properties`.
When working on a snapshot, supply the intended release version as a local override such as `'-Pversion=1.0.1'`.

```powershell
.\gradlew.bat verifyReleaseReadiness --configuration-cache-problems=fail
pwsh -NoProfile -File tools/release/Test-Release.ps1 build/release/candidate.zip
```

The Gradle task recreates `build/release`, runs the module builds and publishes into a disposable file repository.
The [consumer](../tools/release/consumer/build.gradle) resolves all Para groups exclusively from that repository.
It exercises generated enum codecs, Spring, JUnit and all three plugin IDs twice, including a POM-only pass.
The library’s tests and a downstream Java project compile against the annotated enum with warnings treated as errors.
The downstream program also checks that the generated codec runs without `para-core`.
The rehearsal creates a temporary signing key, verifies every signature and exercises Portal success and failure responses offline.
The live deployment command rejects local candidates.
Keep signed output outside `build/`.

## Prepare the release commit

1. Review public and protected API, annotation defaults, generated code, plugin IDs, tasks and fixture contracts.
   The first release establishes the baseline.
   For subsequent releases compare with the last published version, including binary compatibility and recompilation of representative consumers.
   Document breaking changes and their migration in the [changelog](../CHANGELOG.md).
2. Confirm publication rights for `cz.auderis.para` and all marker subgroups, and availability of the public signing key.
   Check the [Central requirements](https://central.sonatype.org/publish/requirements/).
3. Confirm `version=X.Y.Z` in `gradle.properties` and replace the unreleased changelog heading with `## X.Y.Z - YYYY-MM-DD`.
   Update the availability note and dependency examples in the [README](../README.md) for the release.
   Confirm the tag and coordinates are unused.
   Merge the reviewed commit to main and wait for CI to pass.
4. Dispatch [Release candidate](../.github/workflows/release-candidate.yml) on main.
   Record the successful run URL, attempt, commit and SHA-256 printed in the summary.
   Download its artifact and extract the inner `candidate.zip` into an ignored local directory.
   Compare against the digest of that inner ZIP from the run summary.

## Sign the verified candidate

Use a clean checkout of the exact release commit.
Set `$version`, `$commit`, `$candidateHash` and `$fingerprint` to the reviewed version, full commit SHA, candidate digest and full uppercase fingerprint of the signing key or subkey.
Use the normal GnuPG agent for signing.
Keep the Portal token unset during preparation.

```powershell
Set-StrictMode -Version Latest
$dir = ".local/para-$version-$commit"
java tools/release/Candidate.java prepare $dir $version $commit .local/candidate.zip $candidateHash $fingerprint
```

Use a new output directory for each preparation.
The tool checks all paths and hashes, signs the 33 payloads unchanged and verifies the signer.
It writes a Maven-layout ZIP, checksums and two manifests.
Record the printed bundle SHA-256 separately as `$digest`.
Stop if any command fails.

```powershell
./tools/release/Release.ps1 check $dir $digest
```

## Stage and publish

Supply `PARA_CENTRAL_TOKEN` to the local PowerShell process from a credential manager.
Use the [Portal bearer token format](https://central.sonatype.org/publish/publish-portal-api/) with the base64 encoding of the token username and password separated by a colon.
Never put the token in command arguments, a workflow or a tracked file.

```powershell
./tools/release/Release.ps1 upload $dir $digest
./tools/release/Release.ps1 status $dir $digest
```

Upload creates a user-managed deployment and records its ID.
Confirm the expected nine coordinates and VALIDATED status in the Portal.
After release approval create the annotated tag `vX.Y.Z` at the reviewed commit and push that tag.
The publish command checks the remote tag and deployment identity before promotion.

```powershell
./tools/release/Release.ps1 publish $dir $digest
./tools/release/Release.ps1 status $dir $digest
```

Wait for PUBLISHED and remove the token from the process environment.
Check public delivery and rerun the independent consumer with a fresh Gradle cache.

```powershell
./tools/release/Release.ps1 verify $dir $digest
.\gradlew.bat -p tools/release/consumer clean check "-PparaVersion=$version" '-PparaRepo=https://repo.maven.apache.org/maven2/' '-Presolution=metadata' --refresh-dependencies
```

Verification compares all 66 payload and signature digests with the local bundle.
Publish the GitHub release against the existing tag only after these checks pass.
Retain the run URL, commit, version, signing fingerprint, manifests, deployment ID, bundle digest and verification output.
Prepare the next snapshot separately.

## Recovery

- Before upload discard an invalid candidate and regenerate it from a corrected commit.
- If a request times out, reconcile the deployment in the Portal before retrying.
  The local `upload.started` and `publish.started` files prevent blind retries.
  If the upload response was lost, verify the exact deployment name including commit and bundle digest, then record the matching UUID alone in `deployment.id` and use `status`.
  Clear an intent file only after confirming the corresponding operation never took effect.
- A failed or validated deployment can be dropped in the Portal before publication.
  Preserve any pushed tag and choose a new version for a different commit.
- Allow for propagation on Maven Central and retry verification on missing files.
  Investigate any digest mismatch before announcement.
  Published versions are immutable.
  Correct a bad release with a new version and retry only the announcement if that alone failed.
