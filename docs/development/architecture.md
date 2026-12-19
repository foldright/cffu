# cffu architecture

`cffu-core` provides two ways to use `CompletableFuture`:

1. **`Cffu`** (recommended): a fluent wrapper, like Guava's `FluentFuture`.
2. **`CompletableFutureUtils`**: static utility methods operating on `CompletableFuture` directly.

The root [POM](../../pom.xml) also builds the `cffu-bom` Bill of Materials and the
[`cffu-ttl-executor-wrapper` SPI extension](#spi-extension).
The unpublished [demos](../../demos/) have a [separate Maven build](build-and-test.md#demos).

## Core classes

The main public API is in [`io.foldright.cffu2`](../../cffu-core/src/main/java/io/foldright/cffu2/).

- `Cffu<T>` implements `Future<T>` and `CompletionStage<T>` and delegates to an underlying `CompletableFuture<T>`.
- `MCffu<E, T extends Iterable<? extends E>>` is the `Cffu` variant for collection-type results.
- `BaseCffu<T, F>` is the abstract base **internal to the library**. Application code must not use it directly.
  Add or change shared instance methods here so both `Cffu` and `MCffu` get them.
  Collection-only methods stay on `MCffu`.
- `CffuFactory` and `CffuFactoryBuilder` create `Cffu` instances (like `CompletableFuture` static factories)
  and hold the default executor and the "forbid `obtrude` methods" setting.

## Utility classes

- `CompletableFutureUtils`: main static utilities
- `CfIterableUtils`: `Iterable` / `Collection` input variants (instead of varargs)
- `CfTupleUtils`: heterogeneous input variants using `Tuple2`..`Tuple5`
- `CfParallelUtils`: SIMD-style parallel data processing (single instruction, multiple data)
- `LLCF`: low-level utilities, Java 9+ method backports for Java 8, internal helpers
- `ConcurrencyLimitExecutor`: package-private executor that limits concurrent execution.
  Public entry points are `CompletableFutureUtils.concurrencyLimitExecutor` and `CffuFactory.concurrencyLimitExecutor`.

For orchestration method placement and naming, see [API method classification](../design/api-method-classification.md).

## Subpackages of `io.foldright.cffu2`

- `internal`: internal utilities (`CommonUtils`, `CffuLogger`), not public API
- `spi`: SPI (`ExecutorWrapperProvider`)
- `tuple`: `Tuple2`..`Tuple5`
- `eh`: exception handling (`SwallowedExceptionHandleUtils`)
- `config`: configuration classes

## SPI extension

`cffu-ttl-executor-wrapper` implements `ExecutorWrapperProvider` for `TransmittableThreadLocal` (TTL) integration.
`ServiceLoader` discovers wrappers via the `META-INF/services` file and the moditect `module-info.java`.
When adding or renaming SPI classes, keep both in sync.

[`CffuFactoryBuilder`](../../cffu-core/src/main/java/io/foldright/cffu2/CffuFactoryBuilder.java)
loads those providers when the class initializes. Wrapping then happens in two places:

- the factory default executor, when `CffuFactory.builder(executor)` constructs the builder
- an ad-hoc executor passed to a `Cffu` or `CffuFactory` method, through `cffuScreened` or `cffuUnscreened`

[`CffuFactory.defaultExecutor()`](../../cffu-core/src/main/java/io/foldright/cffu2/CffuFactory.java)
returns the original executor given to the builder. Async work on that factory uses the screened,
SPI-wrapped executor stored on `CffuDefaultExecutor`.
`cffuUnscreened` skips screening to match `CompletableFuture` (for example `completeAsync` and
`delayedExecutor`) and still applies SPI wrapping. Both paths must preserve wrapper behavior.

Static [`CompletableFutureUtils`](../../cffu-core/src/main/java/io/foldright/cffu2/CompletableFutureUtils.java)
methods use the executor they are given. They do not load or apply `ExecutorWrapperProvider`.
Adding the TTL runtime dependency therefore wraps factory and `Cffu` executor paths, and does not
automatically wrap a static utility call unless that call goes through the factory SPI.
See the [TTL wrapper README](../../cffu-ttl-executor-wrapper/README.md).

## Implementation constraints

These are easy to miss when changing fluent methods, factories or SPI wrappers.
Details stay in the linked sources.

- **Minimal stage.** A derived fluent stage must preserve
  [`isMinimalStage`](../../cffu-core/src/main/java/io/foldright/cffu2/BaseCffu.java).
  Create derived `Cffu` / `MCffu` instances through the `BaseCffu` helpers `create`, `createCffu`
  and `createMCffu`, which copy the current `isMinimalStage` flag.
  `minimalCompletionStage()` creates a minimal stage. Writes and explicit reads on a minimal stage
  go through `checkMinimalStage`.
  [`MinStageTestUtils`](../../cffu-core/src/test/java/io/foldright/test_utils/MinStageTestUtils.kt)
  covers that derived stages keep the flag.
