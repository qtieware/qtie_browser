package com.orbit.browser.data

import java.io.File

/**
 * 앱 캐시 폴더 지우기 (T40-4). 이 프로세스가 지금 쓰는 파일은 남긴다. java.io만 써서 단위 시험할 수 있다.
 */
internal object CacheSweep {

    /**
     * 쓰는 중일 수 있는 폴더: 받는 중인 다운로드(dl-hold), 다른 앱이 건넨 파일의 사본(opened), 파일 올리기·PDF 보기(capture),
     * 다른 앱에 넘기는 백업 파일(backup_share).
     */
    val IN_USE = setOf("dl-hold", "opened", "capture", "backup_share")

    /** 앱을 끝낼 때는 받는 중인 다운로드만 남긴다(나머지는 닫히는 화면의 것). */
    val IN_USE_ON_EXIT = setOf("dl-hold")

    /**
     * [root] 아래를 지운다. [inUse]에 든 이름의 폴더에서는 [keepFrom](ms, 이 프로세스가 시작한 시각)부터 고쳐진 파일을 남긴다.
     * 지운 파일 수를 돌려준다. 오래 걸릴 수 있다.
     */
    fun sweep(root: File, inUse: Set<String>, keepFrom: Long): Int {
        var n = 0
        for (f in root.listFiles() ?: return 0) {
            n += if (f.isDirectory && f.name in inUse) sweepOld(f, keepFrom) else deleteAll(f)
        }
        return n
    }

    private fun deleteAll(f: File): Int {
        var n = 0
        if (f.isDirectory) for (c in f.listFiles() ?: emptyArray()) n += deleteAll(c)
        val wasFile = f.isFile
        if (f.delete() && wasFile) n++
        return n
    }

    /** [keepFrom] 전에 고쳐진 파일만 지운다. 비게 된 하위 폴더는 지우고 [dir] 자신은 둔다. */
    private fun sweepOld(dir: File, keepFrom: Long): Int {
        var n = 0
        for (c in dir.listFiles() ?: return 0) {
            if (c.isDirectory) {
                n += sweepOld(c, keepFrom)
                if (c.listFiles()?.isEmpty() == true) c.delete()
            } else if (c.lastModified() < keepFrom && c.delete()) n++
        }
        return n
    }
}
