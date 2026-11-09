package com.tapovya.app.core.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tapovya.app.R

/** Local-only reminders (skin/hair journal, workout nudge). No analytics, no servers. */
object Notifications {
    const val CHANNEL_REMINDERS = "tapovya_reminders"
    const val ID_SKINHAIR = 1001
    const val ID_WORKOUT = 1002

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_REMINDERS,
                "Journal & training reminders",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Gentle local reminders for your skin & hair journal and workouts. No marketing, ever."
            },
        )
    }

    fun canPost(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED || android.os.Build.VERSION.SDK_INT < 33

    fun post(context: Context, id: Int, title: String, text: String) {
        if (!canPost(context)) return
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Notification permission can be revoked after canPost() returns.
        }
    }
}
