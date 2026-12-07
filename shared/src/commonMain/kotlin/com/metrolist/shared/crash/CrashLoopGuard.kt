package com.metrolist.shared.crash

/**
 * Decides whether the crash screen may be opened automatically after a crash.
 *
 * When the process keeps failing right after it is started (for example a sticky service that Android
 * restarts), opening the crash screen every time would trap the user in a loop. After [maxCrashes]
 * crashes inside [windowMillis] the screen is no longer opened automatically. The report stays pending,
 * so the next time the user opens VYRO themselves the diagnostics screen is shown.
 */
object CrashLoopGuard {
    const val DEFAULT_WINDOW_MILLIS = 60_000L
    const val DEFAULT_MAX_CRASHES = 3

    /**
     * @param previousCrashTimestamps timestamps (epoch millis) of crashes recorded before the current one
     * @param now timestamp of the current crash
     */
    fun shouldOpenCrashScreen(
        previousCrashTimestamps: List<Long>,
        now: Long,
        windowMillis: Long = DEFAULT_WINDOW_MILLIS,
        maxCrashes: Int = DEFAULT_MAX_CRASHES,
    ): Boolean {
        val recent = previousCrashTimestamps.count { it in (now - windowMillis)..now }
        // The current crash counts as one more.
        return recent + 1 <= maxCrashes
    }
}
