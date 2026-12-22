package com.orbit.browser.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * 외부 앱 링크 (T18): 링크 종류 판별·위험한 scheme·열었던 링크 기록. 순수 로직 — 단위 시험 대상.
 *
 * 링크 종류(key): 보통 링크는 scheme("kakaotalk"), intent: 링크는 열 Intent의 data scheme과 package(둘 다 없으면 "intent").
 * 차단은 key 하나라도, 묻지 않고 열기는 key 모두로 판단한다. 기록·표시는 대표 key(scheme 우선)로 한다.
 */
object ExtLinkLog {
    /** 외부 앱으로 넘기지 않는 scheme. 브라우저 안에서 처리하거나(데이터·파일·스크립트) 웹 주소인 것. */
    val DANGEROUS = setOf(
        "javascript", "file", "content", "data", "about", "blob", "filesystem", "view-source",
        "chrome", "chrome-extension", "ws", "wss", "http", "https", "orbit"
    )
    private val SCHEME_RE = Regex("^[a-z][a-z0-9+.\\-]{0,39}$")
    private val PKG_RE = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")
    const val MAX_ENTRIES = 50
    const val MAX_HOSTS = 5

    fun validKey(k: String): Boolean = SCHEME_RE.matches(k) || (PKG_RE.matches(k) && k.length <= 100)

    /**
     * Intent.parseUri가 하듯 %XX를 풀어 읽는다(Uri.decode와 같게 '+'는 그대로). 잘못된 %는 글자 그대로 둔다.
     * T29-1: 전에는 날 글자로 key를 정해 `scheme=kakao%74alk`·`package=…`로 차단을 피할 수 있었다.
     */
    private fun hex(c: Char): Int = Character.digit(c, 16).takeIf { c.code < 128 } ?: -1

    fun pctDecode(s: String): String {
        if ('%' !in s) return s
        val out = java.io.ByteArrayOutputStream()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '%' && i + 2 < s.length && hex(s[i + 1]) >= 0 && hex(s[i + 2]) >= 0) {
                out.write(hex(s[i + 1]) * 16 + hex(s[i + 2])); i += 3; continue
            }
            out.write(c.toString().toByteArray(Charsets.UTF_8))
            i++
        }
        return out.toString("UTF-8")
    }

    /**
     * intent:·android-app: 주소에서 실제로 열릴 data scheme과 package를 꺼낸다. Intent.parseUri 없이(JVM 시험용) 글자로 읽되
     * parseUri와 같게 마지막 '#'의 "#Intent;" 부분을 보고 %XX를 푼다. 기기에서는 [ExternalLinks]가 parseUri 결과로 [keysOf]를 부른다.
     */
    fun intentParts(uri: String): Pair<String?, String?> {
        val outer = uri.substringBefore(':', "").lowercase()
        if (outer == "android-app") {
            // android-app://<package>/<scheme>/<host>/<path>
            val rest = uri.substringAfter("://", "").substringBefore('#')
            val pkg = pctDecode(rest.substringBefore('/'))
            val seg = rest.substringAfter('/', "").substringBefore('/')
            return pctDecode(seg).lowercase().ifEmpty { null } to pkg.ifEmpty { null }
        }
        val h = uri.lastIndexOf('#')
        if (h < 0 || !uri.startsWith("#Intent;", h)) return null to null
        var scheme: String? = null
        var pkg: String? = null
        for (p in uri.substring(h + 8).split(';')) {
            when {
                p.startsWith("scheme=") -> scheme = pctDecode(p.removePrefix("scheme=")).lowercase()
                p.startsWith("package=") -> pkg = pctDecode(p.removePrefix("package="))
            }
        }
        return scheme to pkg
    }

    /**
     * 링크 종류. [primary]는 기록·표시·확인 창에, [all]은 차단(하나라도 차단이면 막음)·항상 열기(모두 허용이어야 묻지 않음)에 쓴다.
     */
    data class Keys(val primary: String, val all: List<String>)

    /**
     * 실제로 열 Intent의 값으로 링크 종류를 정한다. [outerScheme]: 링크 자체의 scheme, [dataScheme]: 열 Intent의 data scheme,
     * [pkg]: 열 Intent의 package. 열면 안 되는 것이면 null.
     * intent:·android-app:은 data scheme(위험한 것이면 빼고)과 package가 모두 key이고, 둘 다 없으면 바깥 scheme.
     */
    fun keysOf(outerScheme: String?, dataScheme: String?, pkg: String?): Keys? {
        val outer = outerScheme?.lowercase() ?: return null
        if (!SCHEME_RE.matches(outer) || outer in DANGEROUS) return null
        if (outer != "intent" && outer != "android-app") return Keys(outer, listOf(outer))
        val ds = dataScheme?.lowercase()
        if (ds != null && !SCHEME_RE.matches(ds)) return null
        if (pkg != null && !(PKG_RE.matches(pkg) && pkg.length <= 100)) return null
        val all = listOfNotNull(ds?.takeIf { it !in DANGEROUS }, pkg)
        return if (all.isEmpty()) Keys(outer, listOf(outer)) else Keys(all[0], all)
    }

    /** 글자로 읽은 링크 종류들(JVM 시험용, 기기와 같은 규칙). */
    fun keysOfText(uri: String): Keys? {
        val outer = uri.substringBefore(':', "").lowercase()
        if (outer == "intent" || outer == "android-app") {
            val (ds, pkg) = intentParts(uri)
            return keysOf(outer, ds, pkg)
        }
        return keysOf(outer, outer, null)
    }

    /** 링크 종류(대표). 열면 안 되는 것이면 null. */
    fun keyOf(uri: String): String? = keysOfText(uri)?.primary

    /** 차단 목록에 걸린 key(없으면 null). */
    fun blockedBy(keys: Keys, blocked: Collection<String>): String? = keys.all.firstOrNull { it in blocked }

    /** 모든 key가 "항상 열기"일 때만 묻지 않는다(다른 key로 받은 허락을 빌려 쓰지 못하게). */
    fun alwaysOpen(keys: Keys, always: Collection<String>): Boolean = keys.all.all { it in always }

    data class Entry(val key: String, val last: Long, val hosts: List<String>, val label: String? = null)

    fun parse(json: String?): List<Entry> = try {
        val a = JSONArray(json ?: "[]")
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val k = o.optString("k")
            if (!validKey(k)) null
            else Entry(k, o.optLong("t"), o.optJSONArray("h")?.let { h -> (0 until h.length()).map { h.optString(it) }.filter { it.isNotEmpty() } } ?: emptyList(),
                o.optString("l").ifEmpty { null })
        }
    } catch (_: Exception) {
        emptyList()
    }

    fun format(list: List<Entry>): String = JSONArray().apply {
        for (e in list) put(JSONObject().put("k", e.key).put("t", e.last).put("h", JSONArray(e.hosts)).apply { e.label?.let { put("l", it) } })
    }.toString()

    /** 연 링크를 맨 앞으로. 연 사이트는 최근 [MAX_HOSTS]개, 종류는 [MAX_ENTRIES]개까지. */
    fun record(list: List<Entry>, key: String, host: String, now: Long, label: String? = null): List<Entry> {
        if (!validKey(key)) return list
        val old = list.firstOrNull { it.key == key }
        val hosts = (listOfNotNull(host.takeIf { it.isNotEmpty() }) + (old?.hosts ?: emptyList())).distinct().take(MAX_HOSTS)
        val e = Entry(key, now, hosts, label ?: old?.label)
        return (listOf(e) + list.filter { it.key != key }).take(MAX_ENTRIES)
    }

    fun remove(list: List<Entry>, key: String): List<Entry> = list.filter { it.key != key }

    /** 방문 기록을 지울 때 (T40-3): [since]가 0 이하면 전부, 아니면 그 시각(ms)부터 연 종류만 지운다. */
    fun clearSince(list: List<Entry>, since: Long): List<Entry> = if (since <= 0L) emptyList() else list.filter { it.last < since }
}
