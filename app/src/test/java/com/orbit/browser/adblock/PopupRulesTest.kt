package com.orbit.browser.adblock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PopupRulesTest {
    @Test fun extract() {
        assertEquals("||ads.example^", PopupRules.extract("||ads.example^\$popup"))
        assertEquals("||ads.example^\$third-party", PopupRules.extract("||ads.example^\$popup,third-party"))
        assertEquals("||x.com^\$domain=a.com|b.com", PopupRules.extract("||x.com^\$script,popup,domain=a.com|b.com"))
        assertEquals("@@||ok.com^", PopupRules.extract("@@||ok.com^\$popup"))
        assertEquals("*\$domain=site.com", PopupRules.extract("\$popup,domain=site.com"))
        assertEquals("||all.example^", PopupRules.extract("||all.example^\$all"))
        assertEquals("/adpop", PopupRules.extract("/adpop\$popup"))
        assertNull(PopupRules.extract("||ads.example^\$script"))
        assertNull(PopupRules.extract("||ads.example^\$~popup"))
        assertNull(PopupRules.extract("! comment \$popup"))
        assertNull(PopupRules.extract("example.com##.ad"))
        assertNull(PopupRules.extract("/ad\\.(js|css)$/"))
        assertNull(PopupRules.extract("||ads.example^"))
    }

    @Test fun collect() {
        val sb = StringBuilder()
        val n = PopupRules.collect(sequenceOf("||a^\$popup", "||b^", "||c^\$popup,3p", "x##y"), sb)
        assertEquals(2, n)
        assertEquals("||a^\n||c^\$3p\n", sb.toString())
        assertEquals(1, PopupRules.collect(sequenceOf("||a^\$popup", "||c^\$popup"), StringBuilder(), limit = 1))
    }
}
