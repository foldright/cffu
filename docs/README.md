# cffu documentation

[Project home](../README.md) · [中文首页](../README_CN.md) · [Java API](https://foldright.io/api-docs/cffu2/)

## Using cffu

- [Dependencies](guide/dependencies.md) — Maven, Gradle, BOM and the TTL executor wrapper.
- [Getting started](guide/getting-started.md) · [两种使用方式](guide/getting-started.zh-CN.md) — `Cffu` or `CompletableFutureUtils`?
- [Migration](guide/migration.md) · [迁移指南](guide/migration.zh-CN.md) — adapting existing `CompletableFuture` code.
- [Orchestration](guide/orchestration.md) · [编排方法与最佳实践](guide/orchestration.zh-CN.md) — choose a method by input, failure policy and timeout.
- [Features](guide/features.md) · [其他功能](guide/features.zh-CN.md) — executors, exception handling, timeouts and Java 8 backports.
- Runnable examples: [Quick Start](../cffu-core/src/test/java/io/foldright/demo/QuickStart.java), [usage modes](../demos/cffu-demo/src/main/java/io/foldright/demo/cffu2/) and [individual features](../cffu-core/src/test/java/io/foldright/demo/).

## CompletableFuture

- [About `CompletableFuture`](completable-future/about.md) · [JDK `CompletionStage`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CompletionStage.html) · [JDK `CompletableFuture`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CompletableFuture.html)
- [并发执行与术语](completable-future/README.md) · [方法分类](completable-future/functions.md) · [设计模式与使用陷阱（WIP）](completable-future/design-patterns.md)

## Developing cffu

- [Architecture](development/architecture.md) — modules, class responsibilities and the executor SPI.
- [Build and test](development/build-and-test.md) — JDKs, generated tests and quality checks.
- [Writing tests for coverage](development/writing-tests-for-coverage.md) — when to test and when to document a gap.
- [Code style](development/code-style.md) — formatting, imports and annotations.
- [Method Javadoc](development/javadoc.md) — what to explain and what to reference.
- [`@CheckReturnValue`](development/check-return-value.md) — placement and explanations.

### Design

- [API method classification](design/api-method-classification.md) — orchestration families, names, placement and missing combinations.
- [API design](design/api-design.md) — `*AndForget` semantics, signatures and cost; `state()` and `cffuState()`.
- [Exception handling](design/exception-handling.md) — completion responsibility, reporting and suppression.

### Conventions

- [Documentation](conventions/documentation.md) — page organization, maintenance and link checks.
- [Wording](conventions/wording.md) — contract strength, terminology and Javadoc tags.

### Implementation notes

- [Timeout hand-over when an executor rejects](internals/timeout-handover-rejection.md)
- [Why `ExecutionHelpers` raw-result methods are not tested](internals/execution-helpers-raw-result.md)
- [`relayAsync0` 同步调用判定的证明](internals/relay-async-proof.md)
