package com.orbit.browser.browser

/**
 * 팝업 차단 잠시 끄기 (T19, 명세 5.24). 탭마다, 그 탭이 같은 사이트에 있는 동안만 유효하다.
 * 사이트 = 주소의 호스트에서 "www."를 뗀 것. 그 하위 도메인도 같은 사이트로 본다.
 * 저장하지 않는다(시크릿 탭도 같다): 탭을 닫거나 다른 사이트로 가면 끝난다.
 */
object PopupPause {
    fun siteOf(url: String?): String? {
        if (url == null) return null
        val lower = url.lowercase()
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return null
        // android.net.Uri 없이(단위 시험) 호스트만 꺼낸다
        val auth = lower.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@')
        val host = if (auth.startsWith("[")) auth.substringBefore(']') + "]" else auth.substringBefore(':')
        return host.removePrefix("www.").trimEnd('.').ifEmpty { null }
    }

    fun matches(site: String, url: String?): Boolean {
        val s = siteOf(url) ?: return false
        return s == site || s.endsWith(".$site")
    }
}
