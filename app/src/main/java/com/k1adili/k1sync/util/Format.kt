package com.k1adili.k1sync.util

import java.util.Locale

fun String.toPersianDigits(): String =
    map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")

/** اندازهٔ فایل با ارقام فارسی (همه‌جا یک سبک ارقام). */
fun formatSize(bytes: Long): String {
    val units = listOf("بایت", "کیلوبایت", "مگابایت", "گیگابایت")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024 && index < units.lastIndex) {
        value /= 1024
        index++
    }
    val number = if (index == 0) bytes.toString()
    else String.format(Locale.US, "%.1f", value).replace('.', '٫')
    return "${number.toPersianDigits()} ${units[index]}"
}
