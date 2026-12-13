@file:Suppress("BlockingMethodInNonBlockingContext")

package io.foldright.cffu2

import io.foldright.cffu2.CfTupleUtils.mostSuccessTupleOf
import io.foldright.cffu2.CompletableFutureUtils.cffuCompleteOnTimeout
import io.foldright.cffu2.CompletableFutureUtils.cffuOrTimeout
import io.foldright.cffu2.CompletableFutureUtils.mostSuccessResultsOf
import io.foldright.cffu2.tuple.Tuple2
import io.foldright.test_utils.SHORT_WAIT_MS
import io.foldright.test_utils.incompleteCf
import io.foldright.test_utils.n
import io.foldright.test_utils.testExecutor
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit.MILLISECONDS
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicInteger

/**
 * The timeout hand-over must terminate the returned stage even when the hand-over executor rejects the task.
 *
 * Before the fix, `executor.execute(...)` was called inside the `peek0` action, whose
 * `safePeekAction` catches and logs every `Throwable`; nothing completed the returned stage afterwards, so it
 * stayed incomplete forever. Every method built on `cffuOrTimeout` / `cffuCompleteOnTimeout` was affected.
 * `mostSuccess*Of` still completes normally: its `handle` swallows the rejection and returns the timeout list,
 * and that completion runs in the delay thread.
 *
 * Each wait is bounded, so a regression fails these tests instead of hanging the build.
 *
 * @see LLCF.switchExecutorIfTriggersInCfDelayerThread
 */
class TimeoutHandoverRejectionTest : FunSpec({
    val rejectingExecutor = Executor { throw RejectedExecutionException("hand-over rejected") }

    test("cffuOrTimeout terminates the returned stage when the hand-over executor rejects") {
        val ret = cffuOrTimeout(incompleteCf<Int>(), SHORT_WAIT_MS, MILLISECONDS, rejectingExecutor)

        val ex = shouldThrow<ExecutionException> { ret.get(2, SECONDS) }
        ex.cause.shouldBeInstanceOf<RejectedExecutionException>()
    }

    test("cffuCompleteOnTimeout terminates the returned stage when the hand-over executor rejects") {
        val ret = cffuCompleteOnTimeout(incompleteCf<Int>(), n, SHORT_WAIT_MS, MILLISECONDS, rejectingExecutor)

        val ex = shouldThrow<ExecutionException> { ret.get(2, SECONDS) }
        ex.cause.shouldBeInstanceOf<RejectedExecutionException>()
    }

    test("the fluent Cffu timeout methods terminate the returned stage the same way") {
        val factory = CffuFactory.builder(rejectingExecutor).build()

        val orTimeout = factory.toCffu(incompleteCf<Int>()).orTimeout(SHORT_WAIT_MS, MILLISECONDS)
        shouldThrow<ExecutionException> { orTimeout.get(2, SECONDS) }
            .cause.shouldBeInstanceOf<RejectedExecutionException>()

        val completeOnTimeout = factory.toCffu(incompleteCf<Int>())
            .completeOnTimeout(n, SHORT_WAIT_MS, MILLISECONDS)
        shouldThrow<ExecutionException> { completeOnTimeout.get(2, SECONDS) }
            .cause.shouldBeInstanceOf<RejectedExecutionException>()
    }

    test("the hand-over executor still runs the completion when it accepts") {
        val calls = AtomicInteger()
        val recordingExecutor = Executor { r ->
            calls.incrementAndGet()
            testExecutor.execute(r)
        }

        val ret = cffuOrTimeout(incompleteCf<Int>(), SHORT_WAIT_MS, MILLISECONDS, recordingExecutor)

        shouldThrow<ExecutionException> { ret.get(2, SECONDS) }
            .cause.shouldBeInstanceOf<TimeoutException>()
        calls.get() shouldBe 1
    }

    test("mostSuccessResultsOf keeps the timeout list and completes it in the delay thread when the hand-over is rejected") {
        val done = CompletableFuture.completedFuture(1)
        val ret = mostSuccessResultsOf(
            rejectingExecutor, n, SHORT_WAIT_MS, MILLISECONDS, done, incompleteCf<Int>()
        ).handle { v, ex ->
            ex shouldBe null
            v shouldBe listOf(1, n)
            Delayer.atCfDelayerThread() shouldBe true
            v
        }

        ret.get(2, SECONDS) shouldBe listOf(1, n)
    }

    test("mostSuccessResultsOf with a single stage keeps the timeout list and completes it in the delay thread when the hand-over is rejected") {
        val ret = mostSuccessResultsOf(
            rejectingExecutor, n, SHORT_WAIT_MS, MILLISECONDS, incompleteCf<Int>()
        ).handle { v, ex ->
            ex shouldBe null
            v shouldBe listOf(n)
            Delayer.atCfDelayerThread() shouldBe true
            v
        }

        ret.get(2, SECONDS) shouldBe listOf(n)
    }

    test("mostSuccessTupleOf keeps the timeout tuple and completes it in the delay thread when the hand-over is rejected") {
        val done = CompletableFuture.completedFuture(1)
        val ret = mostSuccessTupleOf(
            rejectingExecutor, SHORT_WAIT_MS, MILLISECONDS, done, incompleteCf<String>()
        ).handle { v, ex ->
            ex shouldBe null
            v shouldBe Tuple2.of(1, null)
            Delayer.atCfDelayerThread() shouldBe true
            v
        }

        ret.get(2, SECONDS) shouldBe Tuple2.of(1, null)
    }

    test("the rejection carries the source timeout exception as suppressed") {
        val ret = cffuOrTimeout(incompleteCf<Int>(), SHORT_WAIT_MS, MILLISECONDS, rejectingExecutor)

        val rejection = shouldThrow<ExecutionException> { ret.get(2, SECONDS) }.cause!!
        rejection.shouldBeInstanceOf<RejectedExecutionException>()
        rejection.suppressed.any { it is TimeoutException } shouldBe true
    }
})
