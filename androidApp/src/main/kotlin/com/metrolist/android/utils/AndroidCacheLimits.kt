/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.utils

/**
 * Android cache limits are fixed: the app takes whatever space it needs.
 * Songs use -1 (unlimited, still bounded by free device space); images and animated artwork use a very large ceiling.
 */
object AndroidCacheLimits {
    const val SONG_MB = -1
    const val IMAGE_MB = 1_000_000
    const val ANIMATED_MB = 1_000_000
}
