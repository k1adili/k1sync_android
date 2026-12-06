package com.k1adili.k1sync.util

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.Instant

/** گزارش ساده‌ی خطا در فایل داخلی تا بتوان آن را در برنامه دید و کپی کرد. */
object Diagnostics {
    private const val MAX_BYTES = 60_000L
    @Volatile private var file: File? = null

    fun init(context: Context) {
        file = File(context.applicationContext.filesDir, "diagnostics.log")
    }

    @Synchronized
    fun log(tag: String, error: Throwable? = null, message: String = "") {
        val target = file ?: return
        try {
            if (target.exists() && target.length() > MAX_BYTES) target.delete()
            val trace = error?.let {
                val sw = StringWriter()
                it.printStackTrace(PrintWriter(sw))
                sw.toString().lines().take(12).joinToString("\n")
            }.orEmpty()
            target.appendText("[${Instant.now()}] $tag $message\n$trace\n\n")
        } catch (_: Throwable) {
        }
    }

    fun read(): String = try {
        file?.takeIf { it.exists() }?.readText().orEmpty()
    } catch (_: Throwable) {
        ""
    }

    fun clear() {
        try {
            file?.delete()
        } catch (_: Throwable) {
        }
    }
}
