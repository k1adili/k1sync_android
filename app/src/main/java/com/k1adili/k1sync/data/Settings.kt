package com.k1adili.k1sync.data

import android.content.Context

class Settings(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("k1sync_settings", Context.MODE_PRIVATE)

    /** PIN اختیاری؛ خالی یعنی خاموش. جایگزین متغیر محیطی K1_TRANSFER_PIN در نسخهٔ پایتون. */
    var pin: String
        get() = prefs.getString(KEY_PIN, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_PIN, value.trim()).apply()

    private companion object {
        const val KEY_PIN = "pin"
    }
}
