package com.metrolist.shared.crash

import com.metrolist.shared.utils.redactDiagnosticText
import kotlinx.serialization.Serializable
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * A locally stored crash report.
 *
 * New diagnostic fields all have defaults so reports written by older builds still decode.
 * Every free-text field passes through [redacted] before it is stored, shown, copied or shared.
 */
@Serializable
data class CrashReport(
    val timestamp: Long,
    val version: String,
    val platform: String,
    val stackTrace: String,
    val id: String = "$timestamp-${Random.nextLong().toULong()}",
    /** Fully qualified class name of the uncaught exception. */
    val exceptionType: String = "",
    /** Redacted exception message, if any. */
    val exceptionMessage: String = "",
    /** Type and message of the deepest cause when it differs from the top-level exception. */
    val rootCause: String = "",
    /** Name of the thread that failed. */
    val threadName: String = "",
    /** Minimal device facts needed for diagnosis (OS, model, ABI, heap). No identifiers. */
    val device: List<String> = emptyList(),
) {
    /** One-line description, e.g. `java.lang.IllegalStateException: bad state`. */
    val summary: String
        get() =
            when {
                exceptionType.isBlank() -> stackTrace.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().take(SUMMARY_LIMIT)
                exceptionMessage.isBlank() -> exceptionType
                else -> "$exceptionType: $exceptionMessage".take(SUMMARY_LIMIT)
            }

    val text: String
        get() =
            buildString {
                appendLine(Instant.fromEpochMilliseconds(timestamp))
                appendLine(version)
                appendLine(platform)
                if (exceptionType.isNotBlank()) appendLine("Exception: $summary")
                if (rootCause.isNotBlank()) appendLine("Root cause: $rootCause")
                if (threadName.isNotBlank()) appendLine("Thread: $threadName")
                device.forEach { appendLine(it) }
                appendLine()
                append(stackTrace)
            }

    fun redacted(): CrashReport =
        copy(
            version = redactCrashReport(version),
            platform = redactCrashReport(platform),
            stackTrace =
                redactCrashReport(stackTrace).take(256 * 1024),
            exceptionType = redactCrashReport(exceptionType).take(TYPE_LIMIT),
            exceptionMessage = redactCrashReport(exceptionMessage).take(SUMMARY_LIMIT),
            rootCause = redactCrashReport(rootCause).take(SUMMARY_LIMIT),
            threadName = redactCrashReport(threadName).take(TYPE_LIMIT),
            device = device.take(DEVICE_LINES_LIMIT).map { redactCrashReport(it).take(SUMMARY_LIMIT) },
        )

    companion object {
        private const val SUMMARY_LIMIT = 512
        private const val TYPE_LIMIT = 256
        private const val DEVICE_LINES_LIMIT = 16
        private const val CAUSE_DEPTH_LIMIT = 16

        fun create(
            version: String,
            platform: String,
            error: Throwable,
            threadName: String = "",
            device: List<String> = emptyList(),
        ): CrashReport {
            val root = rootCauseOf(error)
            return CrashReport(
                timestamp = Clock.System.now().toEpochMilliseconds(),
                version = version,
                platform = platform,
                stackTrace = error.stackTraceToString(),
                exceptionType = typeName(error),
                exceptionMessage = error.message.orEmpty(),
                rootCause = if (root === error) "" else describe(root),
                threadName = threadName,
                device = device,
            ).redacted()
        }

        private fun typeName(error: Throwable): String = error::class.qualifiedName ?: error::class.simpleName ?: "Throwable"

        private fun describe(error: Throwable): String = error.message?.let { "${typeName(error)}: $it" } ?: typeName(error)

        /** Walks the cause chain with a depth limit so cyclic or very deep chains cannot hang the crash handler. */
        private fun rootCauseOf(error: Throwable): Throwable {
            var current = error
            var depth = 0
            while (depth++ < CAUSE_DEPTH_LIMIT) {
                val next = current.cause ?: break
                if (next === current) break
                current = next
            }
            return current
        }
    }
}

private val EMAIL_PATTERN = Regex("(?i)\\b[a-z0-9._%+\\-]+@[a-z0-9\\-]+(?:\\.[a-z0-9\\-]+)+\\b")

fun redactCrashReport(value: String): String =
    redactDiagnosticText(
        value
            .replace(Regex("(?im)(\\b(?:authorization|cookie|set-cookie|client-token|x-csrf-token)[\\\"']?\\s*[:=]).*$"), "$1 <redacted>")
            .replace(EMAIL_PATTERN, "<redacted-email>"),
    )

interface CrashStore {
    fun save(report: CrashReport)

    fun list(): List<CrashReport>

    fun clear()
}
