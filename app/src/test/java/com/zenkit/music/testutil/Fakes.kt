package com.zenkit.music.testutil

import android.content.ContentResolver
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.zenkit.music.data.KeyValueStore
import java.io.File

class FakeKeyValueStore : KeyValueStore {
    val values = mutableMapOf<String, String>()
    var putCount = 0
    var removeCount = 0

    override fun getString(key: String): String? = values[key]

    override fun putString(key: String, value: String) {
        putCount++
        values[key] = value
    }

    override fun remove(key: String) {
        removeCount++
        values.remove(key)
    }

    override fun keys(): Set<String> = values.keys.toSet()
}

class FakeSharedPreferences : SharedPreferences {
    val values = mutableMapOf<String, Any?>()
    var editCount = 0

    override fun getAll(): MutableMap<String, *> = values.toMutableMap()

    override fun getString(key: String?, defValue: String?): String? =
        key?.let { values[it] } as? String ?: defValue

    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        key?.let { values[it] } as? MutableSet<String> ?: defValues

    override fun getInt(key: String?, defValue: Int): Int = key?.let { values[it] } as? Int ?: defValue

    override fun getLong(key: String?, defValue: Long): Long = key?.let { values[it] } as? Long ?: defValue

    override fun getFloat(key: String?, defValue: Float): Float = key?.let { values[it] } as? Float ?: defValue

    override fun getBoolean(key: String?, defValue: Boolean): Boolean = key?.let { values[it] } as? Boolean ?: defValue

    override fun contains(key: String?): Boolean = key != null && values.containsKey(key)

    override fun edit(): SharedPreferences.Editor {
        editCount++
        return FakeEditor(values)
    }

    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    private class FakeEditor(
        private val values: MutableMap<String, Any?>,
    ) : SharedPreferences.Editor {
        private val updates = mutableMapOf<String, Any?>()
        private val removals = mutableSetOf<String>()
        private var clearAll = false

        override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
            if (key != null) {
                if (value == null) removals += key else updates[key] = value
            }
        }

        override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
            if (key != null) {
                if (values == null) removals += key else updates[key] = values
            }
        }

        override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
            if (key != null) updates[key] = value
        }

        override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
            if (key != null) updates[key] = value
        }

        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
            if (key != null) updates[key] = value
        }

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
            if (key != null) updates[key] = value
        }

        override fun remove(key: String?): SharedPreferences.Editor = apply {
            if (key != null) removals += key
        }

        override fun clear(): SharedPreferences.Editor = apply {
            clearAll = true
        }

        override fun commit(): Boolean {
            apply()
            return true
        }

        override fun apply() {
            if (clearAll) values.clear()
            removals.forEach { values.remove(it) }
            values.putAll(updates)
        }
    }
}

class FakeContentResolver : ContentResolver(null)

class FakeContext(
    val prefs: FakeSharedPreferences = FakeSharedPreferences(),
    private val filesDirectory: File,
) : ContextWrapper(null) {
    override fun getApplicationContext(): Context = this

    override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs

    override fun getFilesDir(): File = filesDirectory

    override fun getContentResolver(): ContentResolver = FakeContentResolver()

    override fun getPackageName(): String = "com.zenkit.music"
}
