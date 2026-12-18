package com.orbit.browser.adblock

/**
 * 필터 목록의 `$popup` 규칙 (T21-3, 명세 5.24). adblock-rust는 `popup` 옵션을 모르는 옵션으로 보고 규칙째 버린다.
 * 그래서 목록을 읽을 때 `$popup`(그리고 popup을 포함하는 `$all`) 규칙만 따로 모아, `popup`과 형식 옵션을 뗀 규칙으로
 * 작은 엔진을 하나 더 만든다. 그 엔진은 새 창의 첫 요청에만 묻는다(형식 "other").
 * 순수 로직 — 단위 시험 대상.
 */
object PopupRules {
    /** 떼어 낼 요청 형식 옵션(popup 엔진에서는 popup만 뜻이 있다). */
    private val TYPES = setOf(
        "script", "image", "stylesheet", "css", "object", "xmlhttprequest", "xhr", "subdocument", "frame", "ping", "beacon",
        "media", "font", "other", "websocket", "document", "doc", "webrtc", "object-subrequest", "inline-script", "inline-font",
        "popunder", "generichide", "ghide", "elemhide", "ehide", "specifichide", "shide",
    )

    /** 한 줄이 $popup 규칙이면 popup 엔진에 넣을 규칙으로 바꿔 돌려준다. 아니면 null. */
    fun extract(raw: String): String? {
        val line = raw.trim()
        if (line.isEmpty() || line[0] == '!' || line[0] == '[') return null
        if ("##" in line || "#@#" in line || "#?#" in line || "#\$#" in line || "#%#" in line) return null
        val i = line.lastIndexOf('$')
        if (i < 0 || i == line.length - 1) return null
        val pattern = line.substring(0, i)
        val opts = line.substring(i + 1).split(',').map { it.trim() }.filter { it.isNotEmpty() }
        // 정규식 규칙 안의 $ (/…$/)를 옵션으로 읽지 않게: 옵션은 글자·숫자·=~|.-_* 등만
        if (opts.any { o -> o.any { c -> c == '/' || c == '\\' || c == '(' || c == ')' } && !o.startsWith("domain=") && !o.startsWith("from=") }) return null
        val lower = opts.map { it.lowercase() }
        if ("popup" !in lower && "all" !in lower) return null
        val keep = opts.filterIndexed { k, _ -> val o = lower[k]; o != "popup" && o != "all" && o.removePrefix("~") !in TYPES }
        // 옵션만 있고 주소가 없는 규칙($popup,domain=x)은 모든 주소
        val p = pattern.ifEmpty { "*" }.let { if (it == "@@") "@@*" else it }
        return if (keep.isEmpty()) p else p + "$" + keep.joinToString(",")
    }

    /** 여러 줄에서 모은다. 많아도 [limit]개까지(목록이 비정상으로 커져도 메모리를 지킨다). */
    fun collect(lines: Sequence<String>, out: StringBuilder, limit: Int = MAX): Int {
        var n = 0
        for (l in lines) {
            if (n >= limit) break
            val r = extract(l) ?: continue
            out.append(r).append('\n'); n++
        }
        return n
    }

    const val MAX = 50_000
}
