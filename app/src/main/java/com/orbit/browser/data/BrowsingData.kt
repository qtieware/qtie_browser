package com.orbit.browser.data

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView

/**
 * 인터넷 사용 기록 삭제 (명세 8.4, W34). 항목을 골라 지운다. 앱에 실제로 있는 것만 항목으로 둔다:
 * 검색어 기록은 따로 저장하지 않고(방문 기록에서 추천), 양식 자동 완성·비밀번호는 앱이 저장하지 않는다.
 */
object BrowsingData {

    enum class Item(val key: String) {
        /** 방문 기록(주소·제목·시각)과 방문에서 남은 것: 배워 둔 다운로드 주소, 사이트 아이콘 파일, 외부 앱 링크 기록. 기간을 고를 수 있다. */
        HISTORY("history"),
        /** 쿠키와 사이트 저장소(localStorage·IndexedDB 등). 로그인이 풀린다. 기간 없이 전부. */
        COOKIES("cookies"),
        /** WebView의 HTTP 캐시와 앱 캐시 폴더. 기간 없이 전부. */
        CACHE("cache"),
        /** 다운로드 목록의 끝난 항목. 받은 파일은 그대로 둔다. 기간을 고를 수 있다. */
        DOWNLOADS("downloads"),
        /** 열린 탭(모두 닫고 로컬 페이지 탭 하나)과 저장해 둔 탭 복원 정보. */
        TABS("tabs"),
        /** 사이트별로 정해 둔 것: 팝업 허용 사이트, HTTP로 여는 사이트, 광고 차단 예외 사이트, 사이트별 최적화·새로 불러오기 설정. */
        SITE("site");

        companion object {
            fun parse(text: String): Set<Item> = text.split(',').mapNotNull { k -> values().firstOrNull { it.key == k.trim() } }.toSet()
            fun format(items: Set<Item>): String = values().filter { it in items }.joinToString(",") { it.key }
        }
    }

    /** "지금 삭제" 창에서 처음 체크돼 있는 것. */
    val DEFAULT_NOW: Set<Item> = setOf(Item.HISTORY, Item.CACHE)

    /** "종료 시 데이터 삭제"의 기본 항목: W34 전의 동작(기록·쿠키·사이트 데이터·캐시)과 같다. */
    val DEFAULT_EXIT: Set<Item> = setOf(Item.HISTORY, Item.COOKIES, Item.CACHE)

    /** 설정 화면에서 "열린 탭"을 지웠다: 탭 화면이 돌아올 때(onResume) 한 번 가져가 탭을 닫는다. */
    @Volatile private var closeTabsPending = false
    fun takeCloseTabs(): Boolean = closeTabsPending.also { closeTabsPending = false }

    /**
     * [items]를 지운다. [since]가 0보다 크면 방문 기록·다운로드 기록은 그 시각(ms) 뒤의 것만 지운다(나머지 항목은 늘 전부).
     * 메인 스레드에서 부른다(캐시를 지우려고 WebView를 잠깐 만든다).
     * [exiting]: 앱을 끝내는 길이다. 프로세스가 곧 끝날 수 있어 뒤로 미룬 일까지 끝난 뒤에 돌아간다.
     */
    fun clear(context: Context, items: Set<Item>, since: Long = 0L, exiting: Boolean = false) {
        val app = context.applicationContext
        if (Item.HISTORY in items) {
            val db = BrowserDb.get(app)
            db.clearHistory(since)
            // 기억해 둔 다운로드 주소(W20-5)도 방문 흔적이다. 시각이 없어 기간과 관계없이 지운다(다시 배운다)
            com.orbit.browser.browser.download.DownloadIntercept.clearLearned(app)
            // 외부 앱 링크 기록에는 링크를 연 사이트의 host가 들어 있다 (T40-3). 차단·항상 열기 목록은 설정이라 둔다
            val p = Prefs(app)
            val log = p.extLinkLog
            if (log.isNotEmpty()) p.extLinkLog = ExtLinkLog.clearSince(log, since)
            // 사이트 아이콘 파일은 이름이 방문한 host다 (T40-3). 북마크·로컬 페이지 항목이 쓰는 것은 남긴다.
            // 남길 host를 읽지 못하면(예외) 아무것도 지우지 않는다
            db.runIo {
                val keep = HashSet<String>()
                for (b in db.bookmarkStore.all()) if (!b.isFolder) keep.addHosts(b.url)
                for (i in db.localItemStore.all()) keep.addHosts(i.url)
                com.orbit.browser.browser.FaviconStore.clearVisited(app, keep, since)
            }
        }
        if (Item.COOKIES in items) {
            // 지우기가 끝난 뒤에 저장 파일에 쓴다 (W35 리뷰). 바로 쓰는 것도 남긴다: 종료 시 삭제는 곧 프로세스가 끝날 수 있다
            val cm = CookieManager.getInstance()
            CookieClear.all(cm)
            try { cm.flush() } catch (_: Throwable) { }
            WebStorage.getInstance().deleteAllData()
        }
        if (Item.CACHE in items) {
            // HTTP 캐시는 WebView를 통해서만 제대로 비운다(앱 전체 캐시가 지워진다). 그 밖의 캐시 폴더 파일도 지운다
            try {
                val w = WebView(app)
                w.clearCache(true)
                w.destroy()
            } catch (_: Throwable) { }
            // 폴더 지우기는 오래 걸릴 수 있어 메인 스레드 밖에서 한다 (T40-4). 이 프로세스가 쓰는 중인 파일(받는 중인 다운로드,
            // 열어 둔 파일, 올리려고 고른 파일, 보내는 백업)은 남긴다. 종료 직전에는 프로세스가 곧 끝나므로 여기서 끝낸다
            val root = app.cacheDir
            val procStart = System.currentTimeMillis() -
                (android.os.SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime())
            if (exiting) {
                try { CacheSweep.sweep(root, CacheSweep.IN_USE_ON_EXIT, procStart) } catch (_: Throwable) { }
            } else {
                Thread({ try { CacheSweep.sweep(root, CacheSweep.IN_USE, procStart) } catch (_: Throwable) { } }, "cache-clear").start()
            }
        }
        if (Item.DOWNLOADS in items) com.orbit.browser.browser.download.Downloads.store(app).clearFinished(since)
        if (Item.TABS in items) {
            Prefs(app).savedSession = ""
            // 저장해 둔 탭: DB 세션·예비 사본·영상 위치 (T40-2). 전에는 옛 형식(savedSession)만 비워 다음 실행에 탭이 되살아났다.
            // DB 스레드에 줄 세운다: 화면을 떠날 때 넣은 저장이 먼저 끝나고 나서 지워진다
            val db = BrowserDb.get(app)
            val dir = app.filesDir
            db.runIo { wipeStoredTabs(db, dir) }
            closeTabsPending = true
        }
        if (Item.SITE in items) {
            val p = Prefs(app)
            p.popupAllow = emptyList()
            p.httpAllow = emptyList()
            p.clearAllowlist()
            p.siteOverrides = emptyMap()
            com.orbit.browser.browser.HttpsFirst.resetSession()
        }
        // 종료 직전: DB 스레드에 줄 선 일(기록·저장된 탭 지우기)이 끝난 뒤에 돌아간다
        if (exiting) BrowserDb.get(app).runIoWait(EXIT_WAIT_MS) { }
    }

    private const val EXIT_WAIT_MS = 3000L

    /** 아이콘 파일 이름으로 쓰이는 host: 북마크 목록과 로컬 페이지가 쓰는 두 방식 모두. */
    private fun HashSet<String>.addHosts(url: String?) {
        if (url.isNullOrEmpty()) return
        com.orbit.browser.util.UrlUtils.host(url).takeIf { it.isNotEmpty() }?.let { add(it) }
        try { com.orbit.browser.ui.home.HomeRules.hostOf(url).takeIf { it.isNotEmpty() }?.let { add(it.lowercase()) } } catch (_: Throwable) { }
    }

    /** DB 스레드에서 부른다. 하나가 실패해도 나머지는 지운다. */
    private fun wipeStoredTabs(db: BrowserDb, dir: java.io.File) {
        try { db.tabStore.clear() } catch (_: Throwable) { }
        try { com.orbit.browser.data.store.SessionSnapshot.delete(dir) } catch (_: Throwable) { }
        com.orbit.browser.media.PosKeep.delete(dir)
    }
}
