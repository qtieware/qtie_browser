package com.orbit.browser.media

/**
 * 전체화면 영상 두 손가락 확대의 배율 범위 (명세 5.27, W35). 확대·화면 이동의 셈은 페이지 스크립트([VideoSeek]의
 * zMove·zClamp)에만 있다(T29-3: 앱이 부르지 않던 Kotlin 사본과 그 시험을 지웠다).
 */
object VideoZoom {
    /** 최소 1(기본 크기보다 작게는 안 된다), 최대 [MAX]. */
    const val MIN = 1.0
    const val MAX = 5.0
}
