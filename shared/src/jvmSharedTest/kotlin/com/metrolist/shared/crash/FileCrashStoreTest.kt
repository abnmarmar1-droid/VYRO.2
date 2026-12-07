package com.metrolist.shared.crash

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FileCrashStoreTest {
    private fun dir(): File = createTempDirectory("vyro-crash").toFile()

    @Test
    fun savesAndMarksReportPending() {
        val store = FileCrashStore(dir())
        val report = CrashReport.create("1", "p", IllegalStateException("boom"))
        store.save(report)

        assertEquals(report.id, store.pendingReportId())
        store.acknowledge(report.id)
        assertNull(store.pendingReportId())
        assertEquals(1, store.list().size)
    }

    @Test
    fun ignoresTruncatedAndGarbageFiles() {
        val directory = dir()
        File(directory, "1-1.json").writeText("""{"timestamp":1,"vers""")
        File(directory, "2-2.json").writeBytes(ByteArray(0))
        File(directory, "3-3.json").writeBytes(byteArrayOf(0, -1, 7, 42))
        val store = FileCrashStore(directory)

        assertTrue(store.list().isEmpty())
        assertEquals(0, store.count())
    }

    @Test
    fun damagedPendingMarkerDoesNotBlockStartup() {
        val directory = dir()
        File(directory, "pending").writeText("not-an-id/../../x")
        val store = FileCrashStore(directory)

        assertNull(store.pendingReportId())
        store.save(CrashReport.create("1", "p", RuntimeException("again")))
        assertEquals(1, store.list().size)
    }

    @Test
    fun savingRemovesUnreadableLeftovers() {
        val directory = dir()
        File(directory, "9-9.json").writeText("{broken")
        val store = FileCrashStore(directory)
        store.save(CrashReport.create("1", "p", RuntimeException("x")))

        assertTrue(!File(directory, "9-9.json").exists())
        assertEquals(1, store.list().size)
    }
}
