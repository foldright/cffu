# Timeout hand-over: rejecting executor

Status: known behavior, not fixed, not yet investigated further.
Found by reading the code. Not reproduced in cffu, and no test covers this path.

## Summary

When a timeout fires in `CompletableFuture`'s delay thread, cffu hands the completion of the returned stage over to an executor.
If that executor rejects the task, the exception is caught and logged at ERROR, and nothing completes the returned stage.
The returned stage can stay incomplete forever.

## Where

- `LLCF#switchExecutorIfTriggersInCfDelayerThread`: when the completion runs in the delay thread, it calls `executor.execute(() -> completeCf0(ret, v, ex))`. Otherwise it completes `ret` directly.
- That call sits inside the action given to `LLCF#peek0`, which registers it with `whenComplete` through `safePeekAction`.
- `safePeekAction` catches every `Throwable` from the action and logs it with `logUncaughtException(ERROR, ...)`. No code path completes `ret` afterwards.

## Paths

| Path | Executor handed to | Checked |
| --- | --- | --- |
| `CompletableFutureUtils#cffuOrTimeout`, `cffuCompleteOnTimeout` (static) | the `executorWhenTimeout` argument, or `defaultExecutor(cfThis)` when not given | read in code |
| `CompletableFutureUtils#mostSuccess*Of`, `CfIterableUtils`, `CfTupleUtils` (static) | `executorWhenTimeout`, or `ASYNC_POOL` when not given | read in code: they call `cffuCompleteOnTimeout` |
| `CffuFactory`, `IterableOps`, `TupleOps` `mostSuccess*Of` (fluent) | the factory default executor | read in code |
| `BaseCffu#orTimeout`, `BaseCffu#completeOnTimeout` (fluent) | the factory default executor (`fac.defaultExecutor`) | read in code: they call `cffuOrTimeout` / `cffuCompleteOnTimeout` |

The path is shared, so the behavior is the same for every executor choice. An explicit executor on the static side does not avoid it.

## Comparison with the JDK

A small experiment on one JDK: a stage built with `thenApplyAsync(fn, executor)`, where `executor.execute` always throws `RejectedExecutionException`, and the source completed from another thread.

- The completing thread saw no exception.
- The dependent stage was already completed exceptionally.

So a rejection on the JDK's own `*Async` path does not leave the dependent stage hanging. The JDK version used was not recorded. Other JDKs were not tried.

## Impact

- Callers that wait without a timeout of their own, or chain on the returned stage, can hang.
- The only trace is one ERROR log line from the delay thread.
- The exception is also not added to any stage.

## Open questions

- When does a rejection happen in practice? Bounded pools and `ConcurrencyLimitExecutor` (it throws `RejectedExecutionException` when all slots are held by synchronous runners) can reject. Whether it is likely during a timeout is not known. One guess, not verified: timeouts often occur under overload, which is when a bounded pool is most likely to reject.
- Which fix is acceptable? One candidate is to complete `ret` exceptionally when `execute` throws. It changes concurrency behavior: which thread completes `ret`, the ordering with the logged error, and what happens when the executor rejects only part of the time. It needs the thread-safety analysis that `AGENTS.md` requires, and tests.

## Not done

- Reproduction inside cffu.
- A test for the rejection path.
- Any fix.

## Related

- [api-method-classification.md](api-method-classification.md), section The timeout executor: why the fluent `mostSuccess*Of` has no executor overload, and why that adds no risk compared with passing an executor explicitly.
- `ConcurrencyLimitExecutorRejectionTest.kt`: tests the executor's own rejection, not this path.
