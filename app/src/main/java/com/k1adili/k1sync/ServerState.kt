package com.k1adili.k1sync

import kotlinx.coroutines.flow.MutableStateFlow

sealed interface ServerStatus {
    data object Stopped : ServerStatus
    data class Running(val url: String, val pinEnabled: Boolean) : ServerStatus
    data class Failed(val message: String) : ServerStatus
}

/** وضعیت مشترک بین سرویس پس‌زمینه و رابط کاربری. */
object ServerState {
    const val PORT = 8585

    val status = MutableStateFlow<ServerStatus>(ServerStatus.Stopped)

    /** با هر تغییر در پوشهٔ انتقال (مثلاً آپلود از کامپیوتر) زیاد می‌شود. */
    val filesTick = MutableStateFlow(0)
}
