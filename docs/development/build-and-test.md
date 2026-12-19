# Build and test

Always use the Maven wrapper (`./mvnw`) from the project root. Compile with Java 21
(the [Maven enforcer](../../pom.xml) requires Java 19+). The library targets Java 8 bytecode.

## Run tests

All changes must pass `./mvnw test`. New features need comprehensive, relevant tests.

```bash
./mvnw test

# Single test class or method in cffu-core
./mvnw test -pl cffu-core -Dtest=CffuTest
./mvnw test -pl cffu-core -Dtest=CffuTest#test_method_name
```

Both Java and Kotlin tests live in [`cffu-core/src/test/java`](../../cffu-core/src/test/java/)
(JUnit 5 + AssertJ, and Kotest for Kotlin). The Kotlin ArchUnit rules live in
[`cffu-core/src/test/archunit`](../../cffu-core/src/test/archunit/).
Before editing tests for coverage or deciding to leave a line uncovered, read
[Writing tests for coverage](writing-tests-for-coverage.md).

### Generated compatibility test

Do not hand-edit [`CffuApiCompatibilityTest.java`](../../cffu-core/src/test/java/io/foldright/compatibility_test/CffuApiCompatibilityTest.java).
Edit [`CompletableFutureApiCompatibilityTest.java`](../../cffu-core/src/test/java/io/foldright/compatibility_test/CompletableFutureApiCompatibilityTest.java)
and regenerate the target. CI regenerates it too. On macOS the script needs `gsed` (`brew install gnu-sed`).

```bash
scripts/gen_CffuApiCompatibilityTest.sh
```

## Java 8 compatibility

The build does not use `--release 8`. A Java 9+ API call can compile and then fail with `NoSuchMethodError`
on an older JDK. Consider behavior differences across supported JDKs.

When adding a Java 9+ call in library code (e.g. `completedStage`, `newIncompleteFuture`, `exceptionallyCompose`,
`resultNow`), add the appropriate `LLCF` runtime guard and a working Java 8 fallback together, then test on JDK 8.
Use `IS_JAVA9_PLUS`, `IS_JAVA12_PLUS`, `IS_JAVA19_PLUS` or `IS_JAVA21_PLUS` as appropriate.
`CompletableFutureUtils.failedFuture` is an example of a fallback.

### Run tests on a lower JDK without recompiling

First compile and run `./mvnw test` with Java 21. Then switch `JAVA_HOME` to the lower JDK and run:

```bash
./mvnw surefire:test
```

SDKMAN installs JDKs under `~/.sdkman/candidates/java`; any way of setting `JAVA_HOME` works.
For the tested JDKs and extra per-JDK Maven options (e.g. logging dependency switches), see
`JDK_VERSIONS` and the corresponding options in [`scripts/integration_test`](../../scripts/integration_test).
Check those options if a lower-JDK run behaves differently than expected.

## Static analysis and quality checks

Code must pass SpotBugs. Run the following command to reach the `lint` profile on `verify`;
`./mvnw test` does not run it.

```bash
./mvnw verify -DperformRelease -P!gen-sign -P!enforce-release-pom-version-when-perform-release
```

The `gen-git-properties` profile checks for a clean working tree. For a local lint run with
uncommitted changes, append `'-P!gen-git-properties'`. Keep the check enabled for release builds.

Run the relevant checks before finishing. CI runs all three:

- [`scripts/check_forbidden_classes.sh`](../../scripts/check_forbidden_classes.sh): [annotation and import rules](code-style.md).
- [`scripts/check_api_docs.sh`](../../scripts/check_api_docs.sh): fails on Javadoc `invalid reference` in generated apidocs.
- [`scripts/run_api_checker.sh`](../../scripts/run_api_checker.sh): binary/API compatibility against released versions (needs network).

## Documentation

Link from the [documentation index](../README.md) to the page that owns a topic.
Keep runnable examples in Java source and use short excerpts in the guides.
When moving a page, check relative links, headings and references in source comments.

With the `scripts/bash-buddy` submodule initialized and `rg`, `doctoc` and `lychee` on `PATH`, run:

```bash
scripts/update_md_toc.sh
lychee --offline --include-fragments --no-progress './*.md' './cffu-*/README.md' './docs/**/*.md'
```

Only files with a `START doctoc` marker get a generated table of contents.
[Strong CI](../../.github/workflows/ci.yaml) checks local links and fails if regeneration changes the tree.

## Full multi-JDK build

Use the slow "Strong CI" build for release-level verification, not routine iteration.
It builds with Java 21, runs the release checks including `lint`, and tests on every JDK in `JDK_VERSIONS`.

```bash
scripts/integration_test
```

## Demos

The unpublished examples are a separate Maven build. The root `./mvnw test` does not cover them.
CI runs [`demos/scripts/integration_test`](../../demos/scripts/integration_test).
