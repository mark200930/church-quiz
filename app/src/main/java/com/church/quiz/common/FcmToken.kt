package com.church.quiz.common

import android.content.Context
import com.church.quiz.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging

/** تفعيل FCM وتسجيل توكن الجهاز عند الأدمن (رئيسي أو فرعي بصلاحية التسجيلات). */
object FcmToken {

    val ready: Boolean
        get() = BuildConfig.FCM_PROJECT_ID.isNotBlank() &&
                BuildConfig.FCM_SENDER_ID.isNotBlank() &&
                BuildConfig.FCM_APP_ID.isNotBlank()

    fun init(ctx: Context) {
        if (!ready) return
        try {
            if (FirebaseApp.getApps(ctx).isEmpty()) {
                FirebaseApp.initializeApp(ctx, FirebaseOptions.Builder()
                    .setApplicationId(BuildConfig.FCM_APP_ID)
                    .setApiKey(BuildConfig.FCM_API_KEY)
                    .setProjectId(BuildConfig.FCM_PROJECT_ID)
                    .setGcmSenderId(BuildConfig.FCM_SENDER_ID)
                    .build())
            }
            register(ctx)
        } catch (_: Exception) { }
    }

    /** بيستدعى عند الدخول كأدمن وكمان لما التوكن يتجدد */
    fun register(ctx: Context) {
        if (!ready) return
        if (!Store.isAdminSession() || !Store.can("regs")) return
        try {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                upload(ctx, token)
            }
        } catch (_: Exception) { }
    }

    fun upload(ctx: Context, token: String) {
        if (token.isBlank() || !Store.isAdminSession() || !Store.can("regs")) return
        val name = Session.name.trim().ifBlank {
            Store.admins.firstOrNull { it.name == Session.adminRole }?.name.orEmpty()
        }
        val role = when {
            Store.isRoot() -> "رئيسي"
            Session.adminRole.isNotBlank() -> "فرعي"
            else -> "خادم"
        }
        Cloud.registerFcm(ctx, token, name, role) { _, _ -> }
    }
}
