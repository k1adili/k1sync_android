package com.k1adili.k1sync

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.k1adili.k1sync.data.Settings
import com.k1adili.k1sync.data.TransferStorage
import com.k1adili.k1sync.server.NetUtils
import com.k1adili.k1sync.server.TransferServer
import com.k1adili.k1sync.util.Diagnostics
import kotlinx.coroutines.flow.update
import java.io.IOException

/** سرویس پیش‌زمینه تا سرور با بسته‌شدن صفحهٔ برنامه خاموش نشود. */
class SyncService : Service() {

    private var server: TransferServer? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        enterForeground()
        startServer()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopServer()
        if (ServerState.status.value is ServerStatus.Running) {
            ServerState.status.value = ServerStatus.Stopped
        }
        super.onDestroy()
    }

    private fun startServer() {
        if (server != null) return
        val ip = NetUtils.localIpv4()
        if (ip == null) {
            ServerState.status.value = ServerStatus.Failed(
                "شبکهٔ محلی پیدا نشد. به Wi‑Fi وصل شوید یا هات‌اسپات را روشن کنید.",
            )
            stopSelf()
            return
        }
        val pin = Settings(this).pin
        val path = TransferServer.generateAccessPath()
        val candidate = TransferServer(
            port = ServerState.PORT,
            downloadDir = TransferStorage.downloadDir(this),
            accessPath = path,
            pin = pin,
            assets = assets,
            onFilesChanged = { ServerState.filesTick.update { it + 1 } },
        )
        try {
            candidate.start(SOCKET_TIMEOUT_MS, false)
        } catch (e: IOException) {
            Diagnostics.log("start", e)
            ServerState.status.value = ServerStatus.Failed(
                "پورت ${ServerState.PORT} در دسترس نیست. برنامه‌ای دیگر از آن استفاده می‌کند؟",
            )
            stopSelf()
            return
        }
        server = candidate
        acquireLocks()
        ServerState.status.value = ServerStatus.Running(
            url = "http://$ip:${ServerState.PORT}/$path",
            pinEnabled = pin.isNotEmpty(),
        )
    }

    private fun stopServer() {
        server?.stop()
        server = null
        releaseLocks()
    }

    @Suppress("DEPRECATION")
    private fun acquireLocks() {
        val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        wifiLock = wifi.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "K1Sync:wifi").apply {
            setReferenceCounted(false)
            acquire()
        }
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "K1Sync:server").apply {
            setReferenceCounted(false)
            acquire(WAKE_LOCK_TIMEOUT_MS)
        }
    }

    private fun releaseLocks() {
        wifiLock?.takeIf { it.isHeld }?.release()
        wakeLock?.takeIf { it.isHeld }?.release()
        wifiLock = null
        wakeLock = null
    }

    private fun enterForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "سرویس انتقال فایل", NotificationManager.IMPORTANCE_LOW),
        )
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, SyncService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("K1 Sync فعال است")
            .setContentText("کامپیوتر می‌تواند از طریق مرورگر فایل ردوبدل کند.")
            .setContentIntent(openApp)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_notification), "توقف", stop).build())
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val ACTION_STOP = "com.k1adili.k1sync.STOP"
        private const val CHANNEL_ID = "k1sync_server"
        private const val NOTIFICATION_ID = 8585
        private const val SOCKET_TIMEOUT_MS = 120_000
        private const val WAKE_LOCK_TIMEOUT_MS = 4 * 60 * 60 * 1000L
    }
}
