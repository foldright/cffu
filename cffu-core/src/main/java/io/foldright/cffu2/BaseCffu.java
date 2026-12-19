package io.foldright.cffu2;

import com.google.common.util.concurrent.Futures;
import edu.umd.cs.findbugs.annotations.CheckReturnValue;
import edu.umd.cs.findbugs.annotations.Nullable;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.foldright.cffu2.tuple.Tuple2;
import io.foldright.cffu2.tuple.Tuple3;
import io.foldright.cffu2.tuple.Tuple4;
import io.foldright.cffu2.tuple.Tuple5;
import org.jetbrains.annotations.Blocking;
import org.jetbrains.annotations.Contract;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.*;

import static io.foldright.cffu2.CffuFactoryBuilder.cffuScreened;
import static io.foldright.cffu2.CffuFactoryBuilder.cffuUnscreened;
import static io.foldright.cffu2.CompletableFutureUtils.*;
import static io.foldright.cffu2.LLCF.*;
import static java.util.Objects.requireNonNull;


/**
 * Base class that provides shared functionality for {@link Cffu} and {@link MCffu} implementations.
 * Application code should use {@link Cffu} or {@link MCffu} types directly rather than this base type {@link BaseCffu}.
 *
 * @param <T> the result type returned by this future's {@code join}
 * @param <F> the type of the implementation {@code BaseCffu}
 * @author Jerry Lee (oldratlee at gmail dot com)
 * @author HuHao (995483610 at qq dot com)
 * @see Cffu
 * @see MCffu
 */
public abstract class BaseCffu<T, F extends BaseCffu<T, F>> implements Future<T>, CompletionStage<T> {
    ////////////////////////////////////////////////////////////////////////////////
    // region# Internal constructor and fields
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * CffuFactory that contains configuration (e.g. default executor).
     */
    final CffuFactory fac;

    final boolean isMinimalStage;

    /**
     * underlying CompletableFuture instance.
     */
    final CompletableFuture<T> cf;

    /**
     * INTERNAL constructor.
     */
    @SuppressFBWarnings("CT_CONSTRUCTOR_THROW")
    BaseCffu(CffuFactory cffuFactory, boolean isMinimalStage, CompletableFuture<T> cf) {
        this.fac = requireNonNull(cffuFactory, "cffuFactory is null");
        this.isMinimalStage = isMinimalStage;
        this.cf = requireNonNull(cf, "cf is null");
    }

    abstract F create(CffuFactory fac, boolean isMinimalStage, CompletableFuture<T> cf);

    private F create(CompletableFuture<T> cf) {
        return create(fac, isMinimalStage, cf);
    }

    @Contract(value = " -> this", pure = true)
    private F this_() {
        return f_selfTypeDownCast(this);
    }

    final <U> Cffu<U> createCffu(CompletableFuture<U> cf) {
        return new Cffu<>(fac, isMinimalStage, cf);
    }

    final <E, U extends Iterable<? extends E>> MCffu<E, U> createMCffu(CompletableFuture<U> cf) {
        return new MCffu<>(fac, isMinimalStage, cf);
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# Then-Single-Action Methods of CompletionStage
    //
    //    - thenApply* (Function: T -> U)       -> Cffu<U>
    //    - thenAccept*(Consumer: T -> Void)    -> Cffu<Void>
    //    - thenRun*   (Runnable: Void -> Void) -> Cffu<Void>
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Returns a new Cffu that, when this Cffu completes normally,
     * is executed with this Cffu's result as the argument to the supplied function.
     * <p>
     * This method is analogous to {@link java.util.Optional#map Optional.map} and
     * {@link java.util.stream.Stream#map Stream.map}.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param fn  the function to use to compute the value of the returned Cffu
     * @param <U> the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptAndForget`")
    @Override
    public final <U> Cffu<U> thenApply(Function<? super T, ? extends U> fn) {
        return createCffu(cf.thenApply(fn));
    }

    /**
     * Returns a new Cffu that, when this Cffu completes normally, is executed using the default executor,
     * with this Cffu's result as the argument to the supplied function.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param fn  the function to use to compute the value of the returned Cffu
     * @param <U> the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptAsyncAndForget`")
    @Override
    public final <U> Cffu<U> thenApplyAsync(Function<? super T, ? extends U> fn) {
        return thenApplyAsync(fn, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when this Cffu completes normally, is executed using the supplied executor,
     * with this Cffu's result as the argument to the supplied function.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param fn       the function to use to compute the value of the returned Cffu
     * @param executor the executor to use for asynchronous execution
     * @param <U>      the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptAsyncAndForget`")
    @Override
    public final <U> Cffu<U> thenApplyAsync(Function<? super T, ? extends U> fn, Executor executor) {
        return createCffu(cf.thenApplyAsync(fn, cffuScreened(executor)));
    }

    /**
     * Returns a new Cffu that, when this Cffu completes normally,
     * is executed with this Cffu's result as the argument to the supplied action.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptAndForget`")
    @Override
    public final Cffu<Void> thenAccept(Consumer<? super T> action) {
        return createCffu(cf.thenAccept(action));
    }

    /**
     * Returns a new Cffu that, when this Cffu completes normally, is executed using the default executor,
     * with this Cffu's result as the argument to the supplied action.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptAsyncAndForget`")
    @Override
    public final Cffu<Void> thenAcceptAsync(Consumer<? super T> action) {
        return thenAcceptAsync(action, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when this Cffu completes normally, is executed using the supplied executor,
     * with this Cffu's result as the argument to the supplied action.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param action   the action to perform before completing the returned Cffu
     * @param executor the executor to use for asynchronous execution
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptAsyncAndForget`")
    @Override
    public final Cffu<Void> thenAcceptAsync(Consumer<? super T> action, Executor executor) {
        return createCffu(cf.thenAcceptAsync(action, cffuScreened(executor)));
    }

    /**
     * Consumes the value of this cffu by the given action and forgets the outcome.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action the action to perform
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_ -> this")
    public final F thenAcceptAndForget(Consumer<? super T> action) {
        CompletableFutureUtils.thenAcceptAndForget(cf, action);
        return this_();
    }

    /**
     * Consumes the value of this cffu asynchronously by the given action
     * and forgets the outcome, using the default executor.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action the action to perform
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_ -> this")
    public final F thenAcceptAsyncAndForget(Consumer<? super T> action) {
        return thenAcceptAsyncAndForget(action, fac.defaultExecutor);
    }

    /**
     * Consumes the value of this cffu asynchronously by the given action and forgets the outcome,
     * using the supplied executor.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action   the action to perform
     * @param executor the executor to use for asynchronous execution
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_, _ -> this")
    public final F thenAcceptAsyncAndForget(Consumer<? super T> action, Executor executor) {
        CompletableFutureUtils.thenAcceptAsyncAndForget(cf, action, cffuScreened(executor));
        return this_();
    }

    /**
     * Returns a new Cffu that, when this Cffu completes normally, executes the given action.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenRunAndForget`")
    @Override
    public final Cffu<Void> thenRun(Runnable action) {
        return createCffu(cf.thenRun(action));
    }

    /**
     * Returns a new Cffu that, when this Cffu completes normally,
     * executes the given action using the default executor.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenRunAsyncAndForget`")
    @Override
    public final Cffu<Void> thenRunAsync(Runnable action) {
        return thenRunAsync(action, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when this Cffu completes normally,
     * executes the given action using the supplied executor.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenRunAsyncAndForget`")
    @Override
    public final Cffu<Void> thenRunAsync(Runnable action, Executor executor) {
        return createCffu(cf.thenRunAsync(action, cffuScreened(executor)));
    }

    /**
     * Runs the action when this cffu completes normally and forgets the outcome.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action the action to perform
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_ -> this")
    public final F thenRunAndForget(Runnable action) {
        CompletableFutureUtils.thenRunAndForget(cf, action);
        return this_();
    }

    /**
     * Runs the action asynchronously when this cffu completes normally
     * and forgets the outcome, using the default executor.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action the action to perform
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_ -> this")
    public final F thenRunAsyncAndForget(Runnable action) {
        return thenRunAsyncAndForget(action, fac.defaultExecutor);
    }

    /**
     * Runs the action asynchronously when this cffu completes normally and forgets the outcome,
     * using the supplied executor.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action   the action to perform
     * @param executor the executor to use for asynchronous execution
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_, _ -> this")
    public final F thenRunAsyncAndForget(Runnable action, Executor executor) {
        CompletableFutureUtils.thenRunAsyncAndForget(cf, action, cffuScreened(executor));
        return this_();
    }

    // endregion
    ////////////////////////////////////////////////////////////
    // region# Then-Multi-Actions(thenM*) Methods
    //
    //    - thenMApply* (Function[]: T -> U)       -> MCffu<U, List<U>>
    //    - thenMAccept*(Consumer[]: T -> Void)    -> Cffu<Void>
    //    - thenMRun*   (Runnable[]: Void -> Void) -> Cffu<Void>
    ////////////////////////////////////////////////////////////

    /**
     * Applies all given functions to the value of this Cffu concurrently
     * and returns their results as a list, failing fast if any application fails, using the default executor.
     * <p>
     * See the {@link CffuFactory#allResultsFailFastOf allResultsFailFastOf} documentation for the rules of
     * result computation.
     */
    @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final <U> MCffu<U, List<U>> thenMApplyFailFastAsync(Function<? super T, ? extends U>... fns) {
        return thenMApplyFailFastAsync(fac.defaultExecutor, fns);
    }

    /**
     * Applies all given functions to the value of this Cffu concurrently
     * and returns their results as a list, failing fast if any application fails,
     * using the supplied executor.
     * <p>
     * See the {@link CffuFactory#allResultsFailFastOf allResultsFailFastOf} documentation for the rules of
     * result computation.
     * <p>
     * <strong>NOTE:</strong> if the {@code executor} argument is passed as a lambda, the {@code Runnable} lambda parameter type
     * needs to be explicitly declared to avoid compilation errors; For more information, see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/LambdaCompilationErrorSolutionOfMultipleActionsMethodsDemo.java">
     * the demo code</a><br><img src="https://github.com/user-attachments/assets/0367d8a2-c3bd-414b-9f9a-4eaf64a16f96" alt="demo code" />
     */
    @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final <U> MCffu<U, List<U>> thenMApplyFailFastAsync(Executor executor, Function<? super T, ? extends U>... fns) {
        return createMCffu(CompletableFutureUtils.thenMApplyFailFastAsync(cf, cffuScreened(executor), fns));
    }

    /**
     * Applies all given functions to the value of this Cffu concurrently
     * and returns the results as a list, tolerating failures, using the default executor.
     * <p>
     * See the {@link CffuFactory#allSuccessResultsOf allSuccessResultsOf} documentation for the rules of result computation.
     */
    @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final <U> MCffu<U, List<U>> thenMApplyAllSuccessAsync(
            @Nullable U valueIfFailed, Function<? super T, ? extends U>... fns) {
        return thenMApplyAllSuccessAsync(fac.defaultExecutor, valueIfFailed, fns);
    }

    /**
     * Applies all given functions to the value of this Cffu concurrently
     * and returns the results as a list, tolerating failures, using the supplied executor.
     * <p>
     * See the {@link CffuFactory#allSuccessResultsOf allSuccessResultsOf} documentation for the rules of result computation.
     * <p>
     * <strong>NOTE:</strong> if the {@code executor} argument is passed as a lambda, the {@code Runnable} lambda parameter type
     * needs to be explicitly declared to avoid compilation errors; For more information, see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/LambdaCompilationErrorSolutionOfMultipleActionsMethodsDemo.java">
     * the demo code</a><br><img src="https://github.com/user-attachments/assets/0367d8a2-c3bd-414b-9f9a-4eaf64a16f96" alt="demo code" />
     */
    @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final <U> MCffu<U, List<U>> thenMApplyAllSuccessAsync(
            Executor executor, @Nullable U valueIfFailed, Function<? super T, ? extends U>... fns) {
        return createMCffu(CompletableFutureUtils.thenMApplyAllSuccessAsync(cf, cffuScreened(executor), valueIfFailed, fns));
    }

    /**
     * Applies all given functions to the value of this Cffu concurrently
     * and returns the results as a list, tolerating failed or timed-out work, using the default executor.
     * <p>
     * See the {@link CffuFactory#mostSuccessResultsOf mostSuccessResultsOf} documentation for the rules of result computation.
     */
    @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final <U> MCffu<U, List<U>> thenMApplyMostSuccessAsync(
            @Nullable U valueIfNotSuccess, long timeout, TimeUnit unit, Function<? super T, ? extends U>... fns) {
        return thenMApplyMostSuccessAsync(fac.defaultExecutor, valueIfNotSuccess, timeout, unit, fns);
    }

    /**
     * Applies all given functions to the value of this Cffu concurrently
     * and returns the results as a list, tolerating failed or timed-out work, using the supplied executor.
     * <p>
     * See the {@link CffuFactory#mostSuccessResultsOf mostSuccessResultsOf} documentation for the rules of result computation.
     */
    @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final <U> MCffu<U, List<U>> thenMApplyMostSuccessAsync(
            Executor executor, @Nullable U valueIfNotSuccess, long timeout, TimeUnit unit,
            Function<? super T, ? extends U>... fns) {
        return createMCffu(CompletableFutureUtils.thenMApplyMostSuccessAsync(
                cf, cffuScreened(executor), valueIfNotSuccess, timeout, unit, fns));
    }

    /**
     * Applies all given functions to the value of this Cffu concurrently and returns the results as a list,
     * using the default executor.
     * <p>
     * See the {@link CffuFactory#allResultsOf allResultsOf} documentation for the rules of result computation.
     */
    @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final <U> MCffu<U, List<U>> thenMApplyAsync(Function<? super T, ? extends U>... fns) {
        return thenMApplyAsync(fac.defaultExecutor, fns);
    }

    /**
     * Applies all given functions to the value of this Cffu concurrently and returns the results as a list,
     * using the supplied executor.
     * <p>
     * See the {@link CffuFactory#allResultsOf allResultsOf} documentation for the rules of result computation.
     * <p>
     * <strong>NOTE:</strong> if the {@code executor} argument is passed as a lambda, the {@code Runnable} lambda parameter type
     * needs to be explicitly declared to avoid compilation errors; For more information, see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/LambdaCompilationErrorSolutionOfMultipleActionsMethodsDemo.java">
     * the demo code</a><br><img src="https://github.com/user-attachments/assets/0367d8a2-c3bd-414b-9f9a-4eaf64a16f96" alt="demo code" />
     */
    @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final <U> MCffu<U, List<U>> thenMApplyAsync(Executor executor, Function<? super T, ? extends U>... fns) {
        return createMCffu(CompletableFutureUtils.thenMApplyAsync(cf, cffuScreened(executor), fns));
    }

    /**
     * Applies all given functions to the value of this Cffu concurrently and returns the first result that succeeds,
     * using the default executor.
     * <p>
     * See the {@link CffuFactory#anySuccessOf anySuccessOf} documentation for the rules of result computation.
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final <U> Cffu<U> thenMApplyAnySuccessAsync(Function<? super T, ? extends U>... fns) {
        return thenMApplyAnySuccessAsync(fac.defaultExecutor, fns);
    }

    /**
     * Applies all given functions to the value of this Cffu concurrently and returns the first result that succeeds,
     * using the supplied executor.
     * <p>
     * See the {@link CffuFactory#anySuccessOf anySuccessOf} documentation for the rules of result computation.
     * <p>
     * <strong>NOTE:</strong> if the {@code executor} argument is passed as a lambda, the {@code Runnable} lambda parameter type
     * needs to be explicitly declared to avoid compilation errors; For more information, see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/LambdaCompilationErrorSolutionOfMultipleActionsMethodsDemo.java">
     * the demo code</a><br><img src="https://github.com/user-attachments/assets/0367d8a2-c3bd-414b-9f9a-4eaf64a16f96" alt="demo code" />
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final <U> Cffu<U> thenMApplyAnySuccessAsync(Executor executor, Function<? super T, ? extends U>... fns) {
        return createCffu(CompletableFutureUtils.thenMApplyAnySuccessAsync(cf, cffuScreened(executor), fns));
    }

    /**
     * Applies all given functions to the value of this Cffu concurrently and returns the first result that completes,
     * using the default executor.
     * <p>
     * See the {@link CffuFactory#anyOf anyOf} documentation for the rules of result computation.
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final <U> Cffu<U> thenMApplyAnyAsync(Function<? super T, ? extends U>... fns) {
        return thenMApplyAnyAsync(fac.defaultExecutor, fns);
    }

    /**
     * Applies all given functions to the value of this Cffu concurrently and returns the first result that completes,
     * using the supplied executor.
     * <p>
     * See the {@link CffuFactory#anyOf anyOf} documentation for the rules of result computation.
     * <p>
     * <strong>NOTE:</strong> if the {@code executor} argument is passed as a lambda, the {@code Runnable} lambda parameter type
     * needs to be explicitly declared to avoid compilation errors; For more information, see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/LambdaCompilationErrorSolutionOfMultipleActionsMethodsDemo.java">
     * the demo code</a><br><img src="https://github.com/user-attachments/assets/0367d8a2-c3bd-414b-9f9a-4eaf64a16f96" alt="demo code" />
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final <U> Cffu<U> thenMApplyAnyAsync(Executor executor, Function<? super T, ? extends U>... fns) {
        return createCffu(CompletableFutureUtils.thenMApplyAnyAsync(cf, cffuScreened(executor), fns));
    }

    /**
     * Runs all given actions on the value of this Cffu concurrently, failing fast if any one fails,
     * using the default executor.
     * <p>
     * See the {@link CffuFactory#allFailFastOf allFailFastOf} documentation for the rules of result computation.
     * <p>
     * <strong>NOTE:</strong> if the first argument is passed as a lambda, the lambda parameter type
     * needs to be explicitly declared to avoid the compilation error; For more information, see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/LambdaCompilationErrorSolutionOfMultipleActionsMethodsDemo.java">
     * the demo code</a><br><img src="https://github.com/user-attachments/assets/4952e8e1-20af-4967-a4a7-b8885b816203" alt="demo code" />
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final Cffu<Void> thenMAcceptFailFastAsync(Consumer<? super T>... actions) {
        return thenMAcceptFailFastAsync(fac.defaultExecutor, actions);
    }

    /**
     * Runs all given actions on the value of this Cffu concurrently, failing fast if any one fails,
     * using the supplied executor.
     * <p>
     * See the {@link CffuFactory#allFailFastOf allFailFastOf} documentation for the rules of result computation.
     * <p>
     * <strong>NOTE:</strong> if the first argument is passed as a lambda, the lambda parameter type
     * needs to be explicitly declared to avoid the compilation error; For more information, see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/LambdaCompilationErrorSolutionOfMultipleActionsMethodsDemo.java">
     * the demo code</a><br><img src="https://github.com/user-attachments/assets/4952e8e1-20af-4967-a4a7-b8885b816203" alt="demo code" />
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final Cffu<Void> thenMAcceptFailFastAsync(Executor executor, Consumer<? super T>... actions) {
        return createCffu(CompletableFutureUtils.thenMAcceptFailFastAsync(cf, cffuScreened(executor), actions));
    }

    /**
     * Runs all given actions on the value of this Cffu concurrently, waiting for all of them to complete,
     * using the default executor.
     * <p>
     * See the {@link CffuFactory#allOf allOf} documentation for the rules of result computation.
     * <p>
     * <strong>NOTE:</strong> if the first argument is passed as a lambda, the lambda parameter type
     * needs to be explicitly declared to avoid the compilation error; For more information, see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/LambdaCompilationErrorSolutionOfMultipleActionsMethodsDemo.java">
     * the demo code</a><br><img src="https://github.com/user-attachments/assets/4952e8e1-20af-4967-a4a7-b8885b816203" alt="demo code" />
     */
    @SafeVarargs
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    public final Cffu<Void> thenMAcceptAsync(Consumer<? super T>... actions) {
        return thenMAcceptAsync(fac.defaultExecutor, actions);
    }

    /**
     * Runs all given actions on the value of this Cffu concurrently, waiting for all of them to complete,
     * using the supplied executor.
     * <p>
     * See the {@link CffuFactory#allOf allOf} documentation for the rules of result computation.
     * <p>
     * <strong>NOTE:</strong> if the first argument is passed as a lambda, the lambda parameter type
     * needs to be explicitly declared to avoid the compilation error; For more information, see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/LambdaCompilationErrorSolutionOfMultipleActionsMethodsDemo.java">
     * the demo code</a><br><img src="https://github.com/user-attachments/assets/4952e8e1-20af-4967-a4a7-b8885b816203" alt="demo code" />
     */
    @SafeVarargs
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    public final Cffu<Void> thenMAcceptAsync(Executor executor, Consumer<? super T>... actions) {
        return createCffu(CompletableFutureUtils.thenMAcceptAsync(cf, cffuScreened(executor), actions));
    }

    /**
     * Runs all given actions on the value of this Cffu concurrently,
     * completing the returned stage when the first one succeeds, using the default executor.
     * <p>
     * See the {@link CffuFactory#anySuccessOf anySuccessOf} documentation for the rules of result computation.
     * <p>
     * <strong>NOTE:</strong> if the first argument is passed as a lambda, the lambda parameter type
     * needs to be explicitly declared to avoid the compilation error; For more information, see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/LambdaCompilationErrorSolutionOfMultipleActionsMethodsDemo.java">
     * the demo code</a><br><img src="https://github.com/user-attachments/assets/4952e8e1-20af-4967-a4a7-b8885b816203" alt="demo code" />
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final Cffu<Void> thenMAcceptAnySuccessAsync(Consumer<? super T>... actions) {
        return thenMAcceptAnySuccessAsync(fac.defaultExecutor, actions);
    }

    /**
     * Runs all given actions on the value of this Cffu concurrently,
     * completing the returned stage when the first one succeeds, using the supplied executor.
     * <p>
     * See the {@link CffuFactory#anySuccessOf anySuccessOf} documentation for the rules of result computation.
     * <p>
     * <strong>NOTE:</strong> if the first argument is passed as a lambda, the lambda parameter type
     * needs to be explicitly declared to avoid the compilation error; For more information, see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/LambdaCompilationErrorSolutionOfMultipleActionsMethodsDemo.java">
     * the demo code</a><br><img src="https://github.com/user-attachments/assets/4952e8e1-20af-4967-a4a7-b8885b816203" alt="demo code" />
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final Cffu<Void> thenMAcceptAnySuccessAsync(Executor executor, Consumer<? super T>... actions) {
        return createCffu(CompletableFutureUtils.thenMAcceptAnySuccessAsync(cf, cffuScreened(executor), actions));
    }

    /**
     * Runs all given actions on the value of this Cffu concurrently,
     * completing the returned stage when the first one completes, using the default executor.
     * <p>
     * See the {@link CffuFactory#anyOf anyOf} documentation for the rules of result computation.
     * <p>
     * <strong>NOTE:</strong> if the first argument is passed as a lambda, the lambda parameter type
     * needs to be explicitly declared to avoid the compilation error; For more information, see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/LambdaCompilationErrorSolutionOfMultipleActionsMethodsDemo.java">
     * the demo code</a><br><img src="https://github.com/user-attachments/assets/4952e8e1-20af-4967-a4a7-b8885b816203" alt="demo code" />
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final Cffu<Void> thenMAcceptAnyAsync(Consumer<? super T>... actions) {
        return thenMAcceptAnyAsync(fac.defaultExecutor, actions);
    }

    /**
     * Runs all given actions on the value of this Cffu concurrently,
     * completing the returned stage when the first one completes, using the supplied executor.
     * <p>
     * See the {@link CffuFactory#anyOf anyOf} documentation for the rules of result computation.
     * <p>
     * <strong>NOTE:</strong> if the first argument is passed as a lambda, the lambda parameter type
     * needs to be explicitly declared to avoid the compilation error; For more information, see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/LambdaCompilationErrorSolutionOfMultipleActionsMethodsDemo.java">
     * the demo code</a><br><img src="https://github.com/user-attachments/assets/4952e8e1-20af-4967-a4a7-b8885b816203" alt="demo code" />
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
    @SafeVarargs
    public final Cffu<Void> thenMAcceptAnyAsync(Executor executor, Consumer<? super T>... actions) {
        return createCffu(CompletableFutureUtils.thenMAcceptAnyAsync(cf, cffuScreened(executor), actions));
    }

    /**
     * Consumes the value of this cffu asynchronously by all input actions and forgets the outcome,
     * using the default executor.
     * This method explicitly indicates that the caller will not care about any exceptions
     * from actions and will not wait for the computations to complete ("fire-and-forget").
     * <p>
     * <strong>NOTE:</strong> if the second argument is passed as a lambda literal, the lambda parameter type
     * needs to be explicitly declared to avoid the compilation errors; For more information, see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/LambdaCompilationErrorSolutionOfMultipleActionsMethodsDemo.java">
     * the demo code</a><br><img src="https://github.com/user-attachments/assets/4952e8e1-20af-4967-a4a7-b8885b816203" alt="demo code" />
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it builds no extra stage and creates no {@code Cffu} wrapper.
     *
     * @return this Cffu
     * @since 2.1.0
     */
    @SafeVarargs
    @Contract("_ -> this")
    public final F thenMAcceptAsyncAndForget(Consumer<? super T>... actions) {
        return thenMAcceptAsyncAndForget(fac.defaultExecutor, actions);
    }

    /**
     * Consumes the value of this cffu asynchronously by all input actions and forgets the outcome,
     * using the supplied executor.
     * This method explicitly indicates that the caller will not care about any exceptions
     * from actions and will not wait for the computations to complete ("fire-and-forget").
     * <p>
     * <strong>NOTE:</strong> if the second argument is passed as a lambda literal, the lambda parameter type
     * needs to be explicitly declared to avoid the compilation errors; For more information, see <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/LambdaCompilationErrorSolutionOfMultipleActionsMethodsDemo.java">
     * the demo code</a><br><img src="https://github.com/user-attachments/assets/4952e8e1-20af-4967-a4a7-b8885b816203" alt="demo code" />
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it builds no extra stage and creates no {@code Cffu} wrapper.
     *
     * @return this Cffu
     * @since 2.1.0
     */
    @SafeVarargs
    @Contract("_, _ -> this")
    public final F thenMAcceptAsyncAndForget(Executor executor, Consumer<? super T>... actions) {
        CompletableFutureUtils.thenMAcceptAsyncAndForget(cf, cffuScreened(executor), actions);
        return this_();
    }

    /**
     * Runs all given actions after this Cffu completes normally, failing fast if any one fails,
     * using the default executor.
     * <p>
     * See the {@link CffuFactory#allFailFastOf allFailFastOf} documentation for the rules of result computation.
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
    public final Cffu<Void> thenMRunFailFastAsync(Runnable... actions) {
        return thenMRunFailFastAsync(fac.defaultExecutor, actions);
    }

    /**
     * Runs all given actions after this Cffu completes normally, failing fast if any one fails,
     * using the supplied executor.
     * <p>
     * See the {@link CffuFactory#allFailFastOf allFailFastOf} documentation for the rules of result computation.
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
    public final Cffu<Void> thenMRunFailFastAsync(Executor executor, Runnable... actions) {
        return createCffu(CompletableFutureUtils.thenMRunFailFastAsync(cf, cffuScreened(executor), actions));
    }

    /**
     * Runs all given actions after this Cffu completes normally, waiting for all of them to complete,
     * using the default executor.
     * <p>
     * See the {@link CffuFactory#allOf allOf} documentation for the rules of result computation.
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
    public final Cffu<Void> thenMRunAsync(Runnable... actions) {
        return thenMRunAsync(fac.defaultExecutor, actions);
    }

    /**
     * Runs all given actions after this Cffu completes normally, waiting for all of them to complete,
     * using the supplied executor.
     * <p>
     * See the {@link CffuFactory#allOf allOf} documentation for the rules of result computation.
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
    public final Cffu<Void> thenMRunAsync(Executor executor, Runnable... actions) {
        return createCffu(CompletableFutureUtils.thenMRunAsync(cf, cffuScreened(executor), actions));
    }

    /**
     * Runs all given actions after this Cffu completes normally,
     * completing the returned stage when the first one succeeds, using the default executor.
     * <p>
     * See the {@link CffuFactory#anySuccessOf anySuccessOf} documentation for the rules of result computation.
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
    public final Cffu<Void> thenMRunAnySuccessAsync(Runnable... actions) {
        return thenMRunAnySuccessAsync(fac.defaultExecutor, actions);
    }

    /**
     * Runs all given actions after this Cffu completes normally,
     * completing the returned stage when the first one succeeds, using the supplied executor.
     * <p>
     * See the {@link CffuFactory#anySuccessOf anySuccessOf} documentation for the rules of result computation.
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
    public final Cffu<Void> thenMRunAnySuccessAsync(Executor executor, Runnable... actions) {
        return createCffu(CompletableFutureUtils.thenMRunAnySuccessAsync(cf, cffuScreened(executor), actions));
    }

    /**
     * Runs all given actions after this Cffu completes normally,
     * completing the returned stage when the first one completes, using the default executor.
     * <p>
     * See the {@link CffuFactory#anyOf anyOf} documentation for the rules of result computation.
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
    public final Cffu<Void> thenMRunAnyAsync(Runnable... actions) {
        return thenMRunAnyAsync(fac.defaultExecutor, actions);
    }

    /**
     * Runs all given actions after this Cffu completes normally,
     * completing the returned stage when the first one completes, using the supplied executor.
     * <p>
     * See the {@link CffuFactory#anyOf anyOf} documentation for the rules of result computation.
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
    public final Cffu<Void> thenMRunAnyAsync(Executor executor, Runnable... actions) {
        return createCffu(CompletableFutureUtils.thenMRunAnyAsync(cf, cffuScreened(executor), actions));
    }

    /**
     * Runs all input actions asynchronously and forgets the outcome, using the default executor.
     * This method explicitly indicates that the caller will not care about any exceptions
     * from actions and will not wait for the computations to complete ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it builds no extra stage and creates no {@code Cffu} wrapper.
     *
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_ -> this")
    public final F thenMRunAsyncAndForget(Runnable... actions) {
        return thenMRunAsyncAndForget(fac.defaultExecutor, actions);
    }

    /**
     * Runs all input actions asynchronously and forgets the outcome, using the supplied executor.
     * This method explicitly indicates that the caller will not care about any exceptions
     * from actions and will not wait for the computations to complete ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it builds no extra stage and creates no {@code Cffu} wrapper.
     *
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_, _ -> this")
    public final F thenMRunAsyncAndForget(Executor executor, Runnable... actions) {
        CompletableFutureUtils.thenMRunAsyncAndForget(cf, cffuScreened(executor), actions);
        return this_();
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# thenBoth* Methods(binary input) of CompletionStage
    //
    //    - thenCombine*   (BiFunction: (T, U) -> V)    -> Cffu<V>
    //    - thenAcceptBoth*(BiConsumer: (T, U) -> Void) -> Cffu<Void>
    //    - runAfterBoth*  (Runnable:   Void -> Void)   -> Cffu<Void>
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * is executed with the two results as arguments to the supplied function.
     * If any of the given stages complete exceptionally, then the returned Cffu also does so
     * *without* waiting other incomplete given CompletionStage,
     * with a CompletionException holding this exception as its cause.
     *
     * @param other the other CompletionStage
     * @param fn    the function to use to compute the value of the returned Cffu
     * @param <U>   the type of the other CompletionStage's result
     * @param <V>   the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptBothAndForget`")
    public final <U, V> Cffu<V> thenCombineFailFast(
            CompletionStage<? extends U> other, BiFunction<? super T, ? super U, ? extends V> fn) {
        return createCffu(CompletableFutureUtils.thenCombineFailFast(cf, other, fn));
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * is executed using the default executor, with the two results as arguments to the supplied function.
     * If any of the given stages complete exceptionally, then the returned Cffu also does so
     * *without* waiting other incomplete given CompletionStage,
     * with a CompletionException holding this exception as its cause.
     *
     * @param other the other CompletionStage
     * @param fn    the function to use to compute the value of the returned Cffu
     * @param <U>   the type of the other CompletionStage's result
     * @param <V>   the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptBothAsyncAndForget`")
    public final <U, V> Cffu<V> thenCombineFailFastAsync(
            CompletionStage<? extends U> other, BiFunction<? super T, ? super U, ? extends V> fn) {
        return thenCombineFailFastAsync(other, fn, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * is executed using the supplied executor, with the two results as arguments to the supplied function.
     * If any of the given stages complete exceptionally, then the returned Cffu also does so
     * *without* waiting other incomplete given CompletionStage,
     * with a CompletionException holding this exception as its cause.
     *
     * @param other    the other CompletionStage
     * @param fn       the function to use to compute the value of the returned Cffu
     * @param executor the executor to use for asynchronous execution
     * @param <U>      the type of the other CompletionStage's result
     * @param <V>      the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptBothAsyncAndForget`")
    public final <U, V> Cffu<V> thenCombineFailFastAsync(
            CompletionStage<? extends U> other, BiFunction<? super T, ? super U, ? extends V> fn, Executor executor) {
        return createCffu(CompletableFutureUtils.thenCombineFailFastAsync(cf, other, fn, cffuScreened(executor)));
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * is executed with the two results as arguments to the supplied function.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other the other CompletionStage
     * @param fn    the function to use to compute the value of the returned Cffu
     * @param <U>   the type of the other CompletionStage's result
     * @param <V>   the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptBothAndForget`")
    @Override
    public final <U, V> Cffu<V> thenCombine(
            CompletionStage<? extends U> other, BiFunction<? super T, ? super U, ? extends V> fn) {
        return createCffu(cf.thenCombine(other, fn));
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * is executed using the default executor, with the two results as arguments to the supplied function.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other the other CompletionStage
     * @param fn    the function to use to compute the value of the returned Cffu
     * @param <U>   the type of the other CompletionStage's result
     * @param <V>   the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptBothAsyncAndForget`")
    @Override
    public final <U, V> Cffu<V> thenCombineAsync(
            CompletionStage<? extends U> other, BiFunction<? super T, ? super U, ? extends V> fn) {
        return thenCombineAsync(other, fn, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * is executed using the supplied executor, with the two results as arguments to the supplied function.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other    the other CompletionStage
     * @param fn       the function to use to compute the value of the returned Cffu
     * @param executor the executor to use for asynchronous execution
     * @param <U>      the type of the other CompletionStage's result
     * @param <V>      the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptBothAsyncAndForget`")
    @Override
    public final <U, V> Cffu<V> thenCombineAsync(
            CompletionStage<? extends U> other, BiFunction<? super T, ? super U, ? extends V> fn, Executor executor) {
        return createCffu(cf.thenCombineAsync(other, fn, cffuScreened(executor)));
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * is executed with the two results as arguments to the supplied action.
     * If any of the given stages complete exceptionally, then the returned Cffu also does so
     * *without* waiting other incomplete given CompletionStage,
     * with a CompletionException holding this exception as its cause.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     * @param <U>    the type of the other CompletionStage's result
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptBothAndForget`")
    public final <U> Cffu<Void> thenAcceptBothFailFast(
            CompletionStage<? extends U> other, BiConsumer<? super T, ? super U> action) {
        return createCffu(CompletableFutureUtils.thenAcceptBothFailFast(cf, other, action));
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * is executed using the default executor, with the two results as arguments to the supplied action.
     * If any of the given stages complete exceptionally, then the returned Cffu also does so
     * *without* waiting other incomplete given CompletionStage,
     * with a CompletionException holding this exception as its cause.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     * @param <U>    the type of the other CompletionStage's result
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptBothAsyncAndForget`")
    public final <U> Cffu<Void> thenAcceptBothFailFastAsync(
            CompletionStage<? extends U> other, BiConsumer<? super T, ? super U> action) {
        return thenAcceptBothFailFastAsync(other, action, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * is executed using the supplied executor, with the two results as arguments to the supplied action.
     * If any of the given stages complete exceptionally, then the returned Cffu also does so
     * *without* waiting other incomplete given CompletionStage,
     * with a CompletionException holding this exception as its cause.
     *
     * @param other    the other CompletionStage
     * @param action   the action to perform before completing the returned Cffu
     * @param executor the executor to use for asynchronous execution
     * @param <U>      the type of the other CompletionStage's result
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptBothAsyncAndForget`")
    public final <U> Cffu<Void> thenAcceptBothFailFastAsync(
            CompletionStage<? extends U> other, BiConsumer<? super T, ? super U> action, Executor executor) {
        return createCffu(CompletableFutureUtils.thenAcceptBothFailFastAsync(cf, other, action, cffuScreened(executor)));
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * is executed with the two results as arguments to the supplied action.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     * @param <U>    the type of the other CompletionStage's result
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptBothAndForget`")
    @Override
    public final <U> Cffu<Void> thenAcceptBoth(CompletionStage<? extends U> other, BiConsumer<? super T, ? super U> action) {
        return createCffu(cf.thenAcceptBoth(other, action));
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * is executed using the default executor, with the two results as arguments to the supplied action.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     * @param <U>    the type of the other CompletionStage's result
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptBothAsyncAndForget`")
    @Override
    public final <U> Cffu<Void> thenAcceptBothAsync(
            CompletionStage<? extends U> other, BiConsumer<? super T, ? super U> action) {
        return thenAcceptBothAsync(other, action, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * is executed using the supplied executor, with the two results as arguments to the supplied action.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other    the other CompletionStage
     * @param action   the action to perform before completing the returned Cffu
     * @param executor the executor to use for asynchronous execution
     * @param <U>      the type of the other CompletionStage's result
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenAcceptBothAsyncAndForget`")
    @Override
    public final <U> Cffu<Void> thenAcceptBothAsync(
            CompletionStage<? extends U> other, BiConsumer<? super T, ? super U> action, Executor executor) {
        return createCffu(cf.thenAcceptBothAsync(other, action, cffuScreened(executor)));
    }

    /**
     * Consumes the values of this cffu and the other stage when both complete normally,
     * and forgets the outcome.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action the action to perform
     * @param <U>    the type of the other CompletionStage's result
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_, _ -> this")
    public final <U> F thenAcceptBothAndForget(
            CompletionStage<? extends U> other, BiConsumer<? super T, ? super U> action) {
        CompletableFutureUtils.thenAcceptBothAndForget(cf, other, action);
        return this_();
    }

    /**
     * Consumes the values of this cffu and the other stage asynchronously when both complete normally,
     * and forgets the outcome, using the default executor.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action the action to perform
     * @param <U>    the type of the other CompletionStage's result
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_, _ -> this")
    public final <U> F thenAcceptBothAsyncAndForget(
            CompletionStage<? extends U> other, BiConsumer<? super T, ? super U> action) {
        return thenAcceptBothAsyncAndForget(other, action, fac.defaultExecutor);
    }

    /**
     * Consumes the values of this cffu and the other stage asynchronously when both complete normally,
     * and forgets the outcome, using the supplied executor.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action   the action to perform
     * @param executor the executor to use for asynchronous execution
     * @param <U>      the type of the other CompletionStage's result
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_, _, _ -> this")
    public final <U> F thenAcceptBothAsyncAndForget(
            CompletionStage<? extends U> other, BiConsumer<? super T, ? super U> action, Executor executor) {
        CompletableFutureUtils.thenAcceptBothAsyncAndForget(cf, other, action, cffuScreened(executor));
        return this_();
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally, executes the given action.
     * If any of the given stages complete exceptionally, then the returned Cffu also does so
     * *without* waiting other incomplete given CompletionStage,
     * with a CompletionException holding this exception as its cause.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `runAfterBothAndForget`")
    public final Cffu<Void> runAfterBothFailFast(CompletionStage<?> other, Runnable action) {
        return createCffu(CompletableFutureUtils.runAfterBothFailFast(cf, other, action));
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * executes the given action using the default executor.
     * If any of the given stages complete exceptionally, then the returned Cffu also does so
     * *without* waiting other incomplete given CompletionStage,
     * with a CompletionException holding this exception as its cause.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `runAfterBothAsyncAndForget`")
    public final Cffu<Void> runAfterBothFailFastAsync(CompletionStage<?> other, Runnable action) {
        return runAfterBothFailFastAsync(other, action, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * executes the given action using the supplied executor.
     * If any of the given stages complete exceptionally, then the returned Cffu also does so
     * *without* waiting other incomplete given CompletionStage,
     * with a CompletionException holding this exception as its cause.
     *
     * @param other    the other CompletionStage
     * @param action   the action to perform before completing the returned Cffu
     * @param executor the executor to use for asynchronous execution
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `runAfterBothAsyncAndForget`")
    public final Cffu<Void> runAfterBothFailFastAsync(CompletionStage<?> other, Runnable action, Executor executor) {
        return createCffu(CompletableFutureUtils.runAfterBothFailFastAsync(cf, other, action, cffuScreened(executor)));
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally, executes the given action.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `runAfterBothAndForget`")
    @Override
    public final Cffu<Void> runAfterBoth(CompletionStage<?> other, Runnable action) {
        return createCffu(cf.runAfterBoth(other, action));
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * executes the given action using the default executor.
     * <p>
     * See the {@link CompletionStage} documentation for rules
     * covering exceptional completion.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `runAfterBothAsyncAndForget`")
    @Override
    public final Cffu<Void> runAfterBothAsync(CompletionStage<?> other, Runnable action) {
        return runAfterBothAsync(other, action, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when this Cffu and the other given stage both complete normally,
     * executes the given action using the supplied executor.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other    the other CompletionStage
     * @param action   the action to perform before completing the returned Cffu
     * @param executor the executor to use for asynchronous execution
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `runAfterBothAsyncAndForget`")
    @Override
    public final Cffu<Void> runAfterBothAsync(CompletionStage<?> other, Runnable action, Executor executor) {
        return createCffu(cf.runAfterBothAsync(other, action, cffuScreened(executor)));
    }

    /**
     * Runs the action when this cffu and the other stage both complete normally, and forgets the outcome.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action the action to perform
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_, _ -> this")
    public final F runAfterBothAndForget(CompletionStage<?> other, Runnable action) {
        CompletableFutureUtils.runAfterBothAndForget(cf, other, action);
        return this_();
    }

    /**
     * Runs the action asynchronously when this cffu and the other stage both complete normally,
     * and forgets the outcome, using the default executor.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action the action to perform
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_, _ -> this")
    public final F runAfterBothAsyncAndForget(CompletionStage<?> other, Runnable action) {
        return runAfterBothAsyncAndForget(other, action, fac.defaultExecutor);
    }

    /**
     * Runs the action asynchronously when this cffu and the other stage both complete normally,
     * and forgets the outcome, using the supplied executor.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action   the action to perform
     * @param executor the executor to use for asynchronous execution
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_, _, _ -> this")
    public final F runAfterBothAsyncAndForget(CompletionStage<?> other, Runnable action, Executor executor) {
        CompletableFutureUtils.runAfterBothAsyncAndForget(cf, other, action, cffuScreened(executor));
        return this_();
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# thenEither* Methods(binary input) of CompletionStage
    //
    //    - applyToEither* (Function: (T) -> U)     -> Cffu<U>
    //    - acceptEither*  (Consumer: (T) -> Void)  -> Cffu<Void>
    //    - runAfterEither*(Runnable: Void -> Void) -> Cffu<Void>
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * is executed with the corresponding result as argument to the supplied function.
     * Otherwise, both complete exceptionally, the returned Cffu also does so,
     * with a CompletionException holding an exception from either as its cause.
     *
     * @param other the other CompletionStage
     * @param fn    the function to use to compute the value of the returned Cffu
     * @param <U>   the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `acceptEitherAndForget`")
    public final <U> Cffu<U> applyToEitherSuccess(CompletionStage<? extends T> other, Function<? super T, ? extends U> fn) {
        return createCffu(CompletableFutureUtils.applyToEitherSuccess(cf, other, fn));
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * is executed using the default executor, with the corresponding result as argument to the supplied function.
     * Otherwise, both complete exceptionally, the returned Cffu also does so,
     * with a CompletionException holding an exception from either as its cause.
     *
     * @param other the other CompletionStage
     * @param fn    the function to use to compute the value of the returned Cffu
     * @param <U>   the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `acceptEitherAsyncAndForget`")
    public final <U> Cffu<U> applyToEitherSuccessAsync(CompletionStage<? extends T> other, Function<? super T, ? extends U> fn) {
        return applyToEitherSuccessAsync(other, fn, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * is executed using the supplied executor, with the corresponding result as argument to the supplied function.
     * Otherwise, both complete exceptionally, the returned Cffu also does so,
     * with a CompletionException holding an exception from either as its cause.
     *
     * @param other    the other CompletionStage
     * @param fn       the function to use to compute the value of the returned Cffu
     * @param executor the executor to use for asynchronous execution
     * @param <U>      the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `acceptEitherAsyncAndForget`")
    public final <U> Cffu<U> applyToEitherSuccessAsync(
            CompletionStage<? extends T> other, Function<? super T, ? extends U> fn, Executor executor) {
        return createCffu(CompletableFutureUtils.applyToEitherSuccessAsync(cf, other, fn, cffuScreened(executor)));
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * is executed with the corresponding result as argument to the supplied function.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other the other CompletionStage
     * @param fn    the function to use to compute the value of the returned Cffu
     * @param <U>   the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `acceptEitherAndForget`")
    @Override
    public final <U> Cffu<U> applyToEither(CompletionStage<? extends T> other, Function<? super T, U> fn) {
        return createCffu(cf.applyToEither(other, fn));
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * is executed using the default executor, with the corresponding result as argument to the supplied function.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other the other CompletionStage
     * @param fn    the function to use to compute the value of the returned Cffu
     * @param <U>   the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `acceptEitherAsyncAndForget`")
    @Override
    public final <U> Cffu<U> applyToEitherAsync(CompletionStage<? extends T> other, Function<? super T, U> fn) {
        return applyToEitherAsync(other, fn, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * is executed using the supplied executor, with the corresponding result as argument to the supplied function.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other    the other CompletionStage
     * @param fn       the function to use to compute the value of the returned Cffu
     * @param executor the executor to use for asynchronous execution
     * @param <U>      the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `acceptEitherAsyncAndForget`")
    @Override
    public final <U> Cffu<U> applyToEitherAsync(
            CompletionStage<? extends T> other, Function<? super T, U> fn, Executor executor) {
        return createCffu(cf.applyToEitherAsync(other, fn, cffuScreened(executor)));
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * is executed with the corresponding result as argument to the supplied action.
     * Otherwise, both complete exceptionally, the returned Cffu also does so,
     * with a CompletionException holding an exception from either as its cause.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `acceptEitherAndForget`")
    public final Cffu<Void> acceptEitherSuccess(CompletionStage<? extends T> other, Consumer<? super T> action) {
        return createCffu(CompletableFutureUtils.acceptEitherSuccess(cf, other, action));
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * is executed using the default executor, with the corresponding result as argument to the supplied action.
     * Otherwise, both complete exceptionally, the returned Cffu also does so,
     * with a CompletionException holding an exception from either as its cause.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `acceptEitherAsyncAndForget`")
    public final Cffu<Void> acceptEitherSuccessAsync(CompletionStage<? extends T> other, Consumer<? super T> action) {
        return acceptEitherSuccessAsync(other, action, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * is executed using the supplied executor, with the corresponding result as argument to the supplied action.
     * Otherwise, both complete exceptionally, the returned Cffu also does so,
     * with a CompletionException holding an exception from either as its cause.
     *
     * @param other    the other CompletionStage
     * @param action   the action to perform before completing the returned Cffu
     * @param executor the executor to use for asynchronous execution
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `acceptEitherAsyncAndForget`")
    public final Cffu<Void> acceptEitherSuccessAsync(
            CompletionStage<? extends T> other, Consumer<? super T> action, Executor executor) {
        return createCffu(CompletableFutureUtils.acceptEitherSuccessAsync(cf, other, action, cffuScreened(executor)));
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * is executed with the corresponding result as argument to the supplied action.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `acceptEitherAndForget`")
    @Override
    public final Cffu<Void> acceptEither(CompletionStage<? extends T> other, Consumer<? super T> action) {
        return createCffu(cf.acceptEither(other, action));
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * is executed using the default executor, with the corresponding result as argument to the supplied action.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `acceptEitherAsyncAndForget`")
    @Override
    public final Cffu<Void> acceptEitherAsync(CompletionStage<? extends T> other, Consumer<? super T> action) {
        return acceptEitherAsync(other, action, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * is executed using the supplied executor, with the corresponding result as argument to the supplied action.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other    the other CompletionStage
     * @param action   the action to perform before completing the returned Cffu
     * @param executor the executor to use for asynchronous execution
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `acceptEitherAsyncAndForget`")
    @Override
    public final Cffu<Void> acceptEitherAsync(
            CompletionStage<? extends T> other, Consumer<? super T> action, Executor executor) {
        return createCffu(cf.acceptEitherAsync(other, action, cffuScreened(executor)));
    }

    /**
     * Consumes the value of this cffu or the other stage when either completes normally,
     * and forgets the outcome.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action the action to perform
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_, _ -> this")
    public final F acceptEitherAndForget(CompletionStage<? extends T> other, Consumer<? super T> action) {
        CompletableFutureUtils.acceptEitherAndForget(cf, other, action);
        return this_();
    }

    /**
     * Consumes the value of this cffu or the other stage asynchronously when either completes normally,
     * and forgets the outcome, using the default executor.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action the action to perform
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_, _ -> this")
    public final F acceptEitherAsyncAndForget(CompletionStage<? extends T> other, Consumer<? super T> action) {
        return acceptEitherAsyncAndForget(other, action, fac.defaultExecutor);
    }

    /**
     * Consumes the value of this cffu or the other stage asynchronously when either completes normally,
     * and forgets the outcome, using the supplied executor.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action   the action to perform
     * @param executor the executor to use for asynchronous execution
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_, _, _ -> this")
    public final F acceptEitherAsyncAndForget(
            CompletionStage<? extends T> other, Consumer<? super T> action, Executor executor) {
        CompletableFutureUtils.acceptEitherAsyncAndForget(cf, other, action, cffuScreened(executor));
        return this_();
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally, executes the given action.
     * Otherwise, both complete exceptionally, the returned Cffu also does so,
     * with a CompletionException holding an exception from either as its cause.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `runAfterEitherAndForget`")
    public final Cffu<Void> runAfterEitherSuccess(CompletionStage<?> other, Runnable action) {
        return createCffu(CompletableFutureUtils.runAfterEitherSuccess(cf, other, action));
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * executes the given action using the default executor.
     * Otherwise, both complete exceptionally, the returned Cffu also does so,
     * with a CompletionException holding an exception from either as its cause.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `runAfterEitherAsyncAndForget`")
    public final Cffu<Void> runAfterEitherSuccessAsync(CompletionStage<?> other, Runnable action) {
        return runAfterEitherSuccessAsync(other, action, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * executes the given action using the supplied executor.
     * Otherwise, both complete exceptionally, the returned Cffu also does so,
     * with a CompletionException holding an exception from either as its cause.
     *
     * @param other    the other CompletionStage
     * @param action   the action to perform before completing the returned Cffu
     * @param executor the executor to use for asynchronous execution
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `runAfterEitherAsyncAndForget`")
    public final Cffu<Void> runAfterEitherSuccessAsync(CompletionStage<?> other, Runnable action, Executor executor) {
        return createCffu(CompletableFutureUtils.runAfterEitherSuccessAsync(cf, other, action, cffuScreened(executor)));
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * executes the given action.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `runAfterEitherAndForget`")
    @Override
    public final Cffu<Void> runAfterEither(CompletionStage<?> other, Runnable action) {
        return createCffu(cf.runAfterEither(other, action));
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * executes the given action using the default executor.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other  the other CompletionStage
     * @param action the action to perform before completing the returned Cffu
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `runAfterEitherAsyncAndForget`")
    @Override
    public final Cffu<Void> runAfterEitherAsync(CompletionStage<?> other, Runnable action) {
        return runAfterEitherAsync(other, action, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when either this or the other given stage complete normally,
     * executes the given action using the supplied executor.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param other    the other CompletionStage
     * @param action   the action to perform before completing the returned Cffu
     * @param executor the executor to use for asynchronous execution
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `runAfterEitherAsyncAndForget`")
    @Override
    public final Cffu<Void> runAfterEitherAsync(CompletionStage<?> other, Runnable action, Executor executor) {
        return createCffu(cf.runAfterEitherAsync(other, action, cffuScreened(executor)));
    }

    /**
     * Runs the action when either this cffu or the other stage completes normally, and forgets the outcome.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action the action to perform
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_, _ -> this")
    public final F runAfterEitherAndForget(CompletionStage<?> other, Runnable action) {
        CompletableFutureUtils.runAfterEitherAndForget(cf, other, action);
        return this_();
    }

    /**
     * Runs the action asynchronously when either this cffu or the other stage completes normally,
     * and forgets the outcome, using the default executor.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action the action to perform
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_, _ -> this")
    public final F runAfterEitherAsyncAndForget(CompletionStage<?> other, Runnable action) {
        return runAfterEitherAsyncAndForget(other, action, fac.defaultExecutor);
    }

    /**
     * Runs the action asynchronously when either this cffu or the other stage completes normally,
     * and forgets the outcome, using the supplied executor.
     * This method explicitly indicates that the caller will not care about any exception
     * from the action and will not observe a completion event of the action ("fire-and-forget").
     * <p>
     * Compared with the plain method, this method has a small performance benefit:
     * it creates no {@code Cffu} wrapper and keeps no new stage.
     *
     * @param action   the action to perform
     * @param executor the executor to use for asynchronous execution
     * @return this Cffu
     * @since 2.1.0
     */
    @Contract("_, _, _ -> this")
    public final F runAfterEitherAsyncAndForget(CompletionStage<?> other, Runnable action, Executor executor) {
        CompletableFutureUtils.runAfterEitherAsyncAndForget(cf, other, action, cffuScreened(executor));
        return this_();
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# Error Handling Methods of CompletionStage
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Returns a new Cffu that, when this Cffu completes exceptionally with the given exceptionType,
     * is executed with the exception from this Cffu as the argument to the supplied function.
     * Otherwise, the returned Cffu contains the same result as this Cffu.
     * <p>
     * <strong>"The exception from this Cffu"</strong> means the cause of the {@link ExecutionException}
     * thrown by {@code get()} or, if {@code get()} throws a different kind of exception, that exception itself,
     * i.e. the exception is unwrapped by {@link CompletableFutureUtils#unwrapCfException(Throwable)}.
     *
     * @param exceptionType the exception type that triggers use of {@code fallback}. The exception type is matched
     *                      against the exception from this Cffu. To avoid hiding bugs and other unrecoverable errors,
     *                      callers should prefer more specific types, avoiding {@code Throwable.class} in particular.
     * @param fallback      the Function to be called if this Cffu fails with the expected exception type.
     *                      The function's argument is the exception from this Cffu.
     * @param <X>           the type of the exception to catch
     * @see CompletableFutureUtils#unwrapCfException(Throwable)
     * @see Futures#catching the equivalent Guava method catching()
     */
    public final <X extends Throwable> F catching(Class<X> exceptionType, Function<? super X, ? extends T> fallback) {
        return create(CompletableFutureUtils.catching(cf, exceptionType, nonExSwallowedFunction(fallback, false)));
    }

    /**
     * Returns a new Cffu that, when this Cffu completes exceptionally with the given exceptionType,
     * is executed with the exception from this Cffu as the argument to the supplied function, using the default executor.
     * Otherwise, the returned Cffu contains the same result as this Cffu.
     * <p>
     * <strong>"The exception from this Cffu"</strong> means the cause of the {@link ExecutionException}
     * thrown by {@code get()} or, if {@code get()} throws a different kind of exception, that exception itself,
     * i.e. the exception is unwrapped by {@link CompletableFutureUtils#unwrapCfException(Throwable)}.
     *
     * @param exceptionType the exception type that triggers use of {@code fallback}. The exception type is matched
     *                      against the exception from this Cffu. To avoid hiding bugs and other unrecoverable errors,
     *                      callers should prefer more specific types, avoiding {@code Throwable.class} in particular.
     * @param fallback      the Function to be called if this Cffu fails with the expected exception type.
     *                      The function's argument is the exception from this Cffu.
     * @param <X>           the type of the exception to catch
     * @see CompletableFutureUtils#unwrapCfException(Throwable)
     * @see Futures#catching the equivalent Guava method catching()
     */
    public final <X extends Throwable> F catchingAsync(
            Class<X> exceptionType, Function<? super X, ? extends T> fallback) {
        return catchingAsync(exceptionType, fallback, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when this Cffu completes exceptionally with the given exceptionType,
     * is executed with the exception from this Cffu as the argument to the supplied function, using the supplied executor.
     * Otherwise, the returned Cffu contains the same result as this Cffu.
     * <p>
     * <strong>"The exception from this Cffu"</strong> means the cause of the {@link ExecutionException}
     * thrown by {@code get()} or, if {@code get()} throws a different kind of exception, that exception itself,
     * i.e. the exception is unwrapped by {@link CompletableFutureUtils#unwrapCfException(Throwable)}.
     *
     * @param exceptionType the exception type that triggers use of {@code fallback}. The exception type is matched
     *                      against the exception from this Cffu. To avoid hiding bugs and other unrecoverable errors,
     *                      callers should prefer more specific types, avoiding {@code Throwable.class} in particular.
     * @param fallback      the Function to be called if this Cffu fails with the expected exception type.
     *                      The function's argument is the exception from this Cffu.
     * @param executor      the executor to use for asynchronous execution
     * @param <X>           the type of the exception to catch
     * @see CompletableFutureUtils#unwrapCfException(Throwable)
     * @see Futures#catching the equivalent Guava method catching()
     */
    public final <X extends Throwable> F catchingAsync(
            Class<X> exceptionType, Function<? super X, ? extends T> fallback, Executor executor) {
        return create(CompletableFutureUtils.catchingAsync(
                cf, exceptionType, nonExSwallowedFunction(fallback, false), cffuScreened(executor)));
    }

    /**
     * Returns a new Cffu that, when this Cffu completes exceptionally,
     * is executed with this Cffu's exception as the argument to the supplied function.
     * Otherwise, if this Cffu completes normally,
     * then the returned Cffu also completes normally with the same value.
     * <p>
     * Just as catching {@code Throwable} is not best practice in general, this method handles the {@code Throwable};
     * <strong>Strongly recommend</strong> using {@link #catching(Class, Function)}
     * instead in your business application.
     *
     * @param fn the function to use to compute the value of the returned Cffu
     *           if this Cffu completed exceptionally
     * @see #catching(Class, Function)
     */
    @Override
    public final F exceptionally(Function<Throwable, ? extends T> fn) {
        return create(cf.exceptionally(nonExSwallowedFunction(fn, false)));
    }

    /**
     * Returns a new Cffu that, when this Cffu completes exceptionally,
     * is executed with this Cffu's exception as the argument to the supplied function,
     * using the default executor.
     * Otherwise, if this Cffu completes normally,
     * then the returned Cffu also completes normally with the same value.
     * <p>
     * Just as catching {@code Throwable} is not best practice in general, this method handles the {@code Throwable};
     * <strong>Strongly recommend</strong> using {@link #catchingAsync(Class, Function)}
     * instead in your business application.
     *
     * @param fn the function to use to compute the value of the returned Cffu
     *           if this Cffu completed exceptionally
     * @see #catchingAsync(Class, Function)
     */
    @Override
    public final F exceptionallyAsync(Function<Throwable, ? extends T> fn) {
        return exceptionallyAsync(fn, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when this Cffu completes exceptionally,
     * is executed with this Cffu's exception as the argument to the supplied function,
     * using the supplied executor. Otherwise, if this Cffu completes normally,
     * then the returned Cffu also completes normally with the same value.
     * <p>
     * Just as catching {@code Throwable} is not best practice in general, this method handles the {@code Throwable};
     * <strong>Strongly recommend</strong> using {@link #catchingAsync(Class, Function, Executor)}
     * instead in your business application.
     *
     * @param fn       the function to use to compute the value of the returned Cffu
     *                 if this Cffu completed exceptionally
     * @param executor the executor to use for asynchronous execution
     * @see #catchingAsync(Class, Function, Executor)
     */
    @Override
    public final F exceptionallyAsync(Function<Throwable, ? extends T> fn, Executor executor) {
        return create(CompletableFutureUtils.exceptionallyAsync(cf, nonExSwallowedFunction(fn, false), cffuScreened(executor)));
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# Timeout Control Methods
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Returns a new Cffu that is completed exceptionally with a {@link TimeoutException}
     * when this Cffu is not completed before the given timeout; otherwise, the returned
     * Cffu is completed with the same successful result or exception of this Cffu.
     * <p>
     * Uses {@link #defaultExecutor()} as {@code executorWhenTimeout}.
     * <p>
     * <strong>CAUTION:</strong> This method returns a new Cffu instead of this Cffu to avoid the subsequent usage of
     * CompletableFuture's internal <strong>SINGLE-thread</strong> delay scheduler thread
     * (a {@code ScheduledThreadPoolExecutor} before Java 25, the {@code ForkJoinPool} common pool's delay scheduler
     * since Java 25); This behavior is DIFFERENT from the original CF method {@link CompletableFuture#orTimeout
     * CompletableFuture#orTimeout} and its backport method {@link #unsafeOrTimeout unsafeOrTimeout}.
     * For more information, see the Javadoc of {@link #unsafeOrTimeout unsafeOrTimeout} and the demo <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/CfDelayDysfunctionDemo.java"
     * >DelayDysfunctionDemo</a>.
     * <p>
     * When the timeout fires in that delay thread, completion of the returned Cffu is
     * handed over to the default executor. The delay-thread isolation guarantee holds only when that
     * executor runs the hand-over task on another thread. Accepting the task is not the same as
     * running it on another thread: a direct executor or {@code CallerRunsPolicy} may still run the
     * task on the delay thread, and subsequent non-async actions then also run there.
     * <p>
     * If the default executor rejects the hand-over task, the returned Cffu is completed exceptionally
     * with the rejection in the delay thread to preserve liveness. This rejection path breaks the normal
     * delay-thread isolation guarantee, so subsequent non-async actions that handle the exceptional completion
     * also run in that thread.
     *
     * @param timeout how long to wait before completing exceptionally with a TimeoutException, in units of {@code unit}
     * @param unit    a {@code TimeUnit} determining how to interpret the {@code timeout} parameter
     */
    public final F orTimeout(long timeout, TimeUnit unit) {
        checkMinimalStage();
        return create(CompletableFutureUtils.cffuOrTimeout(cf, timeout, unit, fac.defaultExecutor));
    }

    /**
     * Exceptionally completes this Cffu with a {@link TimeoutException}
     * if not otherwise completed before the given timeout.
     * <p>
     * <strong>CAUTION:</strong> This method is <strong>UNSAFE</strong>!
     * <p>
     * When the wait timed out, the subsequent non-async actions of the dependent Cffus/CompletableFutures are performed
     * in CompletableFuture's internal <strong>SINGLE-thread</strong> delay scheduler
     * (a {@code ScheduledThreadPoolExecutor} before Java 25, the {@code ForkJoinPool} common pool's delay scheduler
     * since Java 25), which also provides the delay functionality.
     * This means that the long-running subsequent non-async actions will block this scheduler thread, preventing it from
     * handling other timeouts and delays, effectively breaking CompletableFuture's timeout and delay functionality.
     * <p>
     * <strong>Strongly recommend</strong> using the safe method {@link #orTimeout(long, TimeUnit) orTimeout}
     * instead of this method. Using this method is appropriate only when:
     * <ul>
     * <li>the returned Cffu is only read explicitly(e.g. by get/join/resultNow methods),
     * <li>and/or all subsequent actions of dependent Cffus/CompletableFutures are guaranteed to execute asynchronously,
     *    e.g. the dependents are created with async methods whose executor does not run tasks on the caller thread.
     * </ul> In these cases, using this unsafe method avoids an unnecessary thread switching when timeout occurs; However,
     * these conditions are difficult to guarantee in practice, especially when the returned Cffu is used by others' codes.
     * <p>
     * Note: Before Java 21(Java 20-), {@link CompletableFuture#orTimeout CompletableFuture#orTimeout} and
     * {@link CompletableFuture#completeOnTimeout CompletableFuture#completeOnTimeout} leak if the future
     * completes exceptionally; For more information, see <a href="https://bugs.openjdk.org/browse/JDK-8303742">issue JDK-8303742</a>,
     * <a href="https://github.com/openjdk/jdk/pull/13059">PR review openjdk/jdk/13059</a>
     * and <a href="https://github.com/openjdk/jdk/commit/ded6a8131970ac2f7ae59716769e6f6bae3b809a">JDK bugfix commit</a>.
     * The cffu backport logic (for Java 20-) has merged this JDK bugfix.
     *
     * @param timeout how long to wait before completing exceptionally with a TimeoutException, in units of {@code unit}
     * @param unit    a {@code TimeUnit} determining how to interpret the {@code timeout} parameter
     * @return this Cffu
     * @see #orTimeout(long, TimeUnit)
     */
    @Contract("_, _ -> this")
    public final F unsafeOrTimeout(long timeout, TimeUnit unit) {
        checkMinimalStage();
        CompletableFutureUtils.orTimeout(cf, timeout, unit);
        return this_();
    }

    /**
     * Returns a new Cffu that is completed normally with the given value
     * when this Cffu is not completed before the given timeout; otherwise, the returned
     * Cffu is completed with the same successful result or exception of this Cffu.
     * <p>
     * Uses {@link #defaultExecutor()} as {@code executorWhenTimeout}.
     * <p>
     * <strong>CAUTION:</strong> This method returns a new Cffu instead of this Cffu to avoid the subsequent usage
     * of CompletableFuture's internal <strong>SINGLE-thread</strong> delay scheduler thread
     * (a {@code ScheduledThreadPoolExecutor} before Java 25, the {@code ForkJoinPool} common pool's delay scheduler
     * since Java 25); This behavior is DIFFERENT from the original CF method {@link CompletableFuture#completeOnTimeout
     * CompletableFuture#completeOnTimeout} and its backport method {@link #unsafeCompleteOnTimeout unsafeCompleteOnTimeout}.
     * For more information, see the Javadoc of {@link #unsafeCompleteOnTimeout unsafeCompleteOnTimeout} and the demo <a href=
     * "https://github.com/foldright/cffu/blob/2.x-dev/cffu-core/src/test/java/io/foldright/demo/CfDelayDysfunctionDemo.java"
     * >DelayDysfunctionDemo</a>.
     * <p>
     * When the timeout fires in that delay thread, completion of the returned Cffu is
     * handed over to the default executor. The delay-thread isolation guarantee holds only when that
     * executor runs the hand-over task on another thread. Accepting the task is not the same as
     * running it on another thread: a direct executor or {@code CallerRunsPolicy} may still run the
     * task on the delay thread, and subsequent non-async actions then also run there.
     * <p>
     * If the default executor rejects the hand-over task, the returned Cffu is completed exceptionally
     * with the rejection in the delay thread to preserve liveness. This rejection path breaks the normal
     * delay-thread isolation guarantee, so subsequent non-async actions that handle the exceptional completion
     * also run in that thread.
     *
     * @param value   the value to use upon timeout
     * @param timeout how long to wait before completing normally with the given value, in units of {@code unit}
     * @param unit    a {@code TimeUnit} determining how to interpret the {@code timeout} parameter
     */
    public final F completeOnTimeout(@Nullable T value, long timeout, TimeUnit unit) {
        checkMinimalStage();
        return create(CompletableFutureUtils.cffuCompleteOnTimeout(cf, value, timeout, unit, fac.defaultExecutor));
    }

    /**
     * Completes this Cffu with the given value if not otherwise completed before the given timeout.
     * <p>
     * <strong>CAUTION:</strong> This method is <strong>UNSAFE</strong>!
     * <p>
     * When the wait timed out, the subsequent non-async actions of the dependent Cffus/CompletableFutures are performed
     * in CompletableFuture's internal <strong>SINGLE-thread</strong> delay scheduler
     * (a {@code ScheduledThreadPoolExecutor} before Java 25, the {@code ForkJoinPool} common pool's delay scheduler
     * since Java 25), which also provides the delay functionality.
     * This means that the long-running subsequent non-async actions will block this scheduler thread, preventing it from
     * handling other timeouts and delays, effectively breaking CompletableFuture's timeout and delay functionality.
     * <p>
     * <strong>Strongly recommend</strong> using the safe method {@link #completeOnTimeout(Object, long, TimeUnit)
     * completeOnTimeout} instead of this method. Using this method is appropriate only when:
     * <ul>
     * <li>the returned Cffu is only read explicitly(e.g. by get/join/resultNow methods),
     * <li>and/or all subsequent actions of dependent Cffus/CompletableFutures are guaranteed to execute asynchronously,
     *    e.g. the dependents are created with async methods whose executor does not run tasks on the caller thread.
     * </ul> In these cases, using this unsafe method avoids an unnecessary thread switching when timeout occurs; However,
     * these conditions are difficult to guarantee in practice, especially when the returned Cffu is used by others' codes.
     * <p>
     * Note: Before Java 21(Java 20-), {@link CompletableFuture#orTimeout CompletableFuture#orTimeout} and
     * {@link CompletableFuture#completeOnTimeout CompletableFuture#completeOnTimeout} leak if the future
     * completes exceptionally; For more information, see <a href="https://bugs.openjdk.org/browse/JDK-8303742">issue JDK-8303742</a>,
     * <a href="https://github.com/openjdk/jdk/pull/13059">PR review openjdk/jdk/13059</a>
     * and <a href="https://github.com/openjdk/jdk/commit/ded6a8131970ac2f7ae59716769e6f6bae3b809a">JDK bugfix commit</a>.
     * The cffu backport logic (for Java 20-) has merged this JDK bugfix.
     *
     * @param value   the value to use upon timeout
     * @param timeout how long to wait before completing normally with the given value, in units of {@code unit}
     * @param unit    a {@code TimeUnit} determining how to interpret the {@code timeout} parameter
     * @return this Cffu
     * @see #completeOnTimeout(Object, long, TimeUnit)
     */
    @Contract("_, _, _ -> this")
    public final F unsafeCompleteOnTimeout(@Nullable T value, long timeout, TimeUnit unit) {
        checkMinimalStage();
        CompletableFutureUtils.completeOnTimeout(cf, value, timeout, unit);
        return this_();
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# Advanced Methods (compose* and handle-like methods)
    //
    // NOTE about advanced meaning:
    //   - `compose` methods, input function argument returns CompletionStage
    //   - handle the successful and failed result together(handle*/whenComplete*/peek*)
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Returns a new Cffu that is completed with the same value
     * as the CompletionStage returned by the given function.
     * <p>
     * When this Cffu completes normally, the given function is invoked
     * with this Cffu's result as the argument, returning another CompletionStage.
     * When that stage completes normally, the Cffu returned by this method
     * is completed with the same value.
     * <p>
     * To ensure progress, the supplied function must arrange eventual completion of its result.
     * <p>
     * This method is analogous to {@link java.util.Optional#flatMap Optional.flatMap} and
     * {@link java.util.stream.Stream#flatMap Stream.flatMap}.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param fn  the function to use to compute another CompletionStage
     * @param <U> the type of the returned Cffu's result
     */
    @Override
    public final <U> Cffu<U> thenCompose(Function<? super T, ? extends CompletionStage<U>> fn) {
        return createCffu(cf.thenCompose(fn));
    }

    /**
     * Returns a new Cffu that is completed with the same value as the CompletionStage
     * returned by the given function, executed using the default executor.
     * <p>
     * When this Cffu completes normally, the given function is invoked with this Cffu's result as the argument,
     * returning another CompletionStage.  When that stage completes normally,
     * the Cffu returned by this method is completed with the same value.
     * <p>
     * To ensure progress, the supplied function must arrange eventual completion of its result.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param fn  the function to use to compute another CompletionStage
     * @param <U> the type of the returned Cffu's result
     */
    @Override
    public final <U> Cffu<U> thenComposeAsync(Function<? super T, ? extends CompletionStage<U>> fn) {
        return thenComposeAsync(fn, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that is completed with the same value as the CompletionStage
     * returned by the given function, executed using the supplied executor.
     * <p>
     * When this Cffu completes normally, the given function is invoked with this Cffu's result as the argument,
     * returning another CompletionStage.  When that stage completes normally,
     * the Cffu returned by this method is completed with the same value.
     * <p>
     * To ensure progress, the supplied function must arrange eventual completion of its result.
     * <p>
     * See the {@link CompletionStage} documentation for rules covering exceptional completion.
     *
     * @param fn       the function to use to compute another CompletionStage
     * @param executor the executor to use for asynchronous execution
     * @param <U>      the type of the returned Cffu's result
     */
    @Override
    public final <U> Cffu<U> thenComposeAsync(Function<? super T, ? extends CompletionStage<U>> fn, Executor executor) {
        return createCffu(cf.thenComposeAsync(fn, cffuScreened(executor)));
    }

    /**
     * Returns a new Cffu that, when this Cffu completes exceptionally with the given exceptionType,
     * is composed using the results of the supplied function applied to the exception from this Cffu.
     * <p>
     * <strong>"The exception from this Cffu"</strong> means the cause of the {@link ExecutionException}
     * thrown by {@code get()} or, if {@code get()} throws a different kind of exception, that exception itself,
     * i.e. the exception is unwrapped by {@link CompletableFutureUtils#unwrapCfException(Throwable)}.
     *
     * @param exceptionType the exception type that triggers use of {@code fallback}. The exception type is matched
     *                      against the exception from this Cffu. To avoid hiding bugs and other unrecoverable errors,
     *                      callers should prefer more specific types, avoiding {@code Throwable.class} in particular.
     * @param fallback      the Function to be called if this Cffu fails with the expected exception type.
     *                      The function's argument is the exception from this Cffu.
     * @param <X>           the type of the exception to catch
     * @see CompletableFutureUtils#unwrapCfException(Throwable)
     * @see Futures#catchingAsync the equivalent Guava method catchingAsync()
     */
    public final <X extends Throwable> F catchingCompose(
            Class<X> exceptionType, Function<? super X, ? extends CompletionStage<T>> fallback) {
        return create(CompletableFutureUtils.catchingCompose(cf, exceptionType, nonExSwallowedFunction(fallback, false)));
    }

    /**
     * Returns a new Cffu that, when this Cffu completes exceptionally with the given exceptionType, is composed using
     * the results of the supplied function applied to the exception from this Cffu using the default executor.
     * <p>
     * <strong>"The exception from this Cffu"</strong> means the cause of the {@link ExecutionException}
     * thrown by {@code get()} or, if {@code get()} throws a different kind of exception, that exception itself,
     * i.e. the exception is unwrapped by {@link CompletableFutureUtils#unwrapCfException(Throwable)}.
     *
     * @param exceptionType the exception type that triggers use of {@code fallback}. The exception type is matched
     *                      against the exception from this Cffu. To avoid hiding bugs and other unrecoverable errors,
     *                      callers should prefer more specific types, avoiding {@code Throwable.class} in particular.
     * @param fallback      the Function to be called if this Cffu fails with the expected exception type.
     *                      The function's argument is the exception from this Cffu.
     * @param <X>           the type of the exception to catch
     * @see CompletableFutureUtils#unwrapCfException(Throwable)
     * @see Futures#catchingAsync the equivalent Guava method catchingAsync()
     */
    public final <X extends Throwable> F catchingComposeAsync(
            Class<X> exceptionType, Function<? super X, ? extends CompletionStage<T>> fallback) {
        return catchingComposeAsync(exceptionType, fallback, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when this Cffu completes exceptionally with the given exceptionType, is composed using
     * the results of the supplied function applied to the exception from this Cffu, using the supplied executor.
     * <p>
     * <strong>"The exception from this Cffu"</strong> means the cause of the {@link ExecutionException}
     * thrown by {@code get()} or, if {@code get()} throws a different kind of exception, that exception itself,
     * i.e. the exception is unwrapped by {@link CompletableFutureUtils#unwrapCfException(Throwable)}.
     *
     * @param exceptionType the exception type that triggers use of {@code fallback}. The exception type is matched
     *                      against the exception from this Cffu. To avoid hiding bugs and other unrecoverable errors,
     *                      callers should prefer more specific types, avoiding {@code Throwable.class} in particular.
     * @param fallback      the Function to be called if this Cffu fails with the expected exception type.
     *                      The function's argument is the exception from this Cffu.
     * @param executor      the executor to use for asynchronous execution
     * @param <X>           the type of the exception to catch
     * @see CompletableFutureUtils#unwrapCfException(Throwable)
     * @see Futures#catchingAsync the equivalent Guava method catchingAsync()
     */
    public final <X extends Throwable> F catchingComposeAsync(
            Class<X> exceptionType, Function<? super X, ? extends CompletionStage<T>> fallback, Executor executor) {
        return create(CompletableFutureUtils.catchingComposeAsync(
                cf, exceptionType, nonExSwallowedFunction(fallback, false), cffuScreened(executor)));
    }

    /**
     * Returns a new Cffu that, when this Cffu completes exceptionally,
     * is composed using the results of the supplied function applied to this Cffu's exception.
     * <p>
     * Just as catching {@code Throwable} is not best practice in general, this method handles the {@code Throwable};
     * <strong>Strongly recommend</strong> using {@link #catchingCompose(Class, Function)}
     * instead in your business application.
     *
     * @param fn the function to use to compute the returned CompletionStage
     *           if this CompletionStage completed exceptionally
     * @see #catchingCompose(Class, Function)
     */
    @Override
    public final F exceptionallyCompose(Function<Throwable, ? extends CompletionStage<T>> fn) {
        return create(CompletableFutureUtils.exceptionallyCompose(cf, nonExSwallowedFunction(fn, false)));
    }

    /**
     * Returns a new Cffu that, when this Cffu completes exceptionally,
     * is composed using the results of the supplied function applied to this Cffu's exception,
     * using the default executor.
     * <p>
     * Just as catching {@code Throwable} is not best practice in general, this method handles the {@code Throwable};
     * <strong>Strongly recommend</strong> using {@link #catchingComposeAsync(Class, Function)}
     * instead in your business application.
     *
     * @param fn the function to use to compute the returned CompletionStage
     *           if this Cffu completed exceptionally
     * @see #catchingComposeAsync(Class, Function)
     */
    @Override
    public final F exceptionallyComposeAsync(Function<Throwable, ? extends CompletionStage<T>> fn) {
        return exceptionallyComposeAsync(fn, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when this Cffu completes exceptionally,
     * is composed using the results of the supplied function applied to this Cffu's exception,
     * using the supplied executor.
     * <p>
     * Just as catching {@code Throwable} is not best practice in general, this method handles the {@code Throwable};
     * <strong>Strongly recommend</strong> using {@link #catchingComposeAsync(Class, Function, Executor)}
     * instead in your business application.
     *
     * @param fn       the function to use to compute the returned CompletionStage
     *                 if this Cffu completed exceptionally
     * @param executor the executor to use for asynchronous execution
     * @see #catchingComposeAsync(Class, Function, Executor)
     */
    @Override
    public final F exceptionallyComposeAsync(Function<Throwable, ? extends CompletionStage<T>> fn, Executor executor) {
        return create(CompletableFutureUtils.exceptionallyComposeAsync(cf, nonExSwallowedFunction(fn, false), cffuScreened(executor)));
    }

    /**
     * Returns a new Cffu that, when this cffu completes either normally or exceptionally,
     * is executed with this cffu's result and exception as arguments to the supplied function.
     * <p>
     * When this cffu is complete, the given function is invoked with the result (or {@code null} if none)
     * and the exception (or {@code null} if none) of this cffu as arguments,
     * and the function's result is used to complete the returned cffu.
     *
     * @param fn  the function to use to compute the value of the returned Cffu
     * @param <U> the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `peek`")
    @Override
    public final <U> Cffu<U> handle(BiFunction<? super T, Throwable, ? extends U> fn) {
        return createCffu(cf.handle(nonExSwallowedBiFunction(fn, false)));
    }

    /**
     * Returns a new Cffu that, when this cffu completes either normally or exceptionally,
     * is executed using the default executor,
     * with this cffu's result and exception as arguments to the supplied function.
     * <p>
     * When this Cffu is complete, the given function is invoked with the result (or {@code null} if none)
     * and the exception (or {@code null} if none) of this Cffu as arguments,
     * and the function's result is used to complete the returned Cffu.
     *
     * @param fn  the function to use to compute the value of the returned Cffu
     * @param <U> the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `peekAsync`")
    @Override
    public final <U> Cffu<U> handleAsync(BiFunction<? super T, Throwable, ? extends U> fn) {
        return handleAsync(fn, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu that, when this cffu completes either normally or exceptionally,
     * is executed using the supplied executor, with this cffu's result and exception
     * as arguments to the supplied function.
     * <p>
     * When this cffu is complete, the given function is invoked with the result (or {@code null} if none)
     * and the exception (or {@code null} if none) of this cffu as arguments,
     * and the function's result is used to complete the returned cffu.
     *
     * @param fn       the function to use to compute the value of the returned cffu
     * @param executor the executor to use for asynchronous execution
     * @param <U>      the function's return type
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `peekAsync`")
    @Override
    public final <U> Cffu<U> handleAsync(BiFunction<? super T, Throwable, ? extends U> fn, Executor executor) {
        return createCffu(cf.handleAsync(nonExSwallowedBiFunction(fn, false), cffuScreened(executor)));
    }

    /**
     * Returns a new Cffu with the same result or exception as this Cffu,
     * that executes the given action when this Cffu completes.
     * <p>
     * When this Cffu is complete, the given action is invoked with the result (or {@code null} if none)
     * and the exception (or {@code null} if none) of this Cffu as arguments.
     * The returned Cffu is completed when the action returns.
     * <p>
     * Unlike method {@link #handle handle}, this method is not designed to translate completion outcomes,
     * so the supplied action should not throw an exception. However, if it does, the following rules apply:
     * if this Cffu completed normally but the supplied action throws an exception,
     * then the returned Cffu completes exceptionally with the supplied action's exception.
     * Or, if this Cffu completed exceptionally and the supplied action throws an exception,
     * then the returned Cffu completes exceptionally with this Cffu's exception.
     *
     * @param action the action to perform
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `peek`")
    @Override
    public final F whenComplete(BiConsumer<? super T, ? super Throwable> action) {
        return create(cf.whenComplete(nonExSwallowedWrapForJava8(action)));
    }

    private static <T> BiConsumer<? super T, ? super Throwable> nonExSwallowedWrapForJava8(
            BiConsumer<? super T, ? super Throwable> action) {
        // In Java 8, CompletableFuture.whenComplete silently swallows exceptions thrown by the action.
        // In Java 9+, exceptions are properly propagated by being added as suppressed exceptions to the original.
        if (IS_JAVA9_PLUS) return action;
        else return nonExSwallowedBiConsumer(action, true);
    }

    /**
     * Returns a new Cffu with the same result or exception as this Cffu,
     * that executes the given action using the default executor when this Cffu completes.
     * <p>
     * When this Cffu is complete, the given action is invoked with the result (or {@code null} if none)
     * and the exception (or {@code null} if none) of this Cffu as arguments.
     * The returned Cffu is completed when the action returns.
     * <p>
     * Unlike method {@link #handleAsync(BiFunction) handleAsync}, this method is not designed to
     * translate completion outcomes, so the supplied action should not throw an exception.
     * However, if it does, the following rules apply:
     * If this Cffu completed normally but the supplied action throws an exception,
     * then the returned Cffu completes exceptionally with the supplied action's exception.
     * Or, if this Cffu completed exceptionally and the supplied action throws an exception,
     * then the returned Cffu completes exceptionally with this Cffu's exception.
     *
     * @param action the action to perform
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `peekAsync`")
    @Override
    public final F whenCompleteAsync(BiConsumer<? super T, ? super Throwable> action) {
        return whenCompleteAsync(action, fac.defaultExecutor);
    }

    /**
     * Returns a new Cffu with the same result or exception as this Cffu,
     * that executes the given action using the supplied executor when this Cffu completes.
     * <p>
     * When this Cffu is complete, the given action is invoked with the result (or {@code null} if none)
     * and the exception (or {@code null} if none) of this Cffu as arguments.
     * The returned Cffu is completed when the action returns.
     * <p>
     * Unlike method {@link #handleAsync(BiFunction, Executor) handleAsync}, this method is not designed to
     * translate completion outcomes, so the supplied action should not throw an exception.
     * However, if it does, the following rules apply:
     * If this Cffu completed normally but the supplied action throws an exception,
     * then the returned Cffu completes exceptionally with the supplied action's exception.
     * Or, if this Cffu completed exceptionally and the supplied action throws an exception,
     * then the returned Cffu completes exceptionally with this Cffu's exception.
     *
     * @param action   the action to perform
     * @param executor the executor to use for asynchronous execution
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `peekAsync`")
    @Override
    public final F whenCompleteAsync(BiConsumer<? super T, ? super Throwable> action, Executor executor) {
        return create(cf.whenCompleteAsync(nonExSwallowedWrapForJava8(action), cffuScreened(executor)));
    }

    /**
     * Peeks the result by executing the given action when this cffu completes, returns this cffu.
     * <p>
     * When this cffu is complete, the given action is invoked with the result(or {@code null} if none)
     * and the exception (or {@code null} if none) of this cffu as arguments.
     * <p>
     * <strong>NOTE:</strong> When using {@link #whenComplete(BiConsumer)},
     * if the input stage completes normally but the supplied action throws an exception, the returned Cffu will contain
     * a <strong>DIFFERENT</strong> result than the input stage. This subtle behavior of {@code whenComplete} can lead to
     * bugs when you only want to <strong>peek</strong> at the stage's result (e.g. for logging) without modifying it.<br>
     * In contrast, this {@code peek} method guarantees that the returned Cffu (which is the input stage)
     * will maintain its original result, regardless of whether the supplied action throws an exception or not.
     * <p>
     * <strong>CAUTION:</strong> Since this method returns the input stage directly, the execution order between
     * the given action and other actions added to the input stage cannot be guaranteed. The given action must
     * be treated as "fire and forget" - do not make any assumptions about timing or execution sequence.
     * <p>
     * Unlike method {@link #handle(BiFunction)} and like method {@link #whenComplete(BiConsumer)},
     * this method is not designed to translate completion outcomes.
     *
     * @param action the action to perform
     * @return this Cffu
     * @see #whenComplete(BiConsumer)
     * @see java.util.stream.Stream#peek(Consumer)
     */
    @Contract("_ -> this")
    public final F peek(BiConsumer<? super T, ? super Throwable> action) {
        CompletableFutureUtils.peek(cf, action);
        return this_();
    }

    /**
     * Peeks the result by executing the given action using the default executor
     * when this cffu completes, returns this cffu.
     * <p>
     * When this cffu is complete, the given action is invoked with the result(or {@code null} if none)
     * and the exception (or {@code null} if none) of this cffu as arguments.
     * <p>
     * <strong>NOTE:</strong> When using {@link #whenCompleteAsync(BiConsumer)},
     * if the input stage completes normally but the supplied action throws an exception, the returned Cffu will contain
     * a <strong>DIFFERENT</strong> result than the input stage. This subtle behavior of {@code whenComplete} can lead to
     * bugs when you only want to <strong>peek</strong> at the stage's result (e.g. for logging) without modifying it.<br>
     * In contrast, this {@code peekAsync} method guarantees that the returned Cffu (which is the input stage)
     * will maintain its original result, regardless of whether the supplied action throws an exception or not.
     * <p>
     * <strong>CAUTION:</strong> Since this method returns the input stage directly, the execution order between
     * the given action and other actions added to the input stage cannot be guaranteed. The given action must
     * be treated as "fire and forget" - do not make any assumptions about timing or execution sequence.
     * <p>
     * Unlike method {@link #handleAsync(BiFunction)} and like method {@link #whenCompleteAsync(BiConsumer)},
     * this method is not designed to translate completion outcomes.
     *
     * @param action the action to perform
     * @return this Cffu
     * @see #whenCompleteAsync(BiConsumer)
     * @see java.util.stream.Stream#peek(Consumer)
     */
    @Contract("_ -> this")
    public final F peekAsync(BiConsumer<? super T, ? super Throwable> action) {
        return peekAsync(action, fac.defaultExecutor);
    }

    /**
     * Peeks the result by executing the given action using the supplied executor
     * when this cffu completes, returns this cffu.
     * <p>
     * When this cffu is complete, the given action is invoked with the result(or {@code null} if none)
     * and the exception (or {@code null} if none) of this cffu as arguments.
     * <p>
     * <strong>NOTE:</strong> When using {@link #whenCompleteAsync(BiConsumer, Executor)},
     * if the input stage completes normally but the supplied action throws an exception, the returned Cffu will contain
     * a <strong>DIFFERENT</strong> result than the input stage. This subtle behavior of {@code whenComplete} can lead to
     * bugs when you only want to <strong>peek</strong> at the stage's result (e.g. for logging) without modifying it.<br>
     * In contrast, this {@code peekAsync} method guarantees that the returned Cffu (which is the input stage)
     * will maintain its original result, regardless of whether the supplied action throws an exception or not.
     * <p>
     * <strong>CAUTION:</strong> Since this method returns the input stage directly, the execution order between
     * the given action and other actions added to the input stage cannot be guaranteed. The given action must
     * be treated as "fire and forget" - do not make any assumptions about timing or execution sequence.
     * <p>
     * Unlike method {@link #handleAsync(BiFunction, Executor)} and like method {@link
     * #whenCompleteAsync(BiConsumer, Executor)}, this method is not designed to translate completion outcomes.
     *
     * @param action the action to perform
     * @return this Cffu
     * @see #whenCompleteAsync(BiConsumer, Executor)
     * @see java.util.stream.Stream#peek(Consumer)
     */
    @Contract("_, _ -> this")
    public final F peekAsync(BiConsumer<? super T, ? super Throwable> action, Executor executor) {
        CompletableFutureUtils.peekAsync(cf, action, cffuScreened(executor));
        return this_();
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# Read(explicitly) Methods
    //
    //    - get()               // BLOCKING!
    //    - get(timeout, unit)  // BLOCKING!
    //    - join()              // BLOCKING!
    //    - join(timeout, unit) // BLOCKING!
    //    - getNow(T valueIfAbsent)
    //    - getSuccessNow(T valueIfNotSuccess)
    //    - resultNow()
    //    - exceptionNow()
    //
    //    - isDone()
    //    - isCompletedExceptionally()
    //    - isCancelled()
    //    - state()
    //    - cffuState()
    //
    // NOTE about ExecutionException or CompletionException when the computation threw an exception:
    //   - get methods throw ExecutionException(checked exception)
    //     these methods exists in `Future` interface since Java 5
    //   - getNow/join throw CompletionException(unchecked exception),
    //     these methods exists in `CompletableFuture` since Java 8
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Waits if necessary for the computation to complete, and then retrieves its result.
     *
     * @return the computed result
     * @throws CancellationException if the computation was cancelled
     * @throws ExecutionException    if the computation threw an exception
     * @throws InterruptedException  if the current thread was interrupted while waiting
     */
    @Blocking
    @Override
    public final @Nullable T get() throws InterruptedException, ExecutionException {
        checkMinimalStage();
        return cf.get();
    }

    /**
     * Waits if necessary for at most the given time for the computation to complete,
     * and then retrieves its result, if available.
     *
     * @param timeout the maximum time to wait
     * @param unit    the time unit of the timeout argument
     * @return the computed result
     * @throws CancellationException if the computation was cancelled
     * @throws ExecutionException    if the computation threw an exception
     * @throws InterruptedException  if the current thread was interrupted while waiting
     * @throws TimeoutException      if the wait timed out
     */
    @Blocking
    @Override
    public final @Nullable T get(long timeout, TimeUnit unit) throws InterruptedException, ExecutionException, TimeoutException {
        checkMinimalStage();
        return cf.get(timeout, unit);
    }

    /**
     * Returns the result value when complete, or throws an (unchecked) exception if completed exceptionally.
     * <p>
     * To better conform with the use of common functional forms, if a computation involved in the completion
     * of this Cffu threw an exception, this method throws an (unchecked) {@link CompletionException}
     * with the underlying exception as its cause.
     *
     * @return the result value
     * @throws CancellationException if the computation was cancelled
     * @throws CompletionException   if this future completed exceptionally
     *                               or a completion computation threw an exception
     */
    @Blocking
    public final @Nullable T join() {
        checkMinimalStage();
        return cf.join();
    }

    /**
     * Waits if necessary for at most the given time for the computation to complete,
     * and then retrieves its result value when complete, or throws an (unchecked) exception if completed exceptionally.
     * <p>
     * <strong>CAUTION:</strong> if the wait timed out, this method throws an (unchecked) {@link CompletionException}
     * with the {@link TimeoutException} as its cause;
     * NOT throws a (checked) {@link TimeoutException} like {@link #get(long, TimeUnit)}.
     * <p>
     * <strong>NOTE:</strong> Calling this method
     * <p>
     * {@code result = cffu.join(timeout, unit);}
     * <p>
     * is the same as:
     *
     * <pre>{@code result = cffu.copy() // defensive copy to avoid writing this cffu unexpectedly
     *     .orTimeout(timeout, unit)
     *     .join();}</pre>
     *
     * @param timeout the maximum time to wait
     * @param unit    the time unit of the timeout argument
     * @return the result value
     * @throws CancellationException if the computation was cancelled
     * @throws CompletionException   if this future completed exceptionally
     *                               or a completion computation threw an exception
     *                               or the wait timed out (with the {@code TimeoutException} as its cause)
     * @see #orTimeout(long, TimeUnit)
     */
    @Blocking
    public final @Nullable T join(long timeout, TimeUnit unit) {
        checkMinimalStage();
        return CompletableFutureUtils.join(cf, timeout, unit);
    }

    /**
     * Returns the result value (or throws any encountered exception) if completed,
     * else returns the given valueIfAbsent.
     *
     * @param valueIfAbsent the value to return if not completed
     * @return the result value, if completed, else the given valueIfAbsent
     * @throws CancellationException if the computation was cancelled
     * @throws CompletionException   if this future completed exceptionally
     *                               or a completion computation threw an exception
     * @see #getSuccessNow(Object)
     */
    @Contract(pure = true)
    public final @Nullable T getNow(@Nullable T valueIfAbsent) {
        checkMinimalStage();
        return cf.getNow(valueIfAbsent);
    }

    /**
     * Returns the result value if completed normally, else returns the given valueIfNotSuccess.
     * <p>
     * This method is guaranteed not to throw {@link CompletionException}, {@link ExecutionException},
     * {@link CancellationException} and {@link IllegalStateException}.
     *
     * @param valueIfNotSuccess the value to return if not completed normally
     * @return the result value, if completed normally, else the given valueIfNotSuccess
     */
    @Contract(pure = true)
    public final @Nullable T getSuccessNow(@Nullable T valueIfNotSuccess) {
        checkMinimalStage();
        return CompletableFutureUtils.getSuccessNow(cf, valueIfNotSuccess);
    }

    /**
     * Returns the computed result, without waiting.
     * <p>
     * This method is for cases where the caller knows that the task has already completed normally,
     * e.g. when filtering a stream of Future objects for the successful tasks
     * and using a mapping operation to obtain a stream of results.
     *
     * <pre>{@code results = futures.stream()
     *     .filter(f -> f.state() == Future.State.SUCCESS)
     *     .map(Future::resultNow)
     *     .toList();}</pre>
     *
     * @return the computed result
     * @throws IllegalStateException if the task has not completed, or the task did not complete with a result
     */
    @Contract(pure = true)
    @Override
    public final @Nullable T resultNow() {
        checkMinimalStage();
        return CompletableFutureUtils.resultNow(cf);
    }

    /**
     * Returns the exception thrown by the task, without waiting.
     * <p>
     * This method is for cases where the caller knows that the task has already completed with an exception.
     *
     * @return the exception thrown by the task
     * @throws IllegalStateException if the task has not completed, the task completed normally,
     *                               or the task was cancelled
     * @see #getSuccessNow(Object)
     */
    @Contract(pure = true)
    @Override
    public final Throwable exceptionNow() {
        checkMinimalStage();
        return CompletableFutureUtils.exceptionNow(cf);
    }

    /**
     * Returns {@code true} if this task completed.
     * <p>
     * Completion may be due to normal termination, an exception, or cancellation -- in all of these cases,
     * this method will return {@code true}.
     *
     * @return {@code true} if this task completed
     */
    @Contract(pure = true)
    @Override
    public final boolean isDone() {
        checkMinimalStage();
        return cf.isDone();
    }

    /**
     * Returns {@code true} if this Cffu completed exceptionally, in any way.
     * Possible causes include cancellation, explicit invocation of {@code completeExceptionally},
     * and abrupt termination of a CompletionStage action.
     *
     * @return {@code true} if this Cffu completed exceptionally
     */
    @Contract(pure = true)
    public final boolean isCompletedExceptionally() {
        checkMinimalStage();
        return cf.isCompletedExceptionally();
    }

    /**
     * Returns {@code true} if this Cffu was cancelled before it completed normally.
     *
     * @return {@code true} if this Cffu was cancelled
     * before it completed normally
     */
    @Contract(pure = true)
    @Override
    public final boolean isCancelled() {
        checkMinimalStage();
        return cf.isCancelled();
    }

    /**
     * Returns the computation state. This method does not provide Java version compatibility logic;
     * For {@code Java 18-}, use {@link #cffuState()} instead.
     * <p>
     * <strong>NOTE:</strong> Both {@link CompletableFuture#state} method and its return type
     * {@link Future.State} were introduced in {@code Java 19}. The dependency on the new return type
     * makes it IMPOSSIBLE to provide backward compatibility through the {@code Cffu} wrapper.
     *
     * @return the computation state
     * @see #cffuState()
     */
    @Contract(pure = true)
    @Override
    public final Future.State state() {
        checkMinimalStage();
        return cf.state();
    }

    /**
     * Returns the computation state ({@link CffuState}). This method provides equivalent functionality to
     * {@link CompletableFuture#state()} with backwards compatibility for {@code Java 18-}.
     *
     * @return the computation state
     */
    @Contract(pure = true)
    public final CffuState cffuState() {
        checkMinimalStage();
        return CompletableFutureUtils.state(cf);
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# Write Methods
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * If not already completed, sets the value returned by {@link #get()} and related methods to the given value.
     *
     * @param value the result value
     * @return {@code true} if this invocation caused this Cffu to transition to a completed state, else {@code false}
     */
    public final boolean complete(@Nullable T value) {
        checkMinimalStage();
        return cf.complete(value);
    }

    /**
     * Completes this Cffu with the result of the given Supplier function invoked
     * from an asynchronous task using the default executor.
     *
     * @param supplier a function returning the value to be used to complete this Cffu
     * @return this Cffu
     */
    @Contract("_ -> this")
    public final F completeAsync(Supplier<? extends T> supplier) {
        return completeAsync(supplier, fac.defaultExecutor);
    }

    /**
     * Completes this Cffu with the result of the given Supplier function invoked
     * from an asynchronous task using the supplied executor.
     *
     * @param supplier a function returning the value to be used to complete this Cffu
     * @param executor the executor to use for asynchronous execution
     * @return this Cffu
     */
    @Contract("_, _ -> this")
    public final F completeAsync(Supplier<? extends T> supplier, Executor executor) {
        checkMinimalStage();
        // NOTE: do NOT translate (ad hoc input) executor to screened executor; same as CompletableFuture.completeAsync
        CompletableFutureUtils.completeAsync(cf, supplier, cffuUnscreened(executor));
        return this_();
    }

    /**
     * If not already completed, causes invocations of {@link #get()} and related methods to throw the given exception.
     *
     * @param ex the exception
     * @return {@code true} if this invocation caused this Cffu to transition to a completed state, else {@code false}
     */
    public final boolean completeExceptionally(Throwable ex) {
        checkMinimalStage();
        return cf.completeExceptionally(ex);
    }

    /**
     * If not already completed, completes this Cffu with the exception result
     * of the given Supplier function invoked from an asynchronous task using the default executor.
     *
     * @param supplier a function returning the value to be used to complete this Cffu
     * @return this Cffu
     */
    @Contract("_ -> this")
    public final F completeExceptionallyAsync(Supplier<? extends Throwable> supplier) {
        return completeExceptionallyAsync(supplier, fac.defaultExecutor);
    }

    /**
     * If not already completed, completes this Cffu with the exception result
     * of the given Supplier function invoked from an asynchronous task using the supplied executor.
     *
     * @param supplier a function returning the value to be used to complete this Cffu
     * @param executor the executor to use for asynchronous execution
     * @return this Cffu
     */
    @Contract("_, _ -> this")
    public final F completeExceptionallyAsync(Supplier<? extends Throwable> supplier, Executor executor) {
        checkMinimalStage();
        // NOTE: do NOT translate (ad hoc input) executor to screened executor; same as CompletableFuture.completeAsync
        CompletableFutureUtils.completeExceptionallyAsync(cf, supplier, cffuUnscreened(executor));
        return this_();
    }

    /**
     * If not already completed, completes this Cffu with a {@link CancellationException}.
     * Dependent Cffus that have not already completed will also complete exceptionally,
     * with a {@link CompletionException} caused by this {@code CancellationException}.
     *
     * @param mayInterruptIfRunning this value has no effect in this implementation
     *                              because interrupts are not used to control processing.
     * @return {@code true} if this task is now cancelled
     */
    @Override
    public final boolean cancel(boolean mayInterruptIfRunning) {
        checkMinimalStage();
        return cf.cancel(mayInterruptIfRunning);
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# Re-Config Methods
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Returns a new Cffu that is completed normally with the same value as this Cffu when it completes normally.
     * If this Cffu completes exceptionally, then the returned Cffu completes exceptionally
     * with a CompletionException with this exception as cause. The behavior is equivalent to {@code thenApply(x -> x)}.
     * This method may be useful as a form of "defensive copying", to prevent clients from completing,
     * while still being able to arrange dependent actions.
     */
    @CheckReturnValue(explanation = "should use the returned stage; otherwise, the new stage is discarded")
    @Contract(pure = true)
    public final F copy() {
        return create(CompletableFutureUtils.copy(cf));
    }

    /**
     * Returns a {@link CompletableFuture} maintaining the same completion properties as this Cffu.
     * <p>
     * Calling this method is same as calling the {@link CompletableFuture#toCompletableFuture()} method
     * of the underlying CompletableFuture: {@code underlyingCf.toCompletableFuture()}.
     * If you need the underlying CompletableFuture instance, call method {@link #cffuUnwrap()}.
     *
     * @return the CompletableFuture
     */
    @CheckReturnValue(explanation = "should use the returned CompletableFuture; otherwise, the new stage is discarded")
    @Contract(pure = true)
    @Override
    public final CompletableFuture<T> toCompletableFuture() {
        return cf.toCompletableFuture();
    }

    /**
     * Returns a new CompletionStage that is completed normally with the same value
     * as this Cffu when it completes normally, and cannot be independently completed
     * or otherwise used in ways not defined by the methods of interface {@link CompletionStage}.
     * If this Cffu completes exceptionally, then the returned CompletionStage completes
     * exceptionally with a CompletionException with this exception as cause.
     * <p>
     * demo code about re-config methods of Cffu:
     *
     * <pre>{@code cffu2 = cffu
     *     .withDefaultExecutor(executor2) // reset to use executor2
     *     .minimalCompletionStage();      // restrict to methods of CompletionStage}</pre>
     * <p>
     * <strong>CAUTION:</strong> if run on old Java 8 (which does not support *minimal* CompletionStage),
     * this method just returns a *normal* Cffu instance which is NOT a *minimal* CompletionStage.
     */
    @CheckReturnValue(explanation = "should use the returned CompletionStage; otherwise, the new stage is discarded")
    @Contract(pure = true)
    public final CompletionStage<T> minimalCompletionStage() {
        return create(fac, true, (CompletableFuture<T>) CompletableFutureUtils.minimalCompletionStage(cf));
    }

    /**
     * Returns a new Cffu with the given defaultExecutor.
     * <p>
     * Note: The provided defaultExecutor will only affect subsequent newly created Cffu instances,
     * and will not affect this Cffu instance.
     * <p>
     * demo code about re-config methods of Cffu:
     *
     * <pre>{@code cffu2 = cffu
     *     .withDefaultExecutor(executor2) // reset to use executor2
     *     .minimalCompletionStage();      // restrict to methods of CompletionStage}</pre>
     *
     * @see #minimalCompletionStage()
     */
    @CheckReturnValue(explanation = "should use the returned stage; otherwise, the new stage is discarded")
    @Contract(pure = true)
    public final F withDefaultExecutor(Executor defaultExecutor) {
        return withCffuFactory(fac.withDefaultExecutor(defaultExecutor));
    }

    /**
     * Returns a new Cffu with the given CffuFactory(contained configuration).
     * <p>
     * Note: The provided CffuFactory configuration will only affect subsequent newly created Cffu instances,
     * and will not affect this Cffu instance.
     * <p>
     * demo code about re-config methods of Cffu:
     *
     * <pre>{@code cffu2 = cffu
     *     .withCffuFactory(cffuFactory2) // reset to use config from cffuFactory2
     *     .minimalCompletionStage();     // restrict to methods of CompletionStage}</pre>
     *
     * @param cffuFactory cffuFactory contained configuration
     * @see #minimalCompletionStage()
     */
    @CheckReturnValue(explanation = "should use the returned stage; otherwise, the new stage is discarded")
    @Contract(pure = true)
    public final F withCffuFactory(CffuFactory cffuFactory) {
        // NOTE: Copy the underlying cf to ensure this method/with* methods create a new Cffu instance with NEW cf instance,
        //       preventing modifications/write methods to the new returned Cffu instance from affecting this Cffu in surprise
        return create(cffuFactory, isMinimalStage, copy0(cf));
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# Getter Methods of Cffu properties
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Returns the default Executor used for async methods that do not specify an Executor.
     * Config from the {@link CffuFactory#defaultExecutor()},
     * and can re-configured by {@link #withCffuFactory(CffuFactory)}.
     *
     * @return the default executor
     * @see CffuFactory#defaultExecutor()
     * @see CffuFactory#builder(Executor)
     * @see #cffuFactory()
     */
    @Contract(pure = true)
    public final Executor defaultExecutor() {
        return fac.defaultExecutor();
    }

    /**
     * Returns the {@link CffuFactory} of this Cffu.
     * This can be re-configured by {@link #withCffuFactory(CffuFactory)}.
     *
     * @return the CffuFactory
     * @see #defaultExecutor()
     */
    @Contract(pure = true)
    public final CffuFactory cffuFactory() {
        return fac;
    }

    /**
     * Returns {@code forbidObtrudeMethods} or not.
     * This can be re-configured by {@link #withCffuFactory(CffuFactory)}.
     *
     * @see CffuFactoryBuilder#forbidObtrudeMethods(boolean)
     */
    @Contract(pure = true)
    public final boolean forbidObtrudeMethods() {
        return fac.forbidObtrudeMethods;
    }

    /**
     * Returns whether is a {@code minimal stage} or not.
     * <p>
     * create a {@code minimal stage} by below methods:
     * <ul>
     * <li>{@link CffuFactory#completedStage(Object)}
     * <li>{@link CffuFactory#failedStage(Throwable)}
     * <li>{@link #minimalCompletionStage()}
     * <li>{@link CffuFactory#toCffu(CompletionStage)}, this method returns a {@code minimal stage}
     *     when the input is a {@code minimal stage}, otherwise, returns a normal stage.
     * </ul>
     */
    @Contract(pure = true)
    public final boolean isMinimalStage() {
        return isMinimalStage;
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# Inspection Methods
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Returns the estimated number of CompletableFuture(including Cffu wrapper)
     * whose completions are awaiting completion of this Cffu, i.e. its underlying CompletableFuture.
     * This method is designed for use in monitoring system state, not for synchronization control.
     *
     * @return the estimated number of dependent CompletableFutures(including Cffu wrapper)
     * @see CompletableFuture#getNumberOfDependents()
     */
    @Contract(pure = true)
    public final int getNumberOfDependents() {
        checkMinimalStage();
        return cf.getNumberOfDependents();
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# Other Uncommon Methods (dangerous or trivial)
    //
    //  - dangerous
    //    - obtrudeValue(value)
    //    - obtrudeException(ex)
    //    - cffuUnwrap()
    //  - for API compatibility with CompletableFuture
    //    - newIncompleteFuture()
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Forcibly sets or resets the value subsequently returned by method {@link #get()} and related methods,
     * whether already completed or not. This method is designed for use only in error recovery actions, and even in
     * such situations may result in ongoing dependent completions using established versus overwritten outcomes.
     *
     * @param value the completion value
     * @see CffuFactoryBuilder#forbidObtrudeMethods(boolean)
     * @see CffuFactory#forbidObtrudeMethods()
     */
    public final void obtrudeValue(@Nullable T value) {
        checkMinimalStage();
        checkForbidObtrudeMethods();
        cf.obtrudeValue(value);
    }

    /**
     * Forcibly causes subsequent invocations of method {@link #get()} and related methods to throw the given exception,
     * whether already completed or not. This method is designed for use only in error recovery actions, and even
     * in such situations may result in ongoing dependent completions using established versus overwritten outcomes.
     *
     * @param ex the exception
     * @throws NullPointerException if the exception is null
     * @see CffuFactoryBuilder#forbidObtrudeMethods(boolean)
     * @see CffuFactory#forbidObtrudeMethods()
     */
    public final void obtrudeException(Throwable ex) {
        checkMinimalStage();
        checkForbidObtrudeMethods();
        cf.obtrudeException(ex);
    }

    /**
     * Returns the underlying CompletableFuture.
     * <p>
     * <strong>CAUTION:</strong> This method is NOT type safe! The returned CompletableFuture may be a minimal stage.
     * Do not use this method in application code; use {@link #toCompletableFuture()} instead.
     *
     * @return the underlying CompletableFuture
     * @see #toCompletableFuture()
     */
    @CheckReturnValue(explanation = "should use the returned CompletableFuture; otherwise, the new stage is discarded")
    @Contract(pure = true)
    @SuppressFBWarnings("EI_EXPOSE_REP")
    public final CompletableFuture<T> cffuUnwrap() {
        return cf;
    }

    /**
     * Returns a new incomplete Cffu with CompletableFuture of the type to be returned by a CompletionStage method.
     * <p>
     * <strong>NOTE:</strong> This method existed for API compatibility with {@code CompletableFuture},
     * use {@link CffuFactory#newIncompleteCffu()} / {@link CffuFactory#newIncompleteMCffu()} instead.
     * This compatibility surface must not be changed: the return type is {@code Cffu} on every receiver,
     * including {@code MCffu}, because the result collection type of an {@code MCffu} cannot be carried
     * over to a new element type.
     *
     * @param <U> the type of the value
     * @see CffuFactory#newIncompleteCffu()
     * @see CffuFactory#newIncompleteMCffu()
     * @see CompletableFuture#newIncompleteFuture()
     */
    @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, the new stage is discarded")
    @Contract(pure = true)
    public final <U> Cffu<U> newIncompleteFuture() {
        return fac.newIncompleteCffu();
    }

    /**
     * Returns a string identifying this Cffu, as well as its completion state.
     * <p>
     * The state, in brackets, contains the String {@code "Completed Normally"} or
     * the String {@code "Completed Exceptionally"}, or the String {@code "Not completed"}
     * followed by the number of Cffus dependent upon its completion, if any.
     *
     * @return a string identifying this Cffu, as well as its state
     * @see CompletableFuture#toString()
     */
    @Contract(pure = true)
    @Override
    public final String toString() {
        return getClass().getSimpleName() + "@" + Integer.toHexString(System.identityHashCode(this)) + "(" + cf + ")";
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# More Ops
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * Returns a {@link CffuFactory.IterableOps} instance to access the {@link Iterable}-based variants
     * (including {@link Collection} and {@link List}) of same-named varargs methods from {@link Cffu}.
     * These methods handle multiple actions and Futures with the same type, i.e. homogeneous.
     *
     * @see CfIterableUtils
     */
    public final IterableOps iterableOps() {
        return new IterableOps();
    }

    /**
     * Returns a {@link TupleOps} instance to access the tuple-based variants of methods from {@link Cffu}
     * for processing multiple asynchronous actions in a type-safe manner.
     *
     * @see CffuFactory#tupleOps()
     * @see CfTupleUtils
     */
    public final TupleOps tupleOps() {
        return new TupleOps();
    }

    /**
     * The {@link Iterable}-based variants (including {@link Collection} and {@link List}) of
     * same-named varargs methods from {@link Cffu}.
     * These methods handle multiple actions and Futures with the same type, i.e. homogeneous.
     */
    public final class IterableOps {
        ////////////////////////////////////////////////////////////
        // Then-Multi-Actions(thenM*) Methods
        //
        //    - thenMApply* (Iterable<Function>: T -> U)       -> CompletableFuture<List<U>>
        //    - thenMAccept*(Iterable<Consumer>: T -> Void)    -> CompletableFuture<Void>
        //    - thenMRun*   (Iterable<Runnable>: Void -> Void) -> CompletableFuture<Void>
        ////////////////////////////////////////////////////////////

        /**
         * Iterable variant of {@link BaseCffu#thenMApplyFailFastAsync(Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U> MCffu<U, List<U>> thenMApplyFailFastAsync(Iterable<? extends Function<? super T, ? extends U>> fns) {
            return thenMApplyFailFastAsync(fns, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMApplyFailFastAsync(Executor, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U> MCffu<U, List<U>> thenMApplyFailFastAsync(Iterable<? extends Function<? super T, ? extends U>> fns, Executor executor) {
            return createMCffu(CfIterableUtils.thenMApplyFailFastAsync(cf, fns, cffuScreened(executor)));
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMApplyAllSuccessAsync(Object, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U> MCffu<U, List<U>> thenMApplyAllSuccessAsync(
                @Nullable U valueIfFailed, Iterable<? extends Function<? super T, ? extends U>> fns) {
            return thenMApplyAllSuccessAsync(valueIfFailed, fns, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMApplyAllSuccessAsync(Executor, Object, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U> MCffu<U, List<U>> thenMApplyAllSuccessAsync(
                @Nullable U valueIfFailed, Iterable<? extends Function<? super T, ? extends U>> fns, Executor executor) {
            return createMCffu(CfIterableUtils.thenMApplyAllSuccessAsync(cf, valueIfFailed, fns, cffuScreened(executor)));
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMApplyMostSuccessAsync(Object, long, TimeUnit, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U> MCffu<U, List<U>> thenMApplyMostSuccessAsync(
                @Nullable U valueIfNotSuccess, long timeout, TimeUnit unit,
                Iterable<? extends Function<? super T, ? extends U>> fns) {
            return thenMApplyMostSuccessAsync(valueIfNotSuccess, timeout, unit, fns, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMApplyMostSuccessAsync(Executor, Object, long, TimeUnit, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U> MCffu<U, List<U>> thenMApplyMostSuccessAsync(
                @Nullable U valueIfNotSuccess, long timeout, TimeUnit unit,
                Iterable<? extends Function<? super T, ? extends U>> fns, Executor executor) {
            return createMCffu(CfIterableUtils.thenMApplyMostSuccessAsync(
                    cf, valueIfNotSuccess, timeout, unit, fns, cffuScreened(executor)));
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMApplyAsync(Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U> MCffu<U, List<U>> thenMApplyAsync(Iterable<? extends Function<? super T, ? extends U>> fns) {
            return thenMApplyAsync(fns, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMApplyAsync(Executor, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned MCffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U> MCffu<U, List<U>> thenMApplyAsync(Iterable<? extends Function<? super T, ? extends U>> fns, Executor executor) {
            return createMCffu(CfIterableUtils.thenMApplyAsync(cf, fns, cffuScreened(executor)));
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMApplyAnySuccessAsync(Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U> Cffu<U> thenMApplyAnySuccessAsync(Iterable<? extends Function<? super T, ? extends U>> fns) {
            return thenMApplyAnySuccessAsync(fns, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMApplyAnySuccessAsync(Executor, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U> Cffu<U> thenMApplyAnySuccessAsync(Iterable<? extends Function<? super T, ? extends U>> fns, Executor executor) {
            return createCffu(CfIterableUtils.thenMApplyAnySuccessAsync(cf, fns, cffuScreened(executor)));
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMApplyAnyAsync(Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U> Cffu<U> thenMApplyAnyAsync(Iterable<? extends Function<? super T, ? extends U>> fns) {
            return thenMApplyAnyAsync(fns, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMApplyAnyAsync(Executor, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U> Cffu<U> thenMApplyAnyAsync(Iterable<? extends Function<? super T, ? extends U>> fns, Executor executor) {
            return createCffu(CfIterableUtils.thenMApplyAnyAsync(cf, fns, cffuScreened(executor)));
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMAcceptFailFastAsync(Consumer[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public Cffu<Void> thenMAcceptFailFastAsync(Iterable<? extends Consumer<? super T>> actions) {
            return thenMAcceptFailFastAsync(actions, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMAcceptFailFastAsync(Executor, Consumer[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public Cffu<Void> thenMAcceptFailFastAsync(Iterable<? extends Consumer<? super T>> actions, Executor executor) {
            return createCffu(CfIterableUtils.thenMAcceptFailFastAsync(cf, actions, cffuScreened(executor)));
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMAcceptAsync(Consumer[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public Cffu<Void> thenMAcceptAsync(Iterable<? extends Consumer<? super T>> actions) {
            return thenMAcceptAsync(actions, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMAcceptAsync(Executor, Consumer[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public Cffu<Void> thenMAcceptAsync(Iterable<? extends Consumer<? super T>> actions, Executor executor) {
            return createCffu(CfIterableUtils.thenMAcceptAsync(cf, actions, cffuScreened(executor)));
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMAcceptAnySuccessAsync(Consumer[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public Cffu<Void> thenMAcceptAnySuccessAsync(Iterable<? extends Consumer<? super T>> actions) {
            return thenMAcceptAnySuccessAsync(actions, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMAcceptAnySuccessAsync(Executor, Consumer[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public Cffu<Void> thenMAcceptAnySuccessAsync(Iterable<? extends Consumer<? super T>> actions, Executor executor) {
            return createCffu(CfIterableUtils.thenMAcceptAnySuccessAsync(cf, actions, cffuScreened(executor)));
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMAcceptAnyAsync(Consumer[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public Cffu<Void> thenMAcceptAnyAsync(Iterable<? extends Consumer<? super T>> actions) {
            return thenMAcceptAnyAsync(actions, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMAcceptAnyAsync(Executor, Consumer[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public Cffu<Void> thenMAcceptAnyAsync(Iterable<? extends Consumer<? super T>> actions, Executor executor) {
            return createCffu(CfIterableUtils.thenMAcceptAnyAsync(cf, actions, cffuScreened(executor)));
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMAcceptAsyncAndForget(Consumer[])}.
         *
         * @since 2.1.0
         */
        public F thenMAcceptAsyncAndForget(Iterable<? extends Consumer<? super T>> actions) {
            return thenMAcceptAsyncAndForget(actions, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMAcceptAsyncAndForget(Executor, Consumer[])}.
         *
         * @since 2.1.0
         */
        public F thenMAcceptAsyncAndForget(Iterable<? extends Consumer<? super T>> actions, Executor executor) {
            CfIterableUtils.thenMAcceptAsyncAndForget(cf, actions, cffuScreened(executor));
            return this_();
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMRunFailFastAsync(Runnable...)}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
        public Cffu<Void> thenMRunFailFastAsync(Iterable<? extends Runnable> actions) {
            return thenMRunFailFastAsync(actions, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMRunFailFastAsync(Executor, Runnable...)}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
        public Cffu<Void> thenMRunFailFastAsync(Iterable<? extends Runnable> actions, Executor executor) {
            return createCffu(CfIterableUtils.thenMRunFailFastAsync(cf, actions, cffuScreened(executor)));
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMRunAsync(Runnable...)}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
        public Cffu<Void> thenMRunAsync(Iterable<? extends Runnable> actions) {
            return thenMRunAsync(actions, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMRunAsync(Executor, Runnable...)}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
        public Cffu<Void> thenMRunAsync(Iterable<? extends Runnable> actions, Executor executor) {
            return createCffu(CfIterableUtils.thenMRunAsync(cf, actions, cffuScreened(executor)));
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMRunAnySuccessAsync(Runnable...)}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
        public Cffu<Void> thenMRunAnySuccessAsync(Iterable<? extends Runnable> actions) {
            return thenMRunAnySuccessAsync(actions, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMRunAnySuccessAsync(Executor, Runnable...)}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
        public Cffu<Void> thenMRunAnySuccessAsync(Iterable<? extends Runnable> actions, Executor executor) {
            return createCffu(CfIterableUtils.thenMRunAnySuccessAsync(cf, actions, cffuScreened(executor)));
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMRunAnyAsync(Runnable...)}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
        public Cffu<Void> thenMRunAnyAsync(Iterable<? extends Runnable> actions) {
            return thenMRunAnyAsync(actions, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMRunAnyAsync(Executor, Runnable...)}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMRunAsyncAndForget`")
        public Cffu<Void> thenMRunAnyAsync(Iterable<? extends Runnable> actions, Executor executor) {
            return createCffu(CfIterableUtils.thenMRunAnyAsync(cf, actions, cffuScreened(executor)));
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMRunAsyncAndForget(Runnable...)}.
         *
         * @since 2.1.0
         */
        public F thenMRunAsyncAndForget(Iterable<? extends Runnable> actions) {
            return thenMRunAsyncAndForget(actions, fac.defaultExecutor);
        }

        /**
         * Iterable variant of {@link BaseCffu#thenMRunAsyncAndForget(Executor, Runnable...)}.
         *
         * @since 2.1.0
         */
        public F thenMRunAsyncAndForget(Iterable<? extends Runnable> actions, Executor executor) {
            CfIterableUtils.thenMRunAsyncAndForget(cf, actions, cffuScreened(executor));
            return this_();
        }

        private IterableOps() {}
    }

    /**
     * The tuple-based variants of methods from {@link Cffu}
     * for processing multiple asynchronous actions in a type-safe manner.
     * <p>
     * While {@link Cffu} uses array-based methods with varargs, this class uses strongly typed tuples
     * containing 2 to 5 elements. The tuple approach provides better type safety when working with a fixed number of
     * heterogeneous actions, as type mismatches are caught at compile time rather than runtime.
     *
     * @see CffuFactory#tupleOps()
     * @see CfTupleUtils
     */
    public final class TupleOps {
        ////////////////////////////////////////////////////////////
        // Then-Multi-Actions-Tuple(thenMTuple*) Methods
        ////////////////////////////////////////////////////////////

        /**
         * Tuple variant of {@link #thenMApplyFailFastAsync(Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2> Cffu<Tuple2<U1, U2>> thenMApplyTupleFailFastAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2) {
            return thenMApplyTupleFailFastAsync(fn1, fn2, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyFailFastAsync(Executor, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2> Cffu<Tuple2<U1, U2>> thenMApplyTupleFailFastAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2, Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyTupleFailFastAsync(cf, fn1, fn2, cffuScreened(executor)));
        }

        /**
         * Tuple variant of {@link #thenMApplyFailFastAsync(Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3> Cffu<Tuple3<U1, U2, U3>> thenMApplyTupleFailFastAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3) {
            return thenMApplyTupleFailFastAsync(fn1, fn2, fn3, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyFailFastAsync(Executor, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3> Cffu<Tuple3<U1, U2, U3>> thenMApplyTupleFailFastAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyTupleFailFastAsync(cf, fn1, fn2, fn3, cffuScreened(executor)));
        }

        /**
         * Tuple variant of {@link #thenMApplyFailFastAsync(Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4> Cffu<Tuple4<U1, U2, U3, U4>> thenMApplyTupleFailFastAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Function<? super T, ? extends U4> fn4) {
            return thenMApplyTupleFailFastAsync(fn1, fn2, fn3, fn4, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyFailFastAsync(Executor, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4> Cffu<Tuple4<U1, U2, U3, U4>> thenMApplyTupleFailFastAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Function<? super T, ? extends U4> fn4, Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyTupleFailFastAsync(cf, fn1, fn2, fn3, fn4, cffuScreened(executor)));
        }

        /**
         * Tuple variant of {@link #thenMApplyFailFastAsync(Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4, U5> Cffu<Tuple5<U1, U2, U3, U4, U5>> thenMApplyTupleFailFastAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Function<? super T, ? extends U4> fn4,
                Function<? super T, ? extends U5> fn5) {
            return thenMApplyTupleFailFastAsync(fn1, fn2, fn3, fn4, fn5, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyFailFastAsync(Executor, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4, U5> Cffu<Tuple5<U1, U2, U3, U4, U5>> thenMApplyTupleFailFastAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Function<? super T, ? extends U4> fn4,
                Function<? super T, ? extends U5> fn5, Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyTupleFailFastAsync(cf, fn1, fn2, fn3, fn4, fn5, cffuScreened(executor)));
        }

        /**
         * Tuple variant of {@link #thenMApplyAllSuccessAsync(Object, Function[])} with {@code null} valueIfFailed.
         * <p>
         * If any of the provided functions fails, its corresponding position will contain {@code null}
         * (which is indistinguishable from the function having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2> Cffu<Tuple2<U1, U2>> thenMApplyAllSuccessTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2) {
            return thenMApplyAllSuccessTupleAsync(fn1, fn2, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyAllSuccessAsync(Executor, Object, Function[])} with {@code null} valueIfFailed.
         * <p>
         * If any of the provided functions fails, its corresponding position will contain {@code null}
         * (which is indistinguishable from the function having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2> Cffu<Tuple2<U1, U2>> thenMApplyAllSuccessTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2, Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyAllSuccessTupleAsync(cf, fn1, fn2, cffuScreened(executor)));
        }

        /**
         * Tuple variant of {@link #thenMApplyAllSuccessAsync(Object, Function[])} with {@code null} valueIfFailed.
         * <p>
         * If any of the provided functions fails, its corresponding position will contain {@code null}
         * (which is indistinguishable from the function having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3> Cffu<Tuple3<U1, U2, U3>> thenMApplyAllSuccessTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3) {
            return thenMApplyAllSuccessTupleAsync(fn1, fn2, fn3, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyAllSuccessAsync(Executor, Object, Function[])} with {@code null} valueIfFailed.
         * <p>
         * If any of the provided functions fails, its corresponding position will contain {@code null}
         * (which is indistinguishable from the function having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3> Cffu<Tuple3<U1, U2, U3>> thenMApplyAllSuccessTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyAllSuccessTupleAsync(cf, fn1, fn2, fn3, cffuScreened(executor)));
        }

        /**
         * Tuple variant of {@link #thenMApplyAllSuccessAsync(Object, Function[])} with {@code null} valueIfFailed.
         * <p>
         * If any of the provided functions fails, its corresponding position will contain {@code null}
         * (which is indistinguishable from the function having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4> Cffu<Tuple4<U1, U2, U3, U4>> thenMApplyAllSuccessTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Function<? super T, ? extends U4> fn4) {
            return thenMApplyAllSuccessTupleAsync(fn1, fn2, fn3, fn4, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyAllSuccessAsync(Executor, Object, Function[])} with {@code null} valueIfFailed.
         * <p>
         * If any of the provided functions fails, its corresponding position will contain {@code null}
         * (which is indistinguishable from the function having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4> Cffu<Tuple4<U1, U2, U3, U4>> thenMApplyAllSuccessTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Function<? super T, ? extends U4> fn4, Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyAllSuccessTupleAsync(cf, fn1, fn2, fn3, fn4, cffuScreened(executor)));
        }

        /**
         * Tuple variant of {@link #thenMApplyAllSuccessAsync(Object, Function[])} with {@code null} valueIfFailed.
         * <p>
         * If any of the provided functions fails, its corresponding position will contain {@code null}
         * (which is indistinguishable from the function having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4, U5> Cffu<Tuple5<U1, U2, U3, U4, U5>> thenMApplyAllSuccessTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Function<? super T, ? extends U4> fn4,
                Function<? super T, ? extends U5> fn5) {
            return thenMApplyAllSuccessTupleAsync(fn1, fn2, fn3, fn4, fn5, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyAllSuccessAsync(Executor, Object, Function[])} with {@code null} valueIfFailed.
         * <p>
         * If any of the provided functions fails, its corresponding position will contain {@code null}
         * (which is indistinguishable from the function having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4, U5> Cffu<Tuple5<U1, U2, U3, U4, U5>> thenMApplyAllSuccessTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Function<? super T, ? extends U4> fn4,
                Function<? super T, ? extends U5> fn5, Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyAllSuccessTupleAsync(cf, fn1, fn2, fn3, fn4, fn5, cffuScreened(executor)));
        }

        /**
         * Tuple variant of {@link #thenMApplyMostSuccessAsync(Object, long, TimeUnit, Function[])}
         * with {@code null} valueIfNotSuccess.
         * <p>
         * If any of the provided suppliers is not completed normally, its corresponding position will contain {@code null}
         * (which is indistinguishable from the supplier having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2> Cffu<Tuple2<U1, U2>> thenMApplyMostSuccessTupleAsync(
                long timeout, TimeUnit unit, Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2) {
            return thenMApplyMostSuccessTupleAsync(timeout, unit, fn1, fn2, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyMostSuccessAsync(Executor, Object, long, TimeUnit, Function[])}
         * with {@code null} valueIfNotSuccess.
         * <p>
         * If any of the provided suppliers is not completed normally, its corresponding position will contain {@code null}
         * (which is indistinguishable from the supplier having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2> Cffu<Tuple2<U1, U2>> thenMApplyMostSuccessTupleAsync(
                long timeout, TimeUnit unit, Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyMostSuccessTupleAsync(
                    cf, timeout, unit, fn1, fn2, cffuScreened(executor)));
        }

        /**
         * Tuple variant of {@link #thenMApplyMostSuccessAsync(Object, long, TimeUnit, Function[])}
         * with {@code null} valueIfNotSuccess.
         * <p>
         * If any of the provided suppliers is not completed normally, its corresponding position will contain {@code null}
         * (which is indistinguishable from the supplier having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3> Cffu<Tuple3<U1, U2, U3>> thenMApplyMostSuccessTupleAsync(
                long timeout, TimeUnit unit, Function<? super T, ? extends U1> fn1,
                Function<? super T, ? extends U2> fn2, Function<? super T, ? extends U3> fn3) {
            return thenMApplyMostSuccessTupleAsync(timeout, unit, fn1, fn2, fn3, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyMostSuccessAsync(Executor, Object, long, TimeUnit, Function[])}
         * with {@code null} valueIfNotSuccess.
         * <p>
         * If any of the provided suppliers is not completed normally, its corresponding position will contain {@code null}
         * (which is indistinguishable from the supplier having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3> Cffu<Tuple3<U1, U2, U3>> thenMApplyMostSuccessTupleAsync(
                long timeout, TimeUnit unit, Function<? super T, ? extends U1> fn1,
                Function<? super T, ? extends U2> fn2, Function<? super T, ? extends U3> fn3, Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyMostSuccessTupleAsync(
                    cf, timeout, unit, fn1, fn2, fn3, cffuScreened(executor)));
        }

        /**
         * Tuple variant of {@link #thenMApplyMostSuccessAsync(Object, long, TimeUnit, Function[])}
         * with {@code null} valueIfNotSuccess.
         * <p>
         * If any of the provided suppliers is not completed normally, its corresponding position will contain {@code null}
         * (which is indistinguishable from the supplier having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4> Cffu<Tuple4<U1, U2, U3, U4>> thenMApplyMostSuccessTupleAsync(
                long timeout, TimeUnit unit, Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Function<? super T, ? extends U4> fn4) {
            return thenMApplyMostSuccessTupleAsync(timeout, unit, fn1, fn2, fn3, fn4, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyMostSuccessAsync(Executor, Object, long, TimeUnit, Function[])}
         * with {@code null} valueIfNotSuccess.
         * <p>
         * If any of the provided suppliers is not completed normally, its corresponding position will contain {@code null}
         * (which is indistinguishable from the supplier having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4> Cffu<Tuple4<U1, U2, U3, U4>> thenMApplyMostSuccessTupleAsync(
                long timeout, TimeUnit unit, Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Function<? super T, ? extends U4> fn4, Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyMostSuccessTupleAsync(
                    cf, timeout, unit, fn1, fn2, fn3, fn4, cffuScreened(executor)));
        }

        /**
         * Tuple variant of {@link #thenMApplyMostSuccessAsync(Object, long, TimeUnit, Function[])}
         * with {@code null} valueIfNotSuccess.
         * <p>
         * If any of the provided suppliers is not completed normally, its corresponding position will contain {@code null}
         * (which is indistinguishable from the supplier having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4, U5> Cffu<Tuple5<U1, U2, U3, U4, U5>> thenMApplyMostSuccessTupleAsync(
                long timeout, TimeUnit unit, Function<? super T, ? extends U1> fn1,
                Function<? super T, ? extends U2> fn2, Function<? super T, ? extends U3> fn3,
                Function<? super T, ? extends U4> fn4, Function<? super T, ? extends U5> fn5) {
            return thenMApplyMostSuccessTupleAsync(timeout, unit, fn1, fn2, fn3, fn4, fn5, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyMostSuccessAsync(Executor, Object, long, TimeUnit, Function[])}
         * with {@code null} valueIfNotSuccess.
         * <p>
         * If any of the provided suppliers is not completed normally, its corresponding position will contain {@code null}
         * (which is indistinguishable from the supplier having a successful value of {@code null}).
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4, U5> Cffu<Tuple5<U1, U2, U3, U4, U5>> thenMApplyMostSuccessTupleAsync(
                long timeout, TimeUnit unit, Function<? super T, ? extends U1> fn1,
                Function<? super T, ? extends U2> fn2, Function<? super T, ? extends U3> fn3,
                Function<? super T, ? extends U4> fn4, Function<? super T, ? extends U5> fn5, Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyMostSuccessTupleAsync(
                    cf, timeout, unit, fn1, fn2, fn3, fn4, fn5, cffuScreened(executor)));
        }

        /**
         * Tuple variant of {@link #thenMApplyAsync(Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2> Cffu<Tuple2<U1, U2>> thenMApplyTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2) {
            return thenMApplyTupleAsync(fn1, fn2, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyAsync(Executor, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2> Cffu<Tuple2<U1, U2>> thenMApplyTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2, Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyTupleAsync(cf, fn1, fn2, cffuScreened(executor)));
        }

        /**
         * Tuple variant of {@link #thenMApplyAsync(Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3> Cffu<Tuple3<U1, U2, U3>> thenMApplyTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3) {
            return thenMApplyTupleAsync(fn1, fn2, fn3, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyAsync(Executor, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3> Cffu<Tuple3<U1, U2, U3>> thenMApplyTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyTupleAsync(cf, fn1, fn2, fn3, cffuScreened(executor)));
        }

        /**
         * Tuple variant of {@link #thenMApplyAsync(Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4> Cffu<Tuple4<U1, U2, U3, U4>> thenMApplyTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Function<? super T, ? extends U4> fn4) {
            return thenMApplyTupleAsync(fn1, fn2, fn3, fn4, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyAsync(Executor, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4> Cffu<Tuple4<U1, U2, U3, U4>> thenMApplyTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Function<? super T, ? extends U4> fn4, Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyTupleAsync(cf, fn1, fn2, fn3, fn4, cffuScreened(executor)));
        }

        /**
         * Tuple variant of {@link #thenMApplyAsync(Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4, U5> Cffu<Tuple5<U1, U2, U3, U4, U5>> thenMApplyTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Function<? super T, ? extends U4> fn4,
                Function<? super T, ? extends U5> fn5) {
            return thenMApplyTupleAsync(fn1, fn2, fn3, fn4, fn5, fac.defaultExecutor);
        }

        /**
         * Tuple variant of {@link #thenMApplyAsync(Executor, Function[])}.
         */
        @CheckReturnValue(explanation = "should use the returned Cffu; otherwise, use method `thenMAcceptAsyncAndForget`")
        public <U1, U2, U3, U4, U5> Cffu<Tuple5<U1, U2, U3, U4, U5>> thenMApplyTupleAsync(
                Function<? super T, ? extends U1> fn1, Function<? super T, ? extends U2> fn2,
                Function<? super T, ? extends U3> fn3, Function<? super T, ? extends U4> fn4,
                Function<? super T, ? extends U5> fn5, Executor executor) {
            return createCffu(CfTupleUtils.thenMApplyTupleAsync(cf, fn1, fn2, fn3, fn4, fn5, cffuScreened(executor)));
        }

        private TupleOps() {}
    }

    // endregion
    ////////////////////////////////////////////////////////////////////////////////
    // region# internal helper methods
    ////////////////////////////////////////////////////////////////////////////////

    /**
     * checks this is a minimal stage or not
     */
    final void checkMinimalStage() {
        if (isMinimalStage) throw new UnsupportedOperationException("unsupported because this is a minimal stage");
    }

    final void checkForbidObtrudeMethods() {
        if (fac.forbidObtrudeMethods) throw new UnsupportedOperationException("obtrude methods is forbidden by cffu");
    }
}
