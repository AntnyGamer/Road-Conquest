package com.roadconquest.app.map

import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
// These deterministic fixtures do not depend on Android API behavior.
@Config(sdk = [37], manifest = Config.NONE)
class CacheEvictionOrderTest {
    private class Entry(path: String, var modified: Long) : File(path) {
        override fun lastModified(): Long = modified
    }
    @Test fun oldestOrderAndFilenameTies() {
        val files=listOf(Entry("a/z.json",5),Entry("b/a.json",5),Entry("a/a.json",5),
            Entry("a/new.json",Long.MAX_VALUE),Entry("a/old.json",Long.MIN_VALUE))
        val expected=files.sortedWith(compareBy<File> { it.lastModified() }.thenBy { it.name })
        val actual=PlaceOverlayCache.oldestCacheFiles(files)
        assertEquals(expected,actual)
    }
    @Test fun laterMaintenanceReadsFreshTimestampsInsteadOfKeepingAStaleOrder() {
        val a=Entry("a.json",1); val b=Entry("b.json",2)
        val files=listOf(a,b)
        assertEquals(listOf(a,b),PlaceOverlayCache.oldestCacheFiles(files))
        a.modified=3
        assertEquals(listOf(b,a),PlaceOverlayCache.oldestCacheFiles(files))
    }
    @Test fun emptyAndSingleFileMaintenance() {
        assertTrue(PlaceOverlayCache.oldestCacheFiles(emptyList()).isEmpty())
        val file=Entry("only.json",1)
        assertEquals(file,PlaceOverlayCache.oldestCacheFiles(listOf(file)).single())
    }
}
