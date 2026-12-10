package com.church.quiz.common

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** ⏰ جدولة فحص الإشعارات في الخلفية كل 15 دقيقة (بدون Firebase). */
object NotifSchedule {
    private const val REQ = 4711
    private const val INTERVAL = 15L * 60L * 1000L

    fun ensure(c: Context) {
        try {
            val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                c, REQ, Intent(c, NotifReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            am.setInexactRepeating(
                AlarmManager.RTC,
                System.currentTimeMillis() + 60_000L,
                INTERVAL,
                pi
            )
        } catch (_: Exception) { }
    }
}

/**
 * بيشتغل:
 *   • كل 15 دقيقة من المنبّه
 *   • بعد إعادة تشغيل الموبايل
 * ويسحب إشعارات الإدارة + تنبيهات الأسئلة/التسجيلات الجديدة للأدمن.
 */
class NotifReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent?) {
        val app = ctx.applicationContext
        try { NotifSchedule.ensure(app) } catch (_: Exception) { }
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        Thread {
            try { Cloud.bgSync(app) } catch (_: Exception) { }
            finally { try { pending.finish() } catch (_: Exception) { } }
        }.start()
    }
}
