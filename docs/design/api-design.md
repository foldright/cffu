# API design

Decisions for the public API.
See [wording.md](../conventions/wording.md#choose-the-strength-first) for the strength of `must` and `should`.

The current decisions are `*AndForget`, and `state()` with `cffuState()`. Add later decisions as new sections.
The classification of all orchestration methods, and where each one lives, is in [api-method-classification.md](api-method-classification.md).

## `*AndForget`

The `@CheckReturnValue` and `@Contract` rules are in [check-return-value.md](../development/check-return-value.md#andforget).
The Javadoc text of these methods is in [javadoc.md](../development/javadoc.md#andforget).

Read this section before adding, moving, or changing the behavior of a `*AndForget` method.

### What the name means

A `*AndForget` method says the caller does not care about the computed value (`T`) and does not care about the completion event.

A method that returns `CompletableFuture<Void>` or `Cffu<Void>` still returns that event. It is not `*AndForget`. The caller who keeps that stage can wait for the action and can see its exception. The caller who drops it loses the event without saying so.

The forgotten work is a stage the method does not return. For one action, use the matching non-forget call (`runAsync`, `thenAccept`, `thenRun`, `thenAcceptBoth`, `runAfterBoth`, `acceptEither`, or `runAfterEither`). For multi-action and parallel calls, use the individual stages without building an aggregate (see [Cost](#cost)).

Pass the forgotten stages to `handleAllSwallowedExceptions`, then return the input stage if there is one. Do not hide that pair behind another helper. Pass the action through when its type already matches the non-forget call. The default swallowed-exception handler reports action failures at WARN.

`runAsyncAndForget`, `mRunAsyncAndForget`, and `parAcceptAsyncAndForget` have no input stage and return `void`. Methods with an input stage return that original stage so the caller can keep chaining.

### Cost

The reason to choose a `*AndForget` is what the signature says, not speed.
This section records the cost difference once, so that no method claims more than it delivers.

The gain depends on the family, because each method delegates to the simplest call that expresses it.

| Methods | Compared with | Difference |
| --- | --- | --- |
| `CompletableFutureUtils.runAsyncAndForget` | `runAsync` | The implementation is `CompletableFuture.runAsync`, which is the simplest call available. No allocation is saved. The caller does not hold the returned stage. |
| `CffuFactory.runAsyncAndForget` | `CffuFactory.runAsync` | As above, and no `Cffu` wrapper object is created. |
| `CompletableFutureUtils.mRunAsyncAndForget`, `CfParallelUtils.parAcceptAsyncAndForget` | `mRunAsync`, `parAcceptAsync` | The plain method must build an `allOf`-style aggregate stage, and `handleSwallowedExceptions` adds one mirror stage per input. `*AndForget` builds neither: it runs the actions and attaches `handleAllSwallowedExceptions` to them directly. |
| `CffuFactory.mRunAsyncAndForget`, `CffuFactory.ParOps.parAcceptAsyncAndForget` | the same names on `CffuFactory` | As above, and no `Cffu` or `MCffu` wrapper object. |
| `CompletableFutureUtils.thenAcceptAndForget`, `thenRunAndForget`, and their `Async` forms | `thenAccept`, `thenRun`, and their `Async` forms | The implementation is that call itself, which is the simplest available. No allocation is saved. |
| `CompletableFutureUtils.thenMAcceptAsyncAndForget`, `thenMRunAsyncAndForget`, `CfParallelUtils.thenParAcceptAsyncAndForget` | `thenMAccept*`, `thenMApply*`, `thenMRun*`, `thenParAccept*` | The plain methods wrap the work in `thenCompose`, which allocates a dependent `CompletableFuture` and then flattens it. `*AndForget` attaches a dependent action on the input stage and builds neither that composed stage nor an aggregate. The trigger of each family is in [Trigger of `thenM*AndForget`](#trigger-of-thenmandforget). |
| `BaseCffu`, `CffuFactory`, and `MCffu` `then*AndForget` | the same names on the fluent side | As above, and no `Cffu` or `MCffu` wrapper object. |

`handleAllSwallowedExceptions` is not a cost that `*AndForget` introduces.
It reports the exceptions that the forgotten actions throw, which the plain method reports too.
That is a reporting benefit, and it is the work the caller would otherwise write. Do not count it as
a performance loss.

### Trigger of `thenM*AndForget`

`thenMAcceptAsyncAndForget` and `thenParAcceptAsyncAndForget` trigger with `thenAccept`.
`thenMRunAsyncAndForget` triggers with `thenRun`.
The trigger runs on the completing thread, then submits the user actions on the supplied executor.

**Must not** insert an extra async hop on the trigger, such as `thenRunAsync` or `thenAcceptAsync`
without the supplied executor. The trigger only submits the actions. An extra hop uses
`cfThis.defaultExecutor()`, can delay submission until after the method returns, and a rejected
trigger drops the actions without a report.

### One method per action shape

One `*AndForget` per action shape, not per completion policy. FailFast, AllSuccess, MostSuccess, Any, AnySuccess, and EitherSuccess do not get their own method. Those policies are visible only on the returned stage. `*AndForget` does not return that stage. The action still runs on the successful trigger of the plain method: the actions run, both stages succeeded, or the first completed stage completed normally.

A family that has a synchronous method gets a synchronous `*AndForget`, such as `thenAcceptAndForget`. A family that is only asynchronous gets only `*AsyncAndForget`. A synchronous caller points at the synchronous method. An asynchronous caller points at the asynchronous method.

A single-action method points at the single-action `*AndForget`. It **must not** point at an `M*` or `par*` method. Those are a different number of actions.

A value-producing method points at the side-effect `*AndForget` of the same family. `supply` and a start-now `run` point at `run`, because there is no input value to accept. `apply`, `accept`, `combine`, and `applyToEither` point at `accept`, because there is a value.

`handle` and `whenComplete` point at `peek` or `peekAsync`. `peek` already returns the original stage and documents the action as fire-and-forget. Do not add `peekAndForget`.

`*Of` methods compose stages that are already running. They have no `*AndForget`.

Tuple methods have no tuple `*AndForget`. See the [sibling table](../development/check-return-value.md#the-annotation-on-the-siblings) for the exact targets, including the tuple forms.

### Where a method lives

For `m*`, `thenM*`, `par*`, and `thenPar*`, follow the [static and fluent placement table](api-method-classification.md#where-a-method-lives).
The single-action methods live in `CompletableFutureUtils` on the static side. On the fluent side,
`runAsyncAndForget` lives in `CffuFactory`; the others, including the Both and Either forms, live in `BaseCffu`.

### Order

Variants of one action stay together. `*AndForget` is the last variant of that action: after the plain method, and after FailFast or EitherSuccess when that policy exists.

`thenAcceptAndForget` follows `thenAccept*`. `thenRunAndForget` follows `thenRun*`. `thenAcceptBothAndForget` follows `thenAcceptBoth*`. `acceptEitherAndForget` follows `acceptEither*`. `runAfterBothAndForget` and `runAfterEitherAndForget` follow their own `run*` methods.

### Section comments

A section comment names the action shapes in that section. It includes a shape whose methods this class does not declare, because `CompletableFuture` or `CompletionStage` already has them. The return type in the comment is the type that class returns. `CompletableFutureUtils` says `CompletableFuture`. `BaseCffu` and `CffuFactory` say `Cffu`.

The comment stays on the action-shape dimension. Do not add a second line for `*AndForget`. Two dimensions in one list are hard to read.

## `state()` and `cffuState()`

`Cffu` is the equivalent class of `CompletableFuture`. Java 19 added `Future#state()`, which returns `Future.State`.
`Cffu#state()` is that equivalent method. The [compatibility test](../../cffu-core/src/test/java/io/foldright/compatibility_test/CffuApiCompatibilityTest.java)
checks it on Java 19 and newer.

`resultNow()` and `exceptionNow()` return types that already existed, so those methods can run on Java 8.
`state()` returns `Future.State`, a type introduced in Java 19. A `Cffu` wrapper cannot provide that same
signature on Java 8. Compiling on a newer JDK without `--release` does not reject that call.
The method Javadoc of [`Cffu#state()`](../../cffu-core/src/main/java/io/foldright/cffu2/BaseCffu.java)
already states this limit and points to `cffuState()`. Do not restate that Javadoc here.

The Java 8 compatible entry points are `Cffu#cffuState()` and `CompletableFutureUtils#state(Future)`.
Both return [`CffuState`](../../cffu-core/src/main/java/io/foldright/cffu2/CffuState.java), the Java 8 stand-in for `Future.State`.
The user guide names those methods for Java 18 and earlier: [Java 8 backports](../guide/features.md#java-8-backports).

Do not deprecate `state()`. Deprecation means the method remains legal but callers should move to a replacement.
On Java 19 and newer, `state()` is the `Future` method. `cffuState()` returns `CffuState`, so it is not a drop-in
replacement at every call site. Deprecating `state()` would warn Java 19 callers and break the `CompletableFuture`
equivalence. Keep `state()` as the Java 19 method, and keep `cffuState()` as the compatible method.
