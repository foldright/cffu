# Orchestration and best practices

[Documentation](../README.md) · [中文](orchestration.zh-CN.md)

<!-- START doctoc generated TOC please keep comment here to allow auto update -->
<!-- DON'T EDIT THIS SECTION, INSTEAD RE-RUN doctoc TO UPDATE -->

- [Choose by input](#choose-by-input)
- [Reporting exceptions from existing stages](#reporting-exceptions-from-existing-stages)
- [Completion, cancellation and exception reporting](#completion-cancellation-and-exception-reporting)
- [Collect all results](#collect-all-results)
- [Fail fast: `AllFailFast`](#fail-fast-allfailfast)
- [First success: `AnySuccess`](#first-success-anysuccess)
- [Partial results: `AllSuccess` and `MostSuccess`](#partial-results-allsuccess-and-mostsuccess)
- [Run multiple actions](#run-multiple-actions)
- [Process a collection in parallel](#process-a-collection-in-parallel)
- [Typed `anyOf` results](#typed-anyof-results)
- [`CompletionStage` inputs](#completionstage-inputs)

<!-- END doctoc generated TOC please keep comment here to allow auto update -->

Orchestration methods refer to **methods with multiple inputs**,
where inputs are **logic that needs to be executed concurrently**.

Compared to other simpler concurrent programming approaches (including [structured concurrency](https://openjdk.org/jeps/525)),
the ability to **flexibly and efficiently orchestrate** multiple inputs is the advantage of `CompletableFuture`.

## Choose by input

- **Multiple actions (MISD)**: use `m*` or `thenM*` on `CompletableFutureUtils` for a fixed number of actions, or `CfIterableUtils` for an `Iterable`. Use `CfTupleUtils` for different result types.
- **Multiple data items (SIMD)**: use `CfParallelUtils.par*` or `thenPar*` to apply one action to a collection.
- **Existing stages**: use `*Of` on `CompletableFutureUtils` for varargs, `CfIterableUtils` for an `Iterable`, or `CfTupleUtils` for heterogeneous results.

For multiple data items, you should prefer collections to arrays.
Use [`Arrays.asList(...)`](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/Arrays.html#asList(T...)) for an existing object array.
`par*` and `thenPar*` have no varargs overloads.

For the full classification of the orchestration methods, including the combinations that do not exist and the reasons,
see [api-method-classification.md](../design/api-method-classification.md).

## Reporting exceptions from existing stages

Compared to the above method groups (multiple `Action`s/multiple data), these methods that input multiple `CompletableFuture`s:

- **Will swallow exceptions**❗️
  - When input `CompletableFuture`s throw multiple exceptions during execution,
    at most only one of these exceptions can be reported to the business through the returned `CF`,
    while other exceptions are silently swallowed, affecting business problem troubleshooting
- Additional wrapper logic code is cumbersome and obscures the business process

> In business development, these methods that input multiple `CompletableFuture`s
> should be treated as lower-level basic methods, used only when necessary.
>
> In critical business logic, when using these methods, pay attention to
> implementing good exception reporting logic. In particular, do not swallow exceptions:
> - For implementation reference, see `cffu` implementation code, such as `CompletableFutureUtils.mSupplyFailFastAsync()`
> - The `cffu` library provides support utility class [`SwallowedExceptionHandleUtils`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/eh/SwallowedExceptionHandleUtils.html)
    for implementing orchestration exception reporting

## Completion, cancellation and exception reporting

Completing the returned stage does not mean the other input tasks have stopped.
[`allResultsFailFastOf`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#allResultsFailFastOf(java.util.concurrent.CompletionStage...))
completes the returned stage when one input fails, and
[`anySuccessOf`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#anySuccessOf(java.util.concurrent.CompletionStage...))
completes it when one input succeeds. Remaining inputs keep running.
[`mostSuccessResultsOf`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/CompletableFutureUtils.html#mostSuccessResultsOf(java.lang.Object,long,java.util.concurrent.TimeUnit,java.util.concurrent.CompletionStage...))
can complete the returned stage at timeout while unfinished inputs continue.
See [`AllFastFailDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/AllFastFailDemo.java).

Cancellation of the returned stage does not cancel the input stages.
[`Cffu.cancel`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/Cffu.html#cancel(boolean))
completes that stage with a `CancellationException`. Orchestration methods build a new returned
stage from the inputs and do not call `cancel` on those inputs. JDK `allOf` / `anyOf` behave the same way.
Implementation: [`allFailFastOf0`](../../cffu-core/src/main/java/io/foldright/cffu2/CompletableFutureUtils.java)
and [`anySuccessOf0`](../../cffu-core/src/main/java/io/foldright/cffu2/CompletableFutureUtils.java).

Who reports exceptions that the returned stage does not carry:

- `*Of` methods take existing stages. The returned stage carries at most one exception.
  Other input exceptions stay on the input stages. The library does not report them.
  Inspect those stages, or use [`SwallowedExceptionHandleUtils`](https://foldright.io/api-docs/cffu2/2.0.7/io/foldright/cffu2/eh/SwallowedExceptionHandleUtils.html).
- `m*`, `thenM*`, `par*` and `thenPar*` methods create the input work. By default they report
  exceptions not carried by the returned stage through `SwallowedExceptionHandleUtils` (WARN log).
  See [Run multiple actions](#run-multiple-actions).

## Collect all results

The return type of `CompletableFuture#allOf` method is `CF<Void>` without the execution results of the input `CF`s.
To get the execution results of input `CF`s, you need to:

- After the `allOf` method, get results through explicit read operations (like `join` / `get`) on the input parameter `CF`s
  - Cumbersome operation 🔧🤯
  - Calling `join` or `get` before an input completes can block and increase the risk of deadlock❗️\
    For more explanation, see article [CompletableFuture Principles and Practice - 4.2.2 Thread Pool Circular References Can Cause Deadlocks](https://juejin.cn/post/7098727514725416967#heading-24)
- Or set external variables in the passed `CompletableFuture Action`
  - Need to pay attention to thread safety issues of multithreaded read-write ⚠️🔀\
    Multi-threaded read-write involves the complexity of multithreaded data transfer;
    omitting correct handling of concurrent logic data read-write is a common problem in business code❗️
  - Avoid concurrent pitfalls; concurrent logic is complex and bug-prone 🐞\
    If timeouts are involved, it becomes even more complex; even `JDK CompletableFuture` itself has
    [bug fixes](https://github.com/foldright/cffu/releases/tag/v1.0.0-Alpha20) in this area in `Java 21` ⏰

Methods in `cffu` like `allResultsFailFastOf` / `mSupplyFailFastAsync` / `thenMApplyMostSuccessAsync`
provide functionality to return results of input `CF`s.
Using these methods to get overall execution results of input `CF`s:

- Convenient and straightforward
- Because the returned result is a `CF` with overall results,
  you can continue chaining non-blocking operations,
  naturally reducing the use of blocking read methods (like `join` / `get`)
  and minimizing deadlock risk in business logic
- Avoids the thread-safety risks of collecting results in shared mutable state
- Using "reliably implemented and tested" library-provided concurrency features
  instead of implementing them directly is the best practice 🏆✅

Example code:

```java
CompletableFuture<Integer> cf1 = CompletableFuture.completedFuture(21);
CompletableFuture<Integer> cf2 = CompletableFuture.completedFuture(42);
CompletableFuture<List<Integer>> results = CompletableFutureUtils.allResultsOf(cf1, cf2);
System.out.println(results.join()); // [21, 42]
```

> Complete runnable demo code can be found at
> [`AllResultsOfDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/AllResultsOfDemo.java).

## Fail fast: `AllFailFast`

The `allOf` method of `CompletableFuture` waits for all input `CF`s to complete;
even if a `CF` completes exceptionally, it still waits for all subsequent `CF`s to complete before returning an exceptional `CF`.

For business logic, this fail-and-continue-waiting strategy (`AllComplete`) reduces business responsiveness.

What business needs is to fail fast when an input `CF` fails, instead of futile waiting (`AllFailFast`).

- `cffu` provides corresponding methods such as `allResultsFailFastOf` to support the `AllFailFast` concurrent execution strategy
- `AllFailFast` concurrent execution strategy is the most useful and common pattern in asynchronous task orchestration
- Both `AllFailFast` and `AllComplete` return **successful** results only when **all** inputs succeed

For more details, see the article [How to implement the most common pattern in async task orchestration with `CompletableFuture` — fail fast](https://juejin.cn/post/7420597224546091059).

Example code:

```java
CompletableFuture<Integer> pending = new CompletableFuture<>();
CompletableFuture<Integer> failed = CompletableFutureUtils.failedFuture(new RuntimeException());
System.out.println(CompletableFutureUtils.allResultsFailFastOf(pending, failed).isDone()); // true
System.out.println(CompletableFutureUtils.allResultsOf(pending, failed).isDone()); // false
```

> Complete runnable demo code can be found at
> [`AllFastFailDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/AllFastFailDemo.java).

## First success: `AnySuccess`

The `anyOf` method of `CompletableFuture` returns the first completed `CF` without waiting for
subsequent incomplete `CF`s; even if the first completed `CF` is exceptional, it will return this exceptional `CF` result.

Business logic often needs the first **successful** `CF` result (`AnySuccess`), rather than the first completed but possibly exceptional `CF` (`AnyComplete`).

- `cffu` provides corresponding methods like `anySuccessOf` to support the `AnySuccess` concurrent execution strategy
- The `AnySuccess` concurrent execution strategy is the most useful and common pattern in asynchronous task orchestration
- The `AnySuccess` concurrent execution strategy only returns an **exceptional** result when **all** inputs are exceptional

Example code:

```java
CompletableFuture<Integer> failed = CompletableFutureUtils.failedFuture(new RuntimeException());
CompletableFuture<Integer> success = CompletableFuture.completedFuture(42);
System.out.println(CompletableFutureUtils.anySuccessOf(failed, success).join()); // 42
```

> Complete runnable demo code can be found at
> [`AnySuccessDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/AnySuccessDemo.java).

## Partial results: `AllSuccess` and `MostSuccess`

- Return successful results from multiple `CF`s, returning specified default values for exceptional `CF`s
  - When business logic includes fault tolerance, successful partial results can be used,
    instead of overall failure when some `CF`s fail
  - `cffu` provides corresponding methods like `allSuccessResultsOf`
    that support the `AllSuccess` concurrent execution strategy
- Return successful results from multiple `CF`s within a specified time,
  returning specified default values for failed or timed-out `CF`s
  - When business is eventually consistent, return available results as much as possible;
    for `CF`s that couldn't return in time, results will be written to distributed cache
    for the next business request, avoiding duplicate calculations
  - This is a common business usage pattern; `cffu` provides corresponding methods
    like `mostSuccessResultsOf` that support the `MostSuccess` concurrent execution strategy

> 📔 For more about concurrent execution strategies for multiple `CF`s, see the JavaScript specification
> [`Promise Concurrency`](https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Promise#promise_concurrency);
> in JavaScript, `Promise` corresponds to `CompletableFuture`.
>
> JavaScript `Promise` provides 4 concurrent execution methods:
>
> - [`Promise.all()`](https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Promise/all):
    Wait for all `Promise`s to complete, immediately return exceptionally if any input complete exceptionally (`AllFailFast`)
> - [`Promise.allSettled()`](https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Promise/allSettled):
    Wait for all `Promise`s to complete, regardless of success or failure (`AllComplete`)
> - [`Promise.any()`](https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Promise/any):
    Racing mode, immediately return the first successful `Promise` (`AnySuccess`)
> - [`Promise.race()`](https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Promise/race):
    Racing mode, immediately return the first completed `Promise` (`AnyComplete`)
>
> PS: The method naming of JavaScript `Promise` is well-considered~ 👍
>
> `cffu`'s new methods support the concurrent execution approaches of the JavaScript `Promise` specification~

Example code:

```java
CompletableFuture<Integer> success = CompletableFuture.completedFuture(42);
CompletableFuture<Integer> slow = new CompletableFuture<>();
CompletableFuture<Integer> failed = CompletableFutureUtils.failedFuture(new RuntimeException());

System.out.println(CompletableFutureUtils.mostSuccessResultsOf(
        -1, 100, TimeUnit.MILLISECONDS, success, slow, failed).join()); // [42, -1, -1]
slow.complete(4242);
System.out.println(CompletableFutureUtils.allSuccessResultsOf(
        -1, success, slow, failed).join()); // [42, 4242, -1]
```

> Complete runnable demo code can be found at
> [`ConcurrencyStrategyDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/ConcurrencyStrategyDemo.java).

## Run multiple actions

Submit actions directly instead of wrapping each one in a `CompletableFuture`.
If several actions fail, cffu logs exceptions not carried by the returned stage by default.
When wrapping the actions yourself, [report those exceptions explicitly](#reporting-exceptions-from-existing-stages).

Multiple-action methods also support different completion policies and collecting results.

Example code:

```java
CompletableFutureUtils.mRunAsync(
    () -> System.out.println("task1"),
    () -> System.out.println("task2"),
    () -> System.out.println("task3")
).join();
cffuFactory.completedFuture("task").thenMAcceptAsync(
    (String v) -> System.out.println(v + "1"),
    v -> System.out.println(v + "2"),
    v -> System.out.println(v + "3")
).join();
```

> Complete runnable demo code can be found at
> [`MultipleActionsDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/MultipleActionsDemo.java).

## Process a collection in parallel

Async parallel processing of multiple data items is a common business requirement,
but implementing it via the `CompletableFuture` is cumbersome and complex,
also obscures the business logic, and a simple implementation **may swallow exceptions**❗
A returned stage carries at most one exception; other failures may stay unreported unless the
implementation reports them.

`cffu` provides methods for async parallel data processing to solve these problems.

Example code:

```java
CfParallelUtils.parApplyFailFastAsync(
    Arrays.asList(42, 43, 44),
    x -> x + 1
).thenAccept(System.out::println).join();
// output: [43, 44, 45]
```

> Complete runnable demo code can be found at
> [`CfParallelDemo.java`](../../cffu-core/src/test/java/io/foldright/demo/CfParallelDemo.java).

## Typed `anyOf` results

`CompletableFuture`'s `anyOf()` method returns type `Object`, losing specific types,
making it inconvenient to use return values requiring casting operations, and it's not type-safe.

`cffu`'s `anySuccessOf()` / `anyOf()` methods return specific type `T` instead of returning `Object`.

## `CompletionStage` inputs

`CompletableFuture`'s `allOf()` / `anyOf()` methods take `CompletableFuture` parameter types,
not the broader `CompletionStage` types; for `CompletionStage` type inputs,
you need to call the `CompletionStage#toCompletableFuture` method for conversion.

`cffu`'s `allOf()` / `anyOf()` methods accept broader `CompletionStage` parameter types,
making them more convenient to use.
