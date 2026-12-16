package com.church.quiz.common

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.os.Bundle
import com.church.quiz.BuildConfig

/**
 * ☁️ مزامنة تلقائية عبر الإنترنت (Supabase) — بتحل مشكلة «الخدام مش بيشوفوا التعديلات والأدمن مش بيشوف الأسئلة».
 *   • الأدمن  → بينشر «ملف المسابقة» (مراحل / ماتشات / فقرات / قايمة الخدام)  → الخدام بياخدوه تلقائياً لما يفتحوا التطبيق
 *   • الخادم → بيبعت أسئلته تلقائياً → الأدمن بيسحبها تلقائياً لما يفتح التطبيق
 * لازم تملا URL و KEY تحت (مرة واحدة قبل بناء الـ APK) وتشغّل أمر SQL الموجود في ملف دليل المزامنة.
 * لو سيبتهم فاضيين: التطبيق بيشتغل زي الأول بملفات .mqs على واتساب.
 */
object Cloud {
    const val URL_BASE = "https://whatkhhednoyndjwzlil.supabase.co"
    const val KEY = "sb_publishable_a2qVjwDMUQGQoaSpjAa4RQ_AyrN9UA7"   // المفتاح العام (publishable)

    val enabled: Boolean get() = URL_BASE.isNotBlank() && KEY.isNotBlank()

    private val ui = Handler(Looper.getMainLooper())
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("mqs_cloud", Context.MODE_PRIVATE)

    private fun open(path: String, method: String): HttpURLConnection {
        val u = URL(URL_BASE.trimEnd('/') + "/rest/v1/mqs_sync" + path)
        val cn = u.openConnection() as HttpURLConnection
        cn.requestMethod = method
        cn.connectTimeout = 12000; cn.readTimeout = 20000
        cn.setRequestProperty("apikey", KEY)
        /* المفاتيح الجديدة sb_publishable مش JWT — بتتبعت في apikey بس. المفاتيح القديمة eyJ بتتبعت كمان في Authorization */
        if (KEY.startsWith("eyJ")) cn.setRequestProperty("Authorization", "Bearer " + KEY)
        return cn
    }


    /** المفتاح جوه التطبيق من وقت البناء — المستخدم مش مطالب يكتبه أو يشوفه خالص */
    fun regKey(c: Context): String =
        (sp(c).getString("reg_key", "") ?: "").ifBlank { BuildConfig.REG_KEY }
    fun setRegKey(c: Context, k: String) { sp(c).edit().putString("reg_key", k.trim()).apply() }
    /** رابط صفحة التسجيل العامة — يشتغل من أي إنترنت (واي فاي/داتا) */
    const val DEFAULT_REG_URL = "https://mark200930.github.io/church-quiz-registration/register.html"
    fun regUrl(c: Context): String = (sp(c).getString("reg_url", "") ?: "").ifBlank { DEFAULT_REG_URL }
    fun setRegUrl(c: Context, u: String) { sp(c).edit().putString("reg_url", u.trim()).apply() }

    private fun rpc(name: String, body: String, cb: (JSONArray?, String) -> Unit) {
        Thread {
            var arr: JSONArray? = null; var msg = ""
            try {
                val cn = URL(URL_BASE.trimEnd('/') + "/rest/v1/rpc/" + name).openConnection() as HttpURLConnection
                cn.requestMethod = "POST"
                cn.connectTimeout = 12000; cn.readTimeout = 20000
                cn.setRequestProperty("apikey", KEY)
                if (KEY.startsWith("eyJ")) cn.setRequestProperty("Authorization", "Bearer " + KEY)
                cn.setRequestProperty("Content-Type", "application/json")
                cn.doOutput = true
                cn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = cn.responseCode
                val txt = readAll(cn)
                if (code in 200..299) arr = try { JSONArray(txt) } catch (_: Exception) { JSONArray() }
                else msg = when (code) {
                    400, 401, 403 -> "مفتاح الاستلام غلط"
                    404 -> "شغّل ملف SQL بتاع التسجيل في Supabase الأول"
                    else -> "خطأ " + code
                }
                cn.disconnect()
            } catch (e: Exception) { msg = "مفيش اتصال بالإنترنت" }
            ui.post { cb(arr, msg) }
        }.start()
    }

    /** رفع صف/تحديث عبر RPC آمن (بيحتاج admin_key من Supabase) */
    fun pushSecure(ctx: Context, id: String, kind: String, payload: String, cb: (Boolean, String) -> Unit) {
        val key = regKey(ctx)
        if (key.isBlank()) { cb(false, "إعدادات المزامنة غير مكتملة — راجع المطوّر"); return }
        val body = JSONObject().put("p_key", key).put("p_id", id).put("p_kind", kind)
            .put("p_payload", payload).put("p_updated", System.currentTimeMillis()).toString()
        rpc("mqs_put", body) { arr, err -> cb(arr != null, err) }
    }

    /** تسجيل جهاز الأدمن لاستقبال إشعار فوري (FCM) عند وصول تسجيل جديد */
    fun registerFcm(ctx: Context, token: String, name: String, role: String, cb: (Boolean, String) -> Unit) {
        val key = regKey(ctx)
        if (key.isBlank() || token.isBlank()) { cb(false, ""); return }
        Thread {
            var ok = false; var msg = ""
            try {
                val body = JSONObject()
                    .put("p_key", key)
                    .put("p_token", token)
                    .put("p_name", name)
                    .put("p_role", role)
                    .put("p_updated", System.currentTimeMillis())
                    .toString()
                val cn = URL(URL_BASE.trimEnd('/') + "/rest/v1/rpc/mqs_fcm_token").openConnection() as HttpURLConnection
                cn.requestMethod = "POST"
                cn.connectTimeout = 12000; cn.readTimeout = 20000
                cn.setRequestProperty("apikey", KEY)
                if (KEY.startsWith("eyJ")) cn.setRequestProperty("Authorization", "Bearer " + KEY)
                cn.setRequestProperty("Content-Type", "application/json")
                cn.doOutput = true
                cn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                ok = cn.responseCode in 200..299
                if (!ok) msg = readAll(cn)
                cn.disconnect()
            } catch (_: Exception) { msg = "" }
            ui.post { cb(ok, msg) }
        }.start()
    }

    /** سحب تسجيلات الفرق الجديدة من Supabase — cb(عدد الجديد، رسالة خطأ) */
    fun pullRegistrations(ctx: Context, force: Boolean, cb: (Int, String) -> Unit) {
        val key = regKey(ctx)
        if (key.isBlank()) { cb(0, "إعدادات الاستلام غير مكتملة — راجع المطوّر"); return }
        Thread {
            var added = 0; var err = ""
            try {
                /* بنجيب كل التسجيلات كل مرة — p_since ممكن يخلي تسجيل ما ينزلش لو اتسجل
                   بعد آخر سحب أو اتقرأ قبل ما يتحفظ. التكرار بيتم تجاهله جوه RegistrationStore.add */
                val body = JSONObject().put("p_key", key).put("p_since", 0L).toString()
                // synchronous rpc-like call
                val cn = URL(URL_BASE.trimEnd('/') + "/rest/v1/rpc/mqs_list_regs").openConnection() as HttpURLConnection
                cn.requestMethod = "POST"
                cn.connectTimeout = 12000; cn.readTimeout = 20000
                cn.setRequestProperty("apikey", KEY)
                if (KEY.startsWith("eyJ")) cn.setRequestProperty("Authorization", "Bearer " + KEY)
                cn.setRequestProperty("Content-Type", "application/json")
                cn.doOutput = true
                cn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = cn.responseCode
                val txt = readAll(cn)
                if (code in 200..299) {
                    val arr = try { JSONArray(txt) } catch (_: Exception) { JSONArray() }
                    var maxTs = 0L
                    val known = RegistrationStore.all(ctx).map { it.id }.toMutableSet()
                    val fresh = mutableListOf<RegistrationStore.Reg>()
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val ts = o.optLong("created_at", 0L)
                        val r = RegistrationStore.add(ctx,
                            o.optString("name"), o.optString("phone"), o.optString("relation"),
                            o.optString("age_stage"), o.optString("team"), o.optString("leader"),
                            "online", o.optString("photo", ""))
                        if (r != null && known.add(r.id)) { added++; fresh.add(r) }
                        if (ts > maxTs) maxTs = ts
                    }
                    if (maxTs > 0L) sp(ctx).edit().putLong("regs_since", maxTs)
                        .putLong("alert_regs_since", maxTs).apply()
                    if (fresh.isNotEmpty()) notifyNewRegs(ctx, fresh)
                } else {
                    err = when (code) {
                        400, 401, 403 -> "في مشكلة في إعدادات الاستلام — راجع المطوّر"
                        404 -> "شغّل ملف SQL بتاع التسجيل في Supabase الأول"
                        else -> "خطأ " + code
                    }
                }
                cn.disconnect()
            } catch (e: Exception) { err = "مفيش اتصال بالإنترنت" }
            val nAdded = added; val eMsg = err
            ui.post { cb(nAdded, eMsg) }
        }.start()
    }
    private fun readAll(cn: HttpURLConnection): String {
        val s = if (cn.responseCode in 200..299) cn.inputStream else cn.errorStream
        return s?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
    }

    /* ═════════════════ 🔔 الإشعارات ═════════════════ */

    /** تنبيه الأدمن بتسجيلات المخدومين الجديدة — إشعار واحد لكل فريق وببيانات المخدومين جوه الإشعار */
    fun notifyNewRegs(ctx: Context, fresh: List<RegistrationStore.Reg>) {
        if (fresh.isEmpty()) return
        /* فريق بنفس الاسم في مرحلتين مختلفين = كارتين منفصلين */
        val groups = fresh.groupBy {
            it.teamName.trim().ifBlank { it.name.trim() } + "\u0001" + it.ageStage.trim()
        }
        groups.forEach { (key, list) ->
            val parts = key.split("\u0001", limit = 2)
            val team = parts.getOrNull(0).orEmpty().ifBlank { "فريق جديد" }
            val stage = parts.getOrNull(1).orEmpty()
            val first = list.first()
            val id = "reg_" + first.id + "_" + first.createdAt
            val title = "تسجيل جديد: $team"
            val body = buildString {
                append("الفريق: ").append(team)
                if (stage.isNotBlank()) append(" • المرحلة: ").append(stage)
                val leader = list.firstNotNullOfOrNull {
                    it.leaderName.trim().takeIf { n -> n.isNotBlank() }
                }
                if (!leader.isNullOrBlank()) append("\nليدر الفريق: ").append(leader)
                list.take(4).forEach { r ->
                    append("\n")
                    append(r.name.trim().ifBlank { "مخدوم" })
                    if (r.phone.isNotBlank()) append(" — ").append(r.phone.trim())
                }
                if (list.size > 4) append("\n+ ").append(list.size - 4).append(" مخدومين كمان")
            }
            if (NotifStore.add(ctx, title, body, "reg", "regs", id))
                Notifier.show(ctx, id, title, body, "regs")
        }
    }

    /** تنبيه الأدمن بأسئلة وصلت من خادم */
    private fun notifyFreshQuestions(ctx: Context, from: String, count: Int, at: Long) {
        if (from.isBlank() || count <= 0) return
        val id = "qn_" + from.trim() + "_" + at
        val title = "أسئلة جديدة من " + from.trim()
        val body = "$count سؤال وصلوا من الخادم — راجعهم من تبويب الخدام"
        if (NotifStore.add(ctx, title, body, "q", "home", id))
            Notifier.show(ctx, id, title, body, "home")
    }

    /** إرسال إشعار من الأدمن لكل الخدام أو لخادم واحد */
    fun sendAdminNotif(ctx: Context, title: String, body: String, to: String,
                       cb: (Boolean, String) -> Unit) {
        if (!enabled) { cb(false, "المزامنة السحابية مش متفعّلة"); return }
        if (title.isBlank() || body.isBlank()) { cb(false, "اكتب العنوان والرسالة"); return }
        val id = "notif_" + System.currentTimeMillis() + "_" + (1000..9999).random()
        val payload = JSONObject()
            .put("t", title.trim()).put("b", body.trim())
            .put("to", to.trim()).put("at", System.currentTimeMillis())
            .put("by", Session.name.trim().ifBlank { "الأدمن" })
            .toString()
        pushSecure(ctx, id, "notif", payload) { ok, m ->
            if (ok) {
                /* الأدمن يشوف إشعاره هو كمان في المركز */
                NotifStore.add(ctx, title.trim(), body.trim(), "admin", "home", id)
            }
            cb(ok, m)
        }
    }

    /** سحب رسائل الأدمن — بتوصل للخدام حسب الاسم أو للكل */
    fun pullAdminNotifs(ctx: Context, cb: ((Int) -> Unit)? = null) {
        if (!enabled) { cb?.invoke(0); return }
        query("kind=eq.notif&order=updated_at.desc&limit=80") { arr, _ ->
            if (arr == null) { cb?.invoke(0); return@query }
            val me = Session.name.trim().ifBlank { NotifStore.meName(ctx) }
            var n = 0
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                val id = row.optString("id"); if (id.isBlank()) continue
                val at = row.optLong("updated_at", 0L)
                val key = "nseen_" + id + "_" + at
                if (sp(ctx).getBoolean(key, false)) continue
                val o = try { JSONObject(row.optString("payload")) } catch (_: Exception) { continue }
                val to = o.optString("to", "").trim()
                if (to.isNotBlank() && !to.equals(me, ignoreCase = true)) continue
                if (me.isBlank() && to.isNotBlank()) continue
                sp(ctx).edit().putBoolean(key, true).apply()
                val title = o.optString("t").ifBlank { "رسالة من الأدمن" }
                val body = o.optString("b")
                if (NotifStore.add(ctx, title, body, "admin", "home", id)) {
                    n++
                    Notifier.show(ctx, id, title, body, "home")
                }
            }
            cb?.invoke(n)
        }
    }

    /** مزامنة خفيفة في الخلفية (منبّه كل ١٥ دقيقة / بعد إعادة تشغيل الموبايل) */
    fun bgSync(ctx: Context) {
        if (!enabled) return
        pullAdminNotifs(ctx)
        val admin = NotifStore.isAdmin(ctx)
        if (admin && regKey(ctx).isNotBlank()) {
            pullRegistrations(ctx, false) { _, _ -> }
            pullQuestions(ctx, false) { _, _ -> }
        }
    }

    /** رفع صف (upsert) — cb(true,"") أو cb(false,سبب) على الـ UI thread */
    fun push(id: String, kind: String, payload: String, cb: (Boolean, String) -> Unit) {
        Thread {
            var ok = false; var msg = ""
            try {
                val cn = open("?on_conflict=id", "POST")
                cn.doOutput = true
                cn.setRequestProperty("Content-Type", "application/json")
                cn.setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal")
                val body = JSONObject().put("id", id).put("kind", kind).put("payload", payload)
                    .put("updated_at", System.currentTimeMillis()).toString()
                cn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                ok = cn.responseCode in 200..299
                if (!ok) msg = "خطأ " + cn.responseCode + " " + readAll(cn).take(120)
                cn.disconnect()
            } catch (e: Exception) { msg = "مفيش اتصال بالإنترنت" }
            ui.post { cb(ok, msg) }
        }.start()
    }

    /** قراءة صفوف — الشرط مثال: "id=eq.config" أو "kind=eq.questions" */
    private fun query(filter: String, cb: (JSONArray?, String) -> Unit) {
        Thread {
            var arr: JSONArray? = null; var msg = ""
            try {
                val cn = open("?" + filter + "&select=id,payload,updated_at", "GET")
                val txt = readAll(cn)
                if (cn.responseCode in 200..299) arr = JSONArray(txt) else msg = "خطأ " + cn.responseCode
                cn.disconnect()
            } catch (e: Exception) { msg = "مفيش اتصال بالإنترنت" }
            ui.post { cb(arr, msg) }
        }.start()
    }

    /* ───────────── الأدمن: نشر ملف المسابقة ───────────── */
    fun publishConfig(ctx: Context, force: Boolean, cb: (Boolean, String) -> Unit) {
        if (!enabled) { cb(false, "المزامنة السحابية مش متفعّلة"); return }
        /* 🛡 الإعدادات (مراحل/فرق/خدام/ماتشات) ينشرها الأدمن الرئيسي فقط.
           الأدمن الفرعي له مسار منفصل للمراجعات في publishReviews. */
        if (!Store.isRoot()) { cb(false, "نشر الإعدادات للأدمن الرئيسي فقط"); return }
        val json = SyncPackage.configJson(ctx)
        val h = json.hashCode()
        if (!force && sp(ctx).getInt("cfg_pub_hash", 0) == h) { cb(true, "لا تغييرات جديدة"); return }
        pushSecure(ctx, "config", "config", json) { ok, m ->
            if (ok) {
                sp(ctx).edit().putInt("cfg_pub_hash", h).apply()
                cb(true, m)
            } else {
                /* لو مفتاح الأدمن لسه متحددش أو SQL لسه متشغّلش — نرجع للطريقة القديمة */
                push("config", "config", json) { ok2, m2 ->
                    if (ok2) sp(ctx).edit().putInt("cfg_pub_hash", h).apply()
                    cb(ok2, if (ok2) m2 else m2.ifBlank { m })
                }
            }
        }
    }

    /* ───────────── الخادم: سحب ملف المسابقة (لو فيه جديد) ───────────── */
    fun pullConfig(ctx: Context, cb: (changed: Boolean, msg: String) -> Unit) {
        /* الأدمن الرئيسي هو مصدر الإعدادات، فمش محتاج يسحب نسخته.
           الأدمن الفرعي والخادم بيسحبوا عادي. */
        if (!enabled || Store.isRoot()) { cb(false, ""); return }
        query("id=eq.config") { arr, err ->
            if (arr == null || arr.length() == 0) { cb(false, err); return@query }
            val row = arr.optJSONObject(0)
            val at = row?.optLong("updated_at", 0L) ?: 0L
            if (at != 0L && at == sp(ctx).getLong("cfg_at", -1L)) { cb(false, ""); return@query }
            val r = SyncPackage.applyConfig(ctx, row?.optString("payload") ?: "")
            if (r.ok) sp(ctx).edit().putLong("cfg_at", at).apply()
            cb(r.ok, r.message)
        }
    }

    /* ───────────── الخادم: إرسال أسئلته ───────────── */
    fun pushQuestions(ctx: Context, servant: String, force: Boolean, cb: (Boolean, String) -> Unit) {
        if (!enabled) { cb(false, "المزامنة السحابية مش متفعّلة"); return }
        val r = SyncPackage.questionsJson(ctx, servant)
        if (r == null) { cb(false, "لا توجد أسئلة لإرسالها بعد"); return }
        val h = r.first.hashCode()
        val key = "q_hash_" + servant.trim()
        if (!force && sp(ctx).getInt(key, 0) == h) { cb(true, "مرسلة قبل كده"); return }
        push("q_" + servant.trim(), "questions", r.first) { ok, m ->
            if (ok) sp(ctx).edit().putInt(key, h).apply()
            cb(ok, if (ok) r.second.toString() + " سؤال اتبعت للأدمن" else m)
        }
    }

    /* ───────────── الأدمن: سحب أسئلة كل الخدام ───────────── */
    fun pullQuestions(ctx: Context, force: Boolean, cb: (Int, String) -> Unit) {
        if (!enabled) { cb(0, ""); return }
        query("kind=eq.questions") { arr, err ->
            if (arr == null) { cb(0, err); return@query }
            var n = 0
            val e = sp(ctx).edit()
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                val id = row.optString("id"); val at = row.optLong("updated_at", 0L)
                val k = "qat_" + id
                if (!force && at != 0L && at == sp(ctx).getLong(k, -1L)) continue
                val r = SyncPackage.applyQuestions(ctx, row.optString("payload"))
                if (r.ok) {
                    n++; e.putLong(k, at)
                    val from = try {
                        JSONObject(row.optString("payload")).optString("from", "")
                    } catch (_: Exception) { "" }
                    val count = try {
                        val es = JSONObject(row.optString("payload")).optJSONArray("entries")
                        var c = 0
                        if (es != null) for (j in 0 until es.length())
                            c += es.optJSONObject(j)?.optJSONArray("questions")?.length() ?: 0
                        c
                    } catch (_: Exception) { 0 }
                    notifyFreshQuestions(ctx, from.ifBlank { id.removePrefix("q_") }, count, at)
                }
            }
            e.apply()
            cb(n, "")
        }
    }

    /** للخادم: بيسحب أي تحديث للمسابقة ويبعت أسئلته تلقائياً — بيتنادى من onResume */
    fun autoServant(a: Activity, recreateOnChange: Boolean) {
        if (!enabled) return
        if (!checkedUpdate) { checkedUpdate = true; checkUpdate(a) }
        pullPeers(a) { n -> if (n > 0 && recreateOnChange && !a.isFinishing) a.recreate() }
        pullReviews(a) { n -> if (n > 0 && recreateOnChange && !a.isFinishing) a.recreate() }
        pullConfig(a) { changed, msg ->
            if (changed && !a.isFinishing) {
                a.toast("اتحدّثت المسابقة من الأدمن")
                if (recreateOnChange) a.recreate()
            }
        }
        if (Session.name.isNotBlank() && !Store.isRoot())
            pushQuestions(a, Session.name, false) { _, _ -> }
    }

    private var lastAdminPull = 0L

    /** للأدمن: بيسحب أسئلة الخدام الجديدة (مرة كل 20 ثانية على الأكتر) */
    fun autoAdmin(a: Activity, force: Boolean, onNew: (Int) -> Unit) {
        if (!enabled) return
        val now = System.currentTimeMillis()
        if (!force && now - lastAdminPull < 20000L) return
        lastAdminPull = now
        pullQuestions(a, force) { n, _ -> if (n > 0 && !a.isFinishing) onNew(n) }
    }

    /**
     * 🔄 تحديث الكود نفسه (شكل/ميزات جديدة): ده محتاج APK جديد، فالتطبيق بيسأل السحابة لو فيه نسخة أحدث
     * ويظهر للخادم رسالة بزرار تنزيل. تضيف الصف يدوياً من Supabase (الدليل في README_cloud_sync.md).
     */
    fun checkUpdate(a: Activity) {
        if (!enabled) return
        query("id=eq.app_update") { arr, _ ->
            val row = arr?.optJSONObject(0) ?: return@query
            try {
                val o = JSONObject(row.optString("payload"))
                val code = o.optInt("code", 0)
                val url = o.optString("url", "")
                val note = o.optString("note", "")
                @Suppress("DEPRECATION")
                val cur = a.packageManager.getPackageInfo(a.packageName, 0).versionCode
                if (code > cur && url.isNotBlank() && !a.isFinishing) {
                    android.app.AlertDialog.Builder(a)
                        .setTitle("فيه تحديث جديد للبرنامج")
                        .setMessage(if (note.isBlank()) "نزّل النسخة الجديدة عشان توصلك آخر المزايا." else note)
                        .setPositiveButton("تحديث الآن") { _, _ -> downloadAndInstall(a, url) }
                        .setNegativeButton("بعدين", null)
                        .show()
                }
            } catch (_: Exception) { }
        }
    }

    /* ═════════════════ المزامنة التلقائية الكاملة ═════════════════ */
    private var app: Application? = null
    private var cur: Activity? = null
    private var syncPending = false
    private var tickOn = false
    private var checkedUpdate = false
    /** آخر رسالة خطأ في سحب التسجيلات — عشان ما نكررهاش كل 30 ثانية */
    private var regErrShown = ""

    /** بتتنادى مرة من App.onCreate */
    fun init(a: Application) {
        app = a
        try {
            Notifier.ensureChannel(a)
            NotifSchedule.ensure(a)
        } catch (_: Exception) { }
        if (!enabled) return
        /* 1) أي حفظ (سؤال جديد / تعديل أدمن) → مزامنة بعد 3 ثواني */
        Store.onSaved = { scheduleSync() }
        /* 2) أول ما النت يرجع → اتبعت اللي كان متعلّق */
        try {
            val cm = a.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { ui.post { scheduleSync(); tick(true) } }
            })
        } catch (_: Exception) { }
        /* 3) متابعة الشاشة الحالية + سحب دوري كل 15 ثانية طول ما التطبيق مفتوح */
        a.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityResumed(act: Activity) { cur = act; startTick() }
            override fun onActivityPaused(act: Activity) { if (cur === act) cur = null }
            override fun onActivityCreated(act: Activity, b: Bundle?) { }
            override fun onActivityStarted(act: Activity) { }
            override fun onActivityStopped(act: Activity) { }
            override fun onActivitySaveInstanceState(act: Activity, b: Bundle) { }
            override fun onActivityDestroyed(act: Activity) { }
        })
    }

    private fun startTick() {
        if (tickOn) return
        tickOn = true
        ui.postDelayed(object : Runnable {
            override fun run() {
                tick(false)
                if (cur != null) ui.postDelayed(this, 15000L) else tickOn = false
            }
        }, 30000L)
    }

    /** بعد أي حفظ: استنى 3 ثواني (تجميع تعديلات) وبعدين ابعت */
    fun scheduleSync() {
        if (!enabled || syncPending) return
        syncPending = true
        ui.postDelayed({
            syncPending = false
            val c = app ?: return@postDelayed
            val reviewAdmin = !Store.isRoot() && Store.isAdminSession() && Store.can("review")
            when {
                Store.isRoot() -> {
                    publishConfig(c, false) { ok, m -> if (!ok && m.isNotBlank()) c.toast("محفوظ — هيتنشر لما النت يرجع") }
                    publishReviews(c) { _, _ -> }
                }
                reviewAdmin -> {
                    /* الأدمن الفرعي: يسحب آخر مراجعات الرئيسي الأول، وبعدين ينشر مراجعته.
                       كده مراجعة أي أدمن توصل للخدام من غير ما يلمس إعدادات المسابقة. */
                    pullReviews(c) { _ -> publishReviews(c) { _, _ -> } }
                }
                Session.name.isNotBlank() -> {
                    pushQuestions(c, Session.name, false) { ok, m ->
                        if (ok && m.endsWith("للأدمن")) c.toast(m)
                        else if (!ok && m.startsWith("مفيش")) c.toast("الأسئلة محفوظة — هتتبعت لما النت يرجع")
                    }
                }
            }
        }, 3000L)
    }

    /** السحب الدوري: الأدمن يسحب أسئلة الخدام — الخادم يسحب تحديثات الأدمن وأسئلة زملائه في نفس المادة */
    private fun tick(now: Boolean) {
        val a = cur ?: return
        if (a.isFinishing || !enabled) return
        pullAdminNotifs(a) { n -> if (n > 0 && !a.isFinishing) a.toast("وصلك إشعار جديد 🔔") }
        /* الأدمن: سحب تسجيلات المخدومين الجديدة كل دورة عشان تظهر في مركز الإشعارات */
        if (Store.isAdminSession() && regKey(a).isNotBlank()) {
            pullRegistrations(a, false) { n, err ->
                if (a.isFinishing) return@pullRegistrations
                if (err.isNotBlank()) {
                    /* نظهر الخطأ مرة واحدة لحد ما يتغيّر — عشان المستخدم يعرف إن المفتاح غلط أو النت واقع */
                    if (err != regErrShown) { regErrShown = err; a.toast(err) }
                } else {
                    regErrShown = ""
                    if (n > 0) {
                        (a as? com.church.quiz.admin.RegistrationActivity)?.refresh()
                        (a as? com.church.quiz.admin.AdminActivity)?.cloudRefresh()
                    }
                }
            }
        }
        val reviewAdmin = !Store.isRoot() && Store.isAdminSession() && Store.can("review")
        if (Store.isRoot() || reviewAdmin) {
            /* الرئيسي وصاحب صلاحية المراجعة: يسحبوا أسئلة الخدام الجديدة.
               كده المراجعة مش مربوطة بجهاز واحد. */
            autoAdmin(a, now) { n ->
                a.toast("وصلت أسئلة جديدة من الخدام")
                (a as? com.church.quiz.admin.AdminActivity)?.cloudRefresh()
            }
            if (reviewAdmin) {
                pullReviews(a) { n ->
                    if (n > 0 && !a.isFinishing) {
                        a.toast("الأدمن راجع $n سؤال — شوف الحالة")
                        a.recreate()
                    }
                }
            }
        } else if (Session.name.isNotBlank()) {
            val name = a.javaClass.simpleName
            if (name == "QuestionEditorActivity") return      // ما نقطعش الخادم وهو بيكتب
            pullConfig(a) { changed, _ ->
                if (changed && !a.isFinishing) { a.toast("اتحدّثت المسابقة من الأدمن"); a.recreate() }
            }
            pullPeers(a) { n ->
                if (n > 0 && !a.isFinishing) { a.toast("وصلت أسئلة جديدة من زملائك في المادة"); a.recreate() }
            }
            pullReviews(a) { n ->
                if (n > 0 && !a.isFinishing) { a.toast("الأدمن راجع " + n + " سؤال — شوف الحالة"); a.recreate() }
            }
        }
    }

    private fun qHash(q: Question): Int = (q.q + "|" + q.opts.joinToString("¦") + "|" + q.c + "|" + q.answer).hashCode()

    /** الأدمن: ينشر نتيجة مراجعته (مقبول / مرفوض / ملاحظة) لكل سؤال — الخدام بيشوفوها عندهم */
    fun publishReviews(ctx: Context, cb: (Boolean, String) -> Unit) {
        if (!enabled) { cb(false, ""); return }
        if (!Store.isRoot() && !Store.can("review")) {
            cb(false, "المراجعة محتاجة صلاحية اعتماد"); return
        }
        val o = JSONObject()
        for (e in Store.entries) for (q in e.questions) {
            if (q.qid.isBlank() || q.status == "new") continue
            o.put(q.qid, JSONArray().put(q.status).put(q.note).put(q.reviewedBy).put(qHash(q)))
        }
        /* 🛡 مينفعش نرفع كائن فاضي — كان ممكن يمسح مراجعات الأدمن الرئيسي من السحابة */
        if (o.length() == 0) { cb(true, "مفيش مراجعات جديدة"); return }
        val json = o.toString()
        val h = json.hashCode()
        if (sp(ctx).getInt("rev_pub_hash", 0) == h) { cb(true, ""); return }
        push("reviews", "reviews", json) { ok, m ->
            if (ok) sp(ctx).edit().putInt("rev_pub_hash", h).apply()
            cb(ok, m)
        }
    }

    /** الخادم: ياخد نتيجة مراجعة الأدمن — بيتطبق بس لو السؤال لسه زي ما اتراجع (محتواه ما اتغيرش) */
    fun pullReviews(ctx: Context, cb: (Int) -> Unit) {
        if (!enabled || Store.isRoot()) { cb(0); return }
        query("id=eq.reviews") { arr, _ ->
            val row = arr?.optJSONObject(0)
            if (row == null) { cb(0); return@query }
            val at = row.optLong("updated_at", 0L)
            if (at != 0L && at == sp(ctx).getLong("rev_at", -1L)) { cb(0); return@query }
            var n = 0
            try {
                val o = JSONObject(row.optString("payload"))
                for (e in Store.entries) for (q in e.questions) {
                    val a = o.optJSONArray(q.qid) ?: continue
                    if (a.optInt(3) != qHash(q)) continue
                    val st = a.optString(0); val note = a.optString(1); val rv = a.optString(2)
                    if (q.status != st || q.note != note || q.reviewedBy != rv) {
                        q.status = st; q.note = note; q.reviewedBy = rv; n++
                    }
                }
                if (n > 0) Store.save()
                sp(ctx).edit().putLong("rev_at", at).apply()
            } catch (_: Exception) { }
            cb(n)
        }
    }

    /** الخادم: أسئلة الزملاء في نفس المادة */
    fun pullPeers(ctx: Context, cb: (Int) -> Unit) {
        val me = Session.name.trim()
        val subj = Store.settings.servantSubject[me] ?: ""
        if (!enabled || me.isEmpty() || subj.isEmpty()) { cb(0); return }
        query("kind=eq.questions") { arr, _ ->
            if (arr == null) { cb(0); return@query }
            var n = 0
            val e = sp(ctx).edit()
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                val id = row.optString("id")
                if (id == "q_" + me) continue
                val at = row.optLong("updated_at", 0L)
                val k = "pat_" + id
                if (at != 0L && at == sp(ctx).getLong(k, -1L)) continue
                val r = SyncPackage.applyQuestions(ctx, row.optString("payload"), subj, false)
                if (r.ok) { n++; e.putLong(k, at) }
            }
            e.apply()
            cb(n)
        }
    }

    /* ═════════════════ تحديث التطبيق نفسه من جوه التطبيق ═════════════════ */
    private fun downloadAndInstall(a: Activity, url: String) {
        a.toast("جاري تنزيل التحديث ... استنى لحد ما يظهر شاشة التثبيت")
        Thread {
            var f: java.io.File? = null
            try {
                val dir = java.io.File(a.cacheDir, "exports"); dir.mkdirs()
                val out = java.io.File(dir, "update.apk")
                val cn = URL(url).openConnection() as HttpURLConnection
                cn.connectTimeout = 15000; cn.readTimeout = 60000; cn.instanceFollowRedirects = true
                cn.inputStream.use { ins -> out.outputStream().use { ins.copyTo(it) } }
                cn.disconnect()
                f = out
            } catch (e: Exception) { }
            ui.post {
                if (f == null || f.length() < 100000L) { a.toast("تعذّر تنزيل التحديث — جرّب تاني"); return@post }
                try {
                    if (android.os.Build.VERSION.SDK_INT >= 26 && !a.packageManager.canRequestPackageInstalls()) {
                        a.toast("اسمح للتطبيق بتثبيت التحديثات ثم ارجع واضغط تحديث تاني")
                        a.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            android.net.Uri.parse("package:" + a.packageName)))
                        return@post
                    }
                    val uri = androidx.core.content.FileProvider.getUriForFile(a, a.packageName + ".fp", f)
                    val i = android.content.Intent(android.content.Intent.ACTION_VIEW)
                        .setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    a.startActivity(i)
                } catch (e: Exception) { a.toast("تعذّر فتح التثبيت") }
            }
        }.start()
    }
}
