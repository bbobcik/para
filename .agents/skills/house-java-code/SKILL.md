---
name: house-java-code
description: "House style for production Java. Use when writing, refactoring or reviewing main-source Java: final locals and limited var, braces, imports, records, Optional, Clock, exceptions, text blocks, Javadoc."
---

# Write production Java in the house style

Code should read like natural phrases: names, call chains and structure make each call site say what happens.
Explicit types and `final` make every declaration state its intent; agents default to `var` and mutable locals, which is the most common drift.
See [CleanupStack](../../../libs/para-core/src/main/java/cz/auderis/para/cleanup/CleanupStack.java) for lifecycle contracts and [CodedEnum](../../../libs/para-core/src/main/java/cz/auderis/para/enums/CodedEnum.java) for annotation defaults.

## Formatting

- Follow the repository `.editorconfig`; otherwise indent 4 spaces, continuation 8, and wrap near 120 columns.
- Order imports: other packages, blank line, `javax.*`, `java.*`, blank line, static imports.
- Import single types; a static on-demand import is acceptable only where the formatter collapses many static members of one class.
- Brace every `if`, `else`, `for`, `while` and `do` body, including one-line guards.
- Put each call of a wrapped chain on its own line.

## Locals and expressions

- Declare locals with their explicit type and `final` when assigned once, including deferred assignment in exclusive branches and enhanced-for variables.
- Use `var` only for a constructor-call initializer (`final var parser = new ReportParser();`) or a try-with-resources resource.
- Leave parameters without `final`.
- Name intermediate values instead of nesting calls in arguments, and return a named local when the returned expression is complex.
- Extract a private method only when it is reused or names a step the caller would otherwise need a comment for; do not wrap a single call.
- Prefer `"...".formatted(args)` for plain string substitution. Keep at most one text block literal per concatenation.
- Choose the locale explicitly for locale-sensitive conversions. For stable identifiers use `String.format(Locale.ROOT, "Customer %d", id)`. Numeric formats such as `"%d".formatted(id)` depend on the JVM default and can fail Error Prone's `DefaultLocale` check. Use the user's locale for localized output.
- Use `Locale.ROOT` for machine-facing case conversion.

- Keep one meaningful expression per line. Name constructed arguments before passing them to another constructor. Allow trivial accessors inline.
- Close a multiline text block on its own line. Check indentation and the trailing newline when converting literals.

```java
final var address = new Address(city, street);
final var recipient = new Recipient(name, address);
final String notice = """
        Delivery for %s
        """.formatted(recipient.name());
```

## Types

- Model data carriers, DTOs and value objects as records; validate and copy collections (`List.copyOf`) in the compact constructor.
- Lay out a public record with one component per line, each preceded by its Javadoc, and the parentheses on their own lines.
- Use `List.of`, `Map.of` and `Stream.toList()`; use switch expressions, pattern matching and sealed types for closed variants.
- Put public records, enums and contracts in their own files; do not nest records in service interfaces.
- Add a named static factory when callers would otherwise select a variant through empty or interchangeable arguments.
- Keep one authoritative enum per domain; do not translate between near-identical enums by `name()`.
- Mark classes `final` only for utilities and types whose contract forbids extension; inject through constructors only.
  `-Xlint:this-escape` rejects a constructor that calls overridable methods of a non-final class, such as `add` in a `JPanel` subclass.

## Nullness and time

- Neither accept nor return `null` in new APIs; return `Optional` for an absent result and empty collections for none, and do not use `Optional` for fields or parameters.
- Check required arguments at public boundaries with `Objects.requireNonNull(value, "value")`.
- Validate input once at the boundary that owns it and pass typed values inward without rechecking them.
- Use the existing JSpecify annotations for nullness.
- Inject a `Clock` wherever the current instant is needed; exchange and store `Instant` or `OffsetDateTime` with explicit zones.
- Document whether interval ends are inclusive and how daylight-saving transitions behave.

## Exceptions

- Throw `IllegalArgumentException` for invalid arguments, `IllegalStateException` for invalid state, and typed domain exceptions for business failures that adapters map to the wire contract.
- Name the operation, the failed condition and the safe offending value in the message.
- Catch `Exception` only at boundaries that log or translate the failure.

## Embedded literals

- Mark embedded Java, CSV and regular expressions with a language comment before the literal.
- For generated Java, compile representative output and verify diagnostics, package placement and behavior.

## Javadoc

- Add `package-info.java` with package Javadoc to every new package.
- Document each public type with a summary sentence and its contract: purpose, invariants, caller obligations, failure behavior, thread safety and lifecycle where they apply; a sentence that restates the name is not documentation.
- Document public and protected members with `@param`, `@return` and `@throws`; use `{@inheritDoc}` plus the refinement for overrides.
- Comment non-obvious private logic with its reason.
