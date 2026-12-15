package com.church.quiz.common

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 📦 نقل البيانات بين التليفونات (بدون إنترنت) عبر ملف .mqs يُرسل بالواتساب:
 *   • الخادم  → الأدمن : ملف «أسئلة» (الأسئلة + صورها)
 *   • الأدمن → الخدام : ملف «مسابقة» (المراحل والماتشات والفقرات والمواد وقائمة الخدام — بدون أي رموز سرية)
 */
object SyncPackage {
    const val EXT = ".mqs"
    class Result(val ok: Boolean, val message: String)

    private fun outDir(ctx: Context) = File(ctx.cacheDir, "exports").apply { mkdirs() }
    private fun imgDir(ctx: Context) = File(ctx.filesDir, "qimg").apply { mkdirs() }
    private fun stamp() = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

    /* ───────────── الخادم → الأدمن ───────────── */
    fun buildQuestions(ctx: Context, servant: String): Pair<File, Int>? {
        val r = questionsJson(ctx, servant) ?: return null
        val f = File(outDir(ctx), "questions_" + stamp() + EXT)
        f.writeText(r.first, Charsets.UTF_8)
        return f to r.second
    }

    fun questionsJson(ctx: Context, servant: String): Pair<String, Int>? {
        val mine = Store.entries.filter { it.name.trim() == servant.trim() }
        val total = mine.sumOf { it.questions.size }
        if (mine.isEmpty() || total == 0) return null
        var changed = false
        val imgs = JSONObject()
        val arr = JSONArray()
        for (e in mine) {
            for (q in e.questions) {
                if (q.qid.isBlank()) { q.qid = uid(); changed = true }
                if (q.image.isNotBlank() && !imgs.has(q.image)) {
                    val f = if (q.image.startsWith("/")) File(q.image) else File(File(ctx.filesDir, "qimg"), q.image)
                    if (f.exists()) imgs.put(q.image, Base64.encodeToString(f.readBytes(), Base64.NO_WRAP))
                }
            }
            arr.put(e.toJson())
        }
        if (changed) Store.save()
        val root = JSONObject().put("mqs", 1).put("kind", "questions")
            .put("from", servant.trim()).put("at", System.currentTimeMillis())
            .put("entries", arr).put("imgs", imgs)
        return root.toString() to total
    }

    fun shareQuestions(a: Activity) {
        if (Cloud.enabled) {
            Cloud.pushQuestions(a, Session.name, true) { ok, m -> a.toast(if (ok) m else "تعذّر الإرسال: " + m) }
            return
        }
        val r = buildQuestions(a, Session.name)
        if (r == null) { a.toast("لا توجد أسئلة لإرسالها بعد"); return }
        sendFile(a, r.first, "أسئلة " + Session.name + " — " + r.second + " سؤال", "إرسال الأسئلة إلى الأدمن")
    }

    /* ───────────── الأدمن → الخدام ───────────── */
    fun buildConfig(ctx: Context): File {
        val f = File(outDir(ctx), "competition_" + stamp() + EXT)
        f.writeText(configJson(ctx), Charsets.UTF_8)
        return f
    }

    fun configJson(ctx: Context): String {
        val st = Store.settings
        val bind = JSONObject()
        st.servantSubject.forEach { (k, v) -> bind.put(k, v) }
        val settings = JSONObject().put("compName", st.compName)
            .put("season", st.seasonName)
            .put("coverNote", st.coverNote)
            .put("subjects", JSONArray(st.subjects)).put("servants", JSONArray(st.servants))
            .put("sbind", bind)
        val root = JSONObject().put("mqs", 1).put("kind", "config").put("at", System.currentTimeMillis())
            .put("settings", settings)
            .put("stages", JSONArray(Store.stages.map { it.toJson() }))
            .put("matches", JSONArray(Store.matches.map { it.toJson() }))
            .put("sections", JSONArray(Store.sections.map { it.toJson() }))
        return root.toString()
    }

    fun shareConfig(a: Activity) {
        try {
            sendFile(a, buildConfig(a), "ملف مسابقة " + Store.settings.compName +
                " — افتحه بتطبيق المسابقة لتحديث المراحل والماتشات", "إرسال ملف المسابقة للخدام")
        } catch (_: Exception) { a.toast("تعذّر تجهيز الملف") }
    }

    private fun sendFile(a: Activity, f: File, text: String, title: String) {
        try {
            val uri = androidx.core.content.FileProvider.getUriForFile(a, a.packageName + ".fp", f)
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            a.startActivity(Intent.createChooser(i, title))
        } catch (_: Exception) { a.toast("تعذّر تجهيز الملف للإرسال") }
    }

    /* ───────────── القراءة والتطبيق ───────────── */
    fun read(ctx: Context, uri: Uri): String? = try {
        ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
    } catch (_: Exception) { null }

    fun kindOf(json: String): String? = try {
        val o = JSONObject(json)
        if (o.optInt("mqs", 0) == 1) o.optString("kind") else null
    } catch (_: Exception) { null }

    fun applyQuestions(ctx: Context, json: String, onlySubject: String? = null, log: Boolean = true): Result {
        val o = try { JSONObject(json) } catch (_: Exception) { return Result(false, "الملف غير صالح") }
        if (o.optInt("mqs", 0) != 1 || o.optString("kind") != "questions")
            return Result(false, "هذا الملف ليس ملف أسئلة")
        var imgN = 0
        val imgs = o.optJSONObject("imgs")
        if (imgs != null) {
            val keys = imgs.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                val f = File(imgDir(ctx), File(name).name)
                if (!f.exists()) try {
                    f.writeBytes(Base64.decode(imgs.optString(name), Base64.DEFAULT)); imgN++
                } catch (_: Exception) { }
            }
        }
        var added = 0; var updated = 0; var removed = 0
        val arr = o.optJSONArray("entries") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val inc = try { Entry.fromJson(arr.getJSONObject(i)) } catch (_: Exception) { continue }
            if (inc.name.isBlank() || inc.subject.isBlank()) continue
            if (onlySubject != null && inc.subject != onlySubject) continue
            var ex = Store.entryFor(inc.name, inc.subject)
            if (ex == null) {
                ex = Entry(uid(), inc.name.trim(), inc.subject, inc.team, mutableListOf())
                Store.entries.add(ex)
            }
            if (ex.team.isEmpty() && inc.team.isNotEmpty()) ex.team = inc.team
            val incIds = HashSet<String>()
            for (q in inc.questions) {
                if (q.qid.isBlank()) q.qid = uid()
                incIds.add(q.qid)
                val cur = ex.questions.find { it.qid == q.qid }
                if (cur == null) {
                    q.status = "new"; q.note = ""; q.reviewedBy = ""
                    ex.questions.add(q); added++
                } else if (cur.q != q.q || cur.opts != q.opts || cur.c != q.c || cur.answer != q.answer ||
                    cur.image != q.image || cur.matchId != q.matchId || cur.sectionId != q.sectionId) {
                    cur.q = q.q; cur.opts = q.opts; cur.c = q.c; cur.answer = q.answer; cur.image = q.image
                    cur.matchId = q.matchId; cur.sectionId = q.sectionId; cur.stageId = q.stageId
                    cur.section = q.section; cur.type = q.type; cur.domain = q.domain
                    cur.status = "new"; cur.note = ""; cur.reviewedBy = ""; updated++
                }
            }
            /* أسئلة حذفها الخادم ولم يعتمدها الأدمن بعد */
            val gone = ex.questions.filter { it.qid.isNotBlank() && it.qid !in incIds &&
                (it.status == "new" || it.status == "reviewed") }
            ex.questions.removeAll(gone.toSet()); removed += gone.size
        }
        Store.save()
        val from = o.optString("from").ifBlank { "خادم" }
        /* 📜 تسجيل العملية في سجل الاستيراد — شاشة عرض الخدام بتقرا من هنا */
        if (log) Store.logImport(from, added, updated, removed, imgN)
        return Result(true, "من " + from + ": " + added + " جديد • " + updated + " معدّل • " + removed +
            " محذوف" + (if (imgN > 0) " • " + imgN + " صورة" else ""))
    }

    fun applyConfig(ctx: Context, json: String): Result {
        val o = try { JSONObject(json) } catch (_: Exception) { return Result(false, "الملف غير صالح") }
        if (o.optInt("mqs", 0) != 1 || o.optString("kind") != "config")
            return Result(false, "هذا الملف ليس ملف مسابقة")
        val s = o.optJSONObject("settings") ?: return Result(false, "الملف غير مكتمل")
        val newStages = mutableListOf<StageDef>()
        val newMatches = mutableListOf<MatchDef>()
        val newSections = mutableListOf<SectionDef>()
        try {
            val sa = o.optJSONArray("stages") ?: JSONArray()
            for (i in 0 until sa.length()) newStages.add(StageDef.fromJson(sa.getJSONObject(i)))
            val ma = o.optJSONArray("matches") ?: JSONArray()
            for (i in 0 until ma.length()) newMatches.add(MatchDef.fromJson(ma.getJSONObject(i)))
            val ca = o.optJSONArray("sections") ?: JSONArray()
            for (i in 0 until ca.length()) newSections.add(SectionDef.fromJson(ca.getJSONObject(i)))
        } catch (_: Exception) { return Result(false, "الملف غير مكتمل") }
        if (newStages.isEmpty() || newSections.isEmpty()) return Result(false, "الملف لا يحتوي مراحل أو فقرات")
        /* ✨ أسماء المراحل الرسمية — حتى لو الملف القديم فيه «ماتشات ابتدائي» وغيرها */
        val keepStages = LinkedHashMap<String, StageDef>()
        val remap = HashMap<String, String>()
        newStages.forEach { st ->
            st.name = Store.canonicalStageName(st.name)
            val first = keepStages[st.name.trim()]
            if (first == null) keepStages[st.name.trim()] = st else remap[st.id] = first.id
        }
        if (remap.isNotEmpty()) {
            for (i in newMatches.indices) {
                val m = newMatches[i]
                val to = remap[m.stageId] ?: continue
                newMatches[i] = MatchDef(m.id, to, m.name).apply { teamR = m.teamR; teamL = m.teamL }
            }
            Store.entries.forEach { e -> e.questions.forEach { q -> remap[q.stageId]?.let { q.stageId = it } } }
        }
        newStages.removeAll { remap.containsKey(it.id) }
        if (newStages.isEmpty()) return Result(false, "الملف لا يحتوي مراحل صالحة")
        val st = Store.settings
        st.compName = s.optString("compName", st.compName)
        st.seasonName = s.optString("season", st.seasonName)
        st.coverNote = s.optString("coverNote", st.coverNote)
        val subs = jarr(s.optJSONArray("subjects")); if (subs.isNotEmpty()) { st.subjects.clear(); st.subjects.addAll(subs) }
        val svs = jarr(s.optJSONArray("servants")); if (svs.isNotEmpty()) { st.servants.clear(); st.servants.addAll(svs) }
        val sb = s.optJSONObject("sbind")
        if (sb != null && sb.length() > 0) {
            st.servantSubject.clear()
            val ks = sb.keys(); while (ks.hasNext()) { val k = ks.next(); st.servantSubject[k] = sb.optString(k) }
        }
        Store.stages.clear(); Store.stages.addAll(newStages)
        Store.matches.clear(); Store.matches.addAll(newMatches)
        Store.sections.clear(); Store.sections.addAll(newSections)
        Store.save()
        val ids = newMatches.map { it.id }.toSet()
        val orphan = Store.entries.sumOf { e -> e.questions.count { it.matchId.isNotBlank() && it.matchId !in ids } }
        return Result(true, "تم تحديث المسابقة: " + newStages.size + " مرحلة • " + newMatches.size + " ماتش • " +
            newSections.size + " فقرة" + (if (orphan > 0) "\nتنبيه: " + orphan + " سؤال مكتوب سابقاً تابع لماتشات غير موجودة في الملف الجديد." else ""))
    }
}
