# API method classification

How the orchestration methods are classified, where each group lives, and why some combinations do not exist.

Read this document before adding, removing, renaming, or moving an orchestration method: `m*`, `thenM*`, `par*`, `thenPar*`, and `*Of`, in their static, `Iterable`, `Tuple`, and fluent forms.
The `*AndForget` rules are in [api-design.md](api-design.md). The `@CheckReturnValue` text is in [check-return-value.md](../conventions/check-return-value.md). The strength of `must` / `should` is in [wording.md](../conventions/wording.md).

Every gap and exception below states its reason. The reasons come from the code, the README, and the maintainer.

## Dimensions

An orchestration method is a point in six dimensions. The method name encodes four of them. The class and the parameter types carry the other two.

| Dimension | Values | Carried by |
| --- | --- | --- |
| Usage style | static `*Utils`, returning `CompletableFuture`; fluent `CffuFactory` / `Cffu` / `MCffu`, returning `Cffu` or `MCffu` | the class |
| Input kind | multiple actions (`MISD`): `m*`, `thenM*`; multiple data (`SIMD`): `par*`, `thenPar*`; multiple stages that are already running: `*Of` | the name |
| Input container | varargs array, `Iterable`, `Tuple2`..`Tuple5` | the class (`CompletableFutureUtils`, `CfIterableUtils`, `CfTupleUtils`) and the parameter type |
| Timing | start now; start after the previous stage completes (`then*`) | the name |
| Action shape | `Supply` / `Apply` (returns a value), `Run` (no input, no value), `Accept` (consumes a value, returns none) | the name |
| Completion policy | `FailFast`, `AllSuccess`, `MostSuccess`, `All` (no policy word in the name), `AnySuccess`, `Any`, `AndForget` | the name |

`thenMApplyFailFastAsync` reads: after the previous stage completes (timing), multiple actions (input kind), `Function` (action shape), fail fast (policy), asynchronous.

`AndForget` is listed as a policy because it is named like one. It changes the return value (`void`, or the original stage), not how results are combined.

Not every combination exists. The empty cells follow rules: see [Combinations that do not exist](#combinations-that-do-not-exist).

### The executor is an overload

`Executor` is not a seventh dimension. A method that runs an action has two overloads: one without an `Executor`, one with it.

- `CompletableFutureUtils` varargs methods: the `Executor` comes first for `m*`, and right after the stage for `thenM*`, because the varargs parameter must be last.
- `CfIterableUtils`, `CfParallelUtils`, and `CfTupleUtils`: the `Executor` comes last.
- The one exception is `CfTupleUtils.mostSuccessTupleOf`, which takes the `Executor` first.

Why the position differs:

- The JDK puts the `Executor` last (`supplyAsync(supplier, executor)`). Most of the library follows the JDK.
- Java requires the varargs parameter to be last. A varargs method therefore cannot follow the JDK and puts the `Executor` first.
- When two rules conflict, consistency between methods of the same function ranks above consistency with the JDK. `CfTupleUtils.mostSuccessTupleOf` has the same function as `CompletableFutureUtils.mostSuccessResultsOf(Executor, ...)`. It takes the `Executor` first as well, so a caller moves between the two by changing only the method name and gets a `Tuple` instead of a `List`.

The reason is the maintainer's. New methods follow the same priority.

The `*Of` methods run no action, so they take no `Executor`. The exception is `mostSuccess*Of`: see [The timeout executor](#the-timeout-executor).

## Where a method lives

The static class and the fluent class match method by method. The fluent `thenM*` and `thenPar*` instance methods drop the leading stage parameter, because the receiver is that stage.

| Static | Fluent |
| --- | --- |
| `CompletableFutureUtils`: `m*`, `*Of` | `CffuFactory` |
| `CfIterableUtils`: `m*`, `*Of` | `CffuFactory.IterableOps` |
| `CfParallelUtils`: `par*` | `CffuFactory.ParOps` |
| `CfTupleUtils`: `m*`, `*TupleOf` | `CffuFactory.TupleOps` |
| `CompletableFutureUtils`: `thenM*` | `BaseCffu` |
| `CfIterableUtils`: `thenM*` | `BaseCffu.IterableOps` |
| `CfTupleUtils`: `thenM*` | `BaseCffu.TupleOps` |
| `CfParallelUtils`: `thenPar*` | `MCffu.ParOps` |

`Cffu` and `MCffu` inherit the `BaseCffu` methods. `CompletableFutureUtils` and `CfIterableUtils` each have 35 orchestration names, the same names in the same order. `CfParallelUtils` has 22 (11 `par*`, 11 `thenPar*`). `CfTupleUtils` has 12.

### Order

The static class and its fluent counterpart declare the methods in the same order. Inside one action, the policies follow this order: `FailFast`, `AllSuccess`, `MostSuccess`, `All`, `AnySuccess`, `Any`, `AndForget`. A group that lacks a policy skips it.

## Policy words in names

A policy word goes before the result noun when it says which results are kept, and after the result noun when it says how the returned stage completes.

| Position | Names | Part of speech |
| --- | --- | --- |
| before the noun | `allSuccessResultsOf`, `mostSuccessResultsOf`, `allSuccessTupleOf`, `mostSuccessTupleOf`, `mSupplyAllSuccessTupleAsync` | adjective: it describes the results |
| after the noun | `allResultsFailFastOf`, `allTupleFailFastOf`, `mSupplyTupleFailFastAsync` | adverb: it describes the behavior |

Where a name has no result noun, every policy word sits at the same place: after the action word and before `Async` (`mSupplyFailFastAsync`, `mSupplyAllSuccessAsync`, `parApplyMostSuccessAsync`, `thenMApplyFailFastAsync`). The single-stage methods that combine two stages put it at the end (`thenCombineFailFast`, `acceptEitherSuccess`).

The adjective / adverb reason is the maintainer's. The placement in names without a result noun is an observation of the current code, not a stated rule.

Published names are not renamed.

## Combinations that do not exist

These cells are empty on both the static side and the fluent side. Each is a rule, not a missing method.

| Rule | Reason | Source |
| --- | --- | --- |
| Multiple data (`par*`, `thenPar*`) take an `Iterable` only. There is no varargs overload. | Keep the method count down: the library already has many methods, and every extra overload adds to what users must learn. `Arrays.asList(...)` converts an array to a collection concisely and efficiently. | maintainer; the README says the library no longer provides varargs variants |
| Stages that are already running have `*Of` only. There is no `then*Of`. | A `then*` method is a follow-up that this stage triggers. A `CompletableFuture` already carries its own result, which is the idea of a future. `*Of` starts no action, so a `then` dimension has no meaning for it. The JDK `CompletableFuture` has no such method either (supporting evidence only). | maintainer |
| `Run` does not appear on multiple data. | There is no input element to feed. Running one `Runnable` many times with no difference between runs is meaningless and complicates the logic. | maintainer |
| Start-now multiple actions have `Supply` and `Run`, and no `Accept`. | No previous value exists to consume. | code: there is no `mAccept*` |
| `Tuple` keeps `Supply` / `Apply` only. There is no `Run`, `Accept`, `Any`, `AnySuccess`, or `AndForget`. | A `Tuple` returns several results of different types. `Run` and `Accept` produce no result to build it from. `Any` and `AnySuccess` collapse the inputs into one result, not several. | maintainer |
| `Tuple` `AllSuccess` and `MostSuccess` always use `null` as the value for a failed position. They take no `valueIfFailed` or `valueIfNotSuccess` parameter. | The positions have different types, so one default value cannot fit them all. | maintainer; code: `mSupplyAllSuccessTupleAsync` has no such parameter |
| `AllSuccess` and `MostSuccess` exist only on methods that return a value. | Both policies fill a failed or timed-out slot with a default value. `Run` and `Accept` have no value to fill, so `parAccept*`, `thenParAccept*`, `mRun*`, `thenMRun*`, and `thenMAccept*` have `FailFast`, `All`, `AnySuccess`, `Any`, and `AndForget` only. | maintainer |
| `AndForget` exists only on `Run` and `Accept`, and not per policy. | The caller drops both the value and the completion event. See [api-design.md](api-design.md). | `api-design.md` |
| `thenPar*` exists on `MCffu` only, not on `Cffu` or `BaseCffu`. | `Cffu<T>` guarantees a single value, so there are no multiple elements to process in parallel. `MCffu<E, T>` holds an `Iterable` of elements. `thenM*` is on `BaseCffu` because several actions need only one value. | maintainer |

## The timeout executor

On the static side, `mostSuccess*Of` is the only `*Of` group that takes an `Executor`, because it is the only one with a timeout. The parameter is `executorWhenTimeout`. It is used when the timeout fires in `CompletableFuture`'s single delay thread: on the normal hand-over path, the completion of the returned stage is handed over to this executor, so the subsequent non-async actions do not run in the delay thread. If that executor rejects the hand-over, the returned stage still completes normally with the same list, but in the delay thread, so this rejection path breaks the isolation guarantee to preserve liveness. See [The rejecting executor](#the-rejecting-executor).

| Side | Overloads of `mostSuccess*Of` | Executor used |
| --- | --- | --- |
| static | one without `Executor`, one with `executorWhenTimeout` | `ASYNC_POOL` when not given |
| fluent (`CffuFactory`, `IterableOps`, `TupleOps`) | one | the factory default executor, always |

The fluent side has no overload with an executor. That is deliberate, not a missing method. The rule behind it:

- A fluent method takes an explicit `Executor` only when it runs a user action (`m*`, `thenM*`, `par*`, `thenPar*`).
- A timeout callback always uses the default executor. The `Cffu` timeout methods (`orTimeout`, `completeOnTimeout`) follow the same rule: they have no executor overload.
- Each `*Of` strategy has exactly one method on `CffuFactory`.

### Reasons

1. **Fewer methods, one shape.** Every `CffuFactory.*Of` strategy is one method. An executor overload on one strategy would break that, and it adds to what users must learn.
2. **Safety.** The library treats safety as a core goal, so the argument is stated in full.
   - A static method without an executor falls back to `ASYNC_POOL`, which is `ForkJoinPool.commonPool()`. That pool has about as many threads as CPUs. A timeout can trigger business IO in the dependent stages, so running it there is risky. See the README section 2.4 and the Javadoc of `cffuOrTimeout` / `orTimeout`.
   - The default executor of a `CffuFactory` is the pool the application chose for its business work. A timeout hands over to that pool. It adds no new pool and no new blocking point, and many timeouts at once land on a pool that already runs the application's work.
   - So, compared with passing an executor explicitly, the default executor adds no risk. It does not make the timeout path risk-free: see the next section.

The reasons are the maintainer's. The statement that the default executor adds no new pool or blocking point was checked against `LLCF#switchExecutorIfTriggersInCfDelayerThread`: the hand-over happens only when the completion runs in the delay thread, and the executor is screened.

### The rejecting executor

If the hand-over executor rejects the task, `LLCF#switchExecutorIfTriggersInCfDelayerThread` completes the hand-over stage exceptionally with the rejection in the delay thread, instead of leaving it incomplete. For `cffuOrTimeout`, the timeout exception is suppressed on that rejection. `cffuCompleteOnTimeout` has no timeout exception to attach. This rejection path breaks the delay-thread isolation guarantee to preserve liveness: subsequent non-async actions that handle the exceptional completion also run in the delay thread.

`cffuOrTimeout`, `cffuCompleteOnTimeout`, and the fluent `orTimeout` / `completeOnTimeout` return that stage, so the caller observes the rejection.

`mostSuccess*Of` does not. It calls `cffuCompleteOnTimeout` and then `handle`, which swallows the rejection and completes normally with the same list or tuple the accepting path returns. That `handle` runs in the delay thread, so the caller-visible stage completes normally there, and subsequent non-async actions also run there. The caller does not observe the rejection.

This holds for every executor choice, including an explicit `executorWhenTimeout` on the static side. The affected paths, the comparison with the JDK, the liveness-versus-isolation trade-off, and the remaining limitation (an executor that accepts the task and never runs it) are in [timeout-handover-rejection.md](../internals/timeout-handover-rejection.md).

## Known inconsistencies

These differences are published or harmless. They are recorded so that nobody "fixes" them by accident, and nobody copies them into new methods.

| Where | Difference | Status |
| --- | --- | --- |
| `CfTupleUtils.mostSuccessTupleOf` (2 to 5 elements) | The `Executor` parameter comes first. Every other `CfTupleUtils` method with an `Executor` takes it last. | By design, not to be fixed: it matches `CompletableFutureUtils.mostSuccessResultsOf(Executor, ...)`. See [The executor is an overload](#the-executor-is-an-overload). |
| `m*Async` supply methods | The static methods name the element type `<T>`. The fluent methods name it `<E>` and return `MCffu<E, List<E>>`. | Naming only. No behavior difference. |
| `@CheckReturnValue` explanation of the tuple `m*` and `thenM*` methods | The `*AndForget` name is written with a class prefix in some places (`CFU#mRunAsyncAndForget` in `CfTupleUtils`, `CffuFactory#mRunAsyncAndForget` in `CffuFactory.TupleOps`) and without one in others. | Text only. [check-return-value.md](../conventions/check-return-value.md) says to name the method with `use method`. |
| `*AndForget` on `*Ops` | The static method has `@Contract`. The fluent method nested in `*Ops` does not. | Required, not an inconsistency: see `@Contract` in [api-design.md](api-design.md). |

## Checklist for a new or changed orchestration method

1. **Find the cell.** Locate the method in the [dimensions](#dimensions). If the combination is listed in [Combinations that do not exist](#combinations-that-do-not-exist), do not add it. To change such a rule, change the table and its reason first.
2. **Add both sides.** Add the static method and the fluent method together, with the same name, the same overloads, and the same declaration order (see [Where a method lives](#where-a-method-lives)). A method that runs an action has the default and the explicit `Executor` overload.
3. **Place it by the table.** Use the class given in [Where a method lives](#where-a-method-lives). Keep the policy order inside one action.
4. **Name it by the rules.** Follow [Policy words in names](#policy-words-in-names). Do not rename published methods.
5. **Take the executor from the rule.** A fluent method takes an explicit `Executor` only if it runs a user action. A timeout callback uses the default executor: see [The timeout executor](#the-timeout-executor).
6. **Annotate.** `@CheckReturnValue` follows [check-return-value.md](../conventions/check-return-value.md). `*Of` and the stage factories also have `@Contract(pure = true)`. Do not write `@Contract("... -> this")` on a method nested in `*Ops`.
7. **`*AndForget`.** Follow [api-design.md](api-design.md).
8. **Wording and Javadoc shape.** Javadoc and comments follow [wording.md](../conventions/wording.md).
   The summary sentence, the reference to the owning policy method, and the tags that must not be
   repeated follow [javadoc.md](../conventions/javadoc.md).
9. **Update the counts.** If the number of names in a class changes, update the counts in [Where a method lives](#where-a-method-lives).
10. **Test.** Run `./mvnw test`. A change to an orchestration method also needs the lower-JDK run described in `AGENTS.md`.
