package com.orbit.browser.protect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ProtectTestUrlTest {
    @Test fun hostStartingWithHttpIsNotAnAddress() {
        assertEquals("https://httpbin.org", ProtectTest.normalizeUrl("httpbin.org"))
        assertEquals("https://httpbin.org/get?a=1", ProtectTest.normalizeUrl(" httpbin.org/get?a=1 "))
        assertEquals("https://https.example.com", ProtectTest.normalizeUrl("https.example.com"))
        assertEquals("https://http:80", ProtectTest.normalizeUrl("http:80"))
    }

    @Test fun addressesAreKept() {
        assertEquals("http://example.com/", ProtectTest.normalizeUrl("http://example.com/"))
        assertEquals("HTTPS://Example.com", ProtectTest.normalizeUrl("HTTPS://Example.com"))
        assertEquals("https://example.com", ProtectTest.normalizeUrl("example.com"))
        assertNull(ProtectTest.normalizeUrl("   "))
    }

    @Test fun badAddressIsAResultNotACrash() {
        // 프록시에 닿기 전에 주소를 풀다 실패해도 예외가 밖으로 나오지 않는다
        val r = ProtectTest.direct("nope://example.com/")
        assertFalse(r.ok)
        assertEquals(true, r.status.startsWith("MalformedURLException"))
    }
}
