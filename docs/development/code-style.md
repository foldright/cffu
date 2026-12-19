# Code style

Follow [`.editorconfig`](../../.editorconfig) for indentation, continuation lines, encoding,
line endings, final newlines and trailing whitespace.

## Annotations and imports

- Use `edu.umd.cs.findbugs.annotations` for `@Nullable`, `@NonNull` and `@CheckReturnValue`.
  Before adding, removing or rewriting `@CheckReturnValue`, see the
  [placement and `explanation` rules](../conventions/check-return-value.md).
- For non-null parameters by default, use `@edu.umd.cs.findbugs.annotations.DefaultAnnotationForParameters(NonNull.class)`.
  `package-info.java` may keep `javax.annotation.ParametersAreNonnullByDefault`.
- Other `javax.annotation` and `org.jetbrains.annotations` types are allowed, including
  `@Contract`, `@Blocking`, `@ApiStatus`, `@VisibleForTesting`, `@ThreadSafe` and `@GuardedBy`.
  Do not use `com.google.common.annotations`.
- In tests, static-import JUnit `Assertions` methods.
  Importing `org.junit.jupiter.api.Assertions` itself is forbidden.

[`scripts/check_forbidden_classes.sh`](../../scripts/check_forbidden_classes.sh) defines the forbidden names
and search exclusions. Any match fails the check. The script skips `package-info.java` and distinguishes
an import of `Assertions` from a static import of one of its methods.

## SpotBugs

Prefer fixing the finding over adding an exclusion. Exclusions go in
[`src/spotbugs-exclude-filter-file.xml`](../../src/spotbugs-exclude-filter-file.xml) at the project root.
See [Static analysis and quality checks](build-and-test.md#static-analysis-and-quality-checks) for the commands.
