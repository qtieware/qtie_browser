package com.orbit.browser.data

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrefMoveTest {

    /** 메모리에만 있는 SharedPreferences. [failCommit]이면 commit이 실패한다. */
    private class Fake(val map: MutableMap<String, Any?> = HashMap(), var failCommit: Boolean = false) : SharedPreferences {
        override fun getAll(): MutableMap<String, *> = HashMap(map)
        override fun getString(key: String, defValue: String?): String? = if (map.containsKey(key)) map[key] as String? else defValue
        override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? = defValues
        override fun getInt(key: String, defValue: Int): Int = map[key] as? Int ?: defValue
        override fun getLong(key: String, defValue: Long): Long = map[key] as? Long ?: defValue
        override fun getFloat(key: String, defValue: Float): Float = map[key] as? Float ?: defValue
        override fun getBoolean(key: String, defValue: Boolean): Boolean = map[key] as? Boolean ?: defValue
        override fun contains(key: String): Boolean = map.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val ops = ArrayList<() -> Unit>()
            override fun putString(key: String, value: String?) = apply { ops.add { map[key] = value } }
            override fun putStringSet(key: String, values: MutableSet<String>?) = apply { ops.add { map[key] = values } }
            override fun putInt(key: String, value: Int) = apply { ops.add { map[key] = value } }
            override fun putLong(key: String, value: Long) = apply { ops.add { map[key] = value } }
            override fun putFloat(key: String, value: Float) = apply { ops.add { map[key] = value } }
            override fun putBoolean(key: String, value: Boolean) = apply { ops.add { map[key] = value } }
            override fun remove(key: String) = apply { ops.add { map.remove(key) } }
            override fun clear() = apply { ops.add { map.clear() } }
            override fun commit(): Boolean { if (failCommit) return false; ops.forEach { it() }; return true }
            override fun apply() { ops.forEach { it() } }
        }
    }

    private val key = "ext_link_log"
    private val old = "[{\"k\":\"kakaotalk\",\"t\":1,\"h\":[\"shop.example.com\"]}]"

    @Test fun movesTheValueAndRemovesTheOldOne() {
        val from = Fake(hashMapOf(key to old, "theme" to "dark"))
        val to = Fake()
        assertTrue(PrefMove.moveString(from, to, key))
        assertEquals(old, to.getString(key, null))
        assertFalse(from.contains(key))
        // 다른 설정은 건드리지 않는다
        assertEquals("dark", from.getString("theme", null))
        // 옮긴 값은 그대로 읽힌다
        assertEquals(listOf("shop.example.com"), ExtLinkLog.parse(to.getString(key, "[]")).single().hosts)
    }

    @Test fun nothingToMove() {
        val from = Fake(hashMapOf("theme" to "dark"))
        val to = Fake(hashMapOf(key to "[]"))
        assertFalse(PrefMove.moveString(from, to, key))
        assertEquals("[]", to.getString(key, null))
    }

    @Test fun keepsTheNewerValueAndDropsTheOldCopy() {
        // 복원으로 옛 orbit.xml이 돌아왔는데 새 자리에 이미 기록이 있다
        val from = Fake(hashMapOf(key to old))
        val to = Fake(hashMapOf(key to "[]"))
        assertTrue(PrefMove.moveString(from, to, key))
        assertEquals("[]", to.getString(key, null))
        assertFalse(from.contains(key))
    }

    @Test fun leavesTheOldValueWhenSavingFails() {
        val from = Fake(hashMapOf(key to old))
        val to = Fake(failCommit = true)
        assertFalse(PrefMove.moveString(from, to, key))
        assertEquals(old, from.getString(key, null))
        assertFalse(to.contains(key))
    }

    @Test fun secondRunDoesNothing() {
        val from = Fake(hashMapOf(key to old))
        val to = Fake()
        assertTrue(PrefMove.moveString(from, to, key))
        assertFalse(PrefMove.moveString(from, to, key))
        assertEquals(old, to.getString(key, null))
    }
}
