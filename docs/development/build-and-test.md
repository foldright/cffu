# Build and test

Always use the Maven wrapper (`./mvnw`) from the project root. Compile with Java 21
(the [Maven enforcer](../../pom.xml) requires Java 19+). The library targets Java 8 bytecode.

## Prerequisites

Initialize the [`scripts/bash-buddy`](../../scripts/bash-buddy) submodule before running the
project scripts that source it:

```bash
git submodule update --init scripts/bash-buddy
```

Local scripts that switch JDKs read versioned homes such as `JAVA21_HOME` and `JAVA8_HOME`
([`scripts/bash-buddy/lib/java_utils.sh`](../../scripts/bash-buddy/lib/java_utils.sh)).
GitHub Actions auto-discovers `JAVA_HOME_<version>_*` and exports `JAVA<version>_HOME`.
A local run must set those variables itself. Setting `JAVA_HOME` is enough for a direct
`./mvnw` command.

| Command | JDK |
| --- | --- |
| `./mvnw test` | Java 21 |
| `./mvnw surefire:test` on a lower JDK | that lower JDK, after a Java 21 compile |
| `./mvnw verify -DperformRelease` (lint and Javadoc) | Java 21 (`enforce-when-release` requires 21) |
| [`scripts/integration_test`](../../scripts/integration_test) | `JAVA21_HOME` to build, then `JAVA8_HOME`, `JAVA9_HOME`, `JAVA11_HOME`, `JAVA17_HOME`, `JAVA25_HOME`, `JAVA27_HOME` |
| [`scripts/run_api_checker.sh`](../../scripts/run_api_checker.sh) | `JAVA21_HOME` |
| [`demos/scripts/integration_test`](../../demos/scripts/integration_test) | `JAVA8_HOME`, `JAVA11_HOME`, `JAVA17_HOME`, `JAVA21_HOME`, `JAVA25_HOME`, `JAVA27_HOME` |
| [`scripts/check_api_docs.sh`](../../scripts/check_api_docs.sh), [`scripts/check_forbidden_classes.sh`](../../scripts/check_forbidden_classes.sh) | none |

On macOS, [`scripts/gen_CffuApiCompatibilityTest.sh`](../../scripts/gen_CffuApiCompatibilityTest.sh)
needs `gsed` (`brew install gnu-sed`).

SDKMAN installs JDKs under `~/.sdkman/candidates/java`.

## Run tests

All changes must pass `./mvnw test`. New features need comprehensive, relevant tests.

```bash
./mvnw test

# Single test class or method in cffu-core
./mvnw test -pl cffu-core -Dtest=CffuTest
./mvnw test -pl cffu-core -Dtest=CffuTest#test_singleActionAndForget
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

Ordinary lower-JDK compatibility: first compile and run `./mvnw test` with Java 21. Then switch
`JAVA_HOME` to the lower JDK and run:

```bash
./mvnw surefire:test
```

For the tested JDKs and extra per-JDK Maven options (e.g. logging dependency switches), see
`JDK_VERSIONS` and the corresponding options in [`scripts/integration_test`](../../scripts/integration_test).
Check those options if a lower-JDK run behaves differently than expected.
Java 8 in that script also passes `'-P!default-logging-dependencies'`.

### Cover both `LLCF.ASYNC_POOL` arms on Java 8

[`LLCF.ASYNC_POOL`](../../cffu-core/src/main/java/io/foldright/cffu2/LLCF.java) chooses an executor
once per process. One ordinary Java 8 `surefire:test` run covers one arm.
[`scripts/integration_test`](../../scripts/integration_test) starts two Java 8 JVMs.
The rationale and the once-per-process rule are in
[Writing tests for coverage](writing-tests-for-coverage.md#give-a-once-per-process-arm-its-own-process).

After a Java 21 compile, switch `JAVA_HOME` to JDK 8 and run both:

```bash
./mvnw surefire:test '-P!default-logging-dependencies' \
  -Djava.util.concurrent.ForkJoinPool.common.parallelism=1
./mvnw surefire:test '-P!default-logging-dependencies' \
  -Djava.util.concurrent.ForkJoinPool.common.parallelism=2
```

`parallelism=1` takes `ThreadPerTaskExecutor`. `parallelism=2` takes `ForkJoinPool.commonPool()`.
Quote `'-P!...'` in zsh so `!` is not history expansion.

## Local coverage reports

JaCoCo runs when `env.CI=true`. The [`gen-code-cov` profile](../../pom.xml) then binds
`jacoco:prepare-agent` (`append=true`) and `jacoco:report` on the `test` phase.
GitHub Actions sets `CI=true`. A normal local `./mvnw test` leaves `CI` unset, so it does not
refresh coverage.

To produce a local report with that same profile:

```bash
CI=true ./mvnw test
```

HTML reports are written under each analyzed module's `target/site/jacoco/`
(for example `cffu-core/target/site/jacoco/index.html`).
[`scripts/integration_test`](../../scripts/integration_test) adds `jacoco:prepare-agent` and
`jacoco:report` to the lower-JDK `surefire:test` runs only when `CI=true`, because those goals
sit outside the default lifecycle of a direct `surefire:test` invocation.
The Java 8 two-JVM merge is described in
[Writing tests for coverage](writing-tests-for-coverage.md#give-a-once-per-process-arm-its-own-process).

## Static analysis and quality checks

Code must pass SpotBugs. Run the following command to reach the `lint` profile on `verify`;
`./mvnw test` does not run it. Quote the `'-P!...'` arguments in zsh.

```bash
./mvnw verify -DperformRelease '-P!gen-sign' '-P!enforce-release-pom-version-when-perform-release'
```

The `gen-git-properties` profile checks for a clean working tree. For a local lint run with
uncommitted changes, append `'-P!gen-git-properties'`. Keep the check enabled for release builds.

`-DperformRelease` also activates [`gen-api-doc`](../../pom.xml), which writes the apidocs that
[`scripts/check_api_docs.sh`](../../scripts/check_api_docs.sh) reads.
[`scripts/integration_test`](../../scripts/integration_test) generates the same reports during
`clean install` with `-DperformRelease`. `./mvnw test` does not generate them.

Run the relevant checks before finishing. CI runs all three:

- [`scripts/check_forbidden_classes.sh`](../../scripts/check_forbidden_classes.sh): [annotation and import rules](code-style.md).
- [`scripts/check_api_docs.sh`](../../scripts/check_api_docs.sh): fails on Javadoc `invalid reference`
  in the aggregated apidocs. Generate Javadoc first.
- [`scripts/run_api_checker.sh`](../../scripts/run_api_checker.sh): binary/API compatibility against
  released versions. Needs network unless `cffu2.maven.metadata.tmp` is already present; the script
  reuses that file and does not refresh it. A stale cache is an incomplete check of currently
  released versions. The script switches to JDK 21, runs Maven `install`, deletes and recreates
  `release.properties`, and writes `next.release.version.info.<commit>`. Protect `release.properties`
  or expect it to be overwritten.

## Full multi-JDK build

Use the slow "Strong CI" build for release-level verification, not routine iteration.
It builds with Java 21, runs the release checks including `lint`, and tests on every JDK in `JDK_VERSIONS`.
Set the versioned `JAVA*_HOME` variables listed under [Prerequisites](#prerequisites).

```bash
scripts/integration_test
```

On Java 8 the script runs the two `ASYNC_POOL` JVMs described above.

## Demos

The unpublished examples are a separate Maven build. The root `./mvnw test` does not cover them.
[`demos/cffu-demo`](../../demos/cffu-demo/pom.xml) depends on `io.foldright:cffu2` at the current
`2.1.0-SNAPSHOT`. Install that SNAPSHOT from the repo root before a local demo run, otherwise Maven
may fail to resolve it or may use an older SNAPSHOT from the local repository:

```bash
./mvnw install
```

[`scripts/integration_test`](../../scripts/integration_test) installs with `clean install` as part of
the Java 21 build. After the SNAPSHOT is installed, CI runs
[`demos/scripts/integration_test`](../../demos/scripts/integration_test).
