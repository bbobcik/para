---
name: house-scripts
description: "House rules for scripts. Use when writing .sh, .ps1, .bat or helper tooling: no new Python in Para, Bash and PowerShell strict headers, script-relative paths, line endings, logs."
---

# Write scripts and tooling

## Choosing the language

- Build durable project tooling in Java, including Gradle tasks in the convention build.
- Use Bash for Git hooks and repository checks and PowerShell for local release commands.
- Use the existing JDK, Bash and PowerShell toolchains. The repository check rejects tracked Python scripts.
- Extend an existing script or Gradle task before adding a new one.

## Bash

- Start with `#!/usr/bin/env bash` and `set -euo pipefail`.
- Resolve paths from the script directory: `SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"`.
- Quote every expansion, test with `[[ ... ]]`, and declare function variables `local`.
- Put logic in named functions with a short `main "$@"` at the end of longer scripts, and register cleanup with `trap` before creating temporary resources.

## PowerShell

- Start with `Set-StrictMode -Version Latest` and `$ErrorActionPreference = 'Stop'`.
- Use approved Verb-Noun function names, `param()` blocks with typed parameters, and paths from `$PSScriptRoot`.

## Files and behavior

- Keep shell scripts LF and `gradlew.bat` and `.ps1` files CRLF through `.gitattributes`, and mark Unix scripts executable (`git update-index --chmod=+x`).
- Write scratch files, probes, argument files and logs under `.local/<task>/` or another ignored log directory, never in tracked paths.
- Fail fast with a message naming the failed step and the next action.
- Scope destructive steps to resources the script created and guard them against empty or computed paths.
- Write full output to a log and print a compact status line with the log path.
- Verify the runtime and target before writes. Transport arguments literally across shells. Register cleanup before acquisition and verify owned resources after interruption.
- Use an isolated temporary keyring for release rehearsals. Never send a rehearsal to the live Portal.
