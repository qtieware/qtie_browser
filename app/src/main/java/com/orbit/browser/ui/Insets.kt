package com.orbit.browser.ui

import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/**
 * 설정·목록 계열 화면의 시스템 바 여백과 바 아이콘 색 (T42-1). targetSdk 36 앱은 Android 15(API 35)부터 화면이 상태바·내비게이션 바
 * 밑까지 그려진다(edge-to-edge 강제). 최상위 view에 그만큼 padding을 줘 제목 줄과 마지막 줄이 가리지 않게 한다.
 * 그보다 낮은 버전은 시스템이 이미 바를 뺀 자리에 그리므로 아무것도 하지 않는다(여백이 두 번 들어가지 않게).
 * [Activity.setContentView] 뒤에 부른다.
 */
fun Activity.padForSystemBars() {
    // 바 아이콘 색: 정하지 않으면 라이트 테마의 3버튼 내비게이션이 밝은 바탕에 흰 버튼이 되어 보이지 않는다
    val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    WindowCompat.getInsetsController(window, window.decorView).apply {
        isAppearanceLightStatusBars = !night
        isAppearanceLightNavigationBars = !night
    }
    if (Build.VERSION.SDK_INT < 35) return
    val root = findViewById<ViewGroup>(android.R.id.content)?.getChildAt(0) ?: return
    ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
        // 키보드(ime)도 넣는다: edge-to-edge에서는 시스템이 화면을 줄여 주지 않아 필터 화면의 규칙 입력 칸이 가린다
        val s = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime()
        )
        v.setPadding(s.left, s.top, s.right, s.bottom)
        insets
    }
}
