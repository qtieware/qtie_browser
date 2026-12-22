package com.orbit.browser.util

import com.orbit.browser.BuildConfig

/**
 * release 로그에 방문한 주소·host·파일 이름이 남지 않게 한다 (T41-5). logcat은 같은 기기의 다른 도구가 읽을 수 있고
 * 시크릿 탭의 것도 섞인다.
 */
object LogSafe {
    /** 예외를 로그에 적을 말. 예외 메시지에는 host나 파일 경로가 들 수 있어 release에서는 종류만 적는다. */
    fun why(t: Throwable): String = if (BuildConfig.DEBUG) t.toString() else t.javaClass.simpleName

    /** 주소·파일 이름처럼 사용자가 본 것. release에서는 빈 문자열. */
    fun detail(s: String?): String = if (BuildConfig.DEBUG) s.orEmpty() else ""
}
