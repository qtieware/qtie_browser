package com.orbit.browser.data

import android.content.SharedPreferences

/** 설정 값을 다른 저장 파일로 옮긴다. SharedPreferences 인터페이스만 써서 단위 시험할 수 있다. */
internal object PrefMove {

    /**
     * [from]에 남아 있는 문자열 [key]를 [to]로 옮기고 [from]에서 지운다. 옮긴 것을 먼저 저장하고 나서 원래 자리에서 지운다.
     * [to]에 이미 값이 있으면 그것(더 새 값)을 두고 [from]의 것만 지운다. [from]에 없으면 아무것도 하지 않는다.
     * 옮겼거나 지웠으면 true.
     */
    fun moveString(from: SharedPreferences, to: SharedPreferences, key: String): Boolean {
        if (!from.contains(key)) return false
        if (!to.contains(key)) {
            val v = try { from.getString(key, null) } catch (_: ClassCastException) { null }
            // 저장하지 못했으면 원래 자리에 둔다(다음에 다시 옮긴다)
            if (v != null && !to.edit().putString(key, v).commit()) return false
        }
        from.edit().remove(key).apply()
        return true
    }
}
