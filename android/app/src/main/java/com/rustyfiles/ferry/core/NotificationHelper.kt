package com.rustyfiles.ferry.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.rustyfiles.ferry.MainActivity
import com.rustyfiles.ferry.R
import com.rustyfiles.ferry.service.FerryService

object NotificationHelper {
    const val CHANNEL_SERVICE = "ferry_service"
    const val CHANNEL_EVENTS = "ferry_events"

    const val SERVICE_NOTIFICATION_ID = 1001
    private const val OFFER_NOTIFICATION_BASE = 2000
    private const val PAIR_NOTIFICATION_ID = 3001
    private const val DONE_NOTIFICATION_BASE = 4000

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val serviceChannel = NotificationChannel(
            CHANNEL_SERVICE,
            "后台接收服务",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "保持 Ferry 在后台可发现并接收局域网文件"
            setShowBadge(false)
        }

        val eventChannel = NotificationChannel(
            CHANNEL_EVENTS,
            "文件与配对提醒",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "收到文件、配对请求与传输完成提醒"
            enableVibration(true)
        }

        manager.createNotificationChannel(serviceChannel)
        manager.createNotificationChannel(eventChannel)
    }

    fun buildServiceNotification(context: Context, subtitle: String): Notification {
        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            context,
            1,
            Intent(context, FerryService::class.java).apply {
                action = FerryService.ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_stat_ferry)
            .setContentTitle("Ferry 正在运行")
            .setContentText(subtitle)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, "停止", stopIntent)
            .build()
    }

    fun notifyIncomingOffer(
        context: Context,
        offerId: Long,
        fromName: String,
        summary: String,
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openIntent = PendingIntent.getActivity(
            context,
            10 + offerId.toInt(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val acceptIntent = PendingIntent.getService(
            context,
            20 + offerId.toInt(),
            Intent(context, FerryService::class.java).apply {
                action = FerryService.ACTION_ACCEPT_OFFER
                putExtra(FerryService.EXTRA_OFFER_ID, offerId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val rejectIntent = PendingIntent.getService(
            context,
            30 + offerId.toInt(),
            Intent(context, FerryService::class.java).apply {
                action = FerryService.ACTION_REJECT_OFFER
                putExtra(FerryService.EXTRA_OFFER_ID, offerId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_EVENTS)
            .setSmallIcon(R.drawable.ic_stat_ferry)
            .setContentTitle("来自 $fromName 的文件")
            .setContentText(summary)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, "拒绝", rejectIntent)
            .addAction(0, "接收", acceptIntent)
            .build()

        manager.notify(OFFER_NOTIFICATION_BASE + (offerId % 1000).toInt(), notification)
    }

    fun cancelOfferNotification(context: Context, offerId: Long) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(OFFER_NOTIFICATION_BASE + (offerId % 1000).toInt())
    }

    fun notifyPairingCode(context: Context, peerName: String, code: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openIntent = PendingIntent.getActivity(
            context,
            40,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_EVENTS)
            .setSmallIcon(R.drawable.ic_stat_ferry)
            .setContentTitle("配对请求：$peerName")
            .setContentText("请核对 6 位配对码：${FormatUtils.formatPairingCode(code)}")
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify(PAIR_NOTIFICATION_ID, notification)
    }

    fun cancelPairingNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(PAIR_NOTIFICATION_ID)
    }

    fun notifyReceivedComplete(
        context: Context,
        transferId: Long,
        title: String,
        subtitle: String,
        openUri: Uri?,
        mimeType: String?,
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val intent = if (openUri != null) {
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(openUri, mimeType ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        }
        val pi = PendingIntent.getActivity(
            context,
            50 + (transferId % 1000).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_EVENTS)
            .setSmallIcon(R.drawable.ic_stat_ferry)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        manager.notify(DONE_NOTIFICATION_BASE + (transferId % 1000).toInt(), notification)
    }
}
