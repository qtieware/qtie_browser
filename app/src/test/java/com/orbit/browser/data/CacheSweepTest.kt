package com.orbit.browser.data

import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CacheSweepTest {
    private lateinit var root: File
    private val start = 1_700_000_000_000L   // 프로세스가 시작한 시각

    @Before fun setUp() {
        root = File.createTempFile("cachesweep", "").apply { delete(); mkdirs() }
    }

    @After fun tearDown() { root.deleteRecursively() }

    private fun file(path: String, modified: Long): File =
        File(root, path).apply { parentFile!!.mkdirs(); writeText("x"); setLastModified(modified) }

    @Test fun deletesEverythingOutsideTheFoldersInUse() {
        val http = file("WebView/Default/HTTP Cache/0001", start + 5_000)
        val loose = file("sitedata-cookies.db", start + 5_000)
        val other = file("image_cache/a/b.png", start - 5_000)
        assertEquals(3, CacheSweep.sweep(root, CacheSweep.IN_USE, start))
        assertFalse(http.exists()); assertFalse(loose.exists()); assertFalse(other.exists())
        assertFalse(File(root, "WebView").exists())
        assertTrue(root.isDirectory)
    }

    @Test fun keepsFilesThisProcessIsUsing() {
        val holdNow = file("dl-hold/big.zip.part", start + 60_000)
        val holdOld = file("dl-hold/leftover.part", start - 60_000)
        val openedNow = file("opened/0a1b.html", start + 1)
        val openedOld = file("opened/ffee.html", start - 1)
        val pickNow = file("capture/v1abc/photo.jpg", start + 10)
        val pickOld = file("capture/v0old/photo.jpg", start - 10)
        val shareNow = file("backup_share/qtie-browser-backup.json", start)
        assertEquals(3, CacheSweep.sweep(root, CacheSweep.IN_USE, start))
        assertTrue(holdNow.exists()); assertTrue(openedNow.exists()); assertTrue(pickNow.exists()); assertTrue(shareNow.exists())
        assertFalse(holdOld.exists()); assertFalse(openedOld.exists()); assertFalse(pickOld.exists())
        // 비게 된 하위 폴더는 지우고, 쓰는 폴더 자신은 둔다
        assertFalse(File(root, "capture/v0old").exists())
        assertTrue(File(root, "capture/v1abc").isDirectory)
        assertTrue(File(root, "dl-hold").isDirectory)
    }

    @Test fun onExitOnlyRunningDownloadsStay() {
        val holdNow = file("dl-hold/big.zip.part", start + 60_000)
        val openedNow = file("opened/0a1b.html", start + 1)
        val pickNow = file("capture/v1abc/photo.jpg", start + 10)
        assertEquals(2, CacheSweep.sweep(root, CacheSweep.IN_USE_ON_EXIT, start))
        assertTrue(holdNow.exists())
        assertFalse(openedNow.exists()); assertFalse(pickNow.exists())
        assertFalse(File(root, "opened").exists())
    }

    @Test fun aFileNamedLikeAFolderInUseIsNotKept() {
        val f = file("opened", start + 1)
        assertEquals(1, CacheSweep.sweep(root, CacheSweep.IN_USE, start))
        assertFalse(f.exists())
    }

    @Test fun missingRootIsFine() {
        assertEquals(0, CacheSweep.sweep(File(root, "nope"), CacheSweep.IN_USE, start))
    }
}
