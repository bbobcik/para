#!/usr/bin/env bash
# Checks repository-wide house rules that no compiler or linter sees.
# Usage: tools/check-repository.sh [--ci] [<base-commit>]
# With a base commit it also checks the subjects of later commits; --ci also rejects fixup!, squash! and amend! commits.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
FAILURES=0
CI_MODE=false

fail() {
    echo "check-repository: $1" >&2
    FAILURES=$((FAILURES + 1))
}

check_tracked_files() {
    local path
    while IFS= read -r path; do
        case "${path}" in
            *.py)
                fail "${path}: write tooling in Java, a Gradle task, Bash or PowerShell instead of Python." ;;
            PLAN.md | TODO.md | HANDOFF.md | STATE.md | IMPOSSIBLE.md | */PLAN.md | */HANDOFF.md | plans/* | */plans/*)
                fail "${path}: keep working plans and hand-over notes in the ignored .local/ directory; record decisions as ADRs." ;;
        esac
    done < <(git -C "${ROOT_DIR}" ls-files)
}

check_line_endings() {
    local index_eol path
    while read -r index_eol _ _ path; do
        case "${path}" in
            gradlew.bat | *.ps1) ;;
            *)
                if [[ "${index_eol}" == "i/crlf" || "${index_eol}" == "i/mixed" ]]; then
                    fail "${path}: store the file with LF line endings, as .gitattributes requires."
                fi ;;
        esac
    done < <(git -C "${ROOT_DIR}" ls-files --eol)
}

check_executable_bits() {
    local mode path
    while read -r mode _ _ path; do
        case "${path}" in
            gradlew | */gradlew | *.sh | .githooks/*)
                if [[ "${mode}" != "100755" ]]; then
                    fail "${path}: mark it executable with 'git update-index --chmod=+x ${path}'."
                fi ;;
        esac
    done < <(git -C "${ROOT_DIR}" ls-files -s)
}

check_commit_subjects() {
    local base="$1" commit commits subject
    if ! git -C "${ROOT_DIR}" rev-parse --verify --quiet "${base}^{commit}" > /dev/null; then
        fail "base commit '${base}' is not in this clone; fetch the full history, for example with 'git fetch --unshallow origin'."
        return
    fi
    commits="$(git -C "${ROOT_DIR}" rev-list --no-merges "${base}..HEAD")"
    for commit in ${commits}; do
        subject="$(git -C "${ROOT_DIR}" log -n 1 --format=%s "${commit}")"
        if [[ "${CI_MODE}" == true && "${subject}" =~ ^(fixup|squash|amend)! ]]; then
            fail "commit ${commit:0:12} is a '${subject%% *}' commit; squash it with 'git rebase --autosquash' before merging."
        elif ! "${ROOT_DIR}/.githooks/commit-msg" <(git -C "${ROOT_DIR}" log -n 1 --format=%B "${commit}"); then
            fail "commit ${commit:0:12} has a subject outside the house format; reword it before merging."
        fi
    done
}

main() {
    local top
    if ! top="$(git -C "${ROOT_DIR}" rev-parse --show-toplevel)" ||
       [[ "$(cd "${top}" && pwd -P)" != "$(cd "${ROOT_DIR}" && pwd -P)" ]]; then
        echo "Run repository checks only in the initialized project root: ${ROOT_DIR}" >&2
        exit 1
    fi
    if [[ "${1:-}" == "--ci" ]]; then
        CI_MODE=true
        shift
    fi
    check_tracked_files
    check_line_endings
    check_executable_bits
    if [[ -n "${1:-}" ]]; then
        check_commit_subjects "$1"
    fi
    if (( FAILURES > 0 )); then
        echo "check-repository: ${FAILURES} problem(s) found." >&2
        exit 1
    fi
    echo "check-repository: OK"
}

main "$@"
