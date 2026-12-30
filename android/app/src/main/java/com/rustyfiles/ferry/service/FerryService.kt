package com.rustyfiles.ferry.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.rustyfiles.ferry.core.FerryRepository
import com.rustyfiles.ferry.core.NotificationHelper
import uniffi.rf_android.FerryLink

class FerryService : Service() {
    private var multicastLock: WifiManager.MulticastLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopFerryAndSelf()
                return START_NOT_STICKY
            }
            ACTION_RESTART -> {
                ensureForeground()
                acquireMulticastLock()
                FerryRepository.restart(this)
                reportWifiLink()
                return START_NOT_STICKY
            }
            ACTION_ACCEPT_OFFER -> {
                val id = intent.getLongExtra(EXTRA_OFFER_ID, -1L)
                if (id > 0L) FerryRepository.decideOffer(id, true)
                return START_NOT_STICKY
            }
            ACTION_REJECT_OFFER -> {
                val id = intent.getLongExtra(EXTRA_OFFER_ID, -1L)
                if (id > 0L) FerryRepository.decideOffer(id, false)
                return START_NOT_STICKY
            }
            else -> {
                ensureForeground()
                acquireMulticastLock()
                FerryRepository.start(this)
                reportWifiLink()
                return START_NOT_STICKY
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // User explicitly wants Ferry to stop completely once swiped away / killed.
        stopFerryAndSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        releaseMulticastLock()
        FerryRepository.stop()
        super.onDestroy()
    }

    private fun ensureForeground() {
        val notification = NotificationHelper.buildServiceNotification(
            context = this,
            subtitle = "在同一 Wi-Fi 下可随时与电脑互传文件",
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NotificationHelper.SERVICE_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NotificationHelper.SERVICE_NOTIFICATION_ID, notification)
        }
    }

    private fun acquireMulticastLock() {
        if (multicastLock?.isHeld == true) return
        runCatching {
            val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            multicastLock = wifi.createMulticastLock("ferry-mdns").apply {
                setReferenceCounted(false)
                acquire()
            }
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
        multicastLock = null
    }

    @Suppress("DEPRECATION")
    private fun reportWifiLink() {
        runCatching {
            val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val info = wifi.connectionInfo
            val speed = info?.linkSpeed ?: 0
            if (speed > 0) {
                FerryRepository.setLink(FerryLink.WIFI, speed)
            }
        }
    }

    private fun stopFerryAndSelf() {
        releaseMulticastLock()
        FerryRepository.stop()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        const val ACTION_START = "com.rustyfiles.ferry.START"
        const val ACTION_RESTART = "com.rustyfiles.ferry.RESTART"
        const val ACTION_STOP = "com.rustyfiles.ferry.STOP"
        const val ACTION_ACCEPT_OFFER = "com.rustyfiles.ferry.ACCEPT_OFFER"
        const val ACTION_REJECT_OFFER = "com.rustyfiles.ferry.REJECT_OFFER"
        const val EXTRA_OFFER_ID = "extra_offer_id"

        fun start(context: Context) {
            val intent = Intent(context, FerryService::class.java).apply { action = ACTION_START }
            ContextCompat.startForegroundService(context, intent)
        }

        fun restart(context: Context) {
            val intent = Intent(context, FerryService::class.java).apply { action = ACTION_RESTART }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FerryService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }
    }
}
