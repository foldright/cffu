# Timeout hand-over: rejecting executor

Status: fixed, with a test.
Found by reading the code; not reproduced in cffu before the fix.

## Summary

When a timeout fires in `CompletableFuture`'s delay thread, cffu hands the completion of the returned stage over to an executor.
If that executor rejects the task, the exception is caught and logged at ERROR, and nothing else completes the returned stage.

Before the fix, the returned stage could stay incomplete forever.
Now it is completed exceptionally with the rejection, the way `CompletableFuture` completes an `*Async` dependent whose executor rejects the task.
The timeout exception is attached to the rejection as a suppressed exception.

## Where

- `LLCF#switchExecutorIfTriggersInCfDelayerThread`: when the completion runs in the delay thread, it calls `executor.execute(() -> completeCf0(ret, v, ex))`. Otherwise, it completes `ret` directly.
- That call is the only completer of `ret`. It sits inside the action given to `CommonUtils#cffuInternalPeek0`, which registers it with `whenComplete`.
- `cffuInternalPeek0` catches every `Throwable` from the action and logs it at ERROR as an escaped cffu-internal exception; the action is fire-and-forget.
  A rejection used to be swallowed there with no completion of `ret`.
  (Before the registrar split, the action was registered by `LLCF#peek0` and `safePeekAction` logged the rejection as an uncaught exception.)

## Behavior after the fix

| Situation | Result of the returned stage |
| --- | --- |
| The executor accepts the hand-over task | the timeout result: a `TimeoutException` for `orTimeout`, the given value for `completeOnTimeout` (unchanged) |
| The executor rejects the hand-over task | completed exceptionally with the rejection; the timeout exception is suppressed on it |
| The executor accepts the task and silently never runs it | the returned stage can stay incomplete; not detectable without a watchdog, and not handled |

The returned stage completes exactly once even if an executor both submits the task and throws:
every path goes through `CompletableFuture#complete` / `#completeExceptionally`, an atomic CAS.

When the hand-over is rejected, the subsequent non-async actions still run in the delay thread, because no other thread is available.
They now observe a failed stage instead of waiting forever.

The rejection is delivered through the stage and is not logged separately: it is a legal failure of `Executor#execute`, so reporting it as an escaped cffu-internal exception from the fire-and-forget action would mislead. See [exception-handling.md](exception-handling.md).

## Paths

The path is shared, so the behavior is the same for every executor choice. An explicit executor on the static side does not differ.

| Path | Executor handed to |
| --- | --- |
| `CompletableFutureUtils#cffuOrTimeout`, `cffuCompleteOnTimeout` (static) | the `executorWhenTimeout` argument, or `defaultExecutor(cfThis)` when not given |
| `CompletableFutureUtils#mostSuccess*Of`, `CfIterableUtils`, `CfTupleUtils` (static) | `executorWhenTimeout`, or `ASYNC_POOL` when not given; they call `cffuCompleteOnTimeout` |
| `CffuFactory`, `IterableOps`, `TupleOps` `mostSuccess*Of` (fluent) | the factory default executor |
| `BaseCffu#orTimeout`, `BaseCffu#completeOnTimeout` (fluent) | the factory default executor (`fac.defaultExecutor`); they call `cffuOrTimeout` / `cffuCompleteOnTimeout` |

`BaseCffu#unsafeOrTimeout` and `#unsafeCompleteOnTimeout` do not hand over; they call the backport methods directly and were never affected.

## Comparison with the JDK

`CompletableFuture.orTimeout` does not hand over at all: it completes the same future in the delay thread, so this path does not exist there.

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

`TimeoutHandoverRejectionTest.kt` covers:

- `cffuOrTimeout` and `cffuCompleteOnTimeout` with a rejecting executor: the returned stage completes with the rejection.
- The fluent `Cffu` timeout methods with a rejecting factory executor.
- The accepting executor: the returned stage still completes with the timeout result, and the executor runs the hand-over once.
- The rejection carries the timeout exception as a suppressed exception.

Every wait is bounded, so a regression fails the tests instead of hanging the build.

## Remaining limitation

An executor that accepts the task and never runs it still leaves the returned stage incomplete.
This cannot be detected without a watchdog, and is left as is.

`LLCF#relayAsync0` had the same shape and follows the same rule: a rejected relay completes its promise
exceptionally with the rejection.

## Related

- [api-method-classification.md](api-method-classification.md), section The timeout executor: why the fluent `mostSuccess*Of` has no executor overload, and why that adds no risk compared with passing an executor explicitly.
- `ConcurrencyLimitExecutorRejectionTest.kt`: tests the executor's own rejection, not this path.
