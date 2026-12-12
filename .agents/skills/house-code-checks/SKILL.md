---
name: house-code-checks
description: "House rules for machine-checked conventions. Use when a Checkstyle, Error Prone, NullAway, or ArchUnit rule fails, when adding or changing such a rule, or when a correction recurs."
---

# Enforce conventions with checks

Test custom rules with compliant and violating examples. A project-approved baseline for initial adoption must shrink. Never extend it to pass a failing change.

## When a check fails

- Read the message and fix the code as it says; the rule behind it is in the matching `house-*` skill.
- Preserve configured checks. Investigate suspected false positives and try a compliant solution first. If changing the rule requires approval, present the rule, evidence and smallest proposed exception.
- Use a suppression only with applicable approval and edit authority. Limit it to one element or line and give its reason: `@SuppressWarnings("checkstyle:finallocalvariable") // <reason>`, `// eslint-disable-next-line <rule> -- <reason>`.
- A repository's own configured checks rank with its `AGENTS.md`: where one contradicts a house rule, follow the check.

## Adding or changing a check

- Before adding or changing a check, porting one to another repository, or turning a recurring correction into a check, read [authoring](references/authoring.md).
- Read the [rule catalog](references/rule-catalog.md) only to find or copy an existing house check.
