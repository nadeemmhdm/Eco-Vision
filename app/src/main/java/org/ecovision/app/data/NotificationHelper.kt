package org.ecovision.app.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.ecovision.app.R

object NotificationHelper {
    const val CHANNEL_ALERTS = "ecovision_app_alerts"
    const val CHANNEL_ACTIVITY = "ecovision_activity_updates"
    private const val CHANNEL_ALERTS_NAME = "EcoVision App Alerts"
    private const val CHANNEL_ACTIVITY_NAME = "Pickups, Wallet & Orders"
    private const val PREFS_NOTIF = "ecovision_notif_seen_prefs"
    private const val KEY_SEEN_IDS = "seen_admin_notif_ids"
    private const val KEY_READ_IDS = "read_admin_notif_ids"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val alertsChannel = NotificationChannel(
                CHANNEL_ALERTS,
                CHANNEL_ALERTS_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Admin announcements, broadcasts, and important account updates"
                enableVibration(true)
            }
            val activityChannel = NotificationChannel(
                CHANNEL_ACTIVITY,
                CHANNEL_ACTIVITY_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Doorstep pickups, Coin rewards, vouchers, and order status"
            }
            manager.createNotificationChannel(alertsChannel)
            manager.createNotificationChannel(activityChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showPushNotification(
        context: Context,
        title: String,
        message: String,
        channelId: String = CHANNEL_ALERTS,
        notificationId: Int = (System.currentTimeMillis() % 100000).toInt()
    ) {
        try {
            ensureChannels(context)
            if (!hasNotificationPermission(context)) {
                return
            }
            val launchIntent = (context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val largeIcon = try {
                BitmapFactory.decodeResource(context.resources, R.drawable.app_logo)
            } catch (_: Exception) {
                null
            }

            val builder = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_eco_notification)
                .setColor(0xFF059669.toInt())
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)

            if (largeIcon != null) {
                builder.setLargeIcon(largeIcon)
            }

            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: Exception) {
        }
    }

    fun getSeenIds(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NOTIF, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_SEEN_IDS, emptySet()) ?: emptySet()
    }

    fun markSeen(context: Context, ids: Collection<String>) {
        if (ids.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS_NOTIF, Context.MODE_PRIVATE)
        val updated = (getSeenIds(context) + ids).toSet()
        prefs.edit().putStringSet(KEY_SEEN_IDS, updated).apply()
    }

    fun getReadIds(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NOTIF, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_READ_IDS, emptySet()) ?: emptySet()
    }

    fun markAllRead(context: Context, ids: Collection<String>) {
        if (ids.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS_NOTIF, Context.MODE_PRIVATE)
        val updated = (getReadIds(context) + ids).toSet()
        prefs.edit().putStringSet(KEY_READ_IDS, updated).apply()
    }
}
