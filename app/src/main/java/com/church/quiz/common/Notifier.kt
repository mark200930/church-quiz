package com.church.quiz.common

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
import com.church.quiz.R

/** 🔔 إشعارات النظام — بتظهر في شريط الموبايل حتى لو التطبيق في الخلفية. */
object Notifier {

    const val CHANNEL = "quiz_notifications"

    fun ensureChannel(c: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        try {
            val mgr = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (mgr.getNotificationChannel(CHANNEL) != null) return
            val ch = NotificationChannel(
                CHANNEL,
                "إشعارات المسابقة",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تسجيلات المخدومين، أسئلة الخدام، وتنبيهات الإدارة"
                enableLights(true)
                enableVibration(true)
            }
            mgr.createNotificationChannel(ch)
        } catch (_: Exception) { }
    }

    fun canPost(c: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(c, android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) return false
        }
        return try { NotificationManagerCompat.from(c).areNotificationsEnabled() } catch (_: Exception) { false }
    }

    /** عرض إشعار في شريط النظام — نفس الـ id بيحدّث نفس الإشعار بدل ما يكرره */
    fun show(c: Context, tag: String, title: String, body: String, route: String = "") {
        if (!canPost(c)) return
        ensureChannel(c)
        try {
            val i = Intent(c, NotificationsActivity::class.java).apply {
                putExtra("route", route)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val id = (tag.hashCode() and 0x7FFFFFFF).coerceAtLeast(1)
            val pi = PendingIntent.getActivity(c, id, i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            NotificationManagerCompat.from(c).notify(id, n)
        } catch (_: Exception) { }
    }
}
