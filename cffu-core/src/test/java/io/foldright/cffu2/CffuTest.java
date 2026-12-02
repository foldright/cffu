package io.foldright.cffu2;

import io.foldright.cffu2.tuple.Tuple2;
import io.foldright.cffu2.tuple.Tuple3;
import io.foldright.cffu2.tuple.Tuple4;
import io.foldright.cffu2.tuple.Tuple5;
import io.foldright.test_utils.TestUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledForJreRange;
import org.junit.jupiter.api.condition.JRE;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

import static io.foldright.test_utils.TestUtils.*;
import static io.foldright.test_utils.TestingConstants.*;
import static io.foldright.test_utils.TestingExecutorUtils.testCffuFac;
import static io.foldright.test_utils.TestingExecutorUtils.testExecutor;
import static java.util.Arrays.asList;
import static java.util.Collections.emptyList;
import static java.util.concurrent.CompletableFuture.completedFuture;
import static java.util.concurrent.TimeUnit.*;
import static java.util.function.Function.identity;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;


/**
 * NOTE:
 * <p>
 * Use {@code java} code to test the api usage problem of {@link Cffu};
 * Do NOT rewrite to {@code kotlin}.
 */
@SuppressWarnings("RedundantThrows")
class CffuTest {
    // region# Simple then* Methods of CompletionStage
    //
    //    - thenApply*(Function):  T -> U
    //    - thenAccept*(Consumer): T -> Void
    //    - thenRun*(Runnable):    Void -> Void

    @Test
    void test_singleActionAndForget() throws Exception {
        final Cffu<Integer> completed = testCffuFac.completedFuture(n);
        final AtomicInteger counter = new AtomicInteger();

        assertSame(completed, completed.thenAcceptAndForget(counter::addAndGet));
        assertEquals(n, counter.get(), "thenAcceptAndForget consumes the value synchronously");

        assertSame(completed, completed.thenAcceptAsyncAndForget(counter::addAndGet));
        assertSame(completed, completed.thenAcceptAsyncAndForget(counter::addAndGet, testExecutor));
        assertSame(completed, completed.thenRunAndForget(counter::incrementAndGet));
        assertSame(completed, completed.thenRunAsyncAndForget(counter::incrementAndGet));
        assertSame(completed, completed.thenRunAsyncAndForget(counter::incrementAndGet, testExecutor));

        sleep(MEDIAN_WAIT_MS);
        assertEquals(3 * n + 3, counter.get(), "every single-action *AndForget variant runs its action exactly once");
        assertEquals(n, completed.join(), "the input stage is returned unchanged");
    }

    @Test
    void test_bothAndForget() throws Exception {
        final Cffu<Integer> completed = testCffuFac.completedFuture(n);
        final Cffu<Integer> other = testCffuFac.completedFuture(anotherN);
        final AtomicInteger counter = new AtomicInteger();

        assertSame(completed, completed.thenAcceptBothAndForget(other, (a, b) -> counter.addAndGet(a + b)));
        assertEquals(n + anotherN, counter.get(), "thenAcceptBothAndForget consumes both values synchronously");

        assertSame(completed, completed.thenAcceptBothAsyncAndForget(other, (a, b) -> counter.addAndGet(a + b)));
        assertSame(completed, completed.thenAcceptBothAsyncAndForget(other, (a, b) -> counter.addAndGet(a + b), testExecutor));
        assertSame(completed, completed.runAfterBothAndForget(other, counter::incrementAndGet));
        assertSame(completed, completed.runAfterBothAsyncAndForget(other, counter::incrementAndGet));
        assertSame(completed, completed.runAfterBothAsyncAndForget(other, counter::incrementAndGet, testExecutor));

        sleep(MEDIAN_WAIT_MS);
        assertEquals(3 * (n + anotherN) + 3, counter.get(), "every both *AndForget variant runs its action exactly once");
        assertEquals(n, completed.join(), "the input stage is returned unchanged");
    }

    @Test
    void test_eitherAndForget() throws Exception {
        // this cffu completes first: the action runs with this cffu's value
        final Cffu<Integer> completed = testCffuFac.completedFuture(n);
        final Cffu<Integer> pending = testCffuFac.newIncompleteCffu();
        final AtomicInteger counter = new AtomicInteger();

        assertSame(completed, completed.acceptEitherAndForget(pending, counter::addAndGet));
        assertEquals(n, counter.get(), "acceptEitherAndForget consumes this cffu's value synchronously");

        assertSame(completed, completed.acceptEitherAsyncAndForget(pending, counter::addAndGet));
        assertSame(completed, completed.acceptEitherAsyncAndForget(pending, counter::addAndGet, testExecutor));
        assertSame(completed, completed.runAfterEitherAndForget(pending, counter::incrementAndGet));
        assertSame(completed, completed.runAfterEitherAsyncAndForget(pending, counter::incrementAndGet));
        assertSame(completed, completed.runAfterEitherAsyncAndForget(pending, counter::incrementAndGet, testExecutor));

        sleep(MEDIAN_WAIT_MS);
        assertEquals(3 * n + 3, counter.get(), "every either *AndForget variant runs its action exactly once");
        assertEquals(n, completed.join(), "the input stage is returned unchanged");
    }

    @Test
    void test_eitherAndForget_otherCompletesFirst() throws Exception {
        // the other stage completes first: the action runs with the other stage's value,
        // even though this cffu is still incomplete
        final Cffu<Integer> pendingThis = testCffuFac.newIncompleteCffu();
        final Cffu<Integer> completedOther = testCffuFac.completedFuture(anotherN);
        final AtomicInteger acceptCounter = new AtomicInteger();

        assertSame(pendingThis, pendingThis.acceptEitherAndForget(completedOther, acceptCounter::addAndGet));
        assertEquals(anotherN, acceptCounter.get(), "acceptEitherAndForget consumes the other stage's value synchronously");

        assertSame(pendingThis, pendingThis.acceptEitherAsyncAndForget(completedOther, acceptCounter::addAndGet));
        assertSame(pendingThis, pendingThis.acceptEitherAsyncAndForget(completedOther, acceptCounter::addAndGet, testExecutor));

        final AtomicInteger runCounter = new AtomicInteger();
        assertSame(pendingThis, pendingThis.runAfterEitherAndForget(completedOther, runCounter::incrementAndGet));
        assertSame(pendingThis, pendingThis.runAfterEitherAsyncAndForget(completedOther, runCounter::incrementAndGet));
        assertSame(pendingThis, pendingThis.runAfterEitherAsyncAndForget(completedOther, runCounter::incrementAndGet, testExecutor));

        sleep(MEDIAN_WAIT_MS);
        assertEquals(3 * anotherN, acceptCounter.get(), "every acceptEither *AndForget variant runs its action exactly once");
        assertEquals(3, runCounter.get(), "every runAfterEither *AndForget variant runs its action exactly once");
        assertFalse(pendingThis.isDone(), "the input stage is returned unchanged");
    }

    // endregion
    // region# Then-Multi-Actions(thenM*) Methods

    @Test
    void test_thenMApply() throws Exception {
        final Cffu<Integer> completed = testCffuFac.completedFuture(n);

        final Function<Integer, Integer> function_n = (x) -> {
            snoreZzz();
            return n;
        };


        final long tick = System.currentTimeMillis();
        @SuppressWarnings("unchecked")
        MCffu<Integer, List<Integer>>[] cfs = new MCffu[]{
                completed.thenMApplyFailFastAsync(function_n, function_n),
                completed.thenMApplyFailFastAsync(testExecutor, function_n, function_n),
                completed.thenMApplyAllSuccessAsync(anotherN, function_n, function_n),
                completed.thenMApplyAllSuccessAsync(testExecutor, anotherN, function_n, function_n),
                completed.thenMApplyMostSuccessAsync(anotherN, LONG_WAIT_MS, MILLISECONDS, function_n, function_n),
                completed.thenMApplyMostSuccessAsync(testExecutor, anotherN, LONG_WAIT_MS, MILLISECONDS, function_n, function_n),
                completed.thenMApplyAsync(function_n, function_n),
                completed.thenMApplyAsync(testExecutor, function_n, function_n)
        };
        assertTrue(System.currentTimeMillis() - tick < 50);

        for (MCffu<Integer, List<Integer>> cf : cfs) {
            assertEquals(Arrays.asList(n, n), cf.get());
        }


        final long tick1 = System.currentTimeMillis();
        @SuppressWarnings("unchecked")
        Cffu<Integer>[] cfs1 = new Cffu[]{
                completed.thenMApplyAnySuccessAsync(function_n, function_n),
                completed.thenMApplyAnySuccessAsync(testExecutor, function_n, function_n),
                completed.thenMApplyAnyAsync(function_n, function_n),
                completed.thenMApplyAnyAsync(testExecutor, function_n, function_n),
        };
        assertTrue(System.currentTimeMillis() - tick1 < 50);

        for (Cffu<Integer> cf : cfs1) {
            assertEquals(n, cf.get());
        }
    }

    @Test
    void test_thenMAccept() throws Exception {
        final Cffu<Integer> completed = testCffuFac.completedFuture(n);
        final Consumer<Integer> consumer = (x) -> {
            assertEquals(n, x);
            snoreZzz();
        };

        final long tick = System.currentTimeMillis();
        @SuppressWarnings("unchecked")
        Cffu<List<Integer>>[] cfs = new Cffu[]{
                completed.thenMAcceptAsync(consumer, consumer),
                completed.thenMAcceptAsync(testExecutor, consumer, consumer),
                completed.thenMAcceptFailFastAsync(consumer, consumer),
                completed.thenMAcceptFailFastAsync(testExecutor, consumer, consumer),
                completed.thenMAcceptAnySuccessAsync(consumer, consumer),
                completed.thenMAcceptAnySuccessAsync(testExecutor, consumer, consumer),
                completed.thenMAcceptAnyAsync(consumer, consumer),
                completed.thenMAcceptAnyAsync(testExecutor, consumer, consumer)
        };
        assertTrue(System.currentTimeMillis() - tick < 50);

        for (Cffu<List<Integer>> cf : cfs) {
            assertNull(cf.get());
        }

        final AtomicInteger counter = new AtomicInteger();
        final Consumer<Integer> addAndGet = counter::addAndGet;
        Cffu<Integer> f = completed.thenMAcceptAsyncAndForget(addAndGet, addAndGet);
        assertSame(completed, f);
        f = completed.thenMAcceptAsyncAndForget(testExecutor, addAndGet, addAndGet);
        assertSame(completed, f);

        sleep(MEDIAN_WAIT_MS);
        assertEquals(n * 4, counter.get());

    }

    @Test
    void test_thenMRun() throws Exception {
        final Cffu<Object> completed = testCffuFac.completedFuture(null);
        final Runnable runnable = TestUtils::snoreZzz;

        final long tick = System.currentTimeMillis();
        @SuppressWarnings("unchecked")
        Cffu<Void>[] cfs = new Cffu[]{
                completed.thenMRunAsync(runnable, runnable),
                completed.thenMRunAsync(testExecutor, runnable, runnable),
                completed.thenMRunFailFastAsync(runnable, runnable),
                completed.thenMRunFailFastAsync(testExecutor, runnable, runnable),
                completed.thenMRunAnySuccessAsync(runnable, runnable),
                completed.thenMRunAnySuccessAsync(testExecutor, runnable, runnable),
                completed.thenMRunAnyAsync(runnable, runnable),
                completed.thenMRunAnyAsync(testExecutor, runnable, runnable),
        };
        assertTrue(System.currentTimeMillis() - tick < 50);

        for (Cffu<Void> cf : cfs) {
            assertNull(cf.get());
        }

        final AtomicInteger counter = new AtomicInteger();
        final Runnable incrementAndGet = counter::incrementAndGet;
        Cffu<Object> f = completed.thenMRunAsyncAndForget(incrementAndGet, incrementAndGet);
        assertSame(completed, f);
        f = completed.thenMRunAsyncAndForget(testExecutor, incrementAndGet, incrementAndGet);
        assertSame(completed, f);

        sleep(MEDIAN_WAIT_MS);
        assertEquals(4, counter.get());
    }

    // endregion
    // region# Then-Multi-Actions-Tuple(thenMTuple*) Methods

    @Test
    void test_thenMApplyTupleAsync() throws Exception {
        final Cffu<Integer> completed = testCffuFac.completedFuture(n);
        final Function<Integer, Integer> function_n = (x) -> {
            nap();
            return n + n;
        };

        final Function<Integer, String> function_s = (x) -> {
            nap();
            return s + n;
        };

        final Function<Integer, Double> function_d = (x) -> {
            nap();
            return d + n;
        };
        final Function<Integer, Integer> function_an = (x) -> {
            nap();
            return anotherN + n;
        };
        final Function<Integer, Integer> function_nnn = (x) -> {
            nap();
            return nnn + n;
        };

        assertEquals(Tuple2.of(n + n, s + n), completed.tupleOps().thenMApplyTupleFailFastAsync(function_n, function_s).get());
        assertEquals(Tuple2.of(n + n, s + n), completed.tupleOps().thenMApplyTupleFailFastAsync(function_n, function_s, testExecutor).get());
        assertEquals(Tuple3.of(n + n, s + n, d + n), completed.tupleOps().thenMApplyTupleFailFastAsync(function_n, function_s, function_d).get());
        assertEquals(Tuple3.of(n + n, s + n, d + n), completed.tupleOps().thenMApplyTupleFailFastAsync(function_n, function_s, function_d, testExecutor).get());
        assertEquals(Tuple4.of(n + n, s + n, d + n, anotherN + n), completed.tupleOps().thenMApplyTupleFailFastAsync(function_n, function_s, function_d, function_an).get());
        assertEquals(Tuple4.of(n + n, s + n, d + n, anotherN + n), completed.tupleOps().thenMApplyTupleFailFastAsync(function_n, function_s, function_d, function_an, testExecutor).get());
        assertEquals(Tuple5.of(n + n, s + n, d + n, anotherN + n, nnn + n), completed.tupleOps().thenMApplyTupleFailFastAsync(function_n, function_s, function_d, function_an, function_nnn).get());
        assertEquals(Tuple5.of(n + n, s + n, d + n, anotherN + n, nnn + n), completed.tupleOps().thenMApplyTupleFailFastAsync(function_n, function_s, function_d, function_an, function_nnn, testExecutor).get());

        assertEquals(Tuple2.of(n + n, s + n), completed.tupleOps().thenMApplyAllSuccessTupleAsync(function_n, function_s).get());
        assertEquals(Tuple2.of(n + n, s + n), completed.tupleOps().thenMApplyAllSuccessTupleAsync(function_n, function_s, testExecutor).get());
        assertEquals(Tuple3.of(n + n, s + n, d + n), completed.tupleOps().thenMApplyAllSuccessTupleAsync(function_n, function_s, function_d).get());
        assertEquals(Tuple3.of(n + n, s + n, d + n), completed.tupleOps().thenMApplyAllSuccessTupleAsync(function_n, function_s, function_d, testExecutor).get());
        assertEquals(Tuple4.of(n + n, s + n, d + n, anotherN + n), completed.tupleOps().thenMApplyAllSuccessTupleAsync(function_n, function_s, function_d, function_an).get());
        assertEquals(Tuple4.of(n + n, s + n, d + n, anotherN + n), completed.tupleOps().thenMApplyAllSuccessTupleAsync(function_n, function_s, function_d, function_an, testExecutor).get());
        assertEquals(Tuple5.of(n + n, s + n, d + n, anotherN + n, nnn + n), completed.tupleOps().thenMApplyAllSuccessTupleAsync(function_n, function_s, function_d, function_an, function_nnn).get());
        assertEquals(Tuple5.of(n + n, s + n, d + n, anotherN + n, nnn + n), completed.tupleOps().thenMApplyAllSuccessTupleAsync(function_n, function_s, function_d, function_an, function_nnn, testExecutor).get());

        assertEquals(Tuple2.of(n + n, s + n), completed.tupleOps().thenMApplyMostSuccessTupleAsync(MEDIAN_WAIT_MS, MILLISECONDS, function_n, function_s).get());
        assertEquals(Tuple2.of(n + n, s + n), completed.tupleOps().thenMApplyMostSuccessTupleAsync(MEDIAN_WAIT_MS, MILLISECONDS, function_n, function_s, testExecutor).get());
        assertEquals(Tuple3.of(n + n, s + n, d + n), completed.tupleOps().thenMApplyMostSuccessTupleAsync(MEDIAN_WAIT_MS, MILLISECONDS, function_n, function_s, function_d).get());
        assertEquals(Tuple3.of(n + n, s + n, d + n), completed.tupleOps().thenMApplyMostSuccessTupleAsync(MEDIAN_WAIT_MS, MILLISECONDS, function_n, function_s, function_d, testExecutor).get());
        assertEquals(Tuple4.of(n + n, s + n, d + n, anotherN + n), completed.tupleOps().thenMApplyMostSuccessTupleAsync(MEDIAN_WAIT_MS, MILLISECONDS, function_n, function_s, function_d, function_an).get());
        assertEquals(Tuple4.of(n + n, s + n, d + n, anotherN + n), completed.tupleOps().thenMApplyMostSuccessTupleAsync(MEDIAN_WAIT_MS, MILLISECONDS, function_n, function_s, function_d, function_an, testExecutor).get());
        assertEquals(Tuple5.of(n + n, s + n, d + n, anotherN + n, nnn + n), completed.tupleOps().thenMApplyMostSuccessTupleAsync(MEDIAN_WAIT_MS, MILLISECONDS, function_n, function_s, function_d, function_an, function_nnn).get());
        assertEquals(Tuple5.of(n + n, s + n, d + n, anotherN + n, nnn + n), completed.tupleOps().thenMApplyMostSuccessTupleAsync(MEDIAN_WAIT_MS, MILLISECONDS, function_n, function_s, function_d, function_an, function_nnn, testExecutor).get());

        assertEquals(Tuple2.of(n + n, s + n), completed.tupleOps().thenMApplyTupleAsync(function_n, function_s).get());
        assertEquals(Tuple2.of(n + n, s + n), completed.tupleOps().thenMApplyTupleAsync(function_n, function_s, testExecutor).get());
        assertEquals(Tuple3.of(n + n, s + n, d + n), completed.tupleOps().thenMApplyTupleAsync(function_n, function_s, function_d).get());
        assertEquals(Tuple3.of(n + n, s + n, d + n), completed.tupleOps().thenMApplyTupleAsync(function_n, function_s, function_d, testExecutor).get());
        assertEquals(Tuple4.of(n + n, s + n, d + n, anotherN + n), completed.tupleOps().thenMApplyTupleAsync(function_n, function_s, function_d, function_an).get());
        assertEquals(Tuple4.of(n + n, s + n, d + n, anotherN + n), completed.tupleOps().thenMApplyTupleAsync(function_n, function_s, function_d, function_an, testExecutor).get());
        assertEquals(Tuple5.of(n + n, s + n, d + n, anotherN + n, nnn + n), completed.tupleOps().thenMApplyTupleAsync(function_n, function_s, function_d, function_an, function_nnn).get());
        assertEquals(Tuple5.of(n + n, s + n, d + n, anotherN + n, nnn + n), completed.tupleOps().thenMApplyTupleAsync(function_n, function_s, function_d, function_an, function_nnn, testExecutor).get());
    }

    // endregion
    // region# thenBoth* Methods(binary input) of CompletionStage

    @Test
    void bothFailFast() throws Exception {
        Cffu<Integer> cf = testCffuFac.newIncompleteCffu();
        final Cffu<Integer> failed = testCffuFac.failedFuture(rte);

        final Runnable runnable = () -> {};
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                cf.runAfterBothFailFast(failed, runnable).get(1, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                cf.runAfterBothFailFastAsync(failed, runnable).get(1, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                cf.runAfterBothFailFastAsync(failed, runnable, testExecutor).get(1, MILLISECONDS)
        ).getCause());

        BiConsumer<Integer, Integer> bc = (i1, i2) -> {};
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                cf.thenAcceptBothFailFast(failed, bc).get(1, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                cf.thenAcceptBothFailFastAsync(failed, bc).get(1, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                cf.thenAcceptBothFailFastAsync(failed, bc, testExecutor).get(1, MILLISECONDS)
        ).getCause());

        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                cf.thenCombineFailFast(failed, Integer::sum).get(1, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                cf.thenCombineFailFastAsync(failed, Integer::sum).get(1, MILLISECONDS)
        ).getCause());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                cf.thenCombineFailFastAsync(failed, Integer::sum, testExecutor).get(1, MILLISECONDS)
        ).getCause());
    }

    // endregion
    // region# thenEither* Methods(binary input) of CompletionStage

    @Test
    void test_either_success() throws Exception {
        final Cffu<Integer> failed = testCffuFac.failedFuture(rte);
        Cffu<Integer> cf = testCffuFac.completedFuture(n);

        final Runnable runnable = () -> {};
        assertNull(failed.runAfterEitherSuccess(cf, runnable).get());
        assertNull(failed.runAfterEitherSuccessAsync(cf, runnable).get());
        assertNull(failed.runAfterEitherSuccessAsync(cf, runnable, testExecutor).get());

        Consumer<Integer> c = i -> {};
        assertNull(failed.acceptEitherSuccess(cf, c).get());
        assertNull(failed.acceptEitherSuccessAsync(cf, c).get());
        assertNull(failed.acceptEitherSuccessAsync(cf, c, testExecutor).get());

        assertEquals(n, failed.applyToEitherSuccess(cf, identity()).get());
        assertEquals(n, failed.applyToEitherSuccessAsync(cf, identity()).get());
        assertEquals(n, failed.applyToEitherSuccessAsync(cf, identity(), testExecutor).get());
    }

    // endregion
    // region# Error Handling Methods of CompletionStage

    @Test
    void test_catching() throws Exception {
        Cffu<Integer> failed = testCffuFac.failedFuture(rte);

        assertEquals(n, failed.catching(RuntimeException.class, ex -> n).get());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                failed.catching(IndexOutOfBoundsException.class, ex -> n).get()
        ).getCause());

        assertEquals(n, failed.catchingAsync(RuntimeException.class, ex -> n).get());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                failed.catchingAsync(IndexOutOfBoundsException.class, ex -> n).get()
        ).getCause());

        Cffu<Integer> success = testCffuFac.completedFuture(n);

        assertEquals(n, success.catching(RuntimeException.class, ex -> anotherN).get());
        assertEquals(n, success.catching(IndexOutOfBoundsException.class, ex -> anotherN).get());

        assertEquals(n, success.catchingAsync(RuntimeException.class, ex -> anotherN).get());
        assertEquals(n, success.catchingAsync(IndexOutOfBoundsException.class, ex -> anotherN).get());
    }

    // endregion
    // region# Timeout Control Methods
    // also tested in CffuApiCompatibilityTest

    @Test
    void test_timeout() throws Exception {
        assertInstanceOf(TimeoutException.class, assertThrowsExactly(ExecutionException.class, () ->
                testCffuFac.newIncompleteCffu().orTimeout(1, MILLISECONDS).get()
        ).getCause());
        assertInstanceOf(TimeoutException.class, assertThrowsExactly(ExecutionException.class, () ->
                testCffuFac.newIncompleteCffu().unsafeOrTimeout(1, MILLISECONDS).get()
        ).getCause());

        assertEquals(n, testCffuFac.completedFuture(n).orTimeout(1, MILLISECONDS).get());
        assertEquals(n, testCffuFac.completedFuture(n).unsafeOrTimeout(1, MILLISECONDS).get());

        assertEquals(n, testCffuFac.newIncompleteCffu().completeOnTimeout(
                n, 1, MILLISECONDS).get());
        assertEquals(n, testCffuFac.newIncompleteCffu().unsafeCompleteOnTimeout(
                n, 1, MILLISECONDS).get());

        assertEquals(n, testCffuFac.completedFuture(n).completeOnTimeout(
                anotherN, 1, MILLISECONDS).get());
        assertEquals(n, testCffuFac.completedFuture(n).unsafeCompleteOnTimeout(
                anotherN, 1, MILLISECONDS).get());
    }

    // endregion
    // region# Advanced Methods(compose* and handle-like methods)

    @Test
    void test_catchingCompose() throws Exception {
        Cffu<Integer> failed = testCffuFac.failedFuture(rte);

        assertEquals(n, failed.catchingCompose(RuntimeException.class, ex -> completedFuture(n)).get());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                failed.catchingCompose(IndexOutOfBoundsException.class, ex -> completedFuture(n)).get()
        ).getCause());

        assertEquals(n, failed.catchingComposeAsync(RuntimeException.class, ex -> completedFuture(n)).get());
        assertSame(rte, assertThrowsExactly(ExecutionException.class, () ->
                failed.catchingComposeAsync(IndexOutOfBoundsException.class, ex -> completedFuture(n)).get()
        ).getCause());

        Cffu<Integer> success = testCffuFac.completedFuture(n);

        assertEquals(n, success.catchingCompose(RuntimeException.class, ex -> completedFuture(anotherN)).get());
        assertEquals(n, success.catchingCompose(IndexOutOfBoundsException.class, ex -> completedFuture(anotherN)).get());

        assertEquals(n, success.catchingComposeAsync(RuntimeException.class, ex -> completedFuture(anotherN)).get());
        assertEquals(n, success.catchingComposeAsync(IndexOutOfBoundsException.class, ex -> completedFuture(anotherN)).get());
    }

    @Test
    void test_peek() throws Exception {
        BiConsumer<Object, Throwable> c = (v, ex) -> {};
        BiConsumer<Object, Throwable> ec = (v, ex) -> {throw anotherRte;};

        Cffu<Object> failed = testCffuFac.failedFuture(rte);
        assertSame(failed.peek(c), failed);
        assertSame(failed.peekAsync(c), failed);
        assertSame(failed.peekAsync(c, testExecutor), failed);
        assertSame(failed.peek(ec), failed);
        assertSame(failed.peekAsync(ec), failed);
        assertSame(failed.peekAsync(ec, testExecutor), failed);

        Cffu<Integer> success = testCffuFac.completedFuture(n);
        assertEquals(n, success.peek(c).get());
        assertEquals(n, success.peekAsync(c).get());
        assertEquals(n, success.peekAsync(c).get());
        assertEquals(n, success.peek(ec).get());
        assertEquals(n, success.peekAsync(ec).get());
        assertEquals(n, success.peekAsync(ec).get());
    }

    // endregion
    // region# Read(explicitly) Methods

    @Test
    void test_cffuJoin() {
        // Completed Future
        assertEquals(n, testCffuFac.completedFuture(n).join(1, MILLISECONDS));

        // Incomplete Future -> CompletionException with TimeoutException
        Cffu<Object> incomplete = testCffuFac.newIncompleteCffu();
        assertInstanceOf(TimeoutException.class, assertThrowsExactly(CompletionException.class, () ->
                incomplete.join(1, MILLISECONDS)
        ).getCause());

        // Failed Future -> CompletionException
        Cffu<Object> failed = testCffuFac.failedFuture(rte);
        assertSame(rte, assertThrowsExactly(CompletionException.class, () ->
                failed.join(1, MILLISECONDS)
        ).getCause());

        // Incomplete Future -> join before timeout

        Cffu<Integer> cffu = testCffuFac.supplyAsync(supplyLater(n));
        assertEquals(n, cffu.join(LONG_WAIT_MS, MILLISECONDS));
    }

    @Test
    void test_getSuccessNow() {
        final Consumer<Cffu<Integer>> check = (cf) -> {
            assertNull(cf.getSuccessNow(null));
            assertEquals(n, cf.getSuccessNow(n));
        };

        Cffu<Integer> incomplete = testCffuFac.newIncompleteCffu();
        check.accept(incomplete);

        Cffu<Integer> failed = testCffuFac.failedFuture(rte);
        check.accept(failed);

        incomplete.cancel(false);
        check.accept(incomplete);
    }

    @Test
    void test_cffuState() {
        Cffu<Object> incomplete = testCffuFac.newIncompleteCffu();

        assertEquals(CffuState.RUNNING, incomplete.cffuState());
        assertEquals(CffuState.SUCCESS, testCffuFac.completedFuture(n).cffuState());
        assertEquals(CffuState.FAILED, testCffuFac.failedFuture(rte).cffuState());

        incomplete.cancel(false);
        assertEquals(CffuState.CANCELLED, incomplete.cffuState());
    }

    // endregion
    // region# Write Methods
    // also tested in CffuApiCompatibilityTest

    // endregion
    // region# Re-Config Methods

    @Test
    void test_withCffuFactory() {
        Cffu<Integer> cf = testCffuFac.completedFuture(n);
        assertSame(testCffuFac, cf.cffuFactory());

        assertSame(forbidObtrudeMethodsCffuFactory, cf.withCffuFactory(forbidObtrudeMethodsCffuFactory).cffuFactory());

        Executor executor = Runnable::run;
        final Cffu<Integer> f2 = cf.withDefaultExecutor(executor);
        assertSame(executor, f2.defaultExecutor());
        assertEquals(testCffuFac.forbidObtrudeMethods(), f2.cffuFactory().forbidObtrudeMethods());
    }

    // endregion
    // region# Getter Methods of Cffu properties

    @Test
    void test_isMinimalStage() {
        Cffu<Integer> cf = testCffuFac.completedFuture(n);
        assertFalse(cf.isMinimalStage());

        assertTrue(((Cffu<Integer>) testCffuFac.completedStage(n)).isMinimalStage());
        assertTrue(((Cffu<Object>) testCffuFac.failedStage(rte)).isMinimalStage());

        assertTrue(((Cffu<Integer>) cf.minimalCompletionStage()).isMinimalStage());

        assertFalse(forbidObtrudeMethodsCffuFactory.completedFuture(n).isMinimalStage());
        assertTrue(((Cffu<Integer>) forbidObtrudeMethodsCffuFactory.completedStage(n)).isMinimalStage());
        assertTrue(((Cffu<Object>) forbidObtrudeMethodsCffuFactory.failedStage(rte)).isMinimalStage());
    }

    // endregion
    // region# Inspection Methods

    @Test
    void test_cffuUnwrap() {
        CompletableFuture<Integer> cf = CompletableFuture.completedFuture(n);
        Cffu<Integer> cffu = testCffuFac.toCffu(cf);

        assertSame(cf, cffu.cffuUnwrap());
    }

    @Test
    @EnabledForJreRange(min = JRE.JAVA_9)
    void test_cffuUnwrap_9_completedStage() {
        CompletionStage<Integer> stage = CompletableFuture.completedStage(n);
        Cffu<Integer> cffu = testCffuFac.toCffu(stage);

        assertNotSame(stage, cffu.cffuUnwrap());
        assertEquals(n, cffu.join());
    }

    // endregion
    // region# Other Uncommon Methods(dangerous or trivial)

    @Test
    void test_forbidObtrudeMethods() {
        assertFalse(testCffuFac.completedFuture(n).forbidObtrudeMethods());
        assertTrue(forbidObtrudeMethodsCffuFactory.completedFuture(n).forbidObtrudeMethods());
    }

    //# Inspection methods of Cffu
    //
    //    - cffuUnwrap()
    //    - getNumberOfDependents()

    @Test
    void test_toString() {
        CompletableFuture<Integer> cf = CompletableFuture.completedFuture(n);
        Cffu<Integer> cffu = testCffuFac.toCffu(cf);

        assertTrue(cffu.toString().contains(cf.toString()));
        assertTrue(cffu.toString().startsWith("Cffu@"));
    }

    // endregion
    // region# More Ops

    @Test
    void test_thenMApply_iterable() throws Exception {
        final Cffu<Integer> cf = testCffuFac.completedFuture(n);

        assertThat(cf.iterableOps().thenMApplyFailFastAsync(emptyList()).get()).isEmpty();
        assertThat(cf.iterableOps().thenMApplyFailFastAsync(asList(v -> v + 1, v -> v + 2)).get()).containsExactly(n + 1, n + 2);
        assertThat(cf.iterableOps().thenMApplyFailFastAsync(asList(v -> v + 1, v -> v + 2), testExecutor).get()).containsExactly(n + 1, n + 2);

        assertThat(cf.iterableOps().thenMApplyAllSuccessAsync(-1, emptyList()).get()).isEmpty();
        assertThat(cf.iterableOps().thenMApplyAllSuccessAsync(-1,
                asList(v -> {throw new RuntimeException();}, v -> v + 2)).get())
                .containsExactly(-1, n + 2);
        assertThat(cf.iterableOps().thenMApplyAllSuccessAsync(-1,
                asList(v -> {throw new RuntimeException();}, v -> v + 2), testExecutor).get())
                .containsExactly(-1, n + 2);

        assertThat(cf.iterableOps().thenMApplyMostSuccessAsync(-1, 1, SECONDS, emptyList()).get()).isEmpty();
        assertThat(cf.iterableOps().thenMApplyMostSuccessAsync(-1, 1, SECONDS,
                asList(v -> {throw new RuntimeException();}, v -> v + 2)).get())
                .containsExactly(-1, n + 2);
        assertThat(cf.iterableOps().thenMApplyMostSuccessAsync(-1, 1, SECONDS,
                asList(v -> {throw new RuntimeException();}, v -> v + 2), testExecutor).get())
                .containsExactly(-1, n + 2);

        assertThat(cf.iterableOps().thenMApplyAsync(emptyList()).get()).isEmpty();
        assertThat(cf.iterableOps().thenMApplyAsync(asList(v -> v + 1, v -> v + 2)).get()).containsExactly(n + 1, n + 2);
        assertThat(cf.iterableOps().thenMApplyAsync(asList(v -> v + 1, v -> v + 2), testExecutor).get()).containsExactly(n + 1, n + 2);

        assertCfWithExType(cf.iterableOps().thenMApplyAnySuccessAsync(emptyList()), NoCfsProvidedException.class);
        assertEquals(2, cf.iterableOps().thenMApplyAnySuccessAsync(asList(v -> {
            throw new RuntimeException();
        }, v -> 2)).get());
        assertEquals(2, cf.iterableOps().thenMApplyAnySuccessAsync(asList(v -> {
            throw new RuntimeException();
        }, v -> 2), testExecutor).get());

        assertTrue(ForkJoinPool.commonPool().awaitQuiescence(2, MINUTES));

        assertCfStillIncompleteIn(cf.iterableOps().thenMApplyAnyAsync(emptyList()));
        assertEquals(2, cf.iterableOps().thenMApplyAnyAsync(asList(v -> {
            sleep(MEDIAN_WAIT_MS);
            return 1;
        }, v -> 2)).get());
        assertEquals(2, cf.iterableOps().thenMApplyAnyAsync(asList(v -> {
            sleep(MEDIAN_WAIT_MS);
            return 1;
        }, v -> 2), testExecutor).get());
    }

    @Test
    void test_thenMAccept_iterable() throws Exception {
        final Cffu<Integer> cf = testCffuFac.completedFuture(n);
        assertNull(cf.iterableOps().thenMAcceptFailFastAsync(emptyList()).get());
        assertNull(cf.iterableOps().thenMAcceptFailFastAsync(asList(v -> {}, v -> {})).get());
        assertNull(cf.iterableOps().thenMAcceptFailFastAsync(asList(v -> {}, v -> {}), testExecutor).get());

        assertNull(cf.iterableOps().thenMAcceptAsync(emptyList()).get());
        assertNull(cf.iterableOps().thenMAcceptAsync(asList(v -> {}, v -> {})).get());
        assertNull(cf.iterableOps().thenMAcceptAsync(asList(v -> {}, v -> {}), testExecutor).get());

        assertCfWithExType(cf.iterableOps().thenMAcceptAnySuccessAsync(emptyList()), NoCfsProvidedException.class);
        assertNull(cf.iterableOps().thenMAcceptAnySuccessAsync(asList(v -> {
            throw new RuntimeException();
        }, v -> {})).get());
        assertNull(cf.iterableOps().thenMAcceptAnySuccessAsync(asList(v -> {
            throw new RuntimeException();
        }, v -> {}), testExecutor).get());

        assertCfStillIncompleteIn(cf.iterableOps().thenMAcceptAnyAsync(emptyList()));
        assertNull(cf.iterableOps().thenMAcceptAnyAsync(asList(v -> {}, v -> {})).get());
        assertNull(cf.iterableOps().thenMAcceptAnyAsync(asList(v -> {}, v -> {}), testExecutor).get());

        final AtomicInteger counter = new AtomicInteger();
        final Consumer<Integer> addAndGet = counter::addAndGet;
        Cffu<Integer> f = cf.iterableOps().thenMAcceptAsyncAndForget(asList(addAndGet, addAndGet));
        assertSame(cf, f);
        f = cf.iterableOps().thenMAcceptAsyncAndForget(asList(addAndGet, addAndGet), testExecutor);
        assertSame(cf, f);

        sleep(MEDIAN_WAIT_MS);
        assertEquals(4 * n, counter.get());
    }

    @Test
    void test_thenMRun_iterable() throws Exception {
        final Cffu<Integer> cf = testCffuFac.completedFuture(n);
        assertNull(cf.iterableOps().thenMRunFailFastAsync(emptyList()).get());
        assertNull(cf.iterableOps().thenMRunFailFastAsync(asList(() -> {}, () -> {})).get());
        assertNull(cf.iterableOps().thenMRunFailFastAsync(asList(() -> {}, () -> {}), testExecutor).get());

        assertNull(cf.iterableOps().thenMRunAsync(emptyList()).get());
        assertNull(cf.iterableOps().thenMRunAsync(asList(() -> {}, () -> {})).get());
        assertNull(cf.iterableOps().thenMRunAsync(asList(() -> {}, () -> {}), testExecutor).get());

        assertCfWithExType(cf.iterableOps().thenMRunAnySuccessAsync(emptyList()), NoCfsProvidedException.class);
        assertNull(cf.iterableOps().thenMRunAnySuccessAsync(asList(() -> {
            throw new RuntimeException();
        }, () -> {})).get());
        assertNull(cf.iterableOps().thenMRunAnySuccessAsync(asList(() -> {
            throw new RuntimeException();
        }, () -> {}), testExecutor).get());

        assertCfStillIncompleteIn(cf.iterableOps().thenMRunAnyAsync(emptyList()));
        assertNull(cf.iterableOps().thenMRunAnyAsync(asList(() -> {}, () -> {})).get());
        assertNull(cf.iterableOps().thenMRunAnyAsync(asList(() -> {}, () -> {}), testExecutor).get());

        final AtomicInteger counter = new AtomicInteger();
        final Runnable incrementAndGet = counter::incrementAndGet;
        Cffu<Integer> f = cf.iterableOps().thenMRunAsyncAndForget(asList(incrementAndGet, incrementAndGet));
        assertSame(cf, f);
        f = cf.iterableOps().thenMRunAsyncAndForget(asList(incrementAndGet, incrementAndGet), testExecutor);
        assertSame(cf, f);

        sleep(MEDIAN_WAIT_MS);
        assertEquals(4, counter.get());
    }

    // endregion
    // region# Test helper fields

    private final CffuFactory forbidObtrudeMethodsCffuFactory = CffuFactory.builder(testExecutor).forbidObtrudeMethods(true).build();
}
