package com.orbit.browser.browser.download

import com.orbit.browser.browser.download.InterceptPolicy.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InterceptPolicyTest {

    @Test fun fileExtensionIsCandidate() {
        assertEquals("ext", InterceptPolicy.urlReason("/lms/upload/complaint/a1b2.pdf", ""))
        assertEquals("ext", InterceptPolicy.urlReason("/files/공문.HWP", ""))
        assertEquals("ext", InterceptPolicy.urlReason("/a/b.xlsx", "v=1"))
    }

    @Test fun downloadHintsInPathOrQuery() {
        assertEquals("hint", InterceptPolicy.urlReason("/common/fileDownload.do", "id=3"))
        assertEquals("hint", InterceptPolicy.urlReason("/board/FileDown.jsp", ""))
        assertEquals("hint", InterceptPolicy.urlReason("/cmm/fms/getFile.do", ""))
        assertEquals("hint", InterceptPolicy.urlReason("/bbs/attachFile", ""))
        assertEquals("hint", InterceptPolicy.urlReason("/stat/excelDown.do", ""))
        assertEquals("hint", InterceptPolicy.urlReason("/common/down.do", "f=1"))
        assertEquals("hint", InterceptPolicy.urlReason("/board.do", "method=download&no=5"))
        assertEquals("hint", InterceptPolicy.urlReason("/dlx/tok/download", "t=abc"))
    }

    @Test fun ordinaryPagesAreNotCandidates() {
        assertNull(InterceptPolicy.urlReason("/", ""))
        assertNull(InterceptPolicy.urlReason("/board/list.do", "page=2"))
        assertNull(InterceptPolicy.urlReason("/news/2026/11/30/article", ""))
        assertNull(InterceptPolicy.urlReason("/downtown/map", ""))
        assertNull(InterceptPolicy.urlReason("/dlx/file/auth", "n=authget"))
        assertNull(InterceptPolicy.urlReason("/dlx/once", "n=once"))
    }

    @Test fun pagesAndMediaAreNeverCandidates() {
        assertNull(InterceptPolicy.urlReason("/download/index.html", ""))
        assertNull(InterceptPolicy.urlReason("/attach/photo.jpg", ""))
        assertNull(InterceptPolicy.urlReason("/download/movie.mp4", ""))
        assertNull(InterceptPolicy.urlReason("/static/download.js", ""))
        assertTrue(InterceptPolicy.pageLike("/a/b.PNG"))
        assertFalse(InterceptPolicy.pageLike("/a/b.do"))
    }

    @Test fun attachmentIsDownload() {
        assertEquals(Verdict.DOWNLOAD, InterceptPolicy.classify("attachment; filename=\"a.html\"", "text/html"))
        assertEquals(Verdict.DOWNLOAD, InterceptPolicy.classify(" Attachment", null))
    }

    @Test fun unrenderableTypesAreDownloads() {
        assertEquals(Verdict.DOWNLOAD, InterceptPolicy.classify(null, "application/pdf"))
        assertEquals(Verdict.DOWNLOAD, InterceptPolicy.classify("inline; filename=\"a.pdf\"", "application/pdf"))
        assertEquals(Verdict.DOWNLOAD, InterceptPolicy.classify(null, "application/octet-stream"))
        assertEquals(Verdict.DOWNLOAD, InterceptPolicy.classify(null, "application/x-hwp"))
        assertEquals(Verdict.DOWNLOAD, InterceptPolicy.classify(null, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
        assertEquals(Verdict.DOWNLOAD, InterceptPolicy.classify(null, "application/zip"))
        assertEquals(Verdict.DOWNLOAD, InterceptPolicy.classify(null, "text/csv; charset=utf-8"))
        assertEquals(Verdict.DOWNLOAD, InterceptPolicy.classify(null, "binary/octet-stream"))
    }

    @Test fun renderableTypesArePages() {
        assertEquals(Verdict.PAGE, InterceptPolicy.classify(null, "text/html; charset=EUC-KR"))
        assertEquals(Verdict.PAGE, InterceptPolicy.classify("inline", "text/html"))
        assertEquals(Verdict.PAGE, InterceptPolicy.classify(null, "text/plain"))
        assertEquals(Verdict.PAGE, InterceptPolicy.classify(null, "application/json"))
        assertEquals(Verdict.PAGE, InterceptPolicy.classify(null, "application/xhtml+xml"))
        assertEquals(Verdict.PAGE, InterceptPolicy.classify(null, "application/rss+xml"))
        assertEquals(Verdict.PAGE, InterceptPolicy.classify(null, "image/png"))
        assertEquals(Verdict.PAGE, InterceptPolicy.classify(null, "video/mp4"))
        // 형식을 모르면 WebView가 판정하게 둔다
        assertEquals(Verdict.PAGE, InterceptPolicy.classify(null, null))
        assertEquals(Verdict.PAGE, InterceptPolicy.classify(null, ""))
    }

    @Test fun contentTypeParts() {
        assertEquals("text/html", InterceptPolicy.mimeOf("Text/HTML; charset=euc-kr"))
        assertEquals("euc-kr", InterceptPolicy.charsetOf("text/html; charset=euc-kr"))
        assertEquals("UTF-8", InterceptPolicy.charsetOf("text/html;charset=\"UTF-8\""))
        assertNull(InterceptPolicy.charsetOf("text/html"))
        assertNull(InterceptPolicy.charsetOf(null))
    }

    @Test fun learnKeyIgnoresQueryNumbersAndIds() {
        assertEquals("a.example.com/dlx/once/file", InterceptPolicy.learnKey("A.example.com", "/dlx/once/file"))
        assertEquals(InterceptPolicy.learnKey("h", "/files/1234/get"), InterceptPolicy.learnKey("h", "/files/98/get"))
        assertEquals(
            InterceptPolicy.learnKey("h", "/f/0a1b2c3d4e5f60718293a4b5c6d7e8f9/doc.PDF"),
            InterceptPolicy.learnKey("h", "/f/ffeeddccbbaa00112233445566778899/doc.pdf"),
        )
        assertFalse(InterceptPolicy.learnKey("h", "/a/view") == InterceptPolicy.learnKey("h", "/a/list"))
    }

    @Test fun sameSiteUsesRegistrableDomain() {
        assertTrue(InterceptPolicy.sameSite("www.example.co.kr", "file.example.co.kr"))
        assertTrue(InterceptPolicy.sameSite("m.example.com", "cdn.example.com"))
        assertFalse(InterceptPolicy.sameSite("a.co.kr", "b.co.kr"))
        assertFalse(InterceptPolicy.sameSite("example.com", "example.org"))
        assertTrue(InterceptPolicy.sameSite("10.0.2.2", "10.0.2.2"))
        assertFalse(InterceptPolicy.sameSite("10.0.2.2", "10.0.2.3"))
        assertFalse(InterceptPolicy.sameSite("", "example.com"))
    }

    @Test fun sharedDomainsAreSplitByOwner() {
        assertFalse(InterceptPolicy.sameSite("a.github.io", "b.github.io"))
        assertTrue(InterceptPolicy.sameSite("a.github.io", "a.github.io"))
        assertTrue(InterceptPolicy.sameSite("docs.a.github.io", "a.github.io"))
        assertEquals("a.github.io", InterceptPolicy.site("x.y.A.GitHub.io."))
        assertEquals("github.io", InterceptPolicy.site("github.io"))
        assertFalse(InterceptPolicy.sameSite("github.io", "a.github.io"))
        for (d in listOf(
            "github.io", "gitlab.io", "pages.dev", "workers.dev", "netlify.app", "vercel.app", "web.app", "firebaseapp.com", "appspot.com",
            "herokuapp.com", "azurewebsites.net", "cloudfront.net", "blogspot.com", "tistory.com", "glitch.me", "onrender.com", "fly.dev", "r2.dev",
        )) {
            assertFalse(d, InterceptPolicy.sameSite("alice.$d", "bob.$d"))
            assertTrue(d, InterceptPolicy.sameSite("www.alice.$d", "alice.$d"))
        }
        // amazonaws.com은 host 전체가 사이트
        assertFalse(InterceptPolicy.sameSite("a.s3.amazonaws.com", "b.s3.amazonaws.com"))
        assertFalse(InterceptPolicy.sameSite("a.s3.ap-northeast-2.amazonaws.com", "b.s3.ap-northeast-2.amazonaws.com"))
        assertTrue(InterceptPolicy.sameSite("a.s3.amazonaws.com", "A.s3.amazonaws.com"))
        // 목록에 없는 도메인은 전과 같다
        assertTrue(InterceptPolicy.sameSite("m.example.com", "cdn.example.com"))
        assertTrue(InterceptPolicy.sameSite("www.example.co.kr", "file.example.co.kr"))
        assertEquals("github.com", InterceptPolicy.site("gist.github.com"))
        assertEquals("example.io", InterceptPolicy.site("a.example.io"))
    }

    @Test fun redirectDocumentEscapesTheAddress() {
        val h = InterceptPolicy.redirectHtml("https://e.com/a?x=1&y=\"</script><b>")
        assertTrue(h, h.contains("location.replace(\"https://e.com/a?x=1\\u0026y=\\\"\\u003c/script\\u003e\\u003cb\\u003e\")"))
        assertFalse(h.substringAfter("location.replace(").substringBefore("</script>").contains("<"))
        assertTrue(h, h.contains("content=\"0;url=https://e.com/a?x=1&amp;y=&quot;&lt;/script&gt;&lt;b&gt;\""))
    }

    @Test fun postIsTakenOnlyFromTheSameSite() {
        assertTrue(InterceptPolicy.postFromSameSite("https://www.example.co.kr", "file.example.co.kr"))
        assertTrue(InterceptPolicy.postFromSameSite("http://10.0.2.2:8390", "10.0.2.2"))
        assertTrue(InterceptPolicy.postFromSameSite("HTTPS://Board.Example.com:8443", "board.example.com"))
        assertFalse(InterceptPolicy.postFromSameSite("https://evil.example.org", "bank.example.com"))
        assertFalse(InterceptPolicy.postFromSameSite("http://localhost:8391", "10.0.2.2"))
        assertFalse(InterceptPolicy.postFromSameSite("https://bank.example.com.evil.net", "bank.example.com"))
        assertFalse(InterceptPolicy.postFromSameSite("https://bank.example.com@evil.net", "bank.example.com"))
        // 보낸 쪽을 모르면 대신 보내지 않는다
        assertFalse(InterceptPolicy.postFromSameSite(null, "bank.example.com"))
        assertFalse(InterceptPolicy.postFromSameSite("", "bank.example.com"))
        assertFalse(InterceptPolicy.postFromSameSite("null", "bank.example.com"))
        assertFalse(InterceptPolicy.postFromSameSite("bank.example.com", "bank.example.com"))
    }

    @Test fun postCarriedToAnotherSiteLosesCookies() {
        val evil = InterceptPolicy.originHost("https://evil.example.org")
        // evil → evil(307) → 대상: 다른 사이트
        assertTrue(InterceptPolicy.postLeavesSite(evil, "bank.example.com"))
        // 같은 사이트 안의 307·308은 그대로
        assertFalse(InterceptPolicy.postLeavesSite(evil, "files.example.org"))
        assertFalse(InterceptPolicy.postLeavesSite(InterceptPolicy.originHost("http://10.0.2.2:8390"), "10.0.2.2"))
        // 보낸 쪽을 모르면 다른 사이트로 본다
        assertTrue(InterceptPolicy.postLeavesSite("", "bank.example.com"))
        assertTrue(InterceptPolicy.postLeavesSite(InterceptPolicy.originHost("null"), "bank.example.com"))
    }

    @Test fun originHostReadsTheHostOnly() {
        assertEquals("a.example.com", InterceptPolicy.originHost("https://A.example.com:8443"))
        assertEquals("[::1]", InterceptPolicy.originHost("http://[::1]:8080"))
        assertEquals("", InterceptPolicy.originHost("null"))
        assertEquals("", InterceptPolicy.originHost(null))
    }

    @Test fun redirectKindRefusesSchemesTheWebViewRunsItself() {
        val unsafe = InterceptPolicy.RedirectKind.UNSAFE
        for (loc in listOf(
            "javascript:alert(document.domain)", "JavaScript:alert(1)", "  javascript:alert(1)", "\u0001\u001fjavascript:alert(1)",
            "java\tscript:alert(1)", "java\nscr\ript:alert(1)", "\tjavascript\t:alert(1)", "data:text/html,<script>alert(1)</script>",
            "DATA:text/html;base64,PHNjcmlwdD4=", "vbscript:msgbox(1)", "file:///data/data/x/shared_prefs/orbit.xml",
            "content://com.qtieware.browser.capture/x", "blob:https://e.com/0a1b", "about:blank", "filesystem:https://e.com/temporary/x",
            "chrome://version", "view-source:https://e.com/", "ws://e.com/", "ftp://e.com/a",
        )) assertEquals(loc, unsafe, InterceptPolicy.redirectKind(loc))
    }

    @Test fun redirectKindKeepsWebAndAppLinks() {
        val web = InterceptPolicy.RedirectKind.WEB
        val app = InterceptPolicy.RedirectKind.APP
        for (loc in listOf("https://e.com/a", "HTTP://e.com/a", " http://e.com/a ", "/down/file.pdf", "//cdn.e.com/a", "file.pdf", "?x=1", "a b:c", ""))
            assertEquals(loc, web, InterceptPolicy.redirectKind(loc))
        for (loc in listOf("intent://scan/#Intent;scheme=zxing;package=com.x;end", "market://details?id=com.x", "tel:0212345678", "mailto:a@e.com", "kakaotalk://launch", "Intent:#Intent;end"))
            assertEquals(loc, app, InterceptPolicy.redirectKind(loc))
    }

    @Test fun cleanLocationDropsWhatBrowsersDrop() {
        assertEquals("javascript:alert(1)", InterceptPolicy.cleanLocation(" \u0000java\tscri\r\npt:alert(1) "))
        assertEquals("https://e.com/a b", InterceptPolicy.cleanLocation("https://e.com/a b"))
    }

    @Test fun garbledHeaderIsDetected() {
        assertTrue(InterceptPolicy.garbled("attachment; filename=\"" + 0xFFFD.toChar() + 0xFFFD.toChar() + ".hwp\""))
        assertFalse(InterceptPolicy.garbled("attachment; filename=\"한글.hwp\""))
        assertFalse(InterceptPolicy.garbled(null))
    }
}
