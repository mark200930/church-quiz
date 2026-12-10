package com.church.quiz.common

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 🔔 مركز الإشعارات المحلي.
 *
 * الإشعارات بتتخزن على الجهاز (SharedPreferences) عشان تفضل موجودة حتى لو النت قطع.
 * الأنواع:
 *   reg   → مخدوم سجّل بياناته (للأدمن)
 *   q     → خادم أرسل أسئلة جديدة (للأدمن)
 *   admin → رسالة من الأدمن لكل الخدام أو لخادم معيّن
 *   team  → فريق اتاعتمد (اختياري)
 */
object NotifStore {

    data class N(
        val id: String,
        val title: String,
        val body: String,
        val at: Long,
        val read: Boolean = false,
        val kind: String = "info",
        val route: String = ""
    )

    private const val MAX = 200

    private fun p(c: Context) =
        c.applicationContext.getSharedPreferences("mqs_notifs", Context.MODE_PRIVATE)

    @Synchronized
    fun all(c: Context): MutableList<N> {
        val out = mutableListOf<N>()
        try {
            val arr = JSONArray(p(c).getString("items_v1", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(N(
                    o.optString("id"), o.optString("t"), o.optString("b"),
                    o.optLong("at"), o.optBoolean("r"),
                    o.optString("k", "info"), o.optString("rt", "")
                ))
            }
        } catch (_: Exception) { }
        return out
    }

    @Synchronized
    private fun save(c: Context, list: List<N>) {
        val arr = JSONArray()
        list.take(MAX).forEach { n ->
            arr.put(JSONObject()
                .put("id", n.id).put("t", n.title).put("b", n.body)
                .put("at", n.at).put("r", n.read).put("k", n.kind).put("rt", n.route))
        }
        p(c).edit().putString("items_v1", arr.toString()).apply()
    }

    /** إضافة إشعار — بيرجع true لو جديد فعلًا (مش مكرر) */
    @Synchronized
    fun add(c: Context, n: N): Boolean {
        if (n.title.isBlank() && n.body.isBlank()) return false
        val list = all(c)
        if (list.any { it.id == n.id }) return false
        list.add(0, n)
        save(c, list)
        return true
    }

    @Synchronized
    fun add(c: Context, title: String, body: String, kind: String, route: String = "",
            id: String = ""): Boolean =
        add(c, N(id.ifBlank { "local_" + System.currentTimeMillis() + "_" + (1000..9999).random() },
            title.trim(), body.trim(), System.currentTimeMillis(), false, kind, route))

    @Synchronized
    fun markRead(c: Context, id: String) {
        val list = all(c)
        var changed = false
        list.forEachIndexed { i, n ->
            if (n.id == id && !n.read) { list[i] = n.copy(read = true); changed = true }
        }
        if (changed) save(c, list)
    }

    @Synchronized
    fun markAllRead(c: Context) {
        val list = all(c)
        var changed = false
        list.forEachIndexed { i, n ->
            if (!n.read) { list[i] = n.copy(read = true); changed = true }
        }
        if (changed) save(c, list)
    }

    fun unread(c: Context): Int = all(c).count { !it.read }

    @Synchronized
    fun clear(c: Context) = save(c, emptyList())

    /* ───────────── هوية الجهاز (للإشعارات الموجّهة) ───────────── */

    fun meName(c: Context): String = p(c).getString("me_name", "") ?: ""
    fun isAdmin(c: Context): Boolean = p(c).getBoolean("me_admin", false)

    fun setIdentity(c: Context, name: String, admin: Boolean) {
        p(c).edit().putString("me_name", name.trim()).putBoolean("me_admin", admin).apply()
    }
}
