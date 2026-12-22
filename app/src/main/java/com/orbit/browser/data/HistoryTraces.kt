package com.orbit.browser.data

/** 방문 기록을 지울 때 같이 지우는 흔적 고르기 (T40-3). Android에 기대지 않는다(단위 시험 대상). */
internal object HistoryTraces {

    /**
     * 지울 favicon 파일 이름. [files]는 (파일 이름, 고친 시각 ms). 파일 이름은 "<host>.png"다.
     * [keepHosts](북마크·로컬 페이지 항목이 쓰는 host)의 것은 남긴다. [since]가 0보다 크면 그 시각부터 고쳐진 것만 지운다.
     */
    fun staleIcons(files: List<Pair<String, Long>>, keepHosts: Set<String>, since: Long): List<String> =
        files.filter { (name, modified) ->
            name.endsWith(".png") && name.removeSuffix(".png").lowercase() !in keepHosts && (since <= 0L || modified >= since)
        }.map { it.first }
}
