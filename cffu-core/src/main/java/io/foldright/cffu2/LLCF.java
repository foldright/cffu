package io.foldright.cffu2;

import edu.umd.cs.findbugs.annotations.Nullable;
import io.foldright.cffu2.internal.CffuLogger;
import io.foldright.cffu2.internal.CommonUtils;
import org.jetbrains.annotations.Contract;

import java.util.ArrayList;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

import static io.foldright.cffu2.CompletableFutureUtils.newIncompleteFuture;
import static io.foldright.cffu2.CompletableFutureUtils.unwrapCfException;
import static io.foldright.cffu2.internal.CommonUtils.containsInArray;
import static io.foldright.cffu2.internal.CommonUtils.mapArray;
import static java.lang.Thread.currentThread;
import static java.util.Objects.requireNonNull;
import static java.util.concurrent.CompletableFuture.completedFuture;


/**
 * Low Level CompletableFuture utility methods for manipulating CompletableFuture. This class is for library writers,
 * the methods intended for end users are in the {@link CompletableFutureUtils} class.
 * <p>
 * Do not use this class unless you understand the underlying logic of CompletableFuture and need to manipulate
 * it directly. Because the methods are Low Level, use below the method name convention intentionally:
 * <ul>
 * <li>methods with {@code f_} prefix mean not type-safe, e.g.
 *    <ul>
 *    <li>return type CompletableFuture that may be a minimal stage
 *    <li>forcefully cast to {@code CompletableFuture<T>} from any {@code CompletableFuture<?>}
 *    </ul>
 * <li>methods with {@code 0} suffix mean no parameter validation, e.g.
 *    <ul><li>no null check</li></ul>
 * </ul>
 *
 * @author Jerry Lee (oldratlee at gmail dot com)
 * @see CompletableFutureUtils
 */
public final class LLCF {
    ////////////////////////////////////////////////////////////////////////////////
    // region# Internal Fields (the Java version checks for compatibility)
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * a naive black hole to prevent code elimination; For more information, see <a href=
     * "https://github.com/openjdk/jmh/blob/1.37/jmh-core/src/main/java/org/openjdk/jmh/infra/Blackhole.java">JMH black hole</a>
     */
    private static volatile int BLACK_HOLE = 0xCFF0;

    // CAUTION: The initialization order of static fields matters. Do not place static fields
    // before their dependencies, as this will result in using uninitialized dependency values.
    //
    // Dependencies:
    // - IS_JAVA*_PLUS depends on BLACK_HOLE
    // - MIN_STAGE_CLASS depends on IS_JAVA9_PLUS

    // `CompletableFuture.completedStage` have been the new method since java 9
    static final boolean IS_JAVA9_PLUS = methodExists(() -> CompletableFuture.completedStage(null));
    // `CompletableFuture.exceptionallyCompose` have been the new method since java 12
    static final boolean IS_JAVA12_PLUS = methodExists(() ->
            completedFuture(null).exceptionallyCompose(ex -> null));
    // `CompletableFuture.resultNow` have been the new method since java 19
    static final boolean IS_JAVA19_PLUS = methodExists(() -> completedFuture(null).resultNow());
    // `List.reversed` have been the new method since java 21
    static final boolean IS_JAVA21_PLUS = methodExists(() -> new ArrayList<>().reversed());

    private static boolean methodExists(Supplier<?> methodCallCheck) {
        try {
            int i = BLACK_HOLE; // volatile read
            BLACK_HOLE = Objects.hashCode(methodCallCheck.get()) ^ i;
            return true;
        } catch (NoSuchMethodError e) {
            return false;
        }
    }

    private static final @Nullable Class<?> MIN_STAGE_CLASS = IS_JAVA9_PLUS
            ? CompletableFuture.completedStage(null).getClass()
            : null;

    private static final CffuLogger logger = CffuLogger.getLogger(LLCF.class);

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# Low Level conversion and test methods for CompletableFuture
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Forcefully casts CompletableFuture with the value type, IGNORE the compile-time type check.
     *
     * @param <T> the type of the returned future's result
     */
    @Contract(pure = true)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <T> CompletableFuture<T> f_cast(CompletableFuture<?> cf) {
        return (CompletableFuture) cf;
    }

    /**
     * Forcefully converts CompletionStage to CompletableFuture, reuse cf instances as many as possible.
     * <p>
     * <strong>CAUTION:</strong> This method is NOT type safe! Because the CF instance is reused, the returned cf
     * may be a minimal stage, and then it must not be written or explicitly read
     * (e.g. {@link CompletableFuture#complete}, {@code get}, {@code join}).
     * Otherwise, those calls may throw UnsupportedOperationException.
     *
     * @param <T> the result type of the given stage
     */
    @Contract(pure = true)
    @SuppressWarnings("unchecked")
    public static <T> CompletableFuture<T> f_toCf0(CompletionStage<? extends T> stage) {
        if (stage instanceof CompletableFuture) return (CompletableFuture<T>) stage;
        else if (stage instanceof BaseCffu) return ((BaseCffu<T, ?>) stage).cf;
        else return (CompletableFuture<T>) stage.toCompletableFuture();
    }

    /**
     * Forcefully converts CompletionStage array to CompletableFuture array, reuse cf instances as many as possible.
     * This method is NOT type safe! For more information, see method {@link #f_toCf0(CompletionStage)}.
     *
     * @param <T> the result type of the given stages
     */
    @Contract(pure = true)
    public static <T> CompletableFuture<T>[] f_toCfArray0(CompletionStage<? extends T>[] stages) {
        return mapArray(stages, CommonUtils::newCfArray, LLCF::f_toCf0);
    }

    /**
     * Converts CompletionStage to a CompletableFuture copy.
     * <p>
     * <strong>CAUTION:</strong> This method is NOT type safe! When the input is a minimal stage, it is returned
     * as-is (a copy of a minimal stage is still a minimal stage), so the returned cf may be a minimal stage,
     * and then it must not be written or explicitly read (e.g. {@link CompletableFuture#complete},
     * {@code get}, {@code join}). Otherwise, those calls may throw UnsupportedOperationException.
     *
     * @param <T> the result type of the given stage
     */
    @Contract(pure = true)
    public static <T> CompletableFuture<T> f_toCfCopy0(CompletionStage<? extends T> stage) {
        final CompletableFuture<T> f = f_toCf0(stage);
        // because minimal stage is not writable, defensive copy is unneeded, directly return minimal stage instance.
        return isMinStageCf0(f) ? f : copy0(f);
    }

    /**
     * Converts CompletionStage array to a CompletableFuture copy array. This method is NOT type safe!
     * For more information, see method {@link #f_toCfCopy0(CompletionStage)}.
     *
     * @param <T> the result type of the given stages
     */
    @Contract(pure = true)
    public static <T> CompletableFuture<T>[] f_toCfCopyArray0(CompletionStage<? extends T>[] stages) {
        return mapArray(stages, CommonUtils::newCfArray, LLCF::f_toCfCopy0);
    }

    /**
     * Converts CompletionStage to non-minimal stage CompletableFuture, reuse cf instances as many as possible.
     * <p>
     * <strong>CAUTION:</strong> because reused the CF instance, if the caller need defensive copy
     * instead of writing it directly, use method {@link #toNonMinCfCopy0(CompletionStage)}).
     *
     * @param <T> the result type of the given stage
     */
    @Contract(pure = true)
    public static <T> CompletableFuture<T> toNonMinCf0(CompletionStage<? extends T> stage) {
        final CompletableFuture<T> f = f_toCf0(stage);
        return isMinStageCf0(f) ? f.toCompletableFuture() : f;
    }

    /**
     * Converts CompletionStage array to a non-minimal stage CompletableFuture array,
     * reuse cf instances as many as possible. For more information, see method {@link #toNonMinCf0(CompletionStage)}.
     *
     * @param <T> the result type of the given stages
     */
    @Contract(pure = true)
    public static <T> CompletableFuture<T>[] toNonMinCfArray0(CompletionStage<? extends T>[] stages) {
        return mapArray(stages, CommonUtils::newCfArray, LLCF::toNonMinCf0);
    }

    /**
     * Converts CompletionStage to a non-minimal stage CompletableFuture copy. This method is type safe.
     * <p>
     * Implementation Note: The returned instances of calling {@code copy} methods
     * ({@link CompletableFuture#copy}) on minimal stage instances is still minimal stage
     * (e.g. {@code minimalCompletionStage().copy()}, {@code completedStage().copy()}).
     *
     * @param <T> the result type of the given stage
     */
    @Contract(pure = true)
    public static <T> CompletableFuture<T> toNonMinCfCopy0(CompletionStage<? extends T> stage) {
        final CompletableFuture<T> f = f_toCf0(stage);
        return isMinStageCf0(f) ? f.toCompletableFuture() : copy0(f);
    }

    /**
     * Converts CompletionStage array to a non-minimal stage CompletableFuture copy array. This method is type safe.
     * For more information, see method {@link #toNonMinCfCopy0(CompletionStage)}.
     *
     * @param <T> the result type of the given stages
     */
    @Contract(pure = true)
    public static <T> CompletableFuture<T>[] toNonMinCfCopyArray0(CompletionStage<? extends T>[] stages) {
        return mapArray(stages, CommonUtils::newCfArray, LLCF::toNonMinCfCopy0);
    }

    /**
     * Checks if the given {@code CompletableFuture} instance is a minimal stage.
     * <p>
     * Implementation Note: While minimal stage is implemented as a private subclass of CompletableFuture,
     * the CompletableFuture API consistently uses CompletionStage type for minimal stage instances
     * and reserves CompletableFuture type for non-minimal stage instances only.
     * <p>
     * This contract for minimal stage type MUST be followed for end users APIs.
     */
    @Contract(pure = true)
    public static boolean isMinStageCf0(CompletableFuture<?> cf) {
        return cf.getClass().equals(MIN_STAGE_CLASS);
    }

    /**
     * Forcefully casts a CompletionStage to a subclass, enabling a "self-type" cast. To maintain generic type safety,
     * the generic type argument of the input stage and the return value must be identical. For more on the "self-type",
     * see "Item 2: Consider a builder when faced with many constructor parameters" in "Effective Java, Third Edition".
     * <p>
     * Example codes:
     * <pre>{@code  CompletionStage<? extends T> input1 = ...;
     * CompletableFuture<? extends T> output1 = f_selfTypeDownCast(input1);
     *
     * CompletionStage<?> input2 = ...;
     * Cffu<?> output2 = f_selfTypeDownCast(input2);}</pre>
     *
     * @param <F> the type of the returned stage
     */
    @Contract(pure = true)
    @SuppressWarnings("unchecked")
    public static <F extends CompletionStage<?>> F f_selfTypeDownCast(CompletionStage<?> stage) {
        return (F) stage;
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# Low level operations of CompletableFuture
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Peeks the result by executing the given action when the given stage completes.
     * This method is guaranteed to return the given stage without modifying it;
     * The uncaught exceptions thrown by the action are reported.
     * <p>
     * <strong>CAUTION:</strong> Since this method returns the input stage directly, the execution order between
     * the given action and other actions added to the input stage cannot be guaranteed. The action must be treated
     * as "fire and forget" - do not make any assumptions about timing or execution sequence.
     *
     * @param <T> the result type of the given stage
     * @param <F> the type of the given stage
     * @see CompletableFutureUtils#peek(CompletionStage, BiConsumer)
     * @see <a href="https://peps.python.org/pep-0020/">Errors should never pass silently. Unless explicitly silenced.</a>
     */
    @Contract("_, _, _ -> param1")
    public static <T, F extends CompletionStage<? extends T>>
    F peek0(F cfThis, BiConsumer<? super T, ? super Throwable> action, String where) {
        cfThis.whenComplete(safePeekAction(action, where));
        return cfThis;
    }

    /**
     * Peeks the result by executing the given action using the supplied executor when the given stage completes.
     * This method is guaranteed to return the given stage without modifying it;
     * The uncaught exceptions thrown by the action are reported.
     * <p>
     * <strong>CAUTION:</strong> Since this method returns the input stage directly, the execution order between
     * the given action and other actions added to the input stage cannot be guaranteed. The action must be treated
     * as "fire and forget" - do not make any assumptions about timing or execution sequence.
     *
     * @param <T> the result type of the given stage
     * @param <F> the type of the given stage
     * @see CompletableFutureUtils#peekAsync(CompletionStage, BiConsumer, Executor)
     * @see <a href="https://peps.python.org/pep-0020/">Errors should never pass silently. Unless explicitly silenced.</a>
     */
    @Contract("_, _, _, _ -> param1")
    public static <T, F extends CompletionStage<? extends T>>
    F peekAsync0(F cfThis, BiConsumer<? super T, ? super Throwable> action, String where, Executor executor) {
        cfThis.whenCompleteAsync(safePeekAction(action, where), executor);
        return cfThis;
    }

    private static <T> BiConsumer<T, Throwable> safePeekAction(BiConsumer<? super T, ? super Throwable> action, String where) {
        return (v, ex) -> {
            try {
                action.accept(v, ex);
            } catch (Throwable e1) {
                safeAddSuppressedEx(ex, e1);
                logger.logUncaughtExceptionFromBizAction(where, e1);
            }
        };
    }

    /**
     * Peeks the result of a cffu-internal action when the given stage completes.
     * This method is guaranteed to return the given stage without modifying it.
     * <p>
     * An exception escaping a cffu-internal action is unexpected: the action must handle every failure it is able to
     * handle (e.g. a {@code RejectedExecutionException} from an executor). Such an exception is reported as a cffu bug,
     * not as caller code that failed.
     * <p>
     * Do not use this method in application code; use {@link CompletableFutureUtils#peek peek} for an action supplied
     * by the caller.
     *
     * @param <T> the result type of the given stage
     * @param <F> the type of the given stage
     * @see #peek0(CompletionStage, BiConsumer, String)
     */
    @Contract("_, _, _ -> param1")
    public static <T, F extends CompletionStage<? extends T>>
    F cffuInternalPeek0(F cfThis, BiConsumer<? super T, ? super Throwable> action, String where) {
        cfThis.whenComplete((v, ex) -> {
            try {
                action.accept(v, ex);
            } catch (Throwable e1) {
                safeAddSuppressedEx(ex, e1);
                logger.logUncaughtExceptionFromCffuInternalBug(where, e1);
            }
        });
        return cfThis;
    }

    /**
     * Completes the given CompletableFuture with the exception (if non-null), otherwise, with the value.
     * Do not use this method in application code; use {@link CompletableFuture#complete(Object)}
     * or {@link CompletableFuture#completeExceptionally(Throwable)} instead.
     *
     * @param <T> the type of the value
     */
    public static <T> boolean completeCf0(CompletableFuture<? super T> cf, @Nullable T value, @Nullable Throwable ex) {
        if (ex == null) return cf.complete(value);
        else return cf.completeExceptionally(ex);
    }

    /**
     * Equivalent method of {@link CompletableFuture#copy()} with {Java 8} backwards compatibility.
     * <p>
     * Implementation Note: The returned instances of calling {@code copy}/{@code thenApply} methods
     * ({@link CompletableFuture#copy}) on minimal stage instances is still minimal stage
     * (e.g. {@code minimalCompletionStage().copy()}, {@code completedStage().thenApply(...)}).
     *
     * @param <T> the result type of the given CompletableFuture
     * @see CompletableFutureUtils#copy(CompletableFuture)
     */
    @Contract(pure = true)
    public static <T> CompletableFuture<T> copy0(CompletableFuture<T> cf) {
        return IS_JAVA9_PLUS ? cf.copy() : cf.thenApply(x -> x);
    }

    /**
     * Safely relax type argument restriction of input CompletionStage
     * when using {@link CompletionStage#exceptionally(Function)}.
     * <p>
     * Example code:
     * <pre>{@code  CompletionStage<? extend T> stage = ...;
     * Function<Throwable, ? extends T> fn = ...;
     *
     * CompletionStage<T> s1 = stage.exceptionally(fn);            // compile ERROR
     * CompletionStage<T> s2 = covariantExceptionally0(stage, fn); // compile success}</pre>
     *
     * @param <T> the result type of the given stage
     */
    @SuppressWarnings("unchecked")
    public static <T> CompletionStage<T> covariantExceptionally0(
            CompletionStage<? extends T> stage, Function<Throwable, ? extends T> fn) {
        return ((CompletionStage<T>) stage).exceptionally(fn);
    }

    /**
     * Provides the "relay async" way to arrange execution of a new stage's computations that guarantees the execution
     * of the new stage's computations not in the caller thread and minimizes thread switching.
     * <blockquote>
     * In {@link CompletionStage} (including {@link CompletableFuture}),
     * execution of a new stage's computations may be arranged in any of three ways:
     * <ul>
     * <li>"default execution",
     * <li>default "asynchronous execution" (using methods with suffix async
     * that employ the stage's default asynchronous execution facility),
     * <li>or custom "asynchronous execution" (via a supplied Executor).
     * </ul>
     * <cite>— the Javadoc of {@link CompletionStage}</cite>
     * </blockquote>
     * <p>
     * This {@code relayAsync0} method introduces the fourth way "relay async"
     * to arrange execution of a new stage's computations:
     * <ul>
     * <li>If input cf is COMPLETED when computations execute, use "asynchronous execution" way (via supplied Executor);
     * Guarantee that a new stage's computations won't block the sequential codes of caller.
     * <li>Otherwise, use the "default execution" way; Save one thread switching.
     * </ul>
     * <p>
     * <strong>CAUTION:</strong> Because one more thread switching generally won't lead to performance problems and using
     * "asynchronous execution" (methods with suffix <em>async</em>) is simpler, make wise use of "relay async" way when necessary.
     * <p>
     * More info about the "relay async" way (including more description and example codes) see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/study/relayasync/RelayAsyncDescriptionAndExample.java"
     * >{@code RelayAsyncDescriptionAndExample.java}</a>
     * <p>
     * If {@code executor} rejects the completion task, the promise is completed exceptionally with the rejection,
     * so the stage returned by {@code relayComputations} does not stay incomplete.
     *
     * @param cfThis            the input stage (including CompletableFuture)
     * @param relayComputations the computations to be arranged after the input stage
     * @param executor          the executor used for asynchronous execution
     * @param <T>               the result type of the given stage
     * @param <F>               the function's return type
     * @return the return value of function {@code relayComputations}
     */
    public static <T, F extends CompletionStage<?>> F relayAsync0(
            CompletionStage<? extends T> cfThis,
            Function<? super CompletableFuture<T>, F> relayComputations, Executor executor) {
        final CompletableFuture<T> promise = new CompletableFuture<>();
        final F ret = relayComputations.apply(promise);

        final Thread callerThread = currentThread();
        final boolean[] returnedFromPeek0 = {false};

        cffuInternalPeek0(cfThis, (v, ex) -> {
            if (currentThread().equals(callerThread) && !returnedFromPeek0[0]) {
                // If the action is running in the caller thread(same single thread) and `peek0` invocation does not
                // return to caller (flag returnedFromPeek0 is false), the action is being executed synchronously.
                // To prevent blocking the caller's sequential code, use the supplied executor to complete the promise.
                try {
                    executor.execute(() -> completeCf0(promise, v, ex));
                } catch (Throwable e1) {
                    // The executor rejected the task. The promise is the only completer of the returned stage,
                    // so complete it exceptionally with the rejection instead of leaving the stage incomplete;
                    // this follows the same rule as the timeout hand-over, see docs/exception-handling.md.
                    safeAddSuppressedEx(ex, e1);
                    completeCf0(promise, null, e1);
                }
            } else {
                // Otherwise, complete the promise directly, avoiding one thread switching.
                completeCf0(promise, v, ex);
            }
        }, "relayAsync0");

        returnedFromPeek0[0] = true;
        return ret;
    }

    /**
     * Returns a new CompletableFuture which guarantees that
     * the execution of subsequent stage's computations not in the cf delayer thread.
     *
     * @param executor used to trigger subsequent stage's computations
     *                 if input CompletableFuture is triggered in cf delayer thread
     * @param <F>      the type of the given stage
     */
    // `pure` is correct: the returned stage is a new stage, so completing it is not a user-visible side effect;
    // the method has a visible effect only when the caller uses the returned stage.
    @Contract(pure = true)
    public static <F extends CompletableFuture<?>> F switchExecutorIfTriggersInCfDelayerThread(F cf, Executor executor) {
        CompletableFuture<Object> ret = newIncompleteFuture(cf);

        cffuInternalPeek0(cf, (v, ex) -> {
            if (!Delayer.atCfDelayerThread()) {
                completeCf0(ret, v, ex);
            } else {
                try {
                    executor.execute(() -> completeCf0(ret, v, ex));
                } catch (Throwable e1) {
                    // The hand-over executor rejected the task (e.g. a saturated or shut-down pool,
                    // or ConcurrencyLimitExecutor with all slots held by synchronous runners).
                    // Executor#execute declares RejectedExecutionException as a legal failure, and this
                    // action is the only completer of ret, so handle it here: complete ret exceptionally
                    // with the rejection, the way CompletableFuture completes an *Async dependent whose
                    // executor rejects the task.
                    // Do not rethrow to safePeekAction: the failure is handled and delivered through ret,
                    // so reporting it as an uncaught exception would mislead (see docs/exception-handling.md).
                    // A pathological executor that submits and then throws races with the submitted task;
                    // both paths go through CompletableFuture#complete/#completeExceptionally (an atomic
                    // CAS), so ret still completes exactly once.
                    // Attach the stage exception to the rejection, as safePeekAction does for an action
                    // that fails unexpectedly.
                    safeAddSuppressedEx(ex, e1);
                    completeCf0(ret, null, e1);
                }
            }
        }, "switchExecutorIfTriggersInCfDelayerThread");

        return f_selfTypeDownCast(ret);
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# CF exception utility methods
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Adds a suppressed exception to a target exception, first unwrapping the target exception
     * if it is a CompletionException or ExecutionException.
     * <p>
     * Unwrapping the target exception is necessary to ensure suppressed exceptions are properly preserved.
     * Because CompletableFuture internally wraps exceptions in CompletionException / ExecutionException, which can
     * later be unwrapped and discarded during CompletableFuture processing (e.g. {@link CompletableFuture#exceptionNow}),
     * any suppressed exceptions attached to the wrapper are potentially lost.
     *
     * @param suppressed the exception to be added as a suppressed exception. If null, no action is taken
     * @param target     the target exception to add the suppressed exception to
     * @see CompletableFutureUtils#unwrapCfException(Throwable)
     */
    public static void safeAddSuppressedEx(@Nullable Throwable suppressed, Throwable target) {
        if (suppressed == null) return;
        target = unwrapCfException(target);
        if (suppressed != target && !containsInArray(target.getSuppressed(), suppressed))
            target.addSuppressed(suppressed);
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# CF executor
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Null-checks user executor argument and translates uses of commonPool to ASYNC_POOL in case parallelism disabled.
     */
    @Contract(pure = true)
    @SuppressWarnings("resource")
    public static Executor screenExecutor(Executor e) {
        // Implementation note: CompletableFuture API methods already call this method internally; Only underlying
        // methods that directly use an executor need to call this method (e.g. CFU#hopExecutorIfAtCfDelayerThread)
        //
        // the below code is copied from CompletableFuture#screenExecutor with small adaptions
        if (!USE_COMMON_POOL && e == ForkJoinPool.commonPool()) return ASYNC_POOL;
        return requireNonNull(e, "executor is null");
    }

    /**
     * code is copied from CompletableFuture#USE_COMMON_POOL
     */
    private static final boolean USE_COMMON_POOL = ForkJoinPool.getCommonPoolParallelism() > 1;

    /**
     * Default executor of CompletableFuture(<strong>NOT</strong> including the customized subclasses of
     * CompletableFuture). Before Java 25: {@link ForkJoinPool#commonPool()} when its parallelism is greater than 1,
     * otherwise, an executor using one thread per async task. Since Java 25: always {@link ForkJoinPool#commonPool()}
     * ({@code ForkJoinPool.asyncCommonPool()} raises parallelism from 0 to 2); there is no per-task thread fallback.
     *
     * @see CompletableFutureUtils#defaultExecutor(CompletionStage)
     */
    // For Java 9+, call CompletableFuture.defaultExecutor() to get the JDK's default executor,
    //   which ensures we always match the JDK behavior (e.g., Java 25+ uses ForkJoinPool.asyncCommonPool()).
    // For Java 8, replicate the logic from CompletableFuture.ASYNC_POOL:
    //   USE_COMMON_POOL ? ForkJoinPool.commonPool() : new ThreadPerTaskExecutor()
    public static final Executor ASYNC_POOL = IS_JAVA9_PLUS
            ? completedFuture(null).defaultExecutor()
            : USE_COMMON_POOL ? ForkJoinPool.commonPool() : new ThreadPerTaskExecutor();

    /**
     * Java 8 fallback if {@link ForkJoinPool#commonPool()} cannot support parallelism.
     * The code is copied from {@link CompletableFuture.ThreadPerTaskExecutor}.
     */
    @SuppressWarnings("JavadocReference")
    private static final class ThreadPerTaskExecutor implements Executor {
        @Override
        public void execute(Runnable r) {
            new Thread(requireNonNull(r)).start();
        }
    }

    private LLCF() {}
}
