# `@CheckReturnValue`

Rules for `edu.umd.cs.findbugs.annotations.CheckReturnValue` on public methods that return a stage.
See [wording.md](../conventions/wording.md#choose-the-strength-first) for the strength of `must` and `should`.

Read this document before adding, removing, or rewriting `@CheckReturnValue` or changing a [return identity contract](#contract).
The shape of the method Javadoc that carries the annotation is in [javadoc.md](javadoc.md).

## Two checkers, two annotations

`@Contract(pure = true)` and `@CheckReturnValue` are not substitutes.

| Checker | What it reads | Warning when the return is ignored |
| --- | --- | --- |
| IntelliJ `IgnoreResultOfCallInspection` | `@Contract(pure = true)`, via `JavaMethodContractUtil.isPure` | `Result of method() is ignored` |
| SpotBugs 4.10.5 (`RV_RETURN_VALUE_IGNORED`) | `@CheckReturnValue` (`edu.umd.cs.findbugs.annotations`, `javax.annotation`, or the simple name) and `CanIgnoreReturnValue` | `Return value of … ignored` |

SpotBugs uses JetBrains `@Contract` for nullness analysis. It does not treat `pure = true` as a return-value check.
A method that has only `@Contract(pure = true)` is warned about in IntelliJ and is silent in `./mvnw` SpotBugs.

**Must** keep `@Contract(pure = true)` where it already describes a method with no visible side effect.
**Must** also add `@CheckReturnValue` when an ignored return must fail CI.

`explanation` is the reason the return is kept. The annotation is `@Documented`, so the sentence is part of the method and of generated javadoc.
Neither IntelliJ's inspection nor SpotBugs 4.10.5 copies `explanation` into the warning text. Write it anyway.

## Where the annotation goes

**Must** put `@CheckReturnValue` on a method that returns a new stage, when completion or the result is visible only through that return.
Ignoring the return drops that completion, and drops any exception the stage would have reported.

## `*AndForget`

See [api-design.md](../design/api-design.md#andforget) for the semantics, placement, ordering, and section comments.

**Must not** put `@CheckReturnValue` on a `*AndForget` method. A `void` method has no return to check.
For methods returning the original stage, the annotation would warn on the very call intended to forget the new work.

### The annotation on the siblings

The siblings in the table **must** have `@CheckReturnValue`. The explanation names the `*AndForget` in the same row. This includes `CompletableFuture<Void>` and `Cffu<Void>`: they still carry a completion event.

```text
should use the returned <Type>; otherwise, use method `<AndForget>`
```

`should` is the right strength. Dropping the return is legal Java, and a named method is the alternative.

Every explanation that names another method uses `use method`. Do not write `prefer method`. `peek` and `peekAsync` use the same verb.

| Siblings | `*AndForget` |
| --- | --- |
| `mSupply*` / `mRun*` other than AndForget, and the tuple `mSupplyTuple*` forms | `mRunAsyncAndForget` |
| `thenMApply*` / `thenMAccept*` other than AndForget, and the tuple `thenMApplyTuple*` forms | `thenMAcceptAsyncAndForget` |
| `thenMRun*` other than AndForget | `thenMRunAsyncAndForget` |
| `parApply*` / `parAccept*` other than AndForget | `parAcceptAsyncAndForget` |
| `thenParApply*` / `thenParAccept*` other than AndForget | `thenParAcceptAsyncAndForget` |
| `supplyAsync`, `runAsync` | `runAsyncAndForget` |
| `thenApply`, `thenAccept` | `thenAcceptAndForget` |
| `thenApplyAsync`, `thenAcceptAsync` | `thenAcceptAsyncAndForget` |
| `thenRun` | `thenRunAndForget` |
| `thenRunAsync` | `thenRunAsyncAndForget` |
| `thenCombine`, `thenCombineFailFast`, `thenAcceptBoth`, `thenAcceptBothFailFast` | `thenAcceptBothAndForget` |
| the `Async` overloads of those four | `thenAcceptBothAsyncAndForget` |
| `runAfterBoth`, `runAfterBothFailFast` | `runAfterBothAndForget` |
| `runAfterBothAsync`, `runAfterBothFailFastAsync` | `runAfterBothAsyncAndForget` |
| `applyToEither`, `applyToEitherSuccess`, `acceptEither`, `acceptEitherSuccess` | `acceptEitherAndForget` |
| the `Async` overloads of those four | `acceptEitherAsyncAndForget` |
| `runAfterEither`, `runAfterEitherSuccess` | `runAfterEitherAndForget` |
| `runAfterEitherAsync`, `runAfterEitherSuccessAsync` | `runAfterEitherAsyncAndForget` |

Existing tuple `m*` and `thenM*` explanations sometimes qualify the name (`CFU#mRunAsyncAndForget`
in `CfTupleUtils`, `CffuFactory#mRunAsyncAndForget` in `CffuFactory.TupleOps`) and sometimes do not.
This is a harmless text difference; leave it alone.

### `@Contract`

For a `*AndForget` that returns the input stage, express that identity with `@Contract` where possible:

- A static method uses `-> param1`. The first parameter is the input stage.
- An instance method of `BaseCffu` uses `-> this`.

A `void` `*AndForget` has no such contract. Neither does a fluent method nested in `*Ops`, even when its static counterpart has one.

**Must not** put `@Contract("... -> this")` on a method nested in `*Ops` (`IterableOps`, `ParOps`, `TupleOps`).

JetBrains `@Contract` return values are fixed tokens: `this`, `new`, `paramN`, and the other tokens in the [Contract](https://javadoc.io/doc/org.jetbrains/annotations/latest/org/jetbrains/annotations/Contract.html) documentation. `this` is defined as the qualifier value of the annotated method. It is the receiver of that method. There is no `Outer.this` token. On an `*Ops` method, `this` means the `*Ops` instance, not the enclosing `Cffu`, `MCffu`, or `CffuFactory`. This limit applies to every method nested in `*Ops`, not only to `*AndForget`.

## `*Of` methods

`*Of` methods compose stages that are already running. They have no `*AndForget` sibling.
They already have `@Contract(pure = true)`. **Must** add `@CheckReturnValue` so SpotBugs sees an ignored return.

Two explanations. Pick from the return type, not from the method name alone.

`allOf` and `allFailFastOf` return `CompletableFuture<Void>` or `Cffu<Void>`.
The return carries no business result. The call exists so the caller can wait.

```text
should use the returned <Type>; forget to call its `join()` method?
```

Every other `*Of` returns the aggregated result: `List`, `Tuple2`..`Tuple5`, or `T`, wrapped as `CompletableFuture`, `Cffu`, or `MCffu`.
That returned stage is the only handle to the result.

```text
should use the returned <Type>; otherwise, the result data is discarded
```

**Must not** reuse the `join()` sentence on a result-bearing `*Of`.
`join()` is how a caller waits on a `Void` stage. A stage that carries a result may be chained (`thenApply`, returned to the caller) without blocking.
The `join()` sentence tells the caller to block.

`otherwise, use method …` does not fit `*Of`. There is no other method to call. `otherwise` states the consequence: the result data is discarded.

## Stage factories and rewraps

These public methods return a new stage, or a new handle around a stage the caller already has.
They have `@Contract(pure = true)`. **Must** also have `@CheckReturnValue`.
SpotBugs does not warn when the caller drops the return of a `pure` method.

| Class | Methods |
| --- | --- |
| `CompletableFutureUtils` | `failedFuture`, `completedStage`, `failedStage`, `newIncompleteFuture`, `copy`, `minimalCompletionStage` |
| `CffuFactory` | `completedFuture`, `failedFuture`, `completedMCffu`, `failedMCffu`, `completedStage`, `failedStage`, `toCffu`, `toMCffu`, `newIncompleteCffu`, `newIncompleteMCffu` |
| `BaseCffu` | `copy`, `toCompletableFuture`, `minimalCompletionStage`, `withDefaultExecutor`, `withCffuFactory`, `cffuUnwrap`, `newIncompleteFuture` |
| `Cffu` | `asMCffu` |
| `MCffu` | `asCffu` |

```text
should use the returned <Type>; otherwise, the new stage is discarded
```

**Must not** write `otherwise, the result data is discarded` here.
These methods do not aggregate input results. `newIncompleteCffu` and `newIncompleteFuture` have no result yet.
`copy`, `toCffu`, `asCffu`, and `withDefaultExecutor` leave the original stage with the caller. The lost object is the new stage.

**Must not** write `forget to call its \`join()\` method?` here.
That sentence tells the caller to block. An incomplete stage is not ready to join. A failed stage fails on `join()`.
A rewrapped stage may be chained without blocking.

`CffuFactory.withDefaultExecutor` returns a `CffuFactory`, not a stage. It is not in this table.

## Leave `@Contract(pure = true)` alone

**Must not** add `@CheckReturnValue` to the methods below.
An ignored call does not drop a stage. IntelliJ already warns through `@Contract(pure = true)`.
SpotBugs stays silent, and that is the decision. Do not add the annotation later, and do not remove it from the stage list above, without changing this document.

Reads. The return is a value or a flag, and the caller already holds the stage or the factory:

- `BaseCffu`: `getNow`, `getSuccessNow`, `resultNow`, `exceptionNow`, `isDone`, `isCompletedExceptionally`, `isCancelled`, `state`, `cffuState`, `defaultExecutor`, `cffuFactory`, `forbidObtrudeMethods`, `isMinimalStage`, `getNumberOfDependents`, `toString`
- `CompletableFutureUtils`: `getSuccessNow`, `resultNow`, `exceptionNow`, `state`, `defaultExecutor`, `unwrapCfException`, `nonExSwallowedFunction`, `nonExSwallowedBiFunction`, `nonExSwallowedBiConsumer`
- `CffuFactory`: `defaultExecutor`, `forbidObtrudeMethods`
- `CffuState`: `toFutureState`, `toCffuState`

Executor and factory objects. The return is not a stage:

- `delayedExecutor`, `concurrencyLimitExecutor`, `sequentialExecutor` on `CompletableFutureUtils` and `CffuFactory`
- `CffuFactory.builder`, `CffuFactory.withDefaultExecutor`, `CffuFactoryBuilder.build`
- `LLCF`, including `f_toCf0`, `copy0`, `screenExecutor`, and the other `pure` helpers in that class. Those methods are internal.

## The type name in `explanation`

**Must** name the type the method actually returns: `CompletableFuture`, `CompletionStage`, `Cffu`, `MCffu`, or `stage` when the declared return is the type parameter `F`.

`copy`, `withDefaultExecutor`, and `withCffuFactory` on `BaseCffu` return `F`.
That is `Cffu` on a `Cffu` and `MCffu` on an `MCffu`, so the explanation says `returned stage`.

`MCffu` does not extend `Cffu`. A method that returns `MCffu` **must not** say `returned Cffu`.
The `Iterable` overloads already say `returned MCffu`. A varargs overload of the same method uses the same word.

## Shape

Choose the `explanation` template by what the caller loses:

- There is a [named alternative](#the-annotation-on-the-siblings), including `peek` / `peekAsync`.
- The call [aggregates results or exists to be awaited](#of-methods).
- The call [creates or rewraps a stage](#stage-factories-and-rewraps).
