# Exception handling: practices and rules

Status: convention.
Worked example: the [timeout hand-over rejection fix](../internals/timeout-handover-rejection.md) (2026-12).

## Principles

1. **Deliver a failure through a stage, not only through a log.** `CffuConfiguration.ExceptionLogFormat` can be `none`, so a log line is never a contract, and a caller that never reads the log must still receive the failure.
2. **A log line must say whose code failed.** One report means "your callback threw"; the other means "cffu has a logic deficiency". The reader acts differently on each.
3. **An action that completes a stage completes it on every path**, including inside `catch`.

## Fire-and-forget actions: `peek0` and `peekAsync0`

`LLCF#peek0` and `LLCF#peekAsync0` register an action on a stage and return the input stage unchanged:

- the returned stage keeps the input stage's result, whatever the action does;
- an exception from the action is reported by `safePeekAction`, not delivered through any stage.

`safePeekAction` catches every `Throwable` from the action, attaches the stage's exception as a suppressed exception when the stage failed, logs it at ERROR, and returns. It never rethrows.

Nothing handles the exception after that catch, so the log line is the only report. Rethrowing would not help: the dependent stage returned by `whenComplete` is discarded, and the input stage is already completed (an internal action may even be its completer), so its result is not a channel for the action's failure.

Who supplies the action decides which report an escaped exception produces. Choose the registrar at the call site, not by parsing the `where` label: a string convention is easy to break silently, while the registrar is visible in code review.

- `LLCF#peek0` / `LLCF#peekAsync0` register a caller-supplied action; `safePeekAction` logs an escaped exception as a biz-action report.
- `CommonUtils#cffuInternalPeek0` registers a cffu-internal action; it returns `void` without modifying the stage, has its own catch with the same shape (`Throwable`, suppressed attachment, ERROR log, no rethrow, so the reasoning above applies too) and logs an escaped exception as a cffu-internal report: the exception is either a force majeure error or a logic deficiency in cffu.

`cffuInternalPeek0` lives in `io.foldright.cffu2.internal.CommonUtils`, which is not public API, so it needs no "do not use in application code" caveat of its own. `CffuLogger` (`io.foldright.cffu2.internal`) only writes the log line; it does not own the report text. Each report message is written where it is logged: `safePeekAction` and `SwallowedExceptionHandleUtils#safeHandle` (biz-action report), `cffuInternalPeek0` (cffu-internal report).

## Two reports

| Report | Trigger | Message |
| --- | --- | --- |
| biz-action report | action supplied by the caller threw (`peek`, `peekAsync` via `safePeekAction`; an `ExceptionHandler` via `SwallowedExceptionHandleUtils#safeHandle`) | `Uncaught exception occurred at <where>` |
| cffu-internal report | action supplied by cffu threw (registered by `cffuInternalPeek0`) | `Unexpected exception escaped a cffu-internal action at <where>; this is either a force majeure error (e.g. OOM) or a logic deficiency in cffu. If it is a logic deficiency in cffu, please report this issue to the cffu library!` |

Both are logged at ERROR, both attach the stage's exception as a suppressed exception, and neither is rethrown.

- Reading a log: the first says to look at the caller's callback; the second says to file an issue against cffu.
- Reading code: `cffuInternalPeek0` marks an internal action, and the completion-responsibility rule below applies there.

| Call site | The action runs | An escaped exception means |
| --- | --- | --- |
| `CompletableFutureUtils#peek`, `#peekAsync` (via `peek0` / `peekAsync0`) | user code | expected: the user's callback threw. The log is the only report, because the method returns the input stage unchanged |
| `FutureCanceller` (`CFU#orTimeout`, `CFU#completeOnTimeout`), `unreferenced` | library code only | a logic deficiency in cffu |
| `LLCF#relayAsync0` | library code plus a user-supplied executor | a logic deficiency in cffu: the action handles the executor's rejection itself |
| `SwallowedExceptionHandleUtils` | library code plus a user-supplied `ExceptionHandler` | a logic deficiency in cffu: `safeHandle` catches the handler's exception itself |

So the invariant is: **an exception escaping a library-internal action means that action did not handle a failure it is able to handle.** It may be a force majeure error (e.g. OOM) rather than a logic deficiency in cffu, so the cffu-internal report names both causes.

## Completion responsibility

If an internal action is the **only** completer of a stage, every failure path of that action must complete the stage.

- An **expected** failure is one the collaborating API declares, e.g. `RejectedExecutionException` from `Executor#execute`. Handle it inside the action and deliver it through the stage. Do not rethrow it to `cffuInternalPeek0`: the action is fire-and-forget, the exception would only be logged as an escaped cffu-internal exception, and the log would report a logic deficiency in cffu for a condition that is not one. Under overload it would also produce one ERROR line per event.
- An **unexpected** failure may stay unhandled. It is logged as a cffu-internal report and the stage stays incomplete; that is a defect to fix, not a behavior to document.

Consequences for a new internal action:

1. If the action completes a stage, complete it on every path before returning, including inside `catch`.
2. Attach the stage's own exception to the new failure first (see [Suppressed exceptions](#suppressed-exceptions)). Complete the stage, then stop. Once the failure is handled there is nothing left to rethrow.
3. Every completion path goes through `CompletableFuture#complete` / `#completeExceptionally`, an atomic CAS, so a pathological collaborator that submits and then throws still completes the stage exactly once.

## Catching `Throwable`, not `RuntimeException | Error`

Internal catch-all sites use `catch (Throwable ...)`. Four reasons.

1. **Consistency.** `CompletableFuture` catches `Throwable` wherever it runs user or composed work: `UniApply#tryFire` (`catch (Throwable ex) { d.completeThrowable(ex); }`), `uniApplyNow`, `postFire`. cffu main sources use `catch (Throwable ...)` in thirteen places. A `RuntimeException | Error` catch would be the only one.
2. **Checked exceptions do reach calls that declare none.** `Executor#execute` declares no checked exception, but a JVM can still see one: `@SneakyThrows`, a Kotlin or Scala function (neither language has checked exceptions), or a wrapper that passes through whatever the base executor throws. cffu is used from non-Java JVM languages, so "the signature declares none" does not mean "cannot be thrown".
3. **A narrow catch leaves the stage incomplete.** `cffuInternalPeek0` catches `Throwable` anyway, so a checked exception that escapes a narrow catch is still caught and logged as a cffu-internal report — but the stage is not completed first. Catching `Throwable` is what makes the completion rule hold.
4. **It is safe.** The catch body is minimal: one CAS completion and one best-effort suppressed attachment, with no rethrow. Nothing is swallowed: a stage carries the outcome, and where a stage is not the channel the exception is rethrown with the context attached. `Error` is no exception to this: completing a stage is a cheap CAS, so the caller receives the `Error` instead of a hang.

A catch around one specific JDK call may use its declared type, e.g. `catch (InterruptedException e)` or `catch (ExecutionException e)`.

## Exception naming

Name an exception from its role, not its type.

| Name | Role | Example |
| --- | --- | --- |
| `ex` | the exception under observation: the stage's result exception | `whenComplete((v, ex) -> ...)`; `catch (Throwable ex)` |
| `e1` | the exception thrown while handling `ex`, when `ex` is already bound | `safePeekAction` and `cffuInternalPeek0`: `catch (Throwable e1) { safeAddSuppressedEx(ex, e1); }` |
| `newEx` | the replacement exception in an exception-processing helper | `nonExSwallowedFunction` |
| `e` | a short-scope catch around one JDK call | `catch (InterruptedException e)` |

## Suppressed exceptions

- `safeAddSuppressedEx(suppressed, target)` attaches the **first** argument to the **second**.
- The convention is: the stage's exception is attached to the new exception that is reported or delivered. The new exception is the subject; the stage exception is context. `safePeekAction` and `cffuInternalPeek0` call `safeAddSuppressedEx(ex, e1)`.
- The target is unwrapped with `unwrapCfException` first, because a suppressed exception attached to a `CompletionException` wrapper can be lost when the wrapper is unwrapped (see the Javadoc of `safeAddSuppressedEx`).
- Attaching twice is safe: `safeAddSuppressedEx` skips an exception already present. This is why an action may attach the context before completing the stage and let `safePeekAction` or `cffuInternalPeek0` attach again.

## Executor rejection is a legal failure

`Executor#execute` declares `RejectedExecutionException`. An unhandled rejection on the only completion path is a cffu defect, not the executor's fault.

The JDK completes the dependent stage exceptionally when an `*Async` executor rejects the task
(see the [JDK source comparison](../internals/timeout-handover-rejection.md#comparison-with-the-jdk)).
Likewise, `LLCF#relayAsync0` completes its promise exceptionally with the rejection: that promise is the only completer of the returned stage.

## Known limits

- `ExceptionLogFormat.NONE` silences every report, including the cffu-internal report. This is explicit silence chosen by the application, not a gap: the failure is still delivered through the stage wherever a stage is the channel.
- `peekAsync0` registers the action with `whenCompleteAsync`, whose dependent stage is discarded. If the executor rejects the action, the JDK completes that discarded stage exceptionally and never runs the action; nothing reaches `safePeekAction`. A rejection of an async peek is therefore silent. This is JDK behavior, not a cffu choice; the `peekAsync` Javadoc states it.

## Related

- [wording.md](../conventions/wording.md)
