package com.metrolist.shared.crash

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CrashReportTest {
    @Test
    fun recordsTypeMessageRootCauseAndDeviceDetails() {
        val error = IllegalStateException("outer", IllegalArgumentException("inner cause"))
        val report = CrashReport.create("1.0 (1)", "Android 14 (34)", error, "main", listOf("ABI: arm64-v8a"))

        assertTrue(report.exceptionType.endsWith("IllegalStateException"))
        assertTrue(report.summary.contains("outer"))
        assertTrue(report.rootCause.contains("inner cause"))
        assertEquals("main", report.threadName)
        assertTrue(report.text.contains("ABI: arm64-v8a"))
        assertTrue(report.text.contains(report.stackTrace.take(40)))
    }

    @Test
    fun redactsSecretsAndAccountDataBeforeStoring() {
        val error = IllegalStateException("login failed for person@example.com password=hunter2 Authorization: Bearer abc.def.ghi")
        val report = CrashReport.create("1.0", "Android", error)
        val everything = report.text

        assertFalse(everything.contains("person@example.com"))
        assertFalse(everything.contains("hunter2"))
        assertFalse(everything.contains("abc.def.ghi"))
    }

    @Test
    fun readsReportsWrittenByOlderBuilds() {
        val legacy = """{"timestamp":1,"version":"v","platform":"p","stackTrace":"java.lang.Error: boom\n\tat A.b","id":"1-2"}"""
        val report = Json { ignoreUnknownKeys = true }.decodeFromString<CrashReport>(legacy)

        assertEquals("java.lang.Error: boom", report.summary)
        assertTrue(report.device.isEmpty())
    }

    @Test
    fun survivesVeryDeepCauseChains() {
        var error: Throwable = RuntimeException("leaf")
        repeat(200) { error = RuntimeException("level $it", error) }
        val report = CrashReport.create("1", "p", error)
        assertTrue(report.rootCause.isNotBlank())
    }

    @Test
    fun loopGuardStopsAutomaticScreenAfterRepeatedCrashes() {
        val now = 1_000_000L
        assertTrue(CrashLoopGuard.shouldOpenCrashScreen(emptyList(), now))
        assertTrue(CrashLoopGuard.shouldOpenCrashScreen(listOf(now - 10_000), now))
        assertFalse(CrashLoopGuard.shouldOpenCrashScreen(listOf(now - 5_000, now - 10_000), now))
        assertTrue(CrashLoopGuard.shouldOpenCrashScreen(listOf(now - 200_000, now - 300_000, now - 400_000), now))
    }
}
