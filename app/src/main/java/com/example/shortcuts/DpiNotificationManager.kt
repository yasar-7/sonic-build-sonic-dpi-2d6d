package com.example.shortcuts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object DpiNotificationManager {
    const val CHANNEL_CONTROLS = "sonic_dpi_controls"
    const val CHANNEL_OVERLAY = "sonic_dpi_overlay"
    const val NOTIF_ID_CONTROLS = 4101
    const val NOTIF_ID_OVERLAY = 4102

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_CONTROLS,
                context.getString(R.string.notif_channel_dpi_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notif_channel_dpi_desc)
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_OVERLAY,
                context.getString(R.string.notif_channel_overlay_name),
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = context.getString(R.string.notif_channel_overlay_desc)
                setShowBadge(false)
            }
        )
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showControlNotification(context: Context, currentDpi: Int, gamingActive: Boolean) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val openIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val gamingIntent = actionPendingIntent(context, 1, ShortcutHelper.ACTION_GAMING)
        val normalIntent = actionPendingIntent(context, 2, ShortcutHelper.ACTION_NORMAL)
        val resetIntent = actionPendingIntent(context, 3, ShortcutHelper.ACTION_EMERGENCY)

        val stateLabel = if (gamingActive) "Gaming Mode Active" else "Normal Mode"
        val notification = NotificationCompat.Builder(context, CHANNEL_CONTROLS)
            .setSmallIcon(if (gamingActive) R.drawable.ic_qs_gaming else R.drawable.ic_qs_normal)
            .setContentTitle("Sonic DPI • $currentDpi DPI")
            .setContentText(stateLabel)
            .setContentIntent(openIntent)
            .setOngoing(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Gaming ON", gamingIntent)
            .addAction(0, "Normal DPI", normalIntent)
            .addAction(0, "Reset", resetIntent)
            .build()

        runCatching { NotificationManagerCompat.from(context).notify(NOTIF_ID_CONTROLS, notification) }
    }

    fun dismissControls(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID_CONTROLS)
    }

    private fun actionPendingIntent(context: Context, reqCode: Int, action: String): PendingIntent {
        val intent = Intent(context, DpiActionReceiver::class.java).apply { this.action = action }
        return PendingIntent.getBroadcast(
            context, reqCode, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
