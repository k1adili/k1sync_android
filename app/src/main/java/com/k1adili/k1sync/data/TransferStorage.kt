package com.k1adili.k1sync.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.k1adili.k1sync.util.Diagnostics
import java.io.File
import java.io.IOException
import java.nio.file.Files

/** پوشهٔ انتقال و عملیات روی آن (معادل پوشهٔ download در نسخهٔ پایتون). */
object TransferStorage {

    data class Item(val name: String, val size: Long)

    private const val TMP_DIR = ".tmp"
    private const val MAX_NAME_BYTES = 200
    private val lock = Any()

    fun downloadDir(context: Context): File {
        val dir = context.getExternalFilesDir("download") ?: File(context.filesDir, "download")
        dir.mkdirs()
        return dir
    }

    fun list(dir: File): List<Item> =
        dir.listFiles().orEmpty()
            .filter { it.isFile && !Files.isSymbolicLink(it.toPath()) }
            .map { Item(it.name, it.length()) }
            .sortedBy { it.name.lowercase() }

    /** فایل را فقط با نام ساده (بدون مسیر) برمی‌گرداند؛ در غیر این صورت null. */
    fun resolve(dir: File, name: String): File? {
        if (name.isEmpty() || name == "." || name == ".." || name.contains('/') || name.contains('\\')) {
            return null
        }
        val file = File(dir, name)
        if (!file.isFile || Files.isSymbolicLink(file.toPath())) return null
        return file
    }

    fun newTempFile(dir: File): File {
        val tmpDir = File(dir, TMP_DIR)
        tmpDir.mkdirs()
        return File.createTempFile("upload_", ".part", tmpDir)
    }

    /** فایل موقت را با نام یکتا به پوشهٔ انتقال منتقل می‌کند. نام نهایی یا null در صورت خطا. */
    fun commit(dir: File, temp: File, originalName: String): File? = synchronized(lock) {
        val destination = availableName(dir, originalName)
        if (temp.renameTo(destination)) destination else null
    }

    fun delete(dir: File, name: String): Boolean = resolve(dir, name)?.delete() == true

    /** کپی فایل انتخاب‌شده توسط کاربر (SAF) به پوشهٔ انتقال. */
    fun importUri(context: Context, uri: Uri): String? {
        val dir = downloadDir(context)
        val name = displayName(context, uri)
        var temp: File? = null
        return try {
            val file = newTempFile(dir)
            temp = file
            val input = context.contentResolver.openInputStream(uri) ?: throw IOException("بدون ورودی")
            input.use { src -> file.outputStream().use { out -> src.copyTo(out) } }
            commit(dir, file, name)?.name
        } catch (e: Throwable) {
            Diagnostics.log("import", e, "uri=$uri")
            null
        } finally {
            temp?.let { if (it.exists()) it.delete() }
        }
    }

    fun exportTo(context: Context, name: String, destination: Uri): Boolean {
        val file = resolve(downloadDir(context), name) ?: return false
        return try {
            val out = context.contentResolver.openOutputStream(destination) ?: return false
            out.use { dst -> file.inputStream().use { it.copyTo(dst) } }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun displayName(context: Context, uri: Uri): String {
        val fromProvider = context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        return fromProvider ?: uri.lastPathSegment ?: "upload"
    }

    // ---- نام‌گذاری امن (پورت _available_name از نسخهٔ پایتون) ----

    private val RESERVED = setOf("CON", "PRN", "AUX", "NUL") +
        (1..9).map { "COM$it" } + (1..9).map { "LPT$it" }

    internal fun safeName(original: String): String {
        var name = original.replace('\\', '/').substringAfterLast('/')
        name = name.filter { !it.isISOControl() && it !in "<>:\"/\\|?*" }.trim(' ', '.')
        if (name.isEmpty() || name == "." || name == "..") name = "upload"
        if (name.substringBefore('.').uppercase() in RESERVED) name = "_$name"
        return clamp(name)
    }

    /** نام فایل در اندروید حداکثر ۲۵۵ بایت است؛ پسوند حفظ می‌شود. */
    private fun clamp(name: String): String {
        if (name.toByteArray().size <= MAX_NAME_BYTES) return name
        val dot = name.lastIndexOf('.')
        val ext = if (dot > 0 && name.length - dot <= 17) name.substring(dot) else ""
        var stem = name.removeSuffix(ext)
        while (stem.isNotEmpty() && (stem + ext).toByteArray().size > MAX_NAME_BYTES) {
            stem = stem.dropLast(1)
        }
        return if (stem.isEmpty()) "upload$ext" else stem + ext
    }

    internal fun availableName(dir: File, original: String): File {
        val safe = safeName(original)
        val dot = safe.lastIndexOf('.')
        val stem = if (dot > 0) safe.substring(0, dot) else safe
        val suffix = if (dot > 0) safe.substring(dot) else ""
        var candidate = File(dir, safe)
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "$stem ($counter)$suffix")
            counter++
        }
        return candidate
    }
}
