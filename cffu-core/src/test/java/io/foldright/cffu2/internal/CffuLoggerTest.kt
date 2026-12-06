package io.foldright.cffu2.internal

import io.foldright.cffu2.config.CffuConfiguration
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain


private val exceptionLogFormat = CffuLogger.exceptionLogFormat

private val logger = CffuLogger.getLogger(CffuLoggerTest::class.java)

class CffuLoggerTest : FunSpec({
    val rte = RuntimeException("CffuLoggerTest")

    test("CffuLogger should not log exception stack trace by default") {
        CffuConfiguration.setExceptionLogFormat(CffuConfiguration.ExceptionLogFormat.NONE)
        logger.logException(CffuLogger.Level.WARN, "NONE - logException - Hello", rte)
        logger.log(CffuLogger.Level.WARN, "NONE - log - Hello")

        CffuConfiguration.setExceptionLogFormat(CffuConfiguration.ExceptionLogFormat.SHORT)
        logger.logException(CffuLogger.Level.WARN, "SHORT - logException - Hello", rte)
        logger.log(CffuLogger.Level.WARN, "SHORT - log - Hello")

        CffuConfiguration.setExceptionLogFormat(CffuConfiguration.ExceptionLogFormat.FULL)
        logger.logException(CffuLogger.Level.WARN, "FULL - logException - Hello", rte)
        logger.log(CffuLogger.Level.WARN, "FULL - log - Hello")
    }

    test("caller report and cffu-bug report are distinguishable") {
        val where = "someWhere"
        val callerReport = CffuLogger.bizUncaughtExceptionMessage(where)
        val cffuBugReport = CffuLogger.cffuInternalBugMessage(where)

        callerReport shouldContain where
        cffuBugReport shouldContain where
        callerReport shouldNotContain "bug in cffu"
        cffuBugReport shouldContain "bug in cffu"
        cffuBugReport shouldContain "report this issue"
        callerReport shouldNotBe cffuBugReport
    }

    afterSpec {
        CffuLogger.exceptionLogFormat = exceptionLogFormat
    }
})

fun peekCffuLoggerExceptionLogFormat(): CffuConfiguration.ExceptionLogFormat = exceptionLogFormat
