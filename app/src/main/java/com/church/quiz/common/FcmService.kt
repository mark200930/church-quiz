package com.church.quiz.common

import android.content.Context
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/** استقبال إشعار التسجيل الجديد وهو التطبيق مقفول/في الخلفية. */
class FcmService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        val ctx: Context = applicationContext
        try { Store.init(ctx) } catch (_: Exception) { }
        try { FcmToken.upload(ctx, token) } catch (_: Exception) { }
    }

    override fun onMessageReceived(msg: RemoteMessage) {
        val ctx = applicationContext
        try { Store.init(ctx) } catch (_: Exception) { }
        val data = msg.data
        val title = data["title"] ?: msg.notification?.title ?: "تسجيل جديد"
        val body = data["body"] ?: msg.notification?.body ?: "في تسجيل جديد وصل — افتح شوف بيانات الفريق"
        val route = data["route"].ifBlank { "teams" }
        val id = data["id"].ifBlank { "fcm_" + System.currentTimeMillis() }

        // خزّن محلياً واعرض الإشعار
        NotifStore.add(ctx, title, body, "reg", "regs", id)
        Notifier.show(ctx, id, title, body, route)

        // اسحب التسجيلات فوراً عشان تبقى جاهزة لما الأدمن يفتح
        if (Cloud.enabled && Store.isAdminSession() && Cloud.regKey(ctx).isNotBlank()) {
            Cloud.pullRegistrations(ctx, true) { _, _ -> }
        } else if (Cloud.enabled && Cloud.regKey(ctx).isNotBlank()) {
            // حتى لو مش في جلسة أدمن حالياً، السحب هيحصل عند فتح اللوحة؛
            // نخزن علامة عشان أول فتح يسحب فوراً.
            ctx.getSharedPreferences("mqs_cloud", Context.MODE_PRIVATE)
                .edit().putBoolean("regs_dirty", true).apply()
        }
    }

    private fun String?.ifBlank(fallback: () -> String): String =
        if (this.isNullOrBlank()) fallback() else this
}
