package com.k1adili.k1sync.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.k1adili.k1sync.ServerState
import com.k1adili.k1sync.data.Settings
import com.k1adili.k1sync.data.TransferStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val settings = Settings(app)

    private val _files = MutableStateFlow<List<TransferStorage.Item>>(emptyList())
    val files: StateFlow<List<TransferStorage.Item>> = _files

    private val _pin = MutableStateFlow(settings.pin)
    val pin: StateFlow<String> = _pin

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages

    init {
        viewModelScope.launch {
            // مقدار اولیه هم یک بار می‌آید؛ بعد از هر آپلود از کامپیوتر دوباره.
            ServerState.filesTick.collect { refresh() }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) {
                TransferStorage.list(TransferStorage.downloadDir(getApplication()))
            }
            _files.value = list
        }
    }

    fun setPin(value: String) {
        settings.pin = value
        _pin.value = value.trim()
    }

    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                uris.count { TransferStorage.importUri(getApplication(), it) != null }
            }
            refresh()
            _messages.tryEmit(
                if (saved == uris.size) "فایل‌ها اضافه شد." else "افزودن ${uris.size - saved} فایل ناموفق بود.",
            )
        }
    }

    fun delete(name: String) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                TransferStorage.delete(TransferStorage.downloadDir(getApplication()), name)
            }
            refresh()
            if (!ok) _messages.tryEmit("حذف فایل ناموفق بود.")
        }
    }

    fun exportTo(name: String, destination: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                TransferStorage.exportTo(getApplication(), name, destination)
            }
            _messages.tryEmit(if (ok) "ذخیره شد." else "ذخیرهٔ فایل ناموفق بود.")
        }
    }
}
