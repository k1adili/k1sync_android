package com.k1adili.k1sync

import android.app.Application
import com.k1adili.k1sync.util.Diagnostics

class K1SyncApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Diagnostics.init(this)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            Diagnostics.log("CRASH", error, "thread=${thread.name}")
            previous?.uncaughtException(thread, error)
        }
    }
}
