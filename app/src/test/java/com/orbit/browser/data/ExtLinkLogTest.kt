package com.orbit.browser.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtLinkLogTest {
    @Test fun keys() {
        assertEquals("kakaotalk", ExtLinkLog.keyOf("kakaotalk://inappbrowser?url=x"))
        assertEquals("tel", ExtLinkLog.keyOf("TEL:010"))
        assertEquals("kakaolink", ExtLinkLog.keyOf("intent://send#Intent;scheme=kakaolink;package=com.kakao.talk;end"))
        assertEquals("com.example.app", ExtLinkLog.keyOf("intent://x#Intent;package=com.example.app;end"))
        assertEquals("intent", ExtLinkLog.keyOf("intent://x#Intent;end"))
        // 안의 scheme이 위험하면 package로(그것으로 판단), 그 밖의 위험한 scheme은 null
        assertEquals("com.x.y", ExtLinkLog.keyOf("intent://x#Intent;scheme=file;package=com.x.y;end"))
        for (bad in listOf("javascript:alert(1)", "file:///sdcard/a", "content://x/y", "data:text/html,x", "about:blank", "blob:https://a/b", "https://a.com")) {
            assertNull(bad, ExtLinkLog.keyOf(bad))
        }
    }

    @Test fun percentEscapesAreDecodedLikeParseUri() {
        assertEquals("kakaotalk", ExtLinkLog.pctDecode("kakao%74alk"))
        assertEquals("a%zz%", ExtLinkLog.pctDecode("a%zz%"))
        assertEquals("a+b", ExtLinkLog.pctDecode("a+b"))
        assertEquals("카", ExtLinkLog.pctDecode("%EC%B9%B4"))
        assertEquals("kakaotalk", ExtLinkLog.keyOf("intent://x#Intent;scheme=kakao%74alk;end"))
        assertEquals("com.kakao.talk", ExtLinkLog.keyOf("intent://x#Intent;package=com.kakao%2Etalk;end"))
        // parseUri처럼 마지막 '#'의 #Intent; 부분을 읽는다
        assertEquals("kakaotalk", ExtLinkLog.keyOf("intent://x#Intent;scheme=tel;end#Intent;scheme=kakaotalk;end"))
        // 풀고 나서 위험한 scheme이면 key가 되지 않는다
        assertEquals("intent", ExtLinkLog.keyOf("intent://x#Intent;scheme=%66ile;end"))
        assertNull(ExtLinkLog.keyOf("intent://x#Intent;scheme=a%20b;end"))
    }

    /** T29-1: 차단한 종류를 다른 글자·package만으로 피하지 못한다. */
    @Test fun blockCannotBeBypassed() {
        val blocked = listOf("kakaotalk", "com.kakao.talk")
        for (u in listOf(
            "kakaotalk://inappbrowser",
            "intent://x#Intent;scheme=kakao%74alk;end",
            "intent://x#Intent;scheme=KAKAOTALK;end",
            "intent://x#Intent;package=com.kakao.talk;end",
            "intent://x#Intent;scheme=other;package=com.kakao.talk;end",
            "intent://x#Intent;scheme=kakaotalk;package=com.other.app;end",
            "android-app://com.kakao.talk/https/a.com/p",
        )) {
            val k = ExtLinkLog.keysOfText(u)
            assertTrue(u, k != null && ExtLinkLog.blockedBy(k, blocked) != null)
        }
        assertEquals("kakaotalk", ExtLinkLog.blockedBy(ExtLinkLog.keysOfText("intent://x#Intent;scheme=kakao%74alk;end")!!, listOf("kakaotalk")))
        assertEquals("com.kakao.talk", ExtLinkLog.blockedBy(ExtLinkLog.keysOfText("intent://x#Intent;scheme=other;package=com.kakao.talk;end")!!, listOf("com.kakao.talk")))
        assertNull(ExtLinkLog.blockedBy(ExtLinkLog.keysOfText("tel:010")!!, blocked))
    }

    /** 항상 열기는 열 Intent의 key 모두가 허용일 때만. */
    @Test fun alwaysNeedsEveryKey() {
        val k = ExtLinkLog.keysOfText("intent://x#Intent;scheme=kakaolink;package=com.evil.app;end")!!
        assertEquals(listOf("kakaolink", "com.evil.app"), k.all)
        assertEquals("kakaolink", k.primary)
        assertFalse(ExtLinkLog.alwaysOpen(k, listOf("kakaolink")))
        assertTrue(ExtLinkLog.alwaysOpen(k, listOf("kakaolink", "com.evil.app")))
        assertTrue(ExtLinkLog.alwaysOpen(ExtLinkLog.keysOfText("intent://x#Intent;scheme=kakao%6Cink;end")!!, listOf("kakaolink")))
        assertTrue(ExtLinkLog.alwaysOpen(ExtLinkLog.keysOfText("kakaolink://x")!!, listOf("kakaolink")))
    }

    /** 기기에서 쓰는 꼴(parseUri 결과의 값). */
    @Test fun keysFromParsedIntent() {
        assertEquals(ExtLinkLog.Keys("kakaotalk", listOf("kakaotalk", "com.kakao.talk")), ExtLinkLog.keysOf("intent", "kakaotalk", "com.kakao.talk"))
        assertEquals(ExtLinkLog.Keys("com.x.y", listOf("com.x.y")), ExtLinkLog.keysOf("android-app", "https", "com.x.y"))
        assertEquals(ExtLinkLog.Keys("intent", listOf("intent")), ExtLinkLog.keysOf("intent", null, null))
        assertNull(ExtLinkLog.keysOf("intent", null, "not a package"))
        assertNull(ExtLinkLog.keysOf("javascript", "javascript", null))
        assertNull(ExtLinkLog.keysOf(null, null, null))
    }

    @Test fun recordAndParse() {
        var l = emptyList<ExtLinkLog.Entry>()
        l = ExtLinkLog.record(l, "kakaotalk", "a.com", 1)
        l = ExtLinkLog.record(l, "tel", "b.com", 2)
        l = ExtLinkLog.record(l, "kakaotalk", "c.com", 3, "카카오톡")
        assertEquals(listOf("kakaotalk", "tel"), l.map { it.key })
        assertEquals(listOf("c.com", "a.com"), l[0].hosts)
        assertEquals("카카오톡", l[0].label)
        val back = ExtLinkLog.parse(ExtLinkLog.format(l))
        assertEquals(l, back)
        for (i in 0 until 10) l = ExtLinkLog.record(l, "kakaotalk", "h$i.com", 10L + i)
        assertEquals(ExtLinkLog.MAX_HOSTS, l[0].hosts.size)
        assertEquals(listOf("tel"), ExtLinkLog.remove(l, "kakaotalk").map { it.key })
        assertEquals(emptyList<ExtLinkLog.Entry>(), ExtLinkLog.parse("not json"))
    }
}
