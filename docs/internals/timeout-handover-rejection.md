# Timeout hand-over: rejecting executor

Status: fixed, with a test (2026-12).
Found by reading the code; not reproduced in cffu before the fix.

TODO: 2.0.8- is not fixed yet.

## Summary

When a timeout fires in `CompletableFuture`'s delay thread, cffu hands the completion of the returned stage over to an executor.
If that executor rejects the task, the hand-over cannot complete the returned stage through the executor.

Before the fix, the rejection was caught and logged at ERROR, and the returned stage could stay incomplete forever.
Now it is completed exceptionally with the rejection, the way `CompletableFuture` completes an `*Async` dependent whose executor rejects the task.
For `cffuOrTimeout`, the timeout exception is attached to the rejection as a suppressed exception.

## Where

- `LLCF#switchExecutorIfTriggersInCfDelayerThread`: when the completion runs in the delay thread, it calls `executor.execute(() -> completeCf0(ret, v, ex))`. Otherwise, it completes `ret` directly.
- That call is the only completer of `ret`. It sits inside the action given to `CommonUtils#cffuInternalPeek0`, which registers it with `whenComplete`.
- `cffuInternalPeek0` catches every `Throwable` from the action and logs it at ERROR as an escaped cffu-internal exception; the action is fire-and-forget.
  A rejection used to be swallowed there with no completion of `ret`.
  (Before the registrar split, the action was registered by `LLCF#peek0` and `safePeekAction` logged the rejection as an uncaught exception.)

## Behavior after the fix

| Situation | Result of the returned stage |
| --- | --- |
| The executor accepts the hand-over task and runs it on another thread | the timeout result: a `TimeoutException` for `cffuOrTimeout`, the given value for `cffuCompleteOnTimeout` (unchanged) |
| The executor accepts the hand-over task and runs it on the delay thread, e.g. a direct executor or `CallerRunsPolicy` | the timeout result, completed on the delay thread; subsequent non-async actions of the returned stage also run there |
| The executor rejects the hand-over task | completed exceptionally with the rejection; for `cffuOrTimeout`, the timeout exception is suppressed on it |
| The executor accepts the task and silently never runs it | the returned stage can stay incomplete; not detectable without a watchdog, and not handled |

The returned stage completes exactly once even if an executor both submits the task and throws:
every path goes through `CompletableFuture#complete` / `#completeExceptionally`, an atomic CAS.

The normal hand-over path preserves the delay-thread isolation guarantee only when the executor actually runs the accepted task on another thread. Accepting a task is not the same as off-thread execution: a direct executor or `CallerRunsPolicy` may still run the hand-over on the delay thread, and subsequent non-async actions of the returned stage then also run there.
The rejection path deliberately breaks this guarantee to preserve liveness. With only the rejecting executor available, the choices are:

- Leave the returned stage incomplete: preserve delay-thread isolation, but lose liveness because callers can wait forever.
- Complete the returned stage in the delay thread: preserve liveness, but break delay-thread isolation because subsequent non-async actions that handle the exceptional completion also run there.

The implementation chooses liveness over delay-thread isolation on the rejection path. Actions attached to the hand-over stage now observe a failed stage instead of waiting forever.
The result carried by that completion is a separate choice. See [Why the result is the rejection](#why-the-result-is-the-rejection).

The failed stage is the one returned by `switchExecutorIfTriggersInCfDelayerThread`. `cffuOrTimeout`, `cffuCompleteOnTimeout`, and the fluent `orTimeout` / `completeOnTimeout` return that stage, so the caller observes the rejection.

`mostSuccess*Of` does not return that stage. It calls `cffuCompleteOnTimeout` and then `handle`. The `handle` discards the rejection and reads the inputs with `getSuccessNow`, the same read the accepting path performs, so the caller receives the same list or tuple and does not observe the rejection. `completeOnTimeout` has already completed its own future before the hand-over is attempted, so that read does not depend on the hand-over succeeding. The `handle` runs in the delay thread and completes the caller-visible stage there, so subsequent non-async actions of that stage also run in the delay thread. If the hand-over stage were left incomplete, the `handle` would not run, and the caller-visible stage would stay incomplete too.

The rejection is delivered through the hand-over stage and is not logged separately: it is a legal failure of `Executor#execute`, so reporting it as an escaped cffu-internal exception from the fire-and-forget action would mislead. See [Completion responsibility](../design/exception-handling.md#completion-responsibility).

## Why the result is the rejection

Completing the returned stage in the delay thread still leaves a choice of result. `execute` has already thrown, so no other thread is available. Either result breaks delay-thread isolation the same way: subsequent non-async actions of that stage run in the delay thread. Either result leaves the hand-over undone.

- The rejection: `completeCf0(ret, null, e1)`. `cffuOrTimeout`, `cffuCompleteOnTimeout`, and the fluent `orTimeout` / `completeOnTimeout` complete with `RejectedExecutionException`. For `cffuOrTimeout`, the `TimeoutException` is suppressed on it. The caller observes a scheduling failure.
- The timeout result, with no hand-over: `completeCf0(ret, v, ex)`, the completion the hand-over task would have run. `cffuOrTimeout` completes with `TimeoutException`. `cffuCompleteOnTimeout` completes normally with the given value. The caller observes the same timeout result a successful hand-over produces, and the rejection is absent from that result.

The implementation completes with the rejection.

A rejection means the executor cannot accept the task, e.g. a saturated pool, a shut-down executor, or `ConcurrencyLimitExecutor` with all slots held by synchronous runners. The hand-over exists so that the normal timeout continuation stays off `CompletableFuture`'s single delay thread. Completing with the timeout result makes that continuation what the non-async actions observe, so it runs in the delay thread at the moment the executor is already unable to take the task.

Completing with the rejection runs, in the delay thread, the non-async actions that handle this exceptional completion. The normal timeout continuation of the returned stage stays off that thread, and the caller observes the rejection.

If the subsequent action is asynchronous and its executor accepts the task, the action stays off the delay thread for either result. The delay thread performs only the completion. The remaining difference is visibility:

- A shut-down executor. The timeout result lets the chain proceed during shutdown. The rejection fails the chain.
- A pool that rejects with `AbortPolicy`. The timeout result leaves the failed hand-over unreported. The rejection reports it.

The rejection result costs the timeout contract of the methods that return the hand-over stage:

- A `cffuOrTimeout` caller that handles only `TimeoutException` observes this rejection as the primary exception. The `TimeoutException` is attached as a suppressed exception.
- A `cffuCompleteOnTimeout` caller receives `RejectedExecutionException` in place of the given value.

`mostSuccess*Of` stands outside this choice. Its `handle` discards the rejection and returns the timeout list or tuple, and that `handle` runs in the delay thread. Completing the hand-over stage with the timeout result would produce that same list or tuple.

This choice matches [JDK `*Async`](#comparison-with-the-jdk). The rejected task here is the transfer `completeCf0(ret, v, ex)`; the dependents of `ret` then run on the completing thread. The implementation keeps the rejection because of those dependents and the visibility above.

## Paths

The hand-over path is shared, so the executor choice does not change the behavior above. An explicit executor on the static side does not differ.

| Path | Executor handed to |
| --- | --- |
| `CompletableFutureUtils#cffuOrTimeout`, `cffuCompleteOnTimeout` (static) | the `executorWhenTimeout` argument, or `defaultExecutor(cfThis)` when not given |
| `CompletableFutureUtils#mostSuccess*Of`, `CfIterableUtils`, `CfTupleUtils` (static) | `executorWhenTimeout`, or `ASYNC_POOL` when not given; they call `cffuCompleteOnTimeout`, then `handle` (a rejected hand-over is swallowed; see above) |
| `CffuFactory`, `IterableOps`, `TupleOps` `mostSuccess*Of` (fluent) | the factory default executor; same `handle` as the static methods |
| `BaseCffu#orTimeout`, `BaseCffu#completeOnTimeout` (fluent) | the factory default executor (`fac.defaultExecutor`); they call `cffuOrTimeout` / `cffuCompleteOnTimeout` |

`BaseCffu#unsafeOrTimeout` and `#unsafeCompleteOnTimeout` do not hand over; they call the backport methods directly and were never affected.

## Comparison with the JDK

The JDK timeout methods do not hand over:

- `CompletableFuture#orTimeout` completes the same future exceptionally with a `TimeoutException` in the delay thread.
- `CompletableFuture#completeOnTimeout` completes the same future normally with the given value in the delay thread.

Neither method takes an executor, so neither has a hand-over rejection path
nor attaches a `TimeoutException` to a `RejectedExecutionException` as a suppressed exception.
In contrast, `cffuOrTimeout` and `cffuCompleteOnTimeout` return a new future and hand over its completion
when the timeout fires in the delay thread. If that hand-over is rejected, only `cffuOrTimeout` has a timeout exception to attach to the rejection;
`cffuCompleteOnTimeout` has completed its intermediate future normally.

The comparable JDK mechanism is `*Async`: the dependent stage is submitted to the executor, and a rejection completes the dependent stage exceptionally.
Checked in the source of JDK 11, 17, 21 and 25:

- When the source is already complete at registration, `uniApplyNow` wraps `e.execute(...)` in `try { ... } catch (Throwable ex) { d.result = encodeThrowable(ex); }`.
- Otherwise `UniCompletion#claim()` performs `e.execute(this)` inside the `try` block of `UniApply#tryFire`, whose `catch (Throwable ex) { d.completeThrowable(ex); }` completes the dependent stage.
  The completing thread sees no exception.

The fix follows that semantic. JDK 8 was not checked (no source archive locally); the structure is expected to be the same.

## Why the executor is not at fault

`Executor#execute` declares `RejectedExecutionException` as a legal failure: a saturated pool with `AbortPolicy`, a shut-down executor, and `ConcurrencyLimitExecutor` with all slots held by synchronous runners (`ConcurrencyLimitExecutor.java`) can all reject.
So the defect was in cffu, not in the executor: a call that may legally fail was the only completion path of the returned stage, and its failure was routed into a fire-and-forget action (the catch of `cffuInternalPeek0`).

## Tests

[`TimeoutHandoverRejectionTest.kt`](../../cffu-core/src/test/java/io/foldright/cffu2/TimeoutHandoverRejectionTest.kt) covers:

- `cffuOrTimeout` and `cffuCompleteOnTimeout` with a rejecting executor: the returned stage completes with the rejection.
- The fluent `Cffu` timeout methods with a rejecting factory executor.
- The accepting executor: the returned stage still completes with the timeout result, and the executor runs the hand-over once.
- For `cffuOrTimeout`, the rejection carries the timeout exception as a suppressed exception.
- `mostSuccessResultsOf` with a rejecting executor: the returned stage completes normally with the timeout list, and that completion runs in the delay thread.

Every wait is bounded, so a regression fails the tests instead of hanging the build.

## Remaining limitation

An executor that accepts the task and never runs it still leaves the returned stage incomplete.
This cannot be detected without a watchdog, and is left as is.

## Related

- [The timeout executor](../design/api-method-classification.md#the-timeout-executor): why the fluent `mostSuccess*Of` has no executor overload, and why that adds no risk compared with passing an executor explicitly.
- [Executor rejection is a legal failure](../design/exception-handling.md#executor-rejection-is-a-legal-failure): the same rule applies to `LLCF#relayAsync0`.
- [`ConcurrencyLimitExecutorRejectionTest.kt`](../../cffu-core/src/test/java/io/foldright/cffu2/ConcurrencyLimitExecutorRejectionTest.kt): tests the executor's own rejection, not this path.
