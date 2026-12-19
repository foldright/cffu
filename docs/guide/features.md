# `cffu` features

[Documentation](../README.md) · [中文](features.zh-CN.md)

<!-- START doctoc generated TOC please keep comment here to allow auto update -->
<!-- DON'T EDIT THIS SECTION, INSTEAD RE-RUN doctoc TO UPDATE -->

- [Default executor](#default-executor)
- [Handle specific exceptions](#handle-specific-exceptions)
- [Timeouts: `orTimeout` and `completeOnTimeout`](#timeouts-ortimeout-and-completeontimeout)
- [Bounded waits with `join`](#bounded-waits-with-join)
- [Java 8 backports](#java-8-backports)
- [Other operations](#other-operations)
- [More feature documentation](#more-feature-documentation)

<!-- END doctoc generated TOC please keep comment here to allow auto update -->

For multiple inputs, see [orchestration and best practices](orchestration.md).

## Default executor

The default thread pool used by `CompletableFuture` `*Async` methods that do not take an `Executor`
is `ForkJoinPool.commonPool()` when that pool can run tasks in parallel; using this default thread pool in business is very dangerous❗

On Java 8–24, when `ForkJoinPool.getCommonPoolParallelism()` is not greater than 1, each async task gets a new thread. Java 25+ always uses the common pool. `LLCF.ASYNC_POOL` follows the same selection.

- `ForkJoinPool.commonPool()` has about as many threads as CPUs, suitable for executing CPU-intensive tasks;
  for business logic, there are often many waiting operations (such as network `IO`, blocking waits)
  that are not CPU-intensive, leading to low business processing capabilities 🐌
- `ForkJoinPool` uses unbounded queues; during high traffic, tasks will accumulate,
  causing memory exhaustion and service crashes 🚨\
  For more information about this problem and its causes, see [this article](https://juejin.cn/post/7476755577193824295)

The result is that in business logic, when calling `CompletableFuture`'s `*Async` methods,
you almost always need to repeatedly pass in a specified business thread pool;
this makes using `CompletableFuture` cumbersome and error-prone 🤯❌

Additionally, when under-layer operations call back to business logic (such as `RPC` callbacks),
it's not appropriate or convenient to provide a thread pool for the business;
using `Cffu` to set the default business thread pool specified by upper-level business
is both convenient, reasonable, and safe.\
For more information about this usage scenario, see
[CompletableFuture Principles and Practice - 4.2.3 Asynchronous RPC Calls Should Not Block IO Thread Pools](https://juejin.cn/post/7098727514725416967#heading-25)

Example code:

```java
CompletableFuture<Integer> result = CompletableFuture.supplyAsync(() -> 21, myBizThreadPool)
        .thenApplyAsync(n -> n * 2, myBizThreadPool);
```

> Complete runnable demo code can be found at
> [`NoDefaultExecutorSettingForCompletableFuture.java`](../../cffu-core/src/test/java/io/foldright/demo/NoDefaultExecutorSettingForCompletableFuture.java).

The `Cffu` class supports setting a default business thread pool,
avoiding the above cumbersomeness and dangers. Example code:

```java
CffuFactory factory = CffuFactory.builder(myBizThreadPool).build();
Cffu<Integer> result = factory.supplyAsync(() -> 21).thenApplyAsync(n -> n * 2);
```

> Complete runnable demo code can be found at
> [`DefaultExecutorSettingForCffu.java`](../../cffu-core/src/test/java/io/foldright/demo/DefaultExecutorSettingForCffu.java).

## Handle specific exceptions

In business processing `try-catch` statements, catching all exceptions (`Throwable`) is often not a best practice.

Similarly, the `CompletableFuture#exceptionally` method also handles all exceptions (`Throwable`);\
You should only handle specific exceptions that the current business clearly understands
and can recover from, letting outer layers handle other exceptions;
avoid masking bugs or incorrectly handling exceptions that you cannot recover from.

`cffu` provides corresponding [`catching*` methods](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#catching(F,java.lang.Class,java.util.function.Function))
that support specifying exception types to handle; compared to the `CF#exceptionally` method,
it adds an exception type parameter, with similar usage, so no code example is provided.

## Timeouts: `orTimeout` and `completeOnTimeout`

The `CF#orTimeout()` / `CF#completeOnTimeout()` methods use
`CF`'s internal single-thread delay scheduler
(a `ScheduledThreadPoolExecutor` before Java 25, the `ForkJoinPool` common pool's delay scheduler since Java 25)
to trigger business logic execution
when timeouts occur, which can break CompletableFuture's timeout and delay functionality❗

Because timeout and delayed execution are basic functionalities, once they fail, it can lead to:

- Business functionality correctness issues, with timeout triggers being inaccurate and delayed
- System stability issues, such as waiting operations in threads not returning,
  other dependent `CF`s not completing, and thread pool exhaustion and memory leaks

The `cffu` library provides timeout-safe new implementation methods:

- [`Cffu#orTimeout()`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/BaseCffu.html#orTimeout(long,java.util.concurrent.TimeUnit))
  / [`Cffu#completeOnTimeout()`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/BaseCffu.html#completeOnTimeout(java.lang.Object,long,java.util.concurrent.TimeUnit))
- [`CFU#cffuOrTimeout()`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#cffuOrTimeout(F,long,java.util.concurrent.TimeUnit))
  / [`CFU#cffuCompleteOnTimeout()`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#cffuCompleteOnTimeout(F,T,long,java.util.concurrent.TimeUnit))

When a timeout fires, cffu hands completion over to an executor. Isolation of the delay thread requires that executor to run the task on another thread. Accepting the task is a separate condition: a direct executor or a caller-runs fallback (`CallerRunsPolicy`) may still run the task on the delay thread.

If the executor rejects the hand-over, this rejection path **breaks the delay-thread isolation guarantee to preserve liveness**: the returned stage is completed exceptionally with the rejection in the delay thread, so subsequent non-async actions that handle the exceptional completion also run there. See [Timeout hand-over: rejecting executor](../internals/timeout-handover-rejection.md).

For more information, see:

- Problem demonstration [`CfDelayDysfunctionDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/CfDelayDysfunctionDemo.java)
- `cffu backport` method JavaDoc: [`CFU#orTimeout()`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#orTimeout(F,long,java.util.concurrent.TimeUnit))
  / [`CFU#completeOnTimeout()`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#completeOnTimeout(F,T,long,java.util.concurrent.TimeUnit))
- Article [Improper Use of `CompletableFuture` Timeout Functionality Causes Production Incidents](https://juejin.cn/post/7411686792342274089)

## Bounded waits with `join`

The `cf.join()` method "waits forever without timeout", which is very dangerous in business❗️
When unexpected long waits occur, it can lead to:

- Main business logic blocking, with no opportunity for appropriate handling to respond to users in time
- Consuming a thread, and threads are very limited resources (usually a few hundred);
  exhausting threads means service paralysis and failure

The `join(timeout, unit)` method is a `join` method that supports timeout;
it's like `cf.get(timeout, unit)` compared to `cf.get()`.

## Java 8 backports

`Java 9+` `CompletableFuture` methods are available on `Java 8` through cffu.

Important `backport` features include:

- Timeout control: `orTimeout` / `completeOnTimeout`
- Delayed execution: `delayedExecutor`
- Factory methods: `failedFuture` / `completedStage` / `failedStage`
- Processing operations: `completeAsync` / `exceptionallyAsync` / `exceptionallyCompose` / `copy`
- Non-blocking reads: `resultNow` / `exceptionNow`
- Computation state on Java 18 and earlier: `cffuState()`, or static `CompletableFutureUtils.state(...)`.
  `Cffu.state()` requires Java 19+ because it returns `Future.State`.

## Other operations

- `peek` processing method that definitely won't modify `CF` results
  - The `whenComplete` method may modify the `CF` result,
    and the returned `CF` result may not be consistent with the input
- Support for the forbidding `obtrude` methods via `CffuFactoryBuilder#forbidObtrudeMethods` method
- Complete code quality annotations attached to class methods,
  enabling `IDE`s to provide early problem warnings during coding
  - Such as `@NonNull`, `@Nullable`, `@CheckReturnValue`, and `@Contract`
- Async exception completion, `completeExceptionallyAsync` method
- Non-blocking retrieval of successful results, returning specified default values
  for exceptional or incomplete `CF`s, `getSuccessNow` method
- Unwrapping `CF` exceptions into business exceptions, `unwrapCfException` method

## More feature documentation

You can refer to:

- [`Java API` Documentation](https://foldright.io/api-docs/cffu2/)
- Implementation source code, such as
  - [`Cffu.java`](../../cffu-core/src/main/java/io/foldright/cffu2/Cffu.java),
    [`MCffu.java`](../../cffu-core/src/main/java/io/foldright/cffu2/MCffu.java),
    [`BaseCffu.java`](../../cffu-core/src/main/java/io/foldright/cffu2/BaseCffu.java),
    [`CffuFactory.java`](../../cffu-core/src/main/java/io/foldright/cffu2/CffuFactory.java)
  - [`CompletableFutureUtils.java`](../../cffu-core/src/main/java/io/foldright/cffu2/CompletableFutureUtils.java),
    [`CfIterableUtils.java`](../../cffu-core/src/main/java/io/foldright/cffu2/CfIterableUtils.java),
    [`CfParallelUtils.java`](../../cffu-core/src/main/java/io/foldright/cffu2/CfParallelUtils.java)
