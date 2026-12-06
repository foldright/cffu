package io.foldright.cffu2

import io.foldright.cffu2.CompletableFutureUtils.completedStage
import io.foldright.cffu2.CompletableFutureUtils.failedFuture
import io.foldright.cffu2.LLCF.relayAsync0
import io.foldright.test_utils.*
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.future.shouldBeCompleted
import io.kotest.matchers.future.shouldCompleteExceptionallyWith
import io.kotest.matchers.ints.shouldBeExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.kotest.matchers.types.shouldNotBeSameInstanceAs
import org.apache.commons.lang3.JavaVersion
import org.apache.commons.lang3.SystemUtils.isJavaVersionAtLeast
import java.lang.Thread.currentThread
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletableFuture.completedFuture
import java.util.concurrent.CompletionStage
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executor
import java.util.concurrent.ForkJoinPool
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit.SECONDS
import java.util.concurrent.atomic.AtomicInteger

class LLCFTest : FunSpec({
    val testExecutor = createThreadPool("CheckMinStageRuntimeTypeTests", queueCapacity = 1000_000)
    val testCffuFac = CffuFactory.builder(testExecutor).build()

    test("f_toCf0") {
        val incomplete = incompleteCf<Int>()
        LLCF.f_toCf0(incomplete) shouldBeSameInstanceAs incomplete
        LLCF.f_toCf0(FooCs(incomplete)) shouldBeSameInstanceAs incomplete
    }

    test("toNonMinCfArray0") {
        val minStages = arrayOf(
            completedStage(n),
            testCffuFac.completedStage(n),
        )
        LLCF.toNonMinCfArray0(minStages).forEachIndexed { idx, f ->
            if (isJava9Plus()) {
                f shouldNotBeSameInstanceAs minStages[idx]
            } else {
                if (idx == 0)
                    f shouldBeSameInstanceAs minStages[idx]
                else {
                    f shouldNotBeSameInstanceAs minStages[idx]
                    f shouldBeSameInstanceAs (minStages[idx] as Cffu<Int>).cffuUnwrap()
                }
            }
            f.shouldBeCompleted()
            f.join() shouldBe n
            LLCF.isMinStageCf0(f).shouldBeFalse()
            f.shouldNotBeMinimalStage()
        }

        val cfs = arrayOf<CompletionStage<Int>>(
            completedFuture(n),
            testCffuFac.completedFuture(n),
        )
        LLCF.toNonMinCfArray0(cfs).forEachIndexed { idx, f ->
            if (idx == 0)
                f shouldBeSameInstanceAs cfs[idx]
            else {
                f shouldNotBeSameInstanceAs cfs[idx]
                f shouldBeSameInstanceAs (cfs[idx] as Cffu<Int>).cffuUnwrap()
            }
            f.shouldBeCompleted()
            f.join() shouldBe n
            LLCF.isMinStageCf0(f).shouldBeFalse()
            f.shouldNotBeMinimalStage()
        }
    }

    test("f_toCfCopy0") {
        completedStage(n).let { s ->
            LLCF.f_toCfCopy0(s).apply {
                if (isJava9Plus()) {
                    LLCF.isMinStageCf0(this).shouldBeTrue()

                    shouldBeSameInstanceAs(s)
                    shouldBeMinimalStage()
                } else {
                    LLCF.isMinStageCf0(this).shouldBeFalse()

                    shouldNotBeSameInstanceAs(s)
                    shouldBeCompleted()
                    join() shouldBe n
                }
            }
        }

        testCffuFac.completedStage(n).let { s ->
            val minCffu = s as Cffu<Int>
            LLCF.f_toCfCopy0(minCffu).apply {
                if (isJava9Plus()) {
                    LLCF.isMinStageCf0(this).shouldBeTrue()

                    shouldBeSameInstanceAs(minCffu.cffuUnwrap())
                    shouldBeMinimalStage()
                } else {
                    LLCF.isMinStageCf0(this).shouldBeFalse()

                    shouldNotBeSameInstanceAs(minCffu.cffuUnwrap())
                    shouldBeCompleted()
                    join() shouldBe n
                }
            }
        }

        arrayOf<CompletionStage<Int>>(
            completedFuture(n),
            testCffuFac.completedFuture(n),
        ).forEach { s ->
            LLCF.f_toCfCopy0(s).apply {
                shouldNotBeSameInstanceAs(s)
                shouldBeCompleted()
                join() shouldBe n

                shouldNotBeMinimalStage()
            }
        }
    }

    test("f_toCfCopyArray0") {
        val minStages = Array(2) { completedStage(it) }
        LLCF.f_toCfCopyArray0(minStages).forEachIndexed { idx, f ->
            if (isJava9Plus()) {
                LLCF.isMinStageCf0(f).shouldBeTrue()

                f shouldBeSameInstanceAs minStages[idx]
                f.shouldBeMinimalStage()
            } else {
                LLCF.isMinStageCf0(f).shouldBeFalse()

                f shouldNotBeSameInstanceAs s
                f.shouldBeCompleted()
                f.join() shouldBe idx
            }
        }

        val minCffus = Array(2) {
            testCffuFac.completedStage(it)
        }
        LLCF.f_toCfCopyArray0(minCffus).forEachIndexed { idx, f ->
            val minCffu: Cffu<Int> = minCffus[idx] as Cffu<Int>
            if (isJava9Plus()) {
                LLCF.isMinStageCf0(f).shouldBeTrue()

                f shouldBeSameInstanceAs minCffu.cffuUnwrap()
                f.shouldBeMinimalStage()
            } else {
                LLCF.isMinStageCf0(f).shouldBeFalse()

                f shouldNotBeSameInstanceAs minCffu.cffuUnwrap()
                f.shouldBeCompleted()
                f.join() shouldBe idx
            }
        }

        val cfs = arrayOf<CompletionStage<Int>>(
            completedFuture(n),
            testCffuFac.completedFuture(n),
        )
        LLCF.f_toCfCopyArray0(cfs).forEachIndexed { idx, f ->
            f shouldNotBeSameInstanceAs cfs[idx]
            f.shouldBeCompleted()
            f.join() shouldBe n

            f.shouldNotBeMinimalStage()
        }
    }

    test("toNonMinCfCopyArray0") {
        val stages = arrayOf(
            completedStage(n),
            testCffuFac.completedStage(n),
            completedFuture(n),
            testCffuFac.completedFuture(n),
        )
        LLCF.toNonMinCfCopyArray0(stages).forEachIndexed { idx, f ->
            f shouldNotBeSameInstanceAs stages[idx]
            f.shouldBeCompleted()
            f.join() shouldBe n

            f.shouldNotBeMinimalStage()
        }
    }

    test("peek0*") {
        val rte = RuntimeException("peekAsync exception")
        val testThread = currentThread()

        val f = failedFuture<String>(rte)
        var args: Pair<String, Throwable>? = null
        var inRightThread: Boolean? = null

        LLCF.peek0(f, { v, ex ->
            args = v to ex
            inRightThread = currentThread() == testThread
            throw RuntimeException("Another")
        }, "peek0 test")
        args.shouldBe(null to rte)
        inRightThread!!.shouldBeTrue()

        args = null
        inRightThread = null
        LLCF.peek0(f, { v, ex ->
            args = v to ex
            inRightThread = currentThread() == testThread
            throw rte
        }, "peek0 test")
        args.shouldBe(null to rte)
        inRightThread!!.shouldBeTrue()

        args = null
        inRightThread = null
        val latch = CountDownLatch(1)
        LLCF.peekAsync0(f, { v, ex ->
            args = v to ex
            inRightThread = currentThread().belongsTo(testExecutor)

            latch.countDown()
            throw RuntimeException("Another")
        }, "peek0 test", testExecutor)
        latch.await()
        args.shouldBe(null to rte)
        inRightThread!!.shouldBeTrue()

        args = null
        inRightThread = null
        val latch2 = CountDownLatch(1)
        LLCF.peekAsync0(f, { v, ex ->
            args = v to ex
            inRightThread = currentThread().belongsTo(testExecutor)

            latch2.countDown()
            throw rte
        }, "peek0 test", testExecutor)
        latch2.await()
        args.shouldBe(null to rte)
        inRightThread!!.shouldBeTrue()
    }

    test("completeCf0 - success") {
        val cf = CompletableFuture<Int>()
        LLCF.completeCf0(cf, n, null).shouldBeTrue()
        cf.shouldBeCompleted()
        cf.get() shouldBeExactly n

        LLCF.completeCf0(cf, n, null).shouldBeFalse()
    }

    test("completeCf0 - exceptionally") {
        val cf = CompletableFuture<Int>()
        val ex = RuntimeException("foo")
        LLCF.completeCf0(cf, n, ex).shouldBeTrue()
        cf shouldCompleteExceptionallyWith ex

        LLCF.completeCf0(cf, n, ex).shouldBeFalse()
    }

    test("relayAsync0") {
        val mainThread = currentThread();

        val completed = completedFuture(21);
        val relayed = relayAsync0(completed, { f ->
            f.thenApply { v ->
                mainThread shouldNotBeSameInstanceAs currentThread()
                currentThread().belongsTo(testExecutor)

                v * 2;
            }
        }, testExecutor);
        relayed.join() shouldBe 21 * 2

        val completeLater = CompletableFuture.supplyAsync({
            sleep(200);
            mainThread shouldNotBeSameInstanceAs currentThread()

            currentThread();
        })
        val relayedOfCompleteLater = relayAsync0(completeLater, { f ->
            f.thenAccept { v ->
                currentThread() shouldBeSameInstanceAs currentThread()
                currentThread() shouldBeSameInstanceAs v
            }
        }, testExecutor)
        relayedOfCompleteLater.isDone.shouldBeFalse()
        relayedOfCompleteLater.join().shouldBeNull()
    }

    test("relayAsync0 completes on the caller thread after peek0 returns") {
        // Completing the input stage on the caller thread after peek0 has returned
        // covers `onCallerThread && returnedFromPeek0` (direct complete, no extra hop).
        val hops = AtomicInteger()
        val recordingExecutor = Executor { r ->
            hops.incrementAndGet()
            testExecutor.execute(r)
        }
        val incomplete = incompleteCf<Int>()
        val relayed = relayAsync0(incomplete, { f -> f.thenApply { v -> v * 2 } }, recordingExecutor)
        relayed.isDone.shouldBeFalse()

        incomplete.complete(21)
        relayed.join() shouldBe 21 * 2
        hops.get() shouldBeExactly 0
    }

    test("relayAsync0 completes the returned stage when the executor rejects") {
        val rejectingExecutor = Executor { throw RejectedExecutionException("relay rejected") }
        val relayed: CompletableFuture<Int> =
            relayAsync0(completedFuture(21), { f -> f.thenApply { it * 2 } }, rejectingExecutor)

        val ex = shouldThrow<ExecutionException> { relayed.get(2, SECONDS) }
        ex.cause.shouldBeInstanceOf<RejectedExecutionException>()
    }

    test("ASYNC_POOL on Java 8 follows USE_COMMON_POOL") {
        // Java 9+ uses CompletableFuture.defaultExecutor(); the inner ternary is Java 8 only.
        // On Java 8 both flags are static finals, latched from ForkJoinPool parallelism
        // at class init, so this JVM checks only the arm it was started with:
        //   parallelism > 1 -> commonPool()
        //   parallelism <= 1 -> ThreadPerTaskExecutor
        if (!LLCF.IS_JAVA9_PLUS) {
            if (ForkJoinPool.getCommonPoolParallelism() > 1) {
                LLCF.ASYNC_POOL shouldBeSameInstanceAs ForkJoinPool.commonPool()
            } else {
                LLCF.ASYNC_POOL.javaClass.name shouldEndWith "\$ThreadPerTaskExecutor"
            }
        }
    }

    test("IS_JAVA*_PLUS") {
        LLCF.IS_JAVA9_PLUS shouldBe isJavaVersionAtLeast(JavaVersion.JAVA_9)
        LLCF.IS_JAVA12_PLUS shouldBe isJavaVersionAtLeast(JavaVersion.JAVA_12)
        LLCF.IS_JAVA19_PLUS shouldBe isJavaVersionAtLeast(JavaVersion.JAVA_19)
        LLCF.IS_JAVA21_PLUS shouldBe isJavaVersionAtLeast(JavaVersion.JAVA_21)
    }
})
