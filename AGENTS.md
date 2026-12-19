# AGENTS.md

cffu (CompletableFuture-Fu) is a Java library that improves the `CompletableFuture` usage experience and reduces misuse.

## Engineering requirements

cffu is a concurrency library: correctness, reliability and high performance are required in every change.

- For any logic change, analyze visibility, atomicity, ordering, exception and cancellation propagation,
  and executor usage. Document why the change is thread-safe in code comments or the PR description.
- When more than one implementation is plausible, compare allocations, extra async hops and contention before choosing.
- Build with Java 21 and target Java 8 bytecode. The build does not use `--release 8`.
  In library code, Java 9+ API calls require an `LLCF` runtime guard and a working Java 8 fallback.
  Add both together and [run the tests on JDK 8](docs/development/build-and-test.md#java-8-compatibility).
- Always use `./mvnw` from the project root. All changes must pass `./mvnw test`.
  New features need comprehensive, relevant tests.
- Before finishing, run [SpotBugs and the relevant quality checks](docs/development/build-and-test.md#static-analysis-and-quality-checks).
  `./mvnw test` does not run `lint`.
- When Javadoc, tests and source disagree about external behavior, follow
  [When sources disagree](docs/conventions/documentation.md#when-sources-disagree).

## Required reading by task

Read only the entries that apply, before starting the corresponding work.

- Before adding or changing shared instance methods, collection-only methods or SPI classes,
  read [Architecture](docs/development/architecture.md).
- Before changing formatting, annotations, test imports or SpotBugs exclusions,
  read [Code style](docs/development/code-style.md).
- Before building or testing, see the relevant section of [Build and test](docs/development/build-and-test.md).
  Never hand-edit `CffuApiCompatibilityTest.java`; [regenerate it](docs/development/build-and-test.md#generated-compatibility-test) after editing its source.
- Before editing tests for coverage or deciding to leave a line uncovered,
  read [Writing tests for coverage](docs/development/writing-tests-for-coverage.md).
- Before adding, removing, renaming, moving, or changing the behavior of a static or fluent orchestration method
  (`m*`, `thenM*`, `par*`, `thenPar*`, `*Of`), read [API method classification](docs/design/api-method-classification.md).
  When changing existing orchestration behavior, also read the [orchestration user guide](docs/guide/orchestration.md).
  Keep the Chinese guide aligned as described in [Documentation conventions](docs/conventions/documentation.md#languages).
- Before adding, moving, or changing the behavior of a `*AndForget` method, changing `state()` or `cffuState()`,
  or adding another API design decision, read [API design](docs/design/api-design.md). For `*AndForget`, also check
  [`@Contract` limits](docs/development/check-return-value.md#contract).
- Before changing a method's return identity, read
  [`@Contract` limits](docs/development/check-return-value.md#contract).
- Before adding or changing an internal callback (`LLCF#peek0`, `LLCF#peekAsync0`, or
  `CommonUtils#cffuInternalPeek0`), a unique completion path, executor-rejection handling, a catch-all,
  or a report message, read [Exception handling](docs/design/exception-handling.md), including
  [completion responsibility](docs/design/exception-handling.md#completion-responsibility),
  for the two fire-and-forget reports, catch scope, exception naming and suppressed exceptions.
  If the change is timeout hand-over, also read
  [timeout hand-over rejection](docs/internals/timeout-handover-rejection.md).
- Before changing `must` / `should` / `may`, `i.e.` / `e.g.`, fixed terms such as `minimal stage` or type-parameter
  `@param <X>` docs in code or documentation, read [Wording](docs/conventions/wording.md).
  Do not rewrite text it says to leave alone.
- Before adding a public method, rewriting a method's Javadoc or changing its type-parameter tags,
  read [Javadoc](docs/development/javadoc.md)
  for the summary sentence, what to reference instead of restating and what not to document.
- Before adding, removing or rewriting `@CheckReturnValue`, read the
  [placement and `explanation` rules](docs/development/check-return-value.md).
- Before editing Markdown, read [Documentation conventions](docs/conventions/documentation.md)
  and run the checks there before finishing. When a page has a translation, follow
  [Languages](docs/conventions/documentation.md#languages).
