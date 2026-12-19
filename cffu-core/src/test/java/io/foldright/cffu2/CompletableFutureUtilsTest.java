package io.foldright.cffu2;

import com.google.common.util.concurrent.MoreExecutors;
import io.foldright.cffu2.tuple.Tuple3;
import io.foldright.test_utils.ConcurrencyChecker;
import io.foldright.test_utils.TestUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledForJreRange;
import org.junit.jupiter.api.condition.JRE;
import org.junit.jupiter.api.function.Executable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static io.foldright.cffu2.CffuTestHelper.assertIsCfDefaultExecutor;
import static io.foldright.cffu2.CompletableFutureUtils.*;
import static io.foldright.cffu2.internal.CommonUtils.newCfArray;
import static io.foldright.test_utils.TestUtils.*;
import static io.foldright.test_utils.TestingConstants.*;
import static io.foldright.test_utils.TestingExecutorUtils.*;
import static java.lang.Thread.currentThread;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static java.util.concurrent.ForkJoinPool.commonPool;
import static java.util.concurrent.TimeUnit.MILLISECONDS;
import static java.util.function.Function.identity;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;


@SuppressWarnings({"RedundantThrows", "ThrowableNotThrown"})
class CompletableFutureUtilsTest {
    // region# CF Factory Methods (including static methods of CF)

    // region## Multi-Actions(M*) Methods(create by actions)

    @Test
    void test_mSupply() throws Exception {
        final Supplier<Integer> supplier = () -> {
            snoreZzz();
            return n;
        };

        final long tick = System.currentTimeMillis();
        @SuppressWarnings("unchecked")
        CompletableFuture<List<Integer>>[] cfs = new CompletableFuture[]{
                mSupplyFailFastAsync(supplier, supplier),
                mSupplyFailFastAsync(testExecutor, supplier, supplier),
                mSupplyAllSuccessAsync(anotherN, supplier, supplier),
                mSupplyAllSuccessAsync(testExecutor, anotherN, supplier, supplier),
                mSupplyMostSuccessAsync(anotherN, LONG_WAIT_MS, MILLISECONDS, supplier, supplier),
                mSupplyMostSuccessAsync(testExecutor, anotherN, LONG_WAIT_MS, MILLISECONDS, supplier, supplier),
                mSupplyAsync(supplier, supplier),
                mSupplyAsync(testExecutor, supplier, supplier),
        };
        assertTrue(System.currentTimeMillis() - tick < 50);

        for (CompletableFuture<List<Integer>> cf : cfs) {
            assertEquals(Arrays.asList(n, n), cf.get());
        }

        final long tick1 = System.currentTimeMillis();
        @SuppressWarnings("unchecked")
        CompletableFuture<Integer>[] cfs1 = new CompletableFuture[]{
                mSupplyAnySuccessAsync(supplier, supplier),
                mSupplyAnySuccessAsync(testExecutor, supplier, supplier),
                mSupplyAnyAsync(supplier, supplier),
                mSupplyAnyAsync(testExecutor, supplier, supplier),
        };
        assertTrue(System.currentTimeMillis() - tick1 < 50);

        for (CompletableFuture<Integer> cf : cfs1) {
            assertEquals(n, cf.get());
        }
    }

    @Test
    void test_mSupply__failure() throws Exception {
        RuntimeException rte1 = new RuntimeException("rte1");
        RuntimeException rte2 = new RuntimeException("rte2");

        assertSame(rte1, assertThrowsExactly(ExecutionException.class, () -> mSupplyFailFastAsync(
                testExecutor,
                () -> 42,
                supplyLater(rte1, SHORT_WAIT_MS),
                supplyLater(rte2, LONG_WAIT_MS)
        ).get()).getCause());
        assertSame(rte2, assertThrowsExactly(ExecutionException.class, () -> mSupplyFailFastAsync(
                testExecutor,
                () -> 42,
                supplyLater(rte1, LONG_WAIT_MS),
                supplyLater(rte2, SHORT_WAIT_MS)).get()).getCause());
        assertEquals(42, mSupplyAnySuccessAsync(
                testExecutor,
                () -> 42,
                supplyLater(rte1, SHORT_WAIT_MS),
                supplyLater(rte2, LONG_WAIT_MS)
        ).get());

        assertEquals(Tuple3.of(42, null, null), CfTupleUtils.mSupplyMostSuccessTupleAsync(
                LONG_WAIT_MS, MILLISECONDS, () -> 42, supplyLater(rte1, SHORT_WAIT_MS), supplyLater(rte2, LONG_WAIT_MS), testExecutor
        ).get());
    }

    @Test
    void test_mRun() throws Exception {
        final Runnable runnable = TestUtils::snoreZzz;

        final long tick = System.currentTimeMillis();
        @SuppressWarnings("unchecked")
        CompletableFuture<Void>[] cfs = new CompletableFuture[]{
                mRunFailFastAsync(runnable, runnable),
                mRunFailFastAsync(testExecutor, runnable, runnable),
                mRunAsync(runnable, runnable),
                mRunAsync(testExecutor, runnable, runnable),
                mRunAnySuccessAsync(runnable, runnable),
                mRunAnySuccessAsync(testExecutor, runnable, runnable),
                mRunAnyAsync(runnable, runnable),
                mRunAnyAsync(testExecutor, runnable, runnable),
        };
        assertTrue(System.currentTimeMillis() - tick < 50);

        for (CompletableFuture<Void> cf : cfs) {
            assertNull(cf.get());
        }

        final AtomicInteger counter = new AtomicInteger();
        final Runnable incrementAndGet = counter::incrementAndGet;
        mRunAsyncAndForget(incrementAndGet, incrementAndGet);
        mRunAsyncAndForget(testExecutor, incrementAndGet, incrementAndGet);

        sleep(MEDIAN_WAIT_MS);
        assertEquals(4, counter.get());
    }

    // endregion
    // region## allOf* Methods (including mostSuccessResultsOf)

    @Test
    void test_allOf_methods__success__trivial_case() throws Exception {
        final List<Integer> a3 = allResultsOf(
                completedFuture(n),
                completedStage(n + 1),
                completedFuture(n + 2)
        ).get();
        assertEquals(Arrays.asList(n, n + 1, n + 2), a3);
        // return list is normal array list, it modifiable
        a3.add(0);
        a3.remove(0);

        assertEquals(Arrays.asList(n, n + 1), allResultsOf(
                completedStage(n),
                completedFuture(n + 1)
        ).get());

        assertEquals(Collections.singletonList(n), allResultsOf(completedFuture(n)).get());
        assertEquals(Collections.singletonList(n), allResultsOf(completedStage(n)).get());

        final List<Object> a0 = allResultsOf().get();
        assertEquals(Collections.emptyList(), a0);
        // return list is normal array list, it modifiable
        a3.add(0);
        a3.remove(0);

        ////////////////////////////////////////////////////////////////////////////////

        assertEquals(Arrays.asList(n, n + 1, n + 2), allResultsFailFastOf(
                completedStage(n),
                completedStage(n + 1),
                completedFuture(n + 2)
        ).get());

        assertEquals(Arrays.asList(n, n + 1), allResultsFailFastOf(
                completedFuture(n),
                completedStage(n + 1)
        ).get());

        assertEquals(Collections.singletonList(n), allResultsFailFastOf(completedFuture(n)).get());
        assertEquals(Collections.singletonList(n), allResultsFailFastOf(completedStage(n)).get());

        assertEquals(Collections.emptyList(), allResultsFailFastOf().get());

        ////////////////////////////////////////////////////////////////////////////////

        Arrays.asList(
                allOf(completedFuture(n), completedStage(n + 1), completedFuture(n + 2)),
                allOf(completedStage(n), completedFuture(n + 1)),
                allOf(completedFuture(n)),
                allOf(completedStage(n)),
                allOf(),

                allFailFastOf(completedFuture(n), completedStage(n + 1), completedFuture(n + 2)),
                allFailFastOf(completedStage(n), completedFuture(n + 1)),
                allFailFastOf(completedFuture(n)),
                allFailFastOf(completedStage(n)),
                allFailFastOf()
        ).forEach(f -> assertNull(f.join()));
    }

    @Test
    void test_allOf__exceptionally() throws Exception {
        final RuntimeException ex1 = new RuntimeException("ex1");
        final RuntimeException ex2 = new RuntimeException("ex2");

        ////////////////////////////////////////////////////////////////////////////////
        // allResultsOf
        ////////////////////////////////////////////////////////////////////////////////

        // all failed
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                // allResultsOf: the ex of first given cf argument win.
                //   ❗dependent on the implementation behavior of `CF.allOf`️
                allResultsOf(
                        failedFuture(rte),
                        failedFuture(anotherRte),
                        failedFuture(ex1),
                        failedFuture(ex2)
                ).get()
        ).getCause());

        // all failed - concurrent
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                // allResultsOf: the ex of first given cf argument win, even subsequent cf failed early.
                //   ❗dependent on the implementation behavior of `CF.allOf`️
                allResultsOf(
                        completeExceptionallyLaterCf(rte),
                        failedFuture(anotherRte),
                        failedFuture(ex1),
                        failedFuture(ex2)
                ).get()
        ).getCause());

        // success and failed
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                allResultsOf(
                        completedFuture(n),
                        failedFuture(rte),
                        completedFuture(s),
                        failedFuture(anotherRte)
                ).get()
        ).getCause());

        // failed/incomplete/failed
        assertThrowsExactly(TimeoutException.class, () ->
                allResultsOf(
                        completedFuture(n),
                        failedFuture(rte),
                        incompleteCf()
                ).get(SHORT_WAIT_MS, MILLISECONDS)
        );

        // incomplete fail incomplete
        assertThrowsExactly(TimeoutException.class, () ->
                allResultsOf(
                        incompleteCf(),
                        failedFuture(rte),
                        incompleteCf()
                ).get(SHORT_WAIT_MS, MILLISECONDS)
        );

        ////////////////////////////////////////////////////////////////////////////////
        // allResultsFailFastOf
        ////////////////////////////////////////////////////////////////////////////////

        // all failed
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                // allResultsFailFastOf: the ex of first given cf argument win.
                //   ❗dependent on the implementation behavior of `CF.allOf`️
                allResultsFailFastOf(
                        failedFuture(rte),
                        failedFuture(anotherRte),
                        failedFuture(ex1),
                        failedFuture(ex2)
                ).get()
        ).getCause());

        // all failed - concurrent
        assertSame(anotherRte, assertThrowsExactly(ExecutionException.class, () ->
                // allResultsFailFastOf: the ex of first given cf argument win, even subsequent cf failed early.
                //   ❗dependent on the implementation behavior of `CF.allOf`️
                allResultsFailFastOf(
                        completeExceptionallyLaterCf(rte),
                        failedFuture(anotherRte),
                        failedFuture(ex1),
                        failedFuture(ex2)
                ).get()
        ).getCause());

        // success and failed
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                allResultsFailFastOf(
                        completedFuture(n),
                        failedFuture(rte),
                        completedFuture(s),
                        failedFuture(anotherRte)
                ).get()
        ).getCause());

        // failed/incomplete/failed
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                allResultsFailFastOf(
                        completedFuture(n),
                        failedFuture(rte),
                        incompleteCf()
                ).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());

        // incomplete fail incomplete
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                allResultsFailFastOf(
                        incompleteCf(),
                        failedFuture(rte),
                        incompleteCf()
                ).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());

        ////////////////////////////////////////////////////////////////////////////////
        // allFailFastOf
        ////////////////////////////////////////////////////////////////////////////////

        // all failed
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                // allFailFastOf: the ex of first complete(in time) cf argument win.
                //   ❗dependent on the implementation behavior of `CF.allOf`️
                allFailFastOf(
                        failedFuture(rte),
                        failedFuture(anotherRte),
                        failedFuture(ex1),
                        failedFuture(ex2)
                ).get()
        ).getCause());

        // all failed - concurrent
        assertSame(anotherRte, assertThrowsExactly(ExecutionException.class, () ->
                // allFailFastOf: the ex of first complete(in time) cf argument win, even subsequent cf failed early.
                //   ❗dependent on the implementation behavior of `CF.allOf`️
                allFailFastOf(
                        completeExceptionallyLaterCf(rte),
                        failedFuture(anotherRte),
                        failedFuture(ex1),
                        failedFuture(ex2)
                ).get()
        ).getCause());

        // success and failed
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                allFailFastOf(
                        completedFuture(n),
                        failedFuture(rte),
                        completedFuture(s),
                        failedFuture(anotherRte)
                ).get()
        ).getCause());

        // failed/incomplete/failed
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                allFailFastOf(
                        completedFuture(n),
                        failedFuture(rte),
                        incompleteCf()
                ).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());

        // incomplete fail incomplete
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                allFailFastOf(
                        incompleteCf(),
                        failedFuture(rte),
                        incompleteCf()
                ).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());

        ////////////////////////////////////////////////////////////////////////////////
        // allOf
        ////////////////////////////////////////////////////////////////////////////////

        // all failed
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                // allOf: the ex of first complete(in time) cf argument win.
                //   ❗dependent on the implementation behavior of `CF.allOf`️
                allOf(
                        failedFuture(rte),
                        failedFuture(anotherRte),
                        failedFuture(ex1),
                        failedFuture(ex2)
                ).get()
        ).getCause());

        // all failed - concurrent
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                // allOf: the ex of first complete(in time) cf argument win, even subsequent cf failed early.
                //   ❗dependent on the implementation behavior of `CF.allOf`️
                allOf(
                        completeExceptionallyLaterCf(rte),
                        failedFuture(anotherRte),
                        failedFuture(ex1),
                        failedFuture(ex2)
                ).get()
        ).getCause());

        // success and failed
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                allOf(
                        completedFuture(n),
                        failedFuture(rte),
                        completedFuture(s),
                        failedFuture(anotherRte)
                ).get()
        ).getCause());

        // failed/incomplete/failed
        assertThrowsExactly(TimeoutException.class, () ->
                allOf(
                        completedFuture(n),
                        failedFuture(rte),
                        incompleteCf()
                ).get(SHORT_WAIT_MS, MILLISECONDS)
        );

        // incomplete fail incomplete
        assertThrowsExactly(TimeoutException.class, () ->
                allOf(
                        incompleteCf(),
                        failedFuture(rte),
                        incompleteCf()
                ).get(SHORT_WAIT_MS, MILLISECONDS)
        );
    }

    @Test
    void test_mostOf() throws Exception {
        final CompletableFuture<Integer> completed = completedFuture(n);
        final CompletionStage<Integer> completedStage = completedStage(n);
        final CompletableFuture<Integer> failed = failedFuture(rte);
        final CompletableFuture<Integer> cancelled = cancelledFuture();
        final CompletableFuture<Integer> incomplete = incompleteCf();

        // 0 input cf
        assertTrue(mostSuccessResultsOf(null, SHORT_WAIT_MS, MILLISECONDS).get().isEmpty());

        // 1 input cf
        assertEquals(Collections.singletonList(n), mostSuccessResultsOf(
                null, SHORT_WAIT_MS, MILLISECONDS, completed).get());
        assertEquals(Collections.singletonList(n), mostSuccessResultsOf(
                anotherN, SHORT_WAIT_MS, MILLISECONDS, completedStage).get());

        assertEquals(Collections.singletonList(anotherN), mostSuccessResultsOf(
                anotherN, SHORT_WAIT_MS, MILLISECONDS, failed).get());
        assertEquals(Collections.singletonList(anotherN), mostSuccessResultsOf(
                anotherN, SHORT_WAIT_MS, MILLISECONDS, cancelled).get());
        assertEquals(Collections.singletonList(anotherN), mostSuccessResultsOf(
                anotherN, SHORT_WAIT_MS, MILLISECONDS, incomplete).get());

        // more input cf
        assertEquals(Arrays.asList(n, null, null, null), mostSuccessResultsOf(
                null, SHORT_WAIT_MS, MILLISECONDS, completed, failed, cancelled, incomplete
        ).get());
        assertEquals(Arrays.asList(n, anotherN, anotherN, anotherN), mostSuccessResultsOf(
                anotherN, SHORT_WAIT_MS, MILLISECONDS, completedStage, failed, cancelled, incomplete
        ).get());

        assertEquals(Arrays.asList(anotherN, anotherN, anotherN), mostSuccessResultsOf(
                anotherN, SHORT_WAIT_MS, MILLISECONDS, failed, cancelled, incomplete
        ).get());

        // do not wait for failed and cancelled
        assertEquals(Arrays.asList(anotherN, anotherN), mostSuccessResultsOf(
                anotherN, LONG_WAIT_MS, MILLISECONDS, failed, cancelled
        ).get());
    }

    @Test
    void test_mostOf_wontModifyInputCf() throws Exception {
        final CompletableFuture<Integer> incomplete = incompleteCf();
        final CompletableFuture<Integer> incomplete2 = incompleteCf();

        assertEquals(Collections.singletonList(null), mostSuccessResultsOf(
                null, SHORT_WAIT_MS, MILLISECONDS, incomplete
        ).get());
        assertEquals(Arrays.asList(null, null), mostSuccessResultsOf(
                null, SHORT_WAIT_MS, MILLISECONDS, incomplete, incomplete2
        ).get());

        assertEquals(CffuState.RUNNING, state(incomplete));
        assertEquals(CffuState.RUNNING, state(incomplete2));
    }

    // endregion
    // region## anyOf* Methods

    @Test
    void test_anyOf_anySuccessOf__trivial_case() throws Exception {
        assertEquals(n, anyOf(
                completedFuture(n),
                completedStage(n + 1),
                completedFuture(n + 2)
        ).get());

        assertEquals(n, anyOf(
                completedStage(n),
                completedStage(n + 1)
        ).get());

        assertEquals(n, anyOf(completedFuture(n)).get());
        assertEquals(n, anyOf(completedStage(n)).get());

        assertFalse(anyOf().isDone());

        // success with incomplete CF
        assertEquals(n, anyOf(
                incompleteCf(),
                incompleteCf(),
                completedFuture(n)
        ).get());
        assertEquals(n, anyOf(
                incompleteCf(),
                incompleteCf(),
                completedStage(n)
        ).get());

        ////////////////////////////////////////

        assertEquals(n, anySuccessOf(
                completedFuture(n),
                completedStage(n + 1),
                completedFuture(n + 2)
        ).get());
        assertEquals(n, anySuccessOf(
                completedStage(n),
                completedFuture(n + 1)
        ).get());

        assertEquals(n, anySuccessOf(completedFuture(n)).get());
        assertEquals(n, anySuccessOf(completedStage(n)).get());

        assertInstanceOf(NoCfsProvidedException.class, assertThrowsExactly(ExecutionException.class, () ->
                anySuccessOf().get()
        ).getCause());

        // success with incomplete CF
        assertEquals(n, anySuccessOf(
                incompleteCf(),
                incompleteCf(),
                completedFuture(n)
        ).get());
        assertEquals(n, anySuccessOf(
                incompleteCf(),
                incompleteCf(),
                completedStage(n)
        ).get());
    }

    @Test
    void test_anyOf__exceptionally() throws Exception {
        final RuntimeException ex1 = new RuntimeException("ex1");
        final RuntimeException ex2 = new RuntimeException("ex2");

        ////////////////////////////////////////////////////////////////////////////////
        // anyOf
        ////////////////////////////////////////////////////////////////////////////////

        // all failed
        assertSame(anotherRte, assertThrowsExactly(ExecutionException.class, () ->
                // anyOf: the ex of first failed cf argument win.
                //   ❗dependent on the implementation behavior of `CF.anyOf`️
                anyOf(
                        completeExceptionallyLaterCf(rte),
                        failedFuture(anotherRte),
                        failedFuture(ex1),
                        failedFuture(ex2)
                ).get()
        ).getCause());

        // incomplete fail incomplete
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                anyOf(
                        incompleteCf(),
                        failedFuture(rte),
                        incompleteCf()
                ).get()
        ).getCause());

        ////////////////////////////////////////////////////////////////////////////////
        // anySuccessOf
        ////////////////////////////////////////////////////////////////////////////////

        // all failed
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                // anySuccessOf: the ex of first failed cf argument win, even subsequent cf failed early.
                //   ❗dependent on the implementation behavior of `CF.allOf`️
                anySuccessOf(
                        completeExceptionallyLaterCf(rte),
                        failedFuture(anotherRte),
                        failedFuture(ex1),
                        failedFuture(ex2)
                ).get()
        ).getCause());

        // incomplete fail incomplete
        assertThrowsExactly(TimeoutException.class, () ->
                anySuccessOf(
                        incompleteCf(),
                        failedFuture(rte),
                        incompleteCf()
                ).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause();
    }

    @Test
    void test_anyOf__concurrent() throws Exception {
        // incomplete/wait-success then success
        assertEquals(n, anyOf(
                incompleteCf(),
                incompleteCf(),
                completeLaterCf(anotherN),
                completedFuture(n)
        ).get());

        // wait/success then success
        assertEquals(n, anyOf(
                completeLaterCf(anotherN),
                completeLaterCf(anotherN),
                completedFuture(n)
        ).get());

        // success then failed
        assertEquals(n, anyOf(
                incompleteCf(),
                incompleteCf(),
                completeExceptionallyLaterCf(rte),
                completedFuture(n)
        ).get());

        // failed then success
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                anyOf(
                        completeLaterCf(n),
                        failedFuture(rte),
                        failedFuture(rte)
                ).get()
        ).getCause());

        ////////////////////////////////////////

        // incomplete/wait-success then success
        assertEquals(n, anySuccessOf(
                incompleteCf(),
                incompleteCf(),
                completeLaterCf(anotherN),
                completedFuture(n)
        ).get());

        // wait/success then success
        assertEquals(n, anySuccessOf(
                completeLaterCf(anotherN),
                completeLaterCf(anotherN),
                completedFuture(n)
        ).get());

        // success then failed
        assertEquals(n, anySuccessOf(
                incompleteCf(),
                incompleteCf(),
                completeExceptionallyLaterCf(rte),
                completedFuture(n)
        ).get());

        // failed then success
        assertEquals(n, anySuccessOf(
                completeLaterCf(n),
                failedFuture(rte),
                failedFuture(rte)
        ).get());
    }

    // endregion
    // region## Immediate Value Argument Factory Methods(backport methods)

    @Test
    void test_failedFuture() throws Exception {
        assertTrue(failedFuture(rte).isDone());
        assertEquals(n, completedStage(n).toCompletableFuture().get());
        assertTrue(failedStage(rte).toCompletableFuture().isDone());
    }

    @Test
    void test_fromSyncCall() throws Exception {
        final CompletableFuture<Integer> cf = fromSyncCall(() -> 42);
        assertTrue(cf.isDone());
        assertEquals(42, cf.get());

        final RuntimeException rte = new RuntimeException("foo");
        final ExecutionException ee = assertThrowsExactly(ExecutionException.class,
                () -> fromSyncCall(() -> {throw rte;}).get());
        assertSame(rte, ee.getCause());

        final InterruptedException ie = new InterruptedException("foo");
        final ExecutionException ee2 = assertThrowsExactly(ExecutionException.class,
                () -> fromSyncCall(() -> {throw ie;}).get());
        assertSame(ie, ee2.getCause());
        assertTrue(Thread.interrupted());
    }

    // endregion
    // region## Delay Execution(backport methods)

    @Test
    void test_delayedExecutor() throws Exception {
        final AtomicReference<String> holder = new AtomicReference<>();

        Executor delayer = delayedExecutor(1, MILLISECONDS);
        CompletableFuture.runAsync(() -> holder.set(testName), delayer).get();
        assertEquals(testName, holder.get());
    }

    @Test
    void test_concurrencyLimitExecutor() {
        final int maxConcurrency = 4;
        final Executor executor = concurrencyLimitExecutor(maxConcurrency);
        final String executorToString = executor.toString();
        System.out.println(executorToString);
        assertThat(executorToString).matches(
                "io\\.foldright\\.cffu2\\.ConcurrencyLimitExecutor@[0-9A-Fa-f]{1,8}"
                        + " \\(current concurrency / worker count: \\d+, synchronous runner count: \\d+,"
                        + " queue size: \\d+, max concurrency: \\d+, base executor: .*\\)");
        testConcurrencyLimit(executor, maxConcurrency);

        testConcurrencyLimit(concurrencyLimitExecutor(maxConcurrency, testExecutor), maxConcurrency);
        testConcurrencyLimit(concurrencyLimitExecutor(maxConcurrency, testFjExecutor), maxConcurrency);

        _testConcurrencyLimit0(concurrencyLimitExecutor(maxConcurrency, MoreExecutors.directExecutor()), maxConcurrency, 0);

        assertThrowsExactly(IllegalArgumentException.class, () -> concurrencyLimitExecutor(-1));
    }

    @Test
    void test_sequentialExecutor() {
        testConcurrencyLimit(sequentialExecutor(), 1);
        testConcurrencyLimit(sequentialExecutor(testExecutor), 1);
        testConcurrencyLimit(sequentialExecutor(testFjExecutor), 1);

        _testConcurrencyLimit0(sequentialExecutor(MoreExecutors.directExecutor()), 1, 0);
    }

    static void testConcurrencyLimit(Executor executor, int maxConcurrency) {
        _testConcurrencyLimit0(executor, maxConcurrency, 0);
        _testConcurrencyLimit0(executor, maxConcurrency, 5);
        _testConcurrencyLimit0(executor, maxConcurrency, 10);
    }

    static void _testConcurrencyLimit0(Executor executor, int maxConcurrency, int startInterval) {
        final CompletableFuture<Void>[] cfs = newCfArray(maxConcurrency > 1 ? 200 : 100);
        ConcurrencyChecker concurrencyChecker = new ConcurrencyChecker(maxConcurrency);
        for (int i = 0; i < cfs.length; i++) {
            cfs[i] = CompletableFuture.runAsync(() -> {
                concurrencyChecker.enter();

                sleep(ThreadLocalRandom.current().nextInt(10));

                concurrencyChecker.leave();
            }, executor);
            if (startInterval > 0) sleep(ThreadLocalRandom.current().nextInt(startInterval));
        }

        assertNull(CompletableFuture.allOf(cfs).join());
        concurrencyChecker.check();
    }

    // endregion
    // endregion
    // region# CF Instance Methods(including new enhanced + backport methods)

    // region## Then-Multi-Actions(thenM*) Methods

    @Test
    void test_thenMRun() throws Exception {
        final Runnable runnable = TestUtils::snoreZzz;
        final CompletableFuture<Object> completed = completedFuture(null);

        final long tick = System.currentTimeMillis();
        @SuppressWarnings("unchecked")
        CompletableFuture<Void>[] cfs = new CompletableFuture[]{
                thenMRunAsync(completed, runnable, runnable),
                thenMRunAsync(completed, testExecutor, runnable, runnable),
                thenMRunFailFastAsync(completed, runnable, runnable),
                thenMRunFailFastAsync(completed, testExecutor, runnable, runnable),
                thenMRunAnySuccessAsync(completed, runnable, runnable),
                thenMRunAnySuccessAsync(completed, testExecutor, runnable, runnable),
                thenMRunAnyAsync(completed, runnable, runnable),
                thenMRunAnyAsync(completed, testExecutor, runnable, runnable),
        };
        assertTrue(System.currentTimeMillis() - tick < 50);

        for (CompletableFuture<Void> cf : cfs) {
            assertNull(cf.get());
        }

        final AtomicInteger counter = new AtomicInteger();
        final Runnable incrementAndGet = counter::incrementAndGet;
        CompletableFuture<Object> f = thenMRunAsyncAndForget(completed, incrementAndGet, incrementAndGet);
        assertSame(completed, f);
        f = thenMRunAsyncAndForget(completed, testExecutor, incrementAndGet, incrementAndGet);
        assertSame(completed, f);

        sleep(MEDIAN_WAIT_MS);
        assertEquals(4, counter.get());

        // Already-complete input: actions must be submitted on the supplied executor
        // before thenMRunAsyncAndForget returns. An extra thenRunAsync hop would return first.
        final CountDownLatch ran = new CountDownLatch(2);
        final AtomicInteger submissions = new AtomicInteger();
        final Executor countingExecutor = command -> {
            submissions.incrementAndGet();
            testExecutor.execute(command);
        };
        assertSame(completed, thenMRunAsyncAndForget(completed, countingExecutor, ran::countDown, ran::countDown));
        assertEquals(2, submissions.get());
        assertTrue(ran.await(LONG_WAIT_MS, MILLISECONDS));

        final AtomicInteger failedCounter = new AtomicInteger();
        thenMRunAsyncAndForget(failedFuture(rte), testExecutor, failedCounter::incrementAndGet);
        sleep(MEDIAN_WAIT_MS);
        assertEquals(0, failedCounter.get());
    }

    @Test
    void test_thenMAccept() throws Exception {
        final Consumer<Integer> consumer = (x) -> {
            assertEquals(n, x);
            snoreZzz();
        };
        final CompletableFuture<Integer> completed = completedFuture(n);

        final long tick = System.currentTimeMillis();
        @SuppressWarnings("unchecked")
        CompletableFuture<Void>[] cfs = new CompletableFuture[]{
                thenMAcceptAsync(completed, consumer, consumer),
                thenMAcceptAsync(completed, testExecutor, consumer, consumer),
                thenMAcceptFailFastAsync(completed, consumer, consumer),
                thenMAcceptFailFastAsync(completed, testExecutor, consumer, consumer),
                thenMAcceptAnySuccessAsync(completed, consumer, consumer),
                thenMAcceptAnySuccessAsync(completed, testExecutor, consumer, consumer),
                thenMAcceptAnyAsync(completed, consumer, consumer),
                thenMAcceptAnyAsync(completed, testExecutor, consumer, consumer),
        };
        assertTrue(System.currentTimeMillis() - tick < 50);

        for (CompletableFuture<Void> cf : cfs) {
            assertNull(cf.get());
        }

        final AtomicInteger counter = new AtomicInteger();
        final Consumer<Integer> addAndGet = counter::addAndGet;
        CompletableFuture<Integer> f = thenMAcceptAsyncAndForget(completed, addAndGet, addAndGet);
        assertSame(completed, f);
        f = thenMAcceptAsyncAndForget(completed, testExecutor, addAndGet, addAndGet);
        assertSame(completed, f);

        sleep(MEDIAN_WAIT_MS);
        assertEquals(n * 4, counter.get());
    }

    @Test
    void test_thenMApply() throws Exception {
        final Function<Integer, Integer> supplier = x -> {
            assertEquals(n, x);
            snoreZzz();
            return x + n;
        };
        final CompletableFuture<Integer> completed = completedFuture(n);

        final long tick = System.currentTimeMillis();
        @SuppressWarnings("unchecked")
        CompletableFuture<List<Integer>>[] cfs = new CompletableFuture[]{
                thenMApplyFailFastAsync(completed, supplier, supplier),
                thenMApplyFailFastAsync(completed, testExecutor, supplier, supplier),
                thenMApplyAllSuccessAsync(completed, anotherN, supplier, supplier),
                thenMApplyAllSuccessAsync(completed, testExecutor, anotherN, supplier, supplier),
                thenMApplyMostSuccessAsync(completed, anotherN, LONG_WAIT_MS, MILLISECONDS, supplier, supplier),
                thenMApplyMostSuccessAsync(completed, testExecutor, anotherN, LONG_WAIT_MS, MILLISECONDS, supplier, supplier),
                thenMApplyAsync(completed, supplier, supplier),
                thenMApplyAsync(completed, testExecutor, supplier, supplier),
        };
        assertTrue(System.currentTimeMillis() - tick < 50);

        for (CompletableFuture<List<Integer>> cf : cfs) {
            assertEquals(Arrays.asList(n + n, n + n), cf.get());
        }

        final long tick1 = System.currentTimeMillis();
        @SuppressWarnings("unchecked")
        CompletableFuture<Integer>[] cfs1 = new CompletableFuture[]{
                thenMApplyAnySuccessAsync(completed, supplier, supplier),
                thenMApplyAnySuccessAsync(completed, testExecutor, supplier, supplier),
                thenMApplyAnyAsync(completed, supplier, supplier),
                thenMApplyAnyAsync(completed, testExecutor, supplier, supplier),
        };
        assertTrue(System.currentTimeMillis() - tick1 < 50);

        for (CompletableFuture<Integer> cf : cfs1) {
            assertEquals(n + n, cf.get());
        }
    }

    // endregion
    // region## thenBoth* Methods(binary input) with fail-fast support

    @Test
    void test_runAsyncAndForget() throws Exception {
        final AtomicInteger counter = new AtomicInteger();
        runAsyncAndForget(counter::incrementAndGet);
        runAsyncAndForget(counter::incrementAndGet, testExecutor);

        sleep(MEDIAN_WAIT_MS);
        assertEquals(2, counter.get(), "both runAsyncAndForget actions run exactly once");
    }

    @Test
    void test_singleAction_AndForget() throws Exception {
        final CompletableFuture<Integer> completed = completedFuture(n);
        final AtomicInteger counter = new AtomicInteger();

        assertSame(completed, thenAcceptAndForget(completed, counter::addAndGet));
        assertEquals(n, counter.get(), "thenAcceptAndForget consumes the value synchronously");

        assertSame(completed, thenAcceptAsyncAndForget(completed, counter::addAndGet));
        assertSame(completed, thenAcceptAsyncAndForget(completed, counter::addAndGet, testExecutor));

        assertSame(completed, thenRunAndForget(completed, counter::incrementAndGet));
        assertSame(completed, thenRunAsyncAndForget(completed, counter::incrementAndGet));
        assertSame(completed, thenRunAsyncAndForget(completed, counter::incrementAndGet, testExecutor));

        sleep(MEDIAN_WAIT_MS);
        assertEquals(3 * n + 3, counter.get(), "every single-action *AndForget variant runs its action exactly once");
        assertEquals(n, completed.join(), "the input stage is returned unchanged");
    }

    @Test
    void test_singleAction_AndForget_withFailedInput() {
        final CompletableFuture<Integer> failed = failedFuture(rte);
        final AtomicInteger counter = new AtomicInteger();

        assertSame(failed, thenAcceptAndForget(failed, counter::addAndGet));
        assertEquals(0, counter.get(), "the action does not run when the input stage failed");
        assertSame(rte, assertThrowsExactly(CompletionException.class, failed::join).getCause(),
                "the input stage still fails with its original exception");
    }

    @Test
    void test_both_AndForget() throws Exception {
        final CompletableFuture<Integer> completed = completedFuture(n);
        final CompletableFuture<Integer> other = completedFuture(anotherN);
        final AtomicInteger counter = new AtomicInteger();

        assertSame(completed, thenAcceptBothAndForget(completed, other, (a, b) -> counter.addAndGet(a + b)));
        assertEquals(n + anotherN, counter.get(), "thenAcceptBothAndForget consumes both values synchronously");

        assertSame(completed, thenAcceptBothAsyncAndForget(completed, other, (a, b) -> counter.addAndGet(a + b)));
        assertSame(completed, thenAcceptBothAsyncAndForget(completed, other, (a, b) -> counter.addAndGet(a + b), testExecutor));
        assertSame(completed, runAfterBothAndForget(completed, other, counter::incrementAndGet));
        assertSame(completed, runAfterBothAsyncAndForget(completed, other, counter::incrementAndGet));
        assertSame(completed, runAfterBothAsyncAndForget(completed, other, counter::incrementAndGet, testExecutor));

        sleep(MEDIAN_WAIT_MS);
        assertEquals(3 * (n + anotherN) + 3, counter.get(), "every both *AndForget variant runs its action exactly once");
        assertEquals(n, completed.join(), "the input stage is returned unchanged");
    }

    @Test
    void test_both_AndForget_completionTiming() throws Exception {
        // the action runs only when the other stage completes later
        final CompletableFuture<Integer> completed = completedFuture(n);
        final CompletableFuture<Integer> late = new CompletableFuture<>();
        final AtomicInteger both = new AtomicInteger();

        assertSame(completed, thenAcceptBothAndForget(completed, late, (a, b) -> both.addAndGet(a + b)));
        assertEquals(0, both.get(), "the action does not run while the other stage is incomplete");

        late.complete(anotherN);
        assertEquals(n + anotherN, both.get(), "the action runs with both values once the other stage completes");

        // a failed other stage: the action does not run, and the input stage is unaffected
        final AtomicBoolean ran = new AtomicBoolean();
        final CompletableFuture<Integer> failedOther = failedFuture(rte);
        assertSame(completed, thenAcceptBothAndForget(completed, failedOther, (a, b) -> ran.set(true)));

        sleep(SHORT_WAIT_MS);
        assertFalse(ran.get(), "the action does not run when the other stage failed");
        assertEquals(n, completed.join(), "the input stage is returned unchanged");
    }

    @Test
    void test_either_AndForget() throws Exception {
        // cfThis completes first: the action runs with cfThis's value,
        // even though the other stage is still incomplete
        final CompletableFuture<Integer> completedThis = completedFuture(n);
        final CompletableFuture<Integer> pendingOther = new CompletableFuture<>();
        final AtomicInteger thisCounter = new AtomicInteger();
        assertSame(completedThis, acceptEitherAndForget(completedThis, pendingOther, thisCounter::addAndGet));
        assertEquals(n, thisCounter.get(), "acceptEitherAndForget consumes cfThis's value synchronously");
        assertSame(completedThis, acceptEitherAsyncAndForget(completedThis, pendingOther, thisCounter::addAndGet));
        assertSame(completedThis, acceptEitherAsyncAndForget(completedThis, pendingOther, thisCounter::addAndGet, testExecutor));

        final AtomicInteger thisRunCounter = new AtomicInteger();
        assertSame(completedThis, runAfterEitherAndForget(completedThis, pendingOther, thisRunCounter::incrementAndGet));
        assertSame(completedThis, runAfterEitherAsyncAndForget(completedThis, pendingOther, thisRunCounter::incrementAndGet));
        assertSame(completedThis, runAfterEitherAsyncAndForget(completedThis, pendingOther, thisRunCounter::incrementAndGet, testExecutor));

        sleep(MEDIAN_WAIT_MS);
        assertEquals(3 * n, thisCounter.get(), "every acceptEither *AndForget variant runs its action exactly once");
        assertEquals(3, thisRunCounter.get(), "every runAfterEither *AndForget variant runs its action exactly once");

        // the other stage completes first: the action runs with the other stage's value,
        // even though cfThis is still incomplete
        final CompletableFuture<Integer> pendingThis = new CompletableFuture<>();
        final CompletableFuture<Integer> completedOther = completedFuture(anotherN);
        final AtomicInteger acceptCounter = new AtomicInteger();
        assertSame(pendingThis, acceptEitherAndForget(pendingThis, completedOther, acceptCounter::addAndGet));
        assertEquals(anotherN, acceptCounter.get(), "acceptEitherAndForget consumes the other stage's value synchronously");
        assertSame(pendingThis, acceptEitherAsyncAndForget(pendingThis, completedOther, acceptCounter::addAndGet));
        assertSame(pendingThis, acceptEitherAsyncAndForget(pendingThis, completedOther, acceptCounter::addAndGet, testExecutor));

        final AtomicInteger runCounter = new AtomicInteger();
        assertSame(pendingThis, runAfterEitherAndForget(pendingThis, completedOther, runCounter::incrementAndGet));
        assertEquals(1, runCounter.get(), "runAfterEitherAndForget runs the action synchronously");
        assertSame(pendingThis, runAfterEitherAsyncAndForget(pendingThis, completedOther, runCounter::incrementAndGet));
        assertSame(pendingThis, runAfterEitherAsyncAndForget(pendingThis, completedOther, runCounter::incrementAndGet, testExecutor));

        sleep(MEDIAN_WAIT_MS);
        assertEquals(3 * anotherN, acceptCounter.get(), "every acceptEither *AndForget variant runs its action exactly once");
        assertEquals(3, runCounter.get(), "every runAfterEither *AndForget variant runs its action exactly once");
        assertFalse(pendingThis.isDone(), "the input stage is returned unchanged");

        // cfThis completes exceptionally first: the action does not run,
        // even though the other stage completes normally
        final CompletableFuture<Integer> failedThis = failedFuture(rte);
        final AtomicInteger acceptCounter2 = new AtomicInteger();
        assertSame(failedThis, acceptEitherAndForget(failedThis, completedOther, acceptCounter2::addAndGet));
        assertSame(failedThis, acceptEitherAsyncAndForget(failedThis, completedOther, acceptCounter2::addAndGet));
        assertSame(failedThis, acceptEitherAsyncAndForget(failedThis, completedOther, acceptCounter2::addAndGet, testExecutor));

        sleep(MEDIAN_WAIT_MS);
        assertEquals(0, acceptCounter2.get(), "the action does not run when cfThis failed first");
        assertSame(rte, assertThrowsExactly(CompletionException.class, failedThis::join).getCause());

        // both stages complete exceptionally: the action does not run, and cfThis is returned as it is
        final AtomicBoolean ran = new AtomicBoolean();
        final CompletableFuture<Integer> failedThis2 = failedFuture(rte);
        assertSame(failedThis2, acceptEitherAndForget(failedThis2, failedFuture(rte), v -> ran.set(true)));
        assertSame(failedThis2, acceptEitherAsyncAndForget(failedThis2, failedFuture(rte), v -> ran.set(true)));
        assertSame(failedThis2, acceptEitherAsyncAndForget(failedThis2, failedFuture(rte), v -> ran.set(true), testExecutor));

        sleep(SHORT_WAIT_MS);
        assertFalse(ran.get(), "the action does not run when both stages failed");
        assertSame(rte, assertThrowsExactly(CompletionException.class, failedThis2::join).getCause());
    }

    @Test
    void test_andForget_nullArguments() {
        final CompletableFuture<Integer> completed = completedFuture(n);
        final CompletableFuture<Integer> other = completedFuture(anotherN);
        final Consumer<Integer> action = v -> {};
        final Runnable runnable = () -> {};

        assertNpeWithMessage("action is null", () -> runAsyncAndForget(null));
        assertNpeWithMessage("executor is null", () -> runAsyncAndForget(runnable, null));

        assertNpeWithMessage("cfThis is null", () -> thenAcceptAndForget(null, action));
        assertNpeWithMessage("action is null", () -> thenAcceptAndForget(completed, null));
        assertNpeWithMessage("executor is null", () -> thenAcceptAsyncAndForget(completed, action, null));
        assertNpeWithMessage("action is null", () -> thenRunAndForget(completed, null));
        assertNpeWithMessage("executor is null", () -> thenRunAsyncAndForget(completed, runnable, null));

        assertNpeWithMessage("other is null", () -> thenAcceptBothAndForget(completed, null, (a, b) -> {}));
        assertNpeWithMessage("action is null", () -> thenAcceptBothAndForget(completed, other, null));
        assertNpeWithMessage("executor is null", () -> thenAcceptBothAsyncAndForget(completed, other, (a, b) -> {}, null));
        assertNpeWithMessage("other is null", () -> runAfterBothAndForget(completed, null, runnable));
        assertNpeWithMessage("executor is null", () -> runAfterBothAsyncAndForget(completed, other, runnable, null));

        assertNpeWithMessage("other is null", () -> acceptEitherAndForget(completed, null, action));
        assertNpeWithMessage("action is null", () -> acceptEitherAndForget(completed, other, null));
        assertNpeWithMessage("executor is null", () -> acceptEitherAsyncAndForget(completed, other, action, null));
        assertNpeWithMessage("other is null", () -> runAfterEitherAndForget(completed, null, runnable));
        assertNpeWithMessage("executor is null", () -> runAfterEitherAsyncAndForget(completed, other, runnable, null));
    }

    @Test
    void test_andForget_actionFailureIsForgotten() throws Exception {
        final CompletableFuture<Integer> completed = completedFuture(n);

        // the forgotten action's exception does not propagate to the caller or to the input stage
        assertSame(completed, thenAcceptAndForget(completed, v -> { throw rte; }));
        assertSame(completed, thenRunAndForget(completed, () -> { throw rte; }));
        assertSame(completed, thenAcceptAsyncAndForget(completed, v -> { throw rte; }, testExecutor));

        sleep(MEDIAN_WAIT_MS);
        assertEquals(n, completed.join(), "the input stage is unaffected by the forgotten action's exception");
    }

    private static void assertNpeWithMessage(String expectedMessage, Executable executable) {
        assertEquals(expectedMessage, assertThrowsExactly(NullPointerException.class, executable).getMessage());
    }

    @Test
    void test_both() throws Exception {
        final CompletableFuture<Integer> cf_n = completedFuture(n);
        final CompletableFuture<Integer> cf_nn = completedFuture(n + n);

        final Runnable runnable = () -> {};
        assertNull(runAfterBothFailFast(cf_n, cf_nn, runnable).get());
        assertNull(runAfterBothFailFastAsync(cf_n, cf_nn, runnable).get());
        assertNull(runAfterBothFailFastAsync(cf_n, cf_nn, runnable, testExecutor).get());

        BiConsumer<Integer, Integer> bc = (i1, i2) -> {};
        assertNull(thenAcceptBothFailFast(cf_n, cf_nn, bc).get());
        assertNull(thenAcceptBothFailFastAsync(cf_n, cf_nn, bc).get());
        assertNull(thenAcceptBothFailFastAsync(cf_n, cf_nn, bc, testExecutor).get());

        assertEquals(3 * n, thenCombineFailFast(cf_n, cf_nn, Integer::sum).get());
        assertEquals(3 * n, thenCombineFailFastAsync(cf_n, cf_nn, Integer::sum).get());
        assertEquals(3 * n, thenCombineFailFastAsync(cf_n, cf_nn, Integer::sum, testExecutor).get());
    }

    @Test
    void bothFailFast() throws Exception {
        CompletableFuture<Integer> cf_n = completeLaterCf(n);
        final CompletableFuture<Integer> failed = failedFuture(rte);
        final CompletableFuture<Integer> cf_ee = failedFuture(anotherRte);

        final Runnable runnable = () -> {};
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                runAfterBothFailFast(cf_n, failed, runnable).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                runAfterBothFailFastAsync(cf_n, failed, runnable).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                runAfterBothFailFastAsync(cf_n, failed, runnable, testExecutor).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                runAfterBothFailFast(failed, cf_n, runnable).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                runAfterBothFailFastAsync(failed, cf_n, runnable).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                runAfterBothFailFastAsync(failed, cf_n, runnable, testExecutor).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                runAfterBothFailFast(failed, cf_ee, runnable).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                runAfterBothFailFastAsync(failed, cf_ee, runnable).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                runAfterBothFailFastAsync(failed, cf_ee, runnable, testExecutor).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());

        BiConsumer<Integer, Integer> bc = (i1, i2) -> {};
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenAcceptBothFailFast(cf_n, failed, bc).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenAcceptBothFailFastAsync(cf_n, failed, bc).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenAcceptBothFailFastAsync(cf_n, failed, bc, testExecutor).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenAcceptBothFailFast(failed, cf_n, bc).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenAcceptBothFailFastAsync(failed, cf_n, bc).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenAcceptBothFailFastAsync(failed, cf_n, bc, testExecutor).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenAcceptBothFailFast(failed, cf_ee, bc).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenAcceptBothFailFastAsync(failed, cf_ee, bc).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenAcceptBothFailFastAsync(failed, cf_ee, bc, testExecutor).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());

        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenCombineFailFast(cf_n, failed, Integer::sum).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenCombineFailFastAsync(cf_n, failed, Integer::sum).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenCombineFailFastAsync(cf_n, failed, Integer::sum, testExecutor).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenCombineFailFast(failed, cf_n, Integer::sum).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenCombineFailFastAsync(failed, cf_n, Integer::sum).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenCombineFailFastAsync(failed, cf_n, Integer::sum, testExecutor).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenCombineFailFast(failed, cf_ee, Integer::sum).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenCombineFailFastAsync(failed, cf_ee, Integer::sum).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                thenCombineFailFastAsync(failed, cf_ee, Integer::sum, testExecutor).get(SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
    }

    // endregion
    // region## thenEither* Methods(binary input) with either(any)-success support

    @Test
    void test_either() throws Exception {
        final CompletableFuture<Integer> cf_n = completedFuture(n);
        CompletableFuture<Integer> incomplete = incompleteCf();

        final Runnable runnable = () -> {};
        assertNull(runAfterEitherSuccess(cf_n, incomplete, runnable).get());
        assertNull(runAfterEitherSuccessAsync(cf_n, incomplete, runnable).get());
        assertNull(runAfterEitherSuccessAsync(cf_n, incomplete, runnable, testExecutor).get());

        Consumer<Integer> c = i -> {};
        assertNull(acceptEitherSuccess(cf_n, incomplete, c).get());
        assertNull(acceptEitherSuccessAsync(cf_n, incomplete, c).get());
        assertNull(acceptEitherSuccessAsync(cf_n, incomplete, c, testExecutor).get());

        assertEquals(n, applyToEitherSuccess(cf_n, incomplete, identity()).get());
        assertEquals(n, applyToEitherSuccessAsync(cf_n, incomplete, identity()).get());
        assertEquals(n, applyToEitherSuccessAsync(cf_n, incomplete, identity(), testExecutor).get());
    }

    @Test
    void test_either_success() throws Exception {
        CompletableFuture<Integer> cf = completedFuture(n);
        final CompletableFuture<Integer> failed = failedFuture(rte);
        final CompletableFuture<Integer> cf_ee = failedFuture(anotherRte);

        final Runnable runnable = () -> {};
        assertNull(runAfterEitherSuccess(cf, failed, runnable).get());
        assertNull(runAfterEitherSuccessAsync(cf, failed, runnable).get());
        assertNull(runAfterEitherSuccessAsync(cf, failed, runnable, testExecutor).get());
        assertNull(runAfterEitherSuccess(failed, cf, runnable).get());
        assertNull(runAfterEitherSuccessAsync(failed, cf, runnable).get());
        assertNull(runAfterEitherSuccessAsync(failed, cf, runnable, testExecutor).get());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                runAfterEitherSuccess(failed, cf_ee, runnable).get()
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                runAfterEitherSuccessAsync(failed, cf_ee, runnable).get()
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                runAfterEitherSuccessAsync(failed, cf_ee, runnable, testExecutor).get()
        ).getCause());

        Consumer<Integer> c = i -> {};
        assertNull(acceptEitherSuccess(cf, failed, c).get());
        assertNull(acceptEitherSuccessAsync(cf, failed, c).get());
        assertNull(acceptEitherSuccessAsync(cf, failed, c, testExecutor).get());
        assertNull(acceptEitherSuccess(failed, cf, c).get());
        assertNull(acceptEitherSuccessAsync(failed, cf, c).get());
        assertNull(acceptEitherSuccessAsync(failed, cf, c, testExecutor).get());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                acceptEitherSuccess(failed, cf_ee, c).get()
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                acceptEitherSuccessAsync(failed, cf_ee, c).get()
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                acceptEitherSuccessAsync(failed, cf_ee, c, testExecutor).get()
        ).getCause());

        assertEquals(n, applyToEitherSuccess(cf, failed, identity()).get());
        assertEquals(n, applyToEitherSuccessAsync(cf, failed, identity()).get());
        assertEquals(n, applyToEitherSuccessAsync(cf, failed, identity(), testExecutor).get());
        assertEquals(n, applyToEitherSuccess(failed, cf, identity()).get());
        assertEquals(n, applyToEitherSuccessAsync(failed, cf, identity()).get());
        assertEquals(n, applyToEitherSuccessAsync(failed, cf, identity(), testExecutor).get());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                applyToEitherSuccess(failed, cf_ee, identity()).get()
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                applyToEitherSuccessAsync(failed, cf_ee, identity()).get()
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                applyToEitherSuccessAsync(failed, cf_ee, identity(), testExecutor).get()
        ).getCause());
    }

    // endregion
    // region## Error Handling Methods of CompletionStage

    @Test
    void test_exceptionallyAsync() throws Exception {
        CompletableFuture<Integer> cf = failedFuture(rte);
        assertEquals(n, exceptionallyAsync(cf, ex -> n).get());

        cf = completedFuture(n);
        assertEquals(n, exceptionallyAsync(cf, ex -> anotherN).get());

    }

    @Test
    void test_catching() throws Exception {
        test_catching_failedCf(failedFuture(rte));
        test_catching_failedCf(CompletableFuture.supplyAsync(() -> {
            throw rte;
        }));
        test_catching_failedCf(CompletableFutureUtils.<Integer>failedFuture(rte).thenApply(x -> x));


        CompletableFuture<Integer> success = completedFuture(n);

        assertEquals(n, catching(success, RuntimeException.class, ex -> anotherN).get());
        assertEquals(n, catching(success, IndexOutOfBoundsException.class, ex -> anotherN).get());

        assertEquals(n, catchingAsync(success, RuntimeException.class, ex -> anotherN).get());
        assertEquals(n, catchingAsync(success, IndexOutOfBoundsException.class, ex -> anotherN).get());
    }

    private static void test_catching_failedCf(CompletableFuture<Integer> failed) throws Exception {
        assertEquals(n, catching(failed, RuntimeException.class, ex -> {
            assertSame(rte, ex);
            return n;
        }).get());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                catching(failed, IndexOutOfBoundsException.class, ex -> {
                    assertSame(rte, ex);
                    return n;
                }).get()
        ).getCause());

        assertEquals(n, catchingAsync(failed, RuntimeException.class, ex -> {
            assertSame(rte, ex);
            return n;
        }).get());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                catchingAsync(failed, IndexOutOfBoundsException.class, ex -> {
                    assertSame(rte, ex);
                    return n;
                }).get()
        ).getCause());
    }

    // endregion
    // region## Timeout Control Methods of CompletableFuture

    //# Backport CF methods
    //  compatibility for low Java version

    @Test
    void test_timeout() throws Exception {
        ////////////////////////////////////////////////////////////////////
        // orTimeout*
        ////////////////////////////////////////////////////////////////////

        assertEquals(n, orTimeout(completedFuture(n), SHORT_WAIT_MS, MILLISECONDS).get());
        assertEquals(n, cffuOrTimeout(completedFuture(n), SHORT_WAIT_MS, MILLISECONDS).get());
        assertEquals(n, cffuOrTimeout(completedFuture(n), SHORT_WAIT_MS, MILLISECONDS, testExecutor).get());

        assertInstanceOf(TimeoutException.class, assertThrowsExactly(ExecutionException.class, () ->
                orTimeout(incompleteCf(), SHORT_WAIT_MS, MILLISECONDS).get()
        ).getCause());
        assertInstanceOf(TimeoutException.class, assertThrowsExactly(ExecutionException.class, () ->
                cffuOrTimeout(incompleteCf(), SHORT_WAIT_MS, MILLISECONDS).get()
        ).getCause());
        assertInstanceOf(TimeoutException.class, assertThrowsExactly(ExecutionException.class, () ->
                cffuOrTimeout(incompleteCf(), SHORT_WAIT_MS, MILLISECONDS, testExecutor).get()
        ).getCause());

        {
            CompletableFuture<Integer> incomplete = incompleteCf();
            @SuppressWarnings("unchecked")
            CompletableFuture<Integer>[] cfs = new CompletableFuture[]{
                    orTimeout(incomplete, MEDIAN_WAIT_MS, MILLISECONDS),
                    cffuOrTimeout(incomplete, MEDIAN_WAIT_MS, MILLISECONDS),
                    cffuOrTimeout(incomplete, MEDIAN_WAIT_MS, MILLISECONDS, testExecutor)
            };
            // complete input cf after orTimeout operation and before timeout tigger
            incomplete.complete(n);

            for (CompletableFuture<Integer> cf : cfs) {
                assertEquals(n, cf.get());
            }
        }

        ////////////////////////////////////////////////////////////////////
        // completeOnTimeout*
        ////////////////////////////////////////////////////////////////////

        assertEquals(n, completeOnTimeout(completedFuture(n), anotherN, SHORT_WAIT_MS, MILLISECONDS).get());
        assertEquals(n, cffuCompleteOnTimeout(completedFuture(n), anotherN, SHORT_WAIT_MS, MILLISECONDS).get());
        assertEquals(n, cffuCompleteOnTimeout(completedFuture(n), anotherN, SHORT_WAIT_MS, MILLISECONDS, testExecutor).get());

        assertEquals(n, completeOnTimeout(incompleteCf(), n, SHORT_WAIT_MS, MILLISECONDS).get());
        assertEquals(n, cffuCompleteOnTimeout(incompleteCf(), n, SHORT_WAIT_MS, MILLISECONDS).get());
        assertEquals(n, cffuCompleteOnTimeout(incompleteCf(), n, SHORT_WAIT_MS, MILLISECONDS, testExecutor).get());

        {
            CompletableFuture<Integer> incomplete = incompleteCf();
            @SuppressWarnings("unchecked")
            CompletableFuture<Integer>[] cfs = new CompletableFuture[]{
                    completeOnTimeout(incomplete, anotherN, MEDIAN_WAIT_MS, MILLISECONDS),
                    cffuCompleteOnTimeout(incomplete, anotherN, MEDIAN_WAIT_MS, MILLISECONDS),
                    cffuCompleteOnTimeout(incomplete, anotherN, MEDIAN_WAIT_MS, MILLISECONDS, testExecutor)
            };
            // complete input cf after completeOnTimeout operation and before timeout tigger
            incomplete.complete(n);

            for (CompletableFuture<Integer> cf : cfs) {
                assertEquals(n, cf.get());
            }
        }
    }

    /**
     * test coverage for all conditions/lines of `FutureCanceller.accept` and `CfTimeout.run` methods
     */
    @Test
    void test_timeout_data_race() throws Exception {
        final int round = 5000;

        List<CompletableFuture<Integer>> cfs = new ArrayList<>(round);
        for (int i = 0; i < round; i++) {
            final CompletableFuture<Integer> cf = incompleteCf();
            orTimeout(cf, 0, MILLISECONDS);

            if (i % 2 == 0) sleepYield();

            cf.complete(n);
            cfs.add(cf);
        }
        sleep();
        for (CompletableFuture<Integer> f : cfs) {
            assertTrue(f.isDone());
            if (f.isCompletedExceptionally()) {
                assertInstanceOf(TimeoutException.class, CompletableFutureUtils.exceptionNow(f));
            } else {
                assertEquals(n, f.get());
            }
        }

        cfs = new ArrayList<>(round);
        for (int i = 0; i < round; i++) {
            final CompletableFuture<Integer> cf = incompleteCf();
            completeOnTimeout(cf, n + n, 0, MILLISECONDS);

            if (i % 2 == 0) sleepYield();

            cf.complete(n);
            cfs.add(cf);
        }
        sleep();
        for (CompletableFuture<Integer> f : cfs) {
            assertTrue(f.isDone());
            final Integer i = f.get();
            assertTrue(i == n || i == n + n);
        }
    }

    /**
     * Before Java 21, the CF delayer leaks the timeout task if the future completes exceptionally,
     * see <a href="https://bugs.openjdk.org/browse/JDK-8303742">JDK-8303742</a>.
     */
    @Test
    void test_timeout_noLeakWhenCompletedExceptionally() throws Exception {
        final List<WeakReference<CompletableFuture<Integer>>> refs = createTimeoutCfsThenCompleteExceptionally();

        final long deadline = System.currentTimeMillis() + 10_000;
        while (refs.stream().anyMatch(r -> r.get() != null) && System.currentTimeMillis() < deadline) {
            System.gc();
            Thread.sleep(10);
        }
        assertTrue(refs.stream().allMatch(r -> r.get() == null),
                "timeout tasks are not cancelled, and leak the completed futures");
    }

    private static List<WeakReference<CompletableFuture<Integer>>> createTimeoutCfsThenCompleteExceptionally() {
        final int round = 100;
        List<WeakReference<CompletableFuture<Integer>>> refs = new ArrayList<>(round * 2);
        for (int i = 0; i < round; i++) {
            CompletableFuture<Integer> cf1 = orTimeout(incompleteCf(), 1, TimeUnit.HOURS);
            cf1.completeExceptionally(rte);
            refs.add(new WeakReference<>(cf1));

            CompletableFuture<Integer> cf2 = completeOnTimeout(incompleteCf(), n, 1, TimeUnit.HOURS);
            cf2.completeExceptionally(rte);
            refs.add(new WeakReference<>(cf2));
        }
        return refs;
    }

    private static void sleepYield() throws InterruptedException {
        Thread.yield();
        Thread.sleep(0);
    }

    @Test
    void test_safeBehavior_orTimeout() {
        final Thread testThread = currentThread();
        final List<Integer> results = IntStream.range(0, 10).boxed().collect(Collectors.toList());

        assertEquals(results, results.stream().map(i ->
                orTimeout(incompleteCf(), SHORT_WAIT_MS, MILLISECONDS).handle((v, ex) -> {
                    assertInstanceOf(TimeoutException.class, ex);
                    assertTrue(Delayer.atCfDelayerThread());
                    return i;
                })
        ).collect(Collectors.toList()).stream().map(CompletableFuture::join).collect(Collectors.toList()));

        assertEquals(results, results.stream().map(i ->
                cffuOrTimeout(incompleteCf(), SHORT_WAIT_MS, MILLISECONDS).handle((v, ex) -> {
                    assertInstanceOf(TimeoutException.class, ex);
                    assertFalse(Delayer.atCfDelayerThread());
                    assertNotSame(testThread, currentThread());
                    return i;
                })
        ).collect(Collectors.toList()).stream().map(CompletableFuture::join).collect(Collectors.toList()));
        assertEquals(results, results.stream().map(i ->
                cffuOrTimeout(incompleteCf(), SHORT_WAIT_MS, MILLISECONDS, testExecutor).handle((v, ex) -> {
                    assertInstanceOf(TimeoutException.class, ex);
                    assertFalse(Delayer.atCfDelayerThread());
                    assertRunningInExecutor(testExecutor);
                    return i;
                })
        ).collect(Collectors.toList()).stream().map(CompletableFuture::join).collect(Collectors.toList()));
    }

    @Test
    void test_safeBehavior_completeOnTimeout() {
        final Thread testThread = currentThread();
        final List<Integer> results = IntStream.range(0, 10).boxed().collect(Collectors.toList());

        assertEquals(results, results.stream().map(i ->
                completeOnTimeout(incompleteCf(), i, SHORT_WAIT_MS, MILLISECONDS).handle((v, ex) -> {
                    assertNull(ex);
                    assertTrue(Delayer.atCfDelayerThread());
                    return v;
                })
        ).collect(Collectors.toList()).stream().map(CompletableFuture::join).collect(Collectors.toList()));

        assertEquals(results, results.stream().map(i ->
                cffuCompleteOnTimeout(incompleteCf(), i, SHORT_WAIT_MS, MILLISECONDS).handle((v, ex) -> {
                    assertNull(ex);
                    assertFalse(Delayer.atCfDelayerThread());
                    assertNotSame(testThread, currentThread());
                    return v;
                })
        ).collect(Collectors.toList()).stream().map(CompletableFuture::join).collect(Collectors.toList()));
        assertEquals(results, results.stream().map(i ->
                cffuCompleteOnTimeout(incompleteCf(), i, SHORT_WAIT_MS, MILLISECONDS, testExecutor).handle((v, ex) -> {
                    assertNull(ex);
                    assertFalse(Delayer.atCfDelayerThread());
                    assertRunningInExecutor(testExecutor);
                    return v;
                })
        ).collect(Collectors.toList()).stream().map(CompletableFuture::join).collect(Collectors.toList()));
    }

    // endregion
    // region## Advanced Methods of CompletionStage(compose* and handle-like methods)

    @Test
    void test_exceptionallyCompose() throws Exception {
        CompletableFuture<Object> completed = completedFuture(n);
        CompletableFuture<Object> failed = failedFuture(rte);

        assertEquals(n, exceptionallyCompose(failed, ex -> completedFuture(n)).get());
        assertEquals(n, exceptionallyCompose(completed, ex -> completedFuture(anotherN)).get());

        assertEquals(n, exceptionallyComposeAsync(failed, ex -> completedFuture(n)).get());
        assertEquals(n, exceptionallyComposeAsync(completed, ex -> completedFuture(anotherN)).get());
    }

    @Test
    void test_catchingCompose() throws Exception {
        test_catchingCompose_failedCf(failedFuture(rte));
        test_catchingCompose_failedCf(CompletableFuture.supplyAsync(() -> {
            throw rte;
        }));
        test_catchingCompose_failedCf(CompletableFutureUtils.<Integer>failedFuture(rte).thenApply(x -> x));

        CompletableFuture<Integer> success = completedFuture(n);

        assertEquals(n, catchingCompose(success, RuntimeException.class, ex -> completedFuture(anotherN)).get());
        assertEquals(n, catchingCompose(success, IndexOutOfBoundsException.class, ex -> completedFuture(anotherN)).get());

        assertEquals(n, catchingComposeAsync(success, RuntimeException.class, ex -> completedFuture(anotherN)).get());
        assertEquals(n, catchingComposeAsync(success, IndexOutOfBoundsException.class, ex -> completedFuture(anotherN)).get());
    }

    private static void test_catchingCompose_failedCf(CompletableFuture<Integer> failed) throws Exception {
        assertEquals(n, catchingCompose(failed, RuntimeException.class, ex -> {
            assertSame(rte, ex);
            return completedFuture(n);
        }).get());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                catchingCompose(failed, IndexOutOfBoundsException.class, ex -> {
                    assertSame(rte, ex);
                    return completedFuture(n);
                }).get()
        ).getCause());

        assertEquals(n, catchingComposeAsync(failed, RuntimeException.class, ex -> {
            assertSame(rte, ex);
            return completedFuture(n);
        }).get());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                catchingComposeAsync(failed, IndexOutOfBoundsException.class, ex -> {
                    assertSame(rte, ex);
                    return completedFuture(n);
                }).get()
        ).getCause());
    }

    @Test
    void test_peek() throws Exception {
        BiConsumer<Object, Throwable> c = (v, ex) -> {};
        BiConsumer<Object, Throwable> ec = (v, ex) -> {throw anotherRte;};

        CompletableFuture<Object> failed = failedFuture(rte);
        assertSame(peek(failed, c), failed);
        assertSame(peekAsync(failed, c), failed);
        assertSame(peekAsync(failed, c, testExecutor), failed);

        assertSame(peek(failed, ec), failed);
        assertSame(peekAsync(failed, ec), failed);
        assertSame(peekAsync(failed, ec, testExecutor), failed);

        CompletableFuture<Integer> success = completedFuture(n);
        assertEquals(n, peek(success, c).get());
        assertEquals(n, peekAsync(success, c).get());
        assertEquals(n, peekAsync(success, c).get());

        assertEquals(n, peek(success, ec).get());
        assertEquals(n, peekAsync(success, ec).get());
        assertEquals(n, peekAsync(success, ec).get());
    }

    // endregion
    // region## Read(explicitly)/Write Methods of CompletableFuture(including Future)

    @Test
    @SuppressWarnings("ThrowableNotThrown")
    void test_read() {
        ////////////////////////////////////////////////////////////////////////////////
        // completed tasks
        ////////////////////////////////////////////////////////////////////////////////

        final CompletableFuture<Integer> completed = completedFuture(n);
        final FutureTask<Integer> completedTask = new FutureTask<>(() -> n);
        completedTask.run();

        final CffuFactory cffuFactory = CffuFactory.builder(Executors.newCachedThreadPool()).build();
        final Cffu<Integer> completedCffu = cffuFactory.completedFuture(n);

        assertEquals(n, join(completed, SHORT_WAIT_MS, MILLISECONDS));
        assertEquals(n, getSuccessNow(completed, anotherN));
        assertEquals(n, getSuccessNow(completed, null));
        assertEquals(n, resultNow(completed));
        assertEquals(n, resultNow(completedTask));
        assertEquals(n, resultNow(completedCffu));
        final String m1 = assertThrowsExactly(IllegalStateException.class, () ->
                exceptionNow(completed)
        ).getMessage();
        if (m1 != null) assertEquals("Task completed with a result", m1);
        assertEquals("Task completed with a result", assertThrowsExactly(IllegalStateException.class, () ->
                exceptionNow(completedTask)
        ).getMessage());
        final String m12 = assertThrowsExactly(IllegalStateException.class, () ->
                exceptionNow(completedCffu)
        ).getMessage();
        if (m12 != null) assertEquals("Task completed with a result", m12);
        assertSame(CffuState.SUCCESS, state(completed));
        assertSame(CffuState.SUCCESS, state(completedTask));
        assertSame(CffuState.SUCCESS, state(completedCffu));

        ////////////////////////////////////////////////////////////////////////////////
        // failed tasks
        ////////////////////////////////////////////////////////////////////////////////

        final CompletableFuture<Object> failed = failedFuture(rte);
        final FutureTask<Integer> failedTask = new FutureTask<>(() -> {
            throw rte;
        });
        failedTask.run();
        final Cffu<Object> failedCffu = cffuFactory.failedFuture(rte);

        assertSame(rte, assertThrowsExactly(CompletionException.class, failed::join).getCause());
        // same as CompletableFuture.join method
        assertSame(rte, assertThrowsExactly(CompletionException.class, () ->
                join(failed, SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertEquals(anotherN, getSuccessNow(failed, anotherN));
        assertNull(getSuccessNow(failed, null));
        final String m2 = assertThrowsExactly(IllegalStateException.class, () ->
                resultNow(failed)
        ).getMessage();
        if (m2 != null) assertEquals("Task completed with exception", m2);
        assertNull(getSuccessNow(failed, null));
        final String m22 = assertThrowsExactly(IllegalStateException.class, () ->
                resultNow(failedTask)
        ).getMessage();
        final String m23 = assertThrowsExactly(IllegalStateException.class, () ->
                resultNow(failedCffu)
        ).getMessage();
        if (m23 != null) assertEquals("Task completed with exception", m22);
        assertSame(rte, exceptionNow(failed));
        assertSame(rte, exceptionNow(failedTask));
        assertSame(rte, exceptionNow(failedCffu));
        assertSame(CffuState.FAILED, state(failed));
        assertSame(CffuState.FAILED, state(failedTask));
        assertSame(CffuState.FAILED, state(failedCffu));

        ////////////////////////////////////////////////////////////////////////////////
        // cancelled tasks
        ////////////////////////////////////////////////////////////////////////////////

        CompletableFuture<Object> cancelled = cancelledFuture();

        assertThrowsExactly(CancellationException.class, cancelled::join);
        // same as CompletableFuture.join method
        assertThrowsExactly(CancellationException.class, () ->
                join(cancelled, SHORT_WAIT_MS, MILLISECONDS)
        );
        final String m3 = assertThrowsExactly(IllegalStateException.class, () ->
                resultNow(cancelled)
        ).getMessage();
        if (m3 != null) assertEquals("Task was cancelled", m3);
        final String m4 = assertThrowsExactly(IllegalStateException.class, () ->
                exceptionNow(cancelled)
        ).getMessage();
        if (m4 != null) assertEquals("Task was cancelled", m4);
        assertSame(CffuState.CANCELLED, state(cancelled));

        ////////////////////////////////////////////////////////////////////////////////
        // incomplete tasks
        ////////////////////////////////////////////////////////////////////////////////

        final CompletableFuture<Object> incomplete = incompleteCf();

        assertInstanceOf(TimeoutException.class, assertThrowsExactly(CompletionException.class, () ->
                join(incomplete, SHORT_WAIT_MS, MILLISECONDS)
        ).getCause());
        assertEquals(anotherN, getSuccessNow(incomplete, anotherN));
        assertNull(getSuccessNow(incomplete, null));
        final String m5 = assertThrowsExactly(IllegalStateException.class, () ->
                resultNow(incomplete)
        ).getMessage();
        if (m5 != null) assertEquals("Task has not completed", m5);
        final String m6 = assertThrowsExactly(IllegalStateException.class, () ->
                exceptionNow(incomplete)
        ).getMessage();
        if (m6 != null) assertEquals("Task has not completed", m6);
        assertSame(CffuState.RUNNING, state(incomplete));

        // Incomplete Future -> join before timeout
        CompletableFuture<Integer> later = completeLaterCf(n);
        assertEquals(n, join(later, LONG_WAIT_MS, MILLISECONDS));
    }

    @Test
    @EnabledForJreRange(min = JRE.JAVA_19)
    void test_toCffuState_null() {
        assertThrowsExactly(NullPointerException.class, () -> CffuState.toCffuState(null));
    }

    @Test
    void test_getSuccessNow_whenJoinThrowsDespiteNormalCompletionCheck() {
        // join() throwing here is the obtrudeException race: isDone && !isCompletedExceptionally
        // passed, then the future was forced exceptional before join().
        JoinThrowsCf<Integer> completionEx = new JoinThrowsCf<>();
        completionEx.complete(n);
        completionEx.joinThrow = rte;
        assertEquals(anotherN, getSuccessNow(completionEx, anotherN));
        assertNull(getSuccessNow(completionEx, null));

        JoinThrowsCf<Integer> cancellationEx = new JoinThrowsCf<>();
        cancellationEx.complete(n);
        cancellationEx.joinThrow = new CancellationException("obtrude");
        assertEquals(anotherN, getSuccessNow(cancellationEx, anotherN));
    }

    /**
     * Covers the Java 18- fallback in {@code resultNow}/{@code exceptionNow}/{@code state}:
     * retry after {@link InterruptedException}, restore the interrupt flag, and treat
     * {@code get()} throwing {@link CancellationException} as cancelled.
     * On Java 19+ this exercises the JDK {@link Future} default methods instead.
     */
    @Test
    void test_resultNow_exceptionNow_state_interruptAndInconsistentFuture() {
        Thread.interrupted();
        try {
            ScriptedFuture<Integer> interruptedThenValue = new ScriptedFuture<>(true, false,
                    new InterruptedException("once"), n);
            assertEquals(n, resultNow(interruptedThenValue));
            assertTrue(currentThread().isInterrupted());
            Thread.interrupted();

            String cancelledMsg = assertThrowsExactly(IllegalStateException.class, () ->
                    resultNow(new ScriptedFuture<>(true, false, new CancellationException("inconsistent")))
            ).getMessage();
            assertEquals("Task was cancelled", cancelledMsg);

            ScriptedFuture<Integer> interruptedThenFail = new ScriptedFuture<>(true, false,
                    new InterruptedException("once"), new ExecutionException(rte));
            assertSame(rte, exceptionNow(interruptedThenFail));
            assertTrue(currentThread().isInterrupted());
            Thread.interrupted();

            ScriptedFuture<Integer> interruptedThenSuccess = new ScriptedFuture<>(true, false,
                    new InterruptedException("once"), n);
            assertSame(CffuState.SUCCESS, state(interruptedThenSuccess));
            assertTrue(currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void test_write() throws Exception {
        ////////////////////////////////////////
        // completeAsync
        ////////////////////////////////////////

        // tests in ForkJoinPool(commonPool)
        {
            final CompletableFuture<Integer> f = incompleteCf();
            final CompletableFuture<Integer> o = completeAsync(f, () -> n);
            assertEquals(n, o.get());
            assertSame(f, o);
        }
        // tests in ThreadPoolExecutor
        {
            final CompletableFuture<Integer> f = incompleteCf();
            final CompletableFuture<Integer> o = completeAsync(f, () -> n);
            assertEquals(n, o.get());
            assertSame(f, o);
        }

        if (isJava9Plus()) {
            CompletableFuture<Integer> f = (CompletableFuture<Integer>) completedStage(n);
            assertThrowsExactly(UnsupportedOperationException.class, () ->
                    completeAsync(f, () -> anotherN)
            );
        } else {
            CompletableFuture<Integer> f = (CompletableFuture<Integer>) completedStage(n);
            final CompletableFuture<Integer> o = completeAsync(f, () -> anotherN);
            assertEquals(n, o.get());
            assertSame(f, o);
        }

        {
            final CompletableFuture<Integer> f = incompleteCf();
            final CompletableFuture<Integer> o = completeAsync(f, () -> {
                throw rte;
            });
            assertSame(rte, assertThrowsExactly(ExecutionException.class, o::get).getCause());
            assertSame(f, o);
        }

        {
            final CompletableFuture<Integer> f = completedFuture(n);
            final CompletableFuture<Integer> o = completeAsync(f, () -> anotherN);
            assertEquals(n, o.get());
            assertSame(f, o);
        }

        ////////////////////////////////////////
        // completeExceptionallyAsync
        ////////////////////////////////////////

        // tests in ForkJoinPool(commonPool)
        {
            final CompletableFuture<Object> f = incompleteCf();
            final CompletableFuture<Object> o = completeExceptionallyAsync(f, () -> rte);
            assertSame(rte, assertThrowsExactly(ExecutionException.class, o::get).getCause());
            assertSame(f, o);
        }
        // tests in ThreadPoolExecutor
        {
            final CompletableFuture<Object> f = incompleteCf();
            final CompletableFuture<Object> o = completeExceptionallyAsync(f, () -> rte, testExecutor);
            assertSame(rte, assertThrowsExactly(ExecutionException.class, o::get).getCause());
            assertSame(f, o);
        }

        if (isJava9Plus()) {
            CompletableFuture<Integer> f = (CompletableFuture<Integer>) completedStage(n);
            assertThrowsExactly(UnsupportedOperationException.class, () ->
                    completeExceptionallyAsync(f, () -> rte)
            );
        } else {
            CompletableFuture<Integer> f = (CompletableFuture<Integer>) completedStage(n);
            final CompletableFuture<Integer> o = completeExceptionallyAsync(f, () -> rte);
            assertEquals(n, o.get());
            assertSame(f, o);
        }

        {
            final CompletableFuture<Object> f = incompleteCf();
            final CompletableFuture<Object> o = completeExceptionallyAsync(f, () -> {
                throw anotherRte;
            });
            assertSame(anotherRte, assertThrowsExactly(ExecutionException.class, o::get).getCause());
            assertSame(f, o);
        }

        {
            final CompletableFuture<Integer> f = completedFuture(n);
            final CompletableFuture<Integer> o = completeExceptionallyAsync(f, () -> rte);
            assertEquals(n, o.get());
            assertSame(f, o);
        }
    }

    // endregion
    // region## Re-Config Methods of CompletableFuture

    @Test
    void test_re_config() throws Exception {
        CompletionStage<Integer> mf = minimalCompletionStage(completedFuture(n));
        assertEquals(n, mf.toCompletableFuture().get());

        CompletableFuture<Integer> cf = incompleteCf();
        copy(cf).complete(n);
        assertFalse(cf.isDone());

        CompletableFuture<Object> incomplete = newIncompleteFuture(cf);
        assertFalse(incomplete.isDone());
        incomplete.complete(n);
        assertFalse(cf.isDone());
    }

    @Test
    void test_defaultExecutor() {
        assertIsCfDefaultExecutor(defaultExecutor(completedFuture(null)));
        assertIsCfDefaultExecutor(LLCF.screenExecutor(commonPool()));

        ExecutorService e = Executors.newCachedThreadPool();
        assertSame(e, LLCF.screenExecutor(e));

        if (isJava9Plus())
            assertSame(testFjExecutor, defaultExecutor(new CustomizedExecutorCf<>()));
        else
            assertIsCfDefaultExecutor(defaultExecutor(new CustomizedExecutorCf<>()));

        // Cffu
        assertSame(testExecutor, defaultExecutor(testCffuFac.completedFuture(null)));

        final UnsupportedOperationException ex = assertThrowsExactly(UnsupportedOperationException.class,
                () -> defaultExecutor(new FooCs<>(new CompletableFuture<>())));
        assertTrue(ex.getMessage().startsWith("Unsupported CompletionStage subclass: "));
    }

    private static class CustomizedExecutorCf<T> extends CompletableFuture<T> {
        public Executor defaultExecutor() {
            return testFjExecutor;
        }
    }

    private static final class JoinThrowsCf<T> extends CompletableFuture<T> {
        volatile Throwable joinThrow;

        @Override
        public T join() {
            Throwable t = joinThrow;
            if (t instanceof CancellationException) throw (CancellationException) t;
            if (t != null) throw new CompletionException(t);
            return super.join();
        }
    }

    /**
     * A non-{@link CompletableFuture} / non-{@link BaseCffu} Future with scripted {@code get()} outcomes.
     */
    private static final class ScriptedFuture<T> implements Future<T> {
        private final boolean done;
        private final boolean cancelled;
        private final Object[] outcomes;
        private int index;

        ScriptedFuture(boolean done, boolean cancelled, Object... outcomes) {
            this.done = done;
            this.cancelled = cancelled;
            this.outcomes = outcomes;
        }

        @Override
        public boolean cancel(boolean mayInterruptIfRunning) {return false;}

        @Override
        public boolean isCancelled() {return cancelled;}

        @Override
        public boolean isDone() {return done;}

        @Override
        @SuppressWarnings("unchecked")
        public T get() throws InterruptedException, ExecutionException {
            Object o = outcomes[Math.min(index++, outcomes.length - 1)];
            if (o instanceof InterruptedException) throw (InterruptedException) o;
            if (o instanceof ExecutionException) throw (ExecutionException) o;
            if (o instanceof CancellationException) throw (CancellationException) o;
            if (o instanceof RuntimeException) throw (RuntimeException) o;
            if (o instanceof Error) throw (Error) o;
            return (T) o;
        }

        @Override
        public T get(long timeout, TimeUnit unit) throws InterruptedException, ExecutionException {
            return get();
        }
    }

    // endregion
    // endregion
    // region# Util Methods(static methods)

    @Test
    void test_unwrapCfException() {
        RuntimeException rt1 = new RuntimeException();
        ExecutionException ee1 = new ExecutionException(rt1);
        assertSame(rt1, unwrapCfException(ee1));

        CompletionException ce1 = new CompletionException(rt1);
        assertSame(rt1, unwrapCfException(ce1));

        CompletionException nakedCe = new CompletionException() {
            @java.io.Serial
            private static final long serialVersionUID = 0;
        };
        assertSame(nakedCe, unwrapCfException(nakedCe));

        assertSame(rte, unwrapCfException(rte));

        Throwable ex = new RuntimeException(new RuntimeException(new IllegalArgumentException()));
        assertSame(ex, unwrapCfException(ex));
    }

    @Test
    void test_unwrapCfException_loop() {
        {
            CompletionException completionException = new CompletionException() {
                @java.io.Serial
                private static final long serialVersionUID = 0;
            };
            ExecutionException ee1 = new ExecutionException(completionException);

            completionException.initCause(ee1);

            assertLoopEx(completionException);
        }
        {
            CompletionException completionException = new CompletionException() {
                @java.io.Serial
                private static final long serialVersionUID = 0;
            };
            ExecutionException ee1 = new ExecutionException(completionException);
            CompletionException ce2 = new CompletionException(ee1);
            ExecutionException ee3 = new ExecutionException(ce2);

            completionException.initCause(ee3);

            assertLoopEx(completionException);
        }
    }

    private void assertLoopEx(Throwable ex) {
        assertSame(ex, unwrapCfException(ex));

        final ExecutionException ee = new ExecutionException(ex);
        assertSame(ee, unwrapCfException(ee));

        final CompletionException ce = new CompletionException(ex);
        assertSame(ce, unwrapCfException(ce));
    }

    // endregion
    // region# Test helper fields

    private static final String testName = "CompletableFutureUtilsTest";
}
