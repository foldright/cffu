# Exception handling: practices and rules

Status: convention.
Worked example: the timeout hand-over rejection fix (2026-12), see [timeout-handover-rejection.md](timeout-handover-rejection.md).

## Principles

1. **Deliver a failure through a stage, not only through a log.** `CffuConfiguration.ExceptionLogFormat` can be `none`, so a log line is never a contract, and a caller that never reads the log must still receive the failure.
2. **A log line must say whose code failed.** One report means "your callback threw"; the other means "cffu has a bug". The reader acts differently on each.
3. **An action that completes a stage completes it on every path**, including inside `catch`.

## Fire-and-forget actions: `peek0` and `peekAsync0`

`LLCF#peek0` and `LLCF#peekAsync0` register an action on a stage and return the input stage unchanged:

- the returned stage keeps the input stage's result, whatever the action does;
- an exception from the action is reported by `safePeekAction`, not delivered through any stage.

`safePeekAction` catches every `Throwable` from the action, attaches the stage's exception as a suppressed exception when the stage failed, reports it, and returns. It never rethrows.

Who supplies the action decides which report an escaped exception produces. There are two peer methods in `LLCF`:

- `peek0` / `peekAsync0` register a caller-supplied action; an exception is reported by `logUncaughtExceptionFromBizAction`.
- `cffuInternalPeek0` registers a cffu-internal action; an exception is reported as a cffu bug by `logUncaughtExceptionFromCffuInternalBug`.

`cffuInternalPeek0` carries the same "do not use in application code" caveat as the other library-internal members of `LLCF`; the report itself is owned by `CffuLogger` (`io.foldright.cffu2.internal`).

## Two reports

| Report | Trigger | Message |
| --- | --- | --- |
| biz-action report | action supplied by the caller (`peek`, `peekAsync`, an `ExceptionHandler`) threw | `Uncaught exception occurred at <where>` |
| cffu-internal-bug report | action supplied by cffu threw | `Unexpected exception escaped a cffu-internal action at <where>; this is a bug in cffu. Please report this issue to the cffu library!` |

Both are logged at ERROR, both attach the stage's exception as a suppressed exception, and neither is rethrown.

- Reading a log: the first says to look at the caller's callback; the second says to file an issue against cffu.
- Reading code: `cffuInternalPeek0` marks an internal action, and the completion-responsibility rule below applies there.

| Call site | The action runs | An escaped exception means |
| --- | --- | --- |
| `CompletableFutureUtils#peek`, `#peekAsync` (via `peek0` / `peekAsync0`) | user code | expected: the user's callback threw. The log is the only report, because the method returns the input stage unchanged |
| `FutureCanceller` (`CFU#orTimeout`, `CFU#completeOnTimeout`), `unreferenced` | library code only | a library bug |
| The timeout hand-over (`LLCF#switchExecutorIfTriggersInCfDelayerThread`), `LLCF#relayAsync0` | library code plus a user-supplied executor | a library bug: both actions handle the executor's rejection themselves |
| `SwallowedExceptionHandleUtils` | library code plus a user-supplied `ExceptionHandler` | a library bug: `safeHandle` catches the handler's exception itself |

So the invariant is: **an exception escaping a library-internal action means that action did not handle a failure it is able to handle.** It is not automatically a bug, but it is always a defect in cffu, either way.

## Completion responsibility

If an internal action is the **only** completer of a stage, every failure path of that action must complete the stage.

- An **expected** failure is one the collaborating API declares, e.g. `RejectedExecutionException` from `Executor#execute`. Handle it inside the action and deliver it through the stage. Do not rethrow it to `safePeekAction`: the action is fire-and-forget, the exception would only be logged as "uncaught", and the log would report a bug for a condition that is not one. Under overload, which is when an executor rejects, it would also produce one ERROR line per event.
- An **unexpected** failure may stay unhandled. It is logged as a cffu bug and the stage stays incomplete; that is a defect to fix, not a behavior to document.

Consequences for a new internal action:

1. If the action completes a stage, complete it on every path before returning, including inside `catch`.
2. Complete the stage, then stop. Once the failure is handled there is nothing left to rethrow. Attach the stage's own exception to the rejection first, so whoever observes the result finds the cause.
3. Every completion path goes through `CompletableFuture#complete` / `#completeExceptionally`, an atomic CAS, so a pathological collaborator that submits and then throws still completes the stage exactly once.

## Catching `Throwable`, not `RuntimeException | Error`

Internal catch-all sites use `catch (Throwable ...)`. Four reasons.

1. **Consistency.** `CompletableFuture` catches `Throwable` wherever it runs user or composed work: `UniApply#tryFire` (`catch (Throwable ex) { d.completeThrowable(ex); }`), `uniApplyNow`, `postFire`. cffu main sources use `catch (Throwable ...)` in ten places. A `RuntimeException | Error` catch would be the only one.
2. **Checked exceptions do reach calls that declare none.** `Executor#execute` declares no checked exception, but a JVM can still see one: `@SneakyThrows`, a Kotlin or Scala function (neither language has checked exceptions), or a wrapper that passes through whatever the base executor throws. cffu is used from non-Java JVM languages, so "the signature declares none" does not mean "cannot be thrown".
3. **A narrow catch routes the failure to the wrong report.** `safePeekAction` catches `Throwable` anyway, so a checked exception that escapes a narrow catch is still caught — but the stage is not completed first, and the log says "caller-supplied code" instead of "cffu". Catching `Throwable` is what makes the completion rule hold.
4. **It is safe.** The catch body is minimal: one CAS completion and one best-effort suppressed attachment, with no rethrow. Nothing is swallowed: a stage carries the outcome, and where a stage is not the channel the exception is rethrown with the context attached. `Error` is no exception to this: completing a stage is a cheap CAS, so the caller receives the `Error` instead of a hang.

A catch around one specific JDK call may use its declared type, e.g. `catch (InterruptedException e)` or `catch (ExecutionException e)`.

## Exception naming

Name an exception from its role, not its type.

| Name | Role | Example |
| --- | --- | --- |
| `ex` | the exception under observation: the stage's result exception | `whenComplete((v, ex) -> ...)`; `catch (Throwable ex)` |
| `e1` | the exception thrown while handling `ex`, when `ex` is already bound | `safePeekAction`: `catch (Throwable e1) { safeAddSuppressedEx(ex, e1); }` |
| `newEx` | the replacement exception in an exception-processing helper | `nonExSwallowedFunction` |
| `e` | a short-scope catch around one JDK call | `catch (InterruptedException e)` |

## Suppressed exceptions

- `safeAddSuppressedEx(suppressed, target)` attaches the **first** argument to the **second**.
- The convention is: the stage's exception is attached to the new exception that is reported or delivered. The new exception is the subject; the stage exception is context. `safePeekAction` calls `safeAddSuppressedEx(ex, e1)`, and the timeout hand-over follows the same direction.
- The target is unwrapped with `unwrapCfException` first, because a suppressed exception attached to a `CompletionException` wrapper can be lost when the wrapper is unwrapped (see the Javadoc of `safeAddSuppressedEx`).
- Attaching twice is safe: `safeAddSuppressedEx` skips an exception already present. This is why an action may attach the context before completing the stage and let `safePeekAction` attach again.

## Executor rejection is a legal failure

`Executor#execute` declares `RejectedExecutionException`: a saturated pool with `AbortPolicy`, a shut-down executor, and `ConcurrencyLimitExecutor` with all slots held by synchronous runners can all reject.

The JDK completes the dependent stage exceptionally when an `*Async` executor rejects the task. This was verified in the source of JDK 11, 17, 21 and 25: `UniCompletion#claim()` performs `e.execute(this)` inside the `try` block of `UniApply#tryFire`, and `uniApplyNow` wraps `e.execute(...)` the same way.

So a rejecting executor is not a broken dependency. An unhandled rejection on the only completion path is a cffu defect, not the executor's fault.

## Known limits

- `ExceptionLogFormat.NONE` silences every report, including the cffu-internal-bug report. This is explicit silence chosen by the application, not a gap: the failure is still delivered through the stage wherever a stage is the channel.
- `peekAsync0` registers the action with `whenCompleteAsync`, whose dependent stage is discarded. If the executor rejects the action, the JDK completes that discarded stage exceptionally and never runs the action; nothing reaches `safePeekAction`. A rejection of an async peek is therefore silent. This is JDK behavior, not a cffu choice; the `peekAsync` Javadoc states it.

## Decisions recorded

Kept so that they are not re-litigated. The date is the month of the decision.

| Decision | Reason |
| --- | --- |
| The timeout hand-over completes the returned stage with the rejection, not with the timeout result. | Matches the JDK's `*Async` semantics, and keeps the failure visible instead of turning it into a timeout result. Neither choice can keep the subsequent action off the delay thread, because no other thread is available at that point. |
| A handled failure is not rethrown to `safePeekAction`. | It is not an uncaught exception. The report would say "bug" about a legal condition, and under overload it adds one ERROR line per timeout. |
| The two reports are distinguished by the registrar used (`peek0` for caller code, `cffuInternalPeek0` for cffu code), not by parsing the `where` label. | A string convention is easy to break silently; the choice is visible at the call site and in code review. The report text is owned by `CffuLogger` (internal). |
| Internal catch-all sites catch `Throwable`. | Consistency with `CompletableFuture`; checked exceptions can reach a call that declares none; it is what makes the completion rule hold; and the catch body is a safe, minimal completion. |
| The stage's exception is attached to the new exception as suppressed, not the reverse. | The new exception is reported or delivered; the stage exception is context for it. |
| The rejecting executor is not treated as a defect. | `Executor#execute` declares `RejectedExecutionException`; rejection is a contract, not a violation. |
| `relayAsync0` completes its promise exceptionally when its executor rejects. | Same rule as the timeout hand-over: the promise is the only completer of the returned stage, and the rejection is a legal failure of `Executor#execute`. |

## Related

- [timeout-handover-rejection.md](timeout-handover-rejection.md)
- [api-method-classification.md](api-method-classification.md), section The timeout executor
- [wording.md](wording.md)
