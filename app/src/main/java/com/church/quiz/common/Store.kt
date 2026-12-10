package com.church.quiz.common

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

fun uid() = UUID.randomUUID().toString()

fun jarr(a: JSONArray?): MutableList<String> {
    val l = ArrayList<String>()
    if (a != null) for (i in 0 until a.length()) l.add(a.optString(i))
    return l
}

class Settings(var compName: String, var pin: String,
               var subjects: MutableList<String>, var servants: MutableList<String>,
               var seasonName: String = "الموسم الرابع",
               var coverNote: String = "") {
    /* ربط الخادم بمادته — الاسم بيفضل مربوط بمادته فقط */
    var servantSubject: LinkedHashMap<String, String> = linkedMapOf()
}

class AdminAccount(var name: String, var pin: String) {
    var canServants = false; var canStages = false; var canMatches = false
    var canQuestions = false; var canReview = false; var canImport = false
    var canLogo = false; var canPin = false; var canExport = false
    var canTeams = false; var canRegs = false

    fun toJson(): JSONObject {
        return JSONObject().put("name", name).put("pin", pin)
            .put("servants", canServants).put("stages", canStages)
            .put("matches", canMatches).put("questions", canQuestions)
            .put("review", canReview)
            .put("import", canImport).put("logo", canLogo)
            .put("pinperm", canPin).put("export", canExport)
            .put("teams", canTeams).put("regs", canRegs)
    }
    companion object {
        fun fromJson(o: JSONObject): AdminAccount {
            val a = AdminAccount(o.optString("name"), o.optString("pin"))
            a.canServants = o.optBoolean("servants"); a.canStages = o.optBoolean("stages")
            a.canMatches = o.optBoolean("matches"); a.canQuestions = o.optBoolean("questions")
            a.canReview = o.optBoolean("review", false)
            a.canImport = o.optBoolean("import"); a.canLogo = o.optBoolean("logo")
            a.canPin = o.optBoolean("pinperm", o.optBoolean("pin"))
            a.canExport = o.optBoolean("export")
            a.canTeams = o.optBoolean("teams", false)
            a.canRegs = o.optBoolean("regs", false)
            return a
        }
    }
}

class StageDef(val id: String, var name: String) {
    fun toJson() = JSONObject().put("id", id).put("name", name)
    companion object {
        fun fromJson(o: JSONObject) = StageDef(o.optString("id", uid()), o.optString("name", "مرحلة"))
    }
}

class MatchDef(val id: String, val stageId: String, var name: String) {
    /* الفرق اللي بتلعب الماتش ده — بتتختار من شاشة الفرق في الماتشات */
    var teamR: String = ""
    var teamL: String = ""

    fun toJson() = JSONObject().put("id", id).put("sid", stageId).put("name", name)
        .put("tr", teamR).put("tl", teamL)
    companion object {
        fun fromJson(o: JSONObject) = MatchDef(o.optString("id", uid()), o.optString("sid", ""),
            o.optString("name", "ماتش")).apply {
                teamR = o.optString("tr", ""); teamL = o.optString("tl", "")
            }
    }
}

/* qtype = نوع أسئلة الفقرة الثابت:
   "mc" = اختيار من متعدد — "fill" = اكمل الفراغ —
   "mix" = اختر أو اكمل (من غير صور) — "img" = سؤال بصورة أو لغز (للأدمن بس)
   adminOnly = فقرة بتُكتب من الأدمن بس — الخادم مش بيشوفها خالص */
data class SectionDef(val id: String, val name: String, val icon: String, val desc: String,
                      val perSubject: Int, val totalTarget: Int, val timerPerQ: Int,
                      val timerTotal: Int, val isImage: Boolean, val locks: Boolean,
                      val only: List<String> = emptyList(),
                      val domains: List<String> = emptyList(),
                      val music: Int = 0, val pts: Int = 10,
                      val qtype: String = "mc", val adminOnly: Boolean = false) {
    fun toJson() = JSONObject().put("id", id).put("name", name).put("icon", icon)
        .put("desc", desc).put("per", perSubject).put("total", totalTarget)
        .put("tq", timerPerQ).put("tt", timerTotal).put("img", isImage).put("lock", locks)
        .put("only", JSONArray(only)).put("domains", JSONArray(domains))
        .put("music", music).put("pts", pts)
        .put("qt", qtype).put("adm", adminOnly)
    companion object {
        fun fromJson(o: JSONObject) = SectionDef(o.optString("id", uid()), o.optString("name"),
            o.optString("icon", "📝"), o.optString("desc", ""),
            o.optInt("per", 0), o.optInt("total", 0), o.optInt("tq", 10), o.optInt("tt", 0),
            o.optBoolean("img", false), o.optBoolean("lock", true),
            jarr(o.optJSONArray("only")), jarr(o.optJSONArray("domains")),
            o.optInt("music", 0), o.optInt("pts", 10),
            o.optString("qt", "mc"), o.optBoolean("adm", false))
    }
}

data class Question(var cat: String, var stageId: String, var matchId: String, var sectionId: String,
                    var section: String, var type: String,
                    var q: String, var opts: MutableList<String>, var c: Int, var answer: String,
                    var status: String = "new", var note: String = "", var reviewedBy: String = "",
                    var image: String = "", var domain: String = "", var qid: String = "") {
    fun toJson() = JSONObject().put("cat", cat).put("sid", stageId).put("mid", matchId)
        .put("secId", sectionId).put("sec", section).put("type", type).put("q", q)
        .put("opts", JSONArray(opts)).put("c", c).put("ans", answer)
        .put("st", status).put("note", note).put("rv", reviewedBy)
        .put("img", image).put("dom", domain).put("qid", qid)
    companion object {
        fun fromJson(o: JSONObject): Question {
            val ops = jarr(o.optJSONArray("opts"))
            while (ops.size < 4) ops.add("")
            return Question(o.optString("cat", "subject"),
                o.optString("sid", ""), o.optString("mid", ""), o.optString("secId", ""),
                o.optString("sec", "عام").ifBlank { "عام" },
                if (o.optString("type", "mc") == "fill") "fill" else "mc",
                o.optString("q"), ops.take(4).toMutableList(), o.optInt("c", -1), o.optString("ans", ""),
                o.optString("st", "new"), o.optString("note", ""), o.optString("rv", ""),
                o.optString("img", ""), o.optString("dom", ""), o.optString("qid", ""))
        }
    }
}

class Entry(val id: String, var name: String, var subject: String,
            var team: MutableList<String> = mutableListOf(),
            var questions: MutableList<Question> = mutableListOf()) {
    fun toJson() = JSONObject().put("id", id).put("name", name).put("subject", subject)
        .put("team", JSONArray(team)).put("qs", JSONArray(questions.map { it.toJson() }))
    companion object {
        fun fromJson(o: JSONObject): Entry {
            val qs = mutableListOf<Question>()
            val qa = o.optJSONArray("qs")
            if (qa != null) for (i in 0 until qa.length()) qs.add(Question.fromJson(qa.getJSONObject(i)))
            return Entry(o.optString("id", uid()), o.optString("name"), o.optString("subject"),
                jarr(o.optJSONArray("team")), qs)
        }
    }
}

data class MatchItem(val subject: String, val section: String, val type: String,
                     val name: String, val q: String, val opts: List<String>, val c: Int, val answer: String,
                     val image: String = "", val domain: String = "")

object Store {
    const val DEFAULT_COMP = "عباقرة الكنيسة الموسم الرابع"
    private const val OLD_COMP = "مسابقة الكنيسة السنوية"
    const val BIBLE = "الكتاب المقدس"
    /* قدرات ذهنية: مجال في العجلة بس (مش مادة) — أسئلته بيكتبها خدام معلومات عامة */
    const val MENTAL = "قدرات ذهنية"
    const val MENTAL_OWNER = "معلومات عامة"
    const val SCHEMA = 5

    /* ═══ طاقم الخدام — كل اسم مربوط بمادته فقط — مارك مجدي هو الأدمن الرئيسي الوحيد ═══ */
    const val MAIN_ADMIN = "مارك مجدي"
    val DEFAULT_SERVANTS = listOf(
        "نجلاء سمير", "نسيم سمير", "مارك مجدي", "عبير فكري",
        "سامح تراث", "مارينا ابراهيم", "ايلاريا ماهر", "ايمن")
    val DEFAULT_BINDINGS = linkedMapOf(
        "نجلاء سمير" to "كتاب مقدس",
        "نسيم سمير" to "عقيدة",
        "عبير فكري" to "اجبية",
        "سامح تراث" to "تراث قبطي",
        "مارينا ابراهيم" to "تاريخ كنيسة",
        "ايلاريا ماهر" to "معلومات رياضية",
        "ايمن" to "معلومات عامة")
    private val OLD_DEMO_SERVANTS = listOf("مينا صابور", "كريم جورج", "بيتر رأفت", "ماري يوسف")

    lateinit var sp: SharedPreferences
    var settings = Settings(DEFAULT_COMP, "",
        mutableListOf("كتاب مقدس", "اجبية", "عقيدة", "تاريخ كنيسة", "تراث قبطي", "معلومات عامة", "معلومات رياضية"),
        DEFAULT_SERVANTS.toMutableList())
    val entries = mutableListOf<Entry>()
    val stages = mutableListOf<StageDef>()
    val matches = mutableListOf<MatchDef>()
    val sections = mutableListOf<SectionDef>()
    val admins = mutableListOf<AdminAccount>()

    var rightTeam = ""
    var leftTeam = ""
    var rightScore = 0
    var leftScore = 0

    fun resetScore() { rightScore = 0; leftScore = 0 }

    fun addScore(isRight: Boolean, pts: Int) {
        if (isRight) rightScore += pts else leftScore += pts
    }

    /* ═══ 🎵 إعدادات الموسيقى والعرض — بتتخزن في مفاتيح منفصلة عن ملف البيانات الرئيسي
       عشان تفضل ثابتة حتى لو اترمّم الملف أو اترجّعت نسخة قديمة، وبتتقري أول التشغيل ═══ */

    /** تشغيل الموسيقى المنفصلة (سؤال/إجابة) في شاشة العرض */
    var showMusicOn = true
    /** ستايل موسيقى شريحة السؤال — فهرس في Sfx.STYLE_NAMES */
    var qMusicStyle = 0
    /** ستايل موسيقى شريحة الإجابة */
    var aMusicStyle = 0
    /** مستوى موسيقى السؤال 0..1 */
    var qMusicVol = 0.35f
    /** مستوى موسيقى الإجابة 0..1 */
    var aMusicVol = 0.55f
    /** مستوى المؤثرات الصوتية (صح/غلط/كوين...) 0..1 */
    var fxVol = 1.0f
    /** مستوى صوت التايمر في اللحظات الحرجة 0..1 */
    var timerVol = 0.9f
    /** مدة تشغيل الموسيقى بالثواني — 0 = مستمرة لحد ما الشريحة تتغير */
    var musicDurSec = 0
    /** مقياس حجم خط شاشة العرض — 1.0 = الطبيعي (بيتقرأ في qSize/ansSize) */
    var showTextScale = 1.0f

    /* ═══ 🎼 موسيقى كل فقرة: 4 خانات (سؤال / إجابة / وقت السؤال / عام) — ملف من الجهاز أو ستايل + مستوى صوت مستقل ═══ */
    class MSlot(var path: String = "", var style: Int = -1, var vol: Float = -1f) {
        fun isSet() = path.isNotEmpty() || style >= 0
    }
    const val ROLE_Q = 0
    const val ROLE_A = 1
    const val ROLE_T = 2
    const val ROLE_G = 3
    val ROLE_NAMES = listOf("موسيقى السؤال", "موسيقى الإجابة", "موسيقى وقت السؤال", "الموسيقى العامة")
    /* المفاتيح الثابتة للشرائح اللي مش فقرات */
    val FIXED_SCENES = listOf("intro" to "المقدمة والعناوين", "wheel" to "عجلة الحظ",
        "bonus" to "البونص", "score" to "عرض النتيجة", "final" to "الختام وإعلان الفائز")
    private val sceneMusic = HashMap<String, Array<MSlot>>()
    fun sceneKey(name: String) = name.replace("؟", "").replace("?", "").replace(" ", "")

    fun sceneSlot(key: String, role: Int): MSlot {
        val arr = sceneMusic.getOrPut(key) { Array(4) { MSlot() } }
        return arr[role.coerceIn(0, 3)]
    }

    private fun loadScenes() {
        sceneMusic.clear()
        try {
            val o = JSONObject(sp.getString("p_scenes", "{}") ?: "{}")
            o.keys().forEach { k ->
                val a = o.optJSONArray(k) ?: return@forEach
                val arr = Array(4) { MSlot() }
                for (i in 0 until minOf(4, a.length())) {
                    val x = a.optJSONObject(i) ?: continue
                    arr[i] = MSlot(x.optString("p", ""), x.optInt("s", -1), x.optDouble("v", -1.0).toFloat())
                }
                sceneMusic[k] = arr
            }
        } catch (_: Exception) { }
    }

    fun saveScenes() {
        try {
            val o = JSONObject()
            sceneMusic.forEach { (k, arr) ->
                if (arr.any { it.isSet() || it.vol >= 0f }) {
                    val a = JSONArray()
                    arr.forEach { a.put(JSONObject().put("p", it.path).put("s", it.style).put("v", it.vol.toDouble())) }
                    o.put(k, a)
                }
            }
            sp.edit().putString("p_scenes", o.toString()).apply()
        } catch (_: Exception) { }
    }

    /** الخانة اللي هتشتغل فعلاً: الدور المطلوب، وإلا العام، وإلا null (يرجع للإعداد القديم) */
    fun resolveSlot(key: String, role: Int): MSlot? {
        val a = sceneSlot(key, role)
        if (a.isSet()) return a
        val g = sceneSlot(key, ROLE_G)
        return if (g.isSet()) g else null
    }

    private fun loadUiPrefs() {
        loadScenes()
        showMusicOn = sp.getBoolean("p_musicOn", true)
        qMusicStyle = sp.getInt("p_qStyle", 0)
        aMusicStyle = sp.getInt("p_aStyle", 0)
        qMusicVol = sp.getFloat("p_qVol", 0.35f)
        aMusicVol = sp.getFloat("p_aVol", 0.55f)
        fxVol = sp.getFloat("p_fxVol", 1.0f)
        timerVol = sp.getFloat("p_timerVol", 0.9f)
        musicDurSec = sp.getInt("p_musicDur", 0)
        showTextScale = sp.getFloat("p_textScale", 1.0f)
    }

    /** حفظ إعدادات الموسيقى والعرض — بتتنادى من شاشة الإعدادات بعد أي تغيير */
    fun saveUiPrefs() {
        try {
            sp.edit()
                .putBoolean("p_musicOn", showMusicOn)
                .putInt("p_qStyle", qMusicStyle).putInt("p_aStyle", aMusicStyle)
                .putFloat("p_qVol", qMusicVol).putFloat("p_aVol", aMusicVol)
                .putFloat("p_fxVol", fxVol).putFloat("p_timerVol", timerVol)
                .putInt("p_musicDur", musicDurSec)
                .putFloat("p_textScale", showTextScale)
                .apply()
        } catch (_: Exception) { }
    }

    fun init(c: Context) {
        appCtx = c.applicationContext
        sp = c.getSharedPreferences("mqs_store", Context.MODE_PRIVATE)
        loadFailed = false
        loadUiPrefs()
        loadImportLog()
        migrateOldBackupHistory(c)
        val s = sp.getString("data", null)
        if (s == null) {
            stages.add(StageDef(uid(), "ابتدائي"))
            stages.add(StageDef(uid(), "إعدادي"))
            stages.add(StageDef(uid(), "ثانوي"))
            stages.add(StageDef(uid(), "شباب جامعة وخريجين"))
                stages.forEach { st ->
                if (matches.none { it.stageId == st.id }) {
                    val base = st.name.replace("ماتشات ", "")
                    matches.add(MatchDef(uid(), st.id, "الماتش الأول — " + base))
                    matches.add(MatchDef(uid(), st.id, "الماتش الثاني — " + base))
                    matches.add(MatchDef(uid(), st.id, "الماتش الثالث — " + base))
                }
            }
            ensureDemoMatch()
            defaultSections()
            seedDemoQuestions()
            markDemoSeeded()
            seedAdmins()
            save(); return
        }
        try {
            val o = JSONObject(s)
            val st = o.getJSONObject("settings")
            val newSettings = Settings(st.optString("compName", DEFAULT_COMP),
                st.optString("pin", ""),
                jarr(st.optJSONArray("subjects")), jarr(st.optJSONArray("servants")),
                st.optString("season", "الموسم الرابع"),
                st.optString("coverNote", ""))
            newSettings.servantSubject.clear()
            val sb = st.optJSONObject("sbind")
            if (sb != null) sb.keys().forEach { k -> newSettings.servantSubject[k] = sb.optString(k) }
            if (newSettings.servantSubject.isEmpty()) newSettings.servantSubject.putAll(DEFAULT_BINDINGS)
            /* 🛡 ترميز أمان: أسماء الطاقم المعتمدة تفضل مربوطة بمادتها —
               لو بيانات قديمة ضيّعت الربط بيرجع لوحده ومن غير ما نغطي على ربط مخصّص */
            DEFAULT_BINDINGS.forEach { (n, sub) ->
                if (newSettings.servants.any { it.trim() == n } && !newSettings.servantSubject.containsKey(n))
                    newSettings.servantSubject[n] = sub
            }
            /* 🧱 القراءة على قوائم مؤقتة — وأي عنصر بايظ بيتخطى لوحده بدل ما يوقع التحميل كله */
            val newEntries = mutableListOf<Entry>()
            val ea = o.optJSONArray("entries") ?: JSONArray()
            for (i in 0 until ea.length()) {
                try { newEntries.add(Entry.fromJson(ea.getJSONObject(i))) } catch (_: Exception) { }
            }
            val newStages = mutableListOf<StageDef>()
            val sa = o.optJSONArray("stages") ?: o.optJSONArray("matches")
            if (sa != null) for (i in 0 until sa.length()) {
                try { newStages.add(StageDef.fromJson(sa.getJSONObject(i))) } catch (_: Exception) { }
            }
            val newMatches = mutableListOf<MatchDef>()
            val ma = o.optJSONArray("matchDefs")
            if (ma != null) for (i in 0 until ma.length()) {
                try { newMatches.add(MatchDef.fromJson(ma.getJSONObject(i))) } catch (_: Exception) { }
            }
            val newSections = mutableListOf<SectionDef>()
            val sc = o.optJSONArray("sections")
            if (sc != null) for (i in 0 until sc.length()) {
                try { newSections.add(SectionDef.fromJson(sc.getJSONObject(i))) } catch (_: Exception) { }
            }
            val newAdmins = mutableListOf<AdminAccount>()
            val aa = o.optJSONArray("admins")
            if (aa != null) for (i in 0 until aa.length()) {
                try { newAdmins.add(AdminAccount.fromJson(aa.getJSONObject(i))) } catch (_: Exception) { }
            }
            /* ✅ كل حاجة اتقرت بنجاح — نثبّتها مرة واحدة */
            settings = newSettings
            entries.clear(); entries.addAll(newEntries)
            stages.clear(); stages.addAll(newStages)
            matches.clear(); matches.addAll(newMatches)
            sections.clear(); sections.addAll(newSections)
            if (sections.isEmpty()) defaultSections()
            admins.clear(); admins.addAll(newAdmins)

            /* 🗑 شيل بند «المباريات النهائية» من بيانات النسخ القديمة (مرة واحدة) */
            migrateDropFinalStage()
            /* 🏷 تنضيف أسماء المراحل: ابتدائي / إعدادي / ثانوي / شباب جامعة وخريجين */
            migrateStageNames(c)

            var fixAdmins = false
            /* 🔐 شيل أي رمز افتراضي قديم (1234 / 2468) — لازم يتحدد رمز خاص */
            if (settings.pin == "1234") { settings.pin = ""; fixAdmins = true }
            admins.forEach {
                if (it.pin == "true" || it.pin == "false" || it.pin == "2468") {
                    it.pin = ""; fixAdmins = true
                }
            }

            /* 🎬 زرع ماتش تجريبي + أسئلته — وبيصلّح كمان أي ماتش تجريبي فاضي
               من نسخة قديمة (كان بيوقف على الغلاف من غير أسئلة) */
            var seeded = false
            val demo = ensureDemoMatch()
            if (demo != null && !demoSeedDone() && matchItems(demo.id).isEmpty()) {
                seedDemoQuestions(demo); seeded = true
            }
            markDemoSeeded()
            if (entries.none { it.questions.isNotEmpty() } && matches.isNotEmpty()) {
                seedDemoQuestions(); seeded = true
            }

            if (fixAdmins || seeded) save()
            if (settings.compName == OLD_COMP) { settings.compName = DEFAULT_COMP; save() }
            if (o.optInt("schema", 1) < 2) migrateV2()
            if (o.optInt("schema", 1) < 3) migrateV3()
            if (o.optInt("schema", 1) < 4) migrateV4()
            if (o.optInt("schema", 1) < 5) migrateV5()
            fixServantNames()
            migrateImages(c)
        } catch (_: Exception) {
            /* 🆘 ملف البيانات اتبوّظ — بنحتفظ بنسخة منه قبل ما أي حفظ جديد يكتب فوقه */
            loadFailed = true
            try { sp.edit().putString("data_corrupt", s).apply() } catch (_: Exception) { }
        }
    }

    /* 🖼 الصور القديمة اتحفظت بمسار كامل برا فولدر qimg — بننقلها ونسيب اسم الملف بس،
       لأن شاشة العرض والتصدير بيدوروا عليها جوه qimg/ */
    /**
     * 🗑 إزالة بند «المباريات النهائية» من بيانات قديمة — مرة واحدة بس.
     * - الماتش التجريبي بيتنقل لأول مرحلة بدل ما يتمسح.
     * - أي ماتشات تانية جوه المرحلة النهائية بتتشال معاها.
     */
    private fun migrateDropFinalStage() {
        if (sp.getBoolean("mig_final_stage_v16", false)) return
        try {
            val fin = stages.filter { it.name.contains("نهائي") }
            val keep = stages.firstOrNull { st -> fin.none { it.id == st.id } }
            if (fin.isNotEmpty() && keep != null) {
                val finIds = fin.map { it.id }.toSet()
                val moved = matches.filter { it.stageId in finIds && it.name.contains("تجريبي") }
                matches.removeAll { it.stageId in finIds }
                moved.forEach { m ->
                    matches.add(0, MatchDef(m.id, keep.id, m.name).apply {
                        teamR = m.teamR; teamL = m.teamL
                    })
                }
                stages.removeAll(fin)
                save()
            }
            sp.edit().putBoolean("mig_final_stage_v16", true).apply()
        } catch (_: Exception) { }
    }

    /* ═══════════ أسماء المراحل الرسمية ═══════════
       ابتدائي / إعدادي / ثانوي / شباب جامعة وخريجين — من غير كلمة «ماتشات». */
    fun canonicalStageName(raw: String): String {
        val n = raw.trim()
        if (n.isBlank()) return n
        val k = n.lowercase()
            .replace("أ", "ا").replace("إ", "ا").replace("آ", "ا")
            .replace("ة", "ه").replace("ى", "ي").replace("ـ", "")
        return when {
            k.contains("ابتدائ") -> "ابتدائي"
            k.contains("اعداد") -> "إعدادي"
            k.contains("ثانو") -> "ثانوي"
            k.contains("جامع") || k.contains("خريج") -> "شباب جامعة وخريجين"
            else -> n
        }
    }

    /** تنضيف أسماء المراحل مرة واحدة + دمج أي مرحلتين بقوا بنفس الاسم */
    private fun migrateStageNames(c: Context) {
        if (sp.getBoolean("mig_stage_names_v17", false)) return
        try {
            var changed = false
            stages.forEach { st ->
                val canon = canonicalStageName(st.name)
                if (canon != st.name) { st.name = canon; changed = true }
            }
            val keep = LinkedHashMap<String, StageDef>()
            val dupIds = mutableListOf<String>()
            stages.forEach { st ->
                val first = keep[st.name.trim()]
                if (first == null) keep[st.name.trim()] = st
                else {
                    matches.forEachIndexed { i, m ->
                        if (m.stageId == st.id) matches[i] = MatchDef(m.id, first.id, m.name).apply {
                            teamR = m.teamR; teamL = m.teamL
                        }
                    }
                    entries.forEach { e -> e.questions.forEach { q ->
                        if (q.stageId == st.id) q.stageId = first.id
                    } }
                    dupIds.add(st.id)
                }
            }
            if (dupIds.isNotEmpty()) {
                stages.removeAll { it.id in dupIds }
                changed = true
            }
            if (changed) save()
        } catch (_: Exception) { }
        /* تسجيلات قديمة مكتوب فيها «جامعة وخريجين» أو «ماتشات ...» تتطبّع كمان */
        try { RegistrationStore.migrateStageNames(c) } catch (_: Exception) { }
        sp.edit().putBoolean("mig_stage_names_v17", true).apply()
    }

    private fun migrateImages(c: Context) {
        var changed = false
        try {
            val dir = java.io.File(c.filesDir, "qimg"); dir.mkdirs()
            entries.forEach { e -> e.questions.forEach { q ->
                if (q.image.startsWith("/")) {
                    val src = java.io.File(q.image)
                    if (src.exists()) {
                        val dst = java.io.File(dir, src.name)
                        if (!dst.exists()) src.copyTo(dst)
                        q.image = src.name; changed = true
                    }
                } } }
        } catch (_: Exception) { }
        if (changed) save()
    }

    /** true لو التحميل فشل في آخر تشغيل (والنسخة الأصلية محفوظة تحت المفتاح data_corrupt) */
    var loadFailed = false
        private set

    fun save() {
        val sbind = JSONObject()
        settings.servantSubject.forEach { (k, v) -> sbind.put(k, v) }
        val o = JSONObject().put("settings", JSONObject()
            .put("compName", settings.compName).put("pin", settings.pin)
            .put("season", settings.seasonName)
            .put("coverNote", settings.coverNote)
            .put("subjects", JSONArray(settings.subjects)).put("servants", JSONArray(settings.servants))
            .put("sbind", sbind))
            .put("entries", JSONArray(entries.map { it.toJson() }))
            .put("stages", JSONArray(stages.map { it.toJson() }))
            .put("matchDefs", JSONArray(matches.map { it.toJson() }))
            .put("sections", JSONArray(sections.map { it.toJson() }))
            .put("admins", JSONArray(admins.map { it.toJson() }))
            .put("schema", SCHEMA)
        sp.edit().putString("data", o.toString()).apply()
        try { onSaved?.invoke() } catch (_: Exception) { }
    }

    /** بيتنادى بعد كل حفظ — منه بتبدأ المزامنة التلقائية (الأدمن ينشر / الخادم يبعت أسئلته) */
    var onSaved: (() -> Unit)? = null

    /* ===== النسخ الاحتياطية الأوتوماتيكية =====
       بتتحفظ كملفات في فولدر backups (مش جوه SharedPreferences) —
       عشان كل نسخة كانت بتتضاف على نفس الملف وتكبّره 11 مرة وتبطّأ فتح التطبيق */
    private const val HIST_MAX = 10
    private const val OLD_HIST_KEY = "backup_history"

    private fun backupDir(c: Context) = java.io.File(c.filesDir, "backups").apply { mkdirs() }

    private fun backupFiles(c: Context): List<java.io.File> =
        (backupDir(c).listFiles { f -> f.name.startsWith("b_") && f.name.endsWith(".json") }
            ?: emptyArray<java.io.File>()).sortedByDescending { it.name }

    /* b_20261125_124400.json  ←→  2026-11-25 12:44 */
    private fun backupLabel(n: String): String {
        val d = n.removePrefix("b_").removeSuffix(".json")
        return if (d.length >= 13 && d[8] == '_')
            d.substring(0, 4) + "-" + d.substring(4, 6) + "-" + d.substring(6, 8) + " " +
                d.substring(9, 11) + ":" + d.substring(11, 13)
        else d
    }

    private fun pruneBackups(c: Context) {
        backupFiles(c).drop(HIST_MAX).forEach { try { it.delete() } catch (_: Exception) { } }
    }

    /* نقل النسخ القديمة اللي كانت متخزنة جوه SharedPreferences لملفات (مرة واحدة) */
    private fun migrateOldBackupHistory(c: Context) {
        try {
            val raw = sp.getString(OLD_HIST_KEY, null) ?: return
            val arr = JSONArray(raw)
            val dir = backupDir(c)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val at = o.optString("at")
                val json = o.optString("json")
                if (json.isBlank()) continue
                val digits = at.filter { it.isDigit() }
                val name = if (digits.length >= 12)
                    "b_" + digits.substring(0, 8) + "_" + digits.substring(8, 12) + "00.json"
                else "b_old_" + i + ".json"
                val f = java.io.File(dir, name)
                if (!f.exists()) f.writeText(json, Charsets.UTF_8)
            }
            pruneBackups(c)
            sp.edit().remove(OLD_HIST_KEY).apply()
        } catch (_: Exception) { }
    }

    fun autoBackup(c: Context): Boolean {
        try {
            val cur = sp.getString("data", "") ?: ""
            if (cur.isBlank()) return false
            val files = backupFiles(c)
            if (files.isNotEmpty() && files[0].readText(Charsets.UTF_8) == cur) return false
            val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US)
                .format(java.util.Date())
            val tmp = java.io.File(backupDir(c), "tmp_backup.part")
            tmp.writeText(cur, Charsets.UTF_8)
            if (!tmp.renameTo(java.io.File(backupDir(c), "b_$stamp.json"))) { tmp.delete(); return false }
            pruneBackups(c)
            return true
        } catch (_: Exception) { return false }
    }

    fun history(): List<Pair<String, String>> {
        val c = appCtx ?: return emptyList()
        val out = ArrayList<Pair<String, String>>()
        try {
            backupFiles(c).forEach { f -> out.add(backupLabel(f.name) to f.readText(Charsets.UTF_8)) }
        } catch (_: Exception) { }
        return out
    }

    /* ===== 🔐 حماية رمز الأدمن من التخمين =====
       5 محاولات غلط = إيقاف (30 ثانية ثم بيتضاعف لحد 10 دقايق) — محفوظ على الجهاز
       فمش بيتصفّر بقفل الشاشة وفتحها من جديد، ومشترك بين شاشة الدخول وشاشة الاستيراد */
    private const val SP_LOCK = "mqs_lock"

    fun pinLockLeftMs(): Long {
        val c = appCtx ?: return 0L
        val until = c.getSharedPreferences(SP_LOCK, Context.MODE_PRIVATE).getLong("until", 0L)
        return maxOf(0L, until - System.currentTimeMillis())
    }

    /** بتتنادى عند رمز غلط — بترجّع رقم المحاولة (5 = اتقفل مؤقتاً) */
    fun pinFailed(): Int {
        val c = appCtx ?: return 1
        val p = c.getSharedPreferences(SP_LOCK, Context.MODE_PRIVATE)
        val f = p.getInt("fails", 0) + 1
        val e = p.edit()
        if (f >= 5) {
            val rounds = p.getInt("rounds", 0)
            val secs = minOf(600L, 30L shl minOf(rounds, 5))
            e.putInt("fails", 0).putInt("rounds", rounds + 1)
                .putLong("until", System.currentTimeMillis() + secs * 1000L)
        } else e.putInt("fails", f)
        e.apply()
        return f
    }

    /** بتتنادى لما رمز أدمن يتأكد صح بس (مش لدخول خادم عادي) */
    fun pinSucceeded() {
        appCtx?.getSharedPreferences(SP_LOCK, Context.MODE_PRIVATE)?.edit()?.clear()?.apply()
    }

    /* ===== دور الجلسة: أدمن ولا خادم عادي + ذاكرة الشاشة الرئيسية ===== */
    private var appCtx: Context? = null
    private const val SP_SESSION = "mqs_session"

    /* الأدمن = اللي دخل بكود PIN. أي حد تاني = خادم عادي (عرض بس) */
    fun isAdminSession(): Boolean = Session.adminRole.isNotBlank()
    fun isServantSession(): Boolean = !isAdminSession()

    /* الخادم العادي ميتفتحلوش الماتش للتعديل — الاعتماد والتعديل للأدمن بس */
    fun canEditMatch(): Boolean = isAdminSession()

    /* المواد المسموح للجلسة الحالية يشوفها:
       null = كل حاجة (أدمن) — ولو خادم = قايمة فيها مادته بس، ميشوفش غيرها */
    fun visibleSubjects(): List<String>? {
        if (isAdminSession()) return null
        val s = Session.subject.trim()
        return if (s.isEmpty()) emptyList() else listOf(s)
    }

    /* آخر خادم دخل + آخر ماتش اتفتح — عشان شاشة الخادم تفتح على طول */
    fun lastServant(): String {
        val c = appCtx ?: return ""
        return c.getSharedPreferences(SP_SESSION, Context.MODE_PRIVATE)
            .getString("servant", "") ?: ""
    }

    fun rememberServant(name: String) {
        val c = appCtx ?: return
        c.getSharedPreferences(SP_SESSION, Context.MODE_PRIVATE)
            .edit().putString("servant", name).apply()
    }

    fun lastMatchId(): String {
        val c = appCtx ?: return ""
        return c.getSharedPreferences(SP_SESSION, Context.MODE_PRIVATE)
            .getString("lastMatch", "") ?: ""
    }

    fun rememberMatch(id: String) {
        val c = appCtx ?: return
        c.getSharedPreferences(SP_SESSION, Context.MODE_PRIVATE)
            .edit().putString("lastMatch", id).apply()
    }

    /* عدادات شاشة الخادم: كتب كام في كل فقرة من الماتش */
    fun servantCount(matchId: String, servantName: String, sectionId: String): Int =
        entries.filter { it.name.trim() == servantName.trim() }
            .sumOf { e -> e.questions.count { it.matchId == matchId && it.sectionId == sectionId } }

    fun servantCountAll(matchId: String, servantName: String): Int =
        entries.filter { it.name.trim() == servantName.trim() }
            .sumOf { e -> e.questions.count { it.matchId == matchId } }

    /* إجمالي أسئلة الخادم في كل الماتشات — الكارت الشخصي في الصفحة الرئيسية */
    fun servantTotal(servantName: String): Int =
        entries.filter { it.name.trim() == servantName.trim() }.sumOf { it.questions.size }

    /* أول ماتش لسه ناقص فيه أسئلة مادة معينة — عشان مساحة الخادم تفتح عليه علطول
       (بحسب حصة الخادم بس — فقرات الأدمن مش بتُحسب عليه) */
    fun firstOpenMatch(subject: String, servantName: String): String {
        if (matches.isEmpty()) return ""
        fun missing(mid: String): Int = sections.sumOf { s ->
            if (s.only.isEmpty() || subject in s.only)
                maxOf(0, servantNeed(s, subject) - servantCount(mid, servantName, s.id)) else 0 }
        val last = lastMatchId()
        if (matches.any { it.id == last } && missing(last) > 0) return last
        return matches.firstOrNull { missing(it.id) > 0 }?.id ?: matches[0].id
    }

    /* ===== ربط الخادم بالمادة =====
       الترتيب: الربط المحفوظ ← الربط المعتمد للأسماء الأساسية (بيعمله لوحده لو ضاع)
       ← آخر مادة الخادم كتب بيها — عشان عمره ما تظهرله «مفيش مادة مربوطة باسمك» غلط */
    fun subjectOf(name: String): String? {
        val k = name.trim()
        settings.servantSubject[k]?.let { return it }
        DEFAULT_BINDINGS[k]?.let { d ->
            if (settings.servants.any { it.trim() == k }) {
                settings.servantSubject[k] = d; save(); return d
            }
        }
        return entries.find { it.name.trim() == k }?.subject?.takeIf { it.isNotBlank() }
    }

    fun assignSubject(name: String, subject: String?) {
        val k = name.trim()
        if (subject == null) settings.servantSubject.remove(k)
        else settings.servantSubject[k] = subject
        val list = entries.filter { it.name.trim() == k }
        if (subject == null) list.forEach { it.subject = "" }
        else if (list.isEmpty()) entries.add(Entry(uid(), name, subject))
        else list.forEach { it.subject = subject }
        save()
    }

    fun moveEntryToAssigned(e: Entry): Boolean {
        val target = subjectOf(e.name) ?: return false
        if (e.subject == target) return false
        e.subject = target; return true
    }

    fun mismatchedEntries(): List<Entry> =
        entries.filter { e ->
            val t = subjectOf(e.name)
            t != null && t.isNotBlank() && e.subject != t }

    fun unassignedServants(): List<String> =
        settings.servants.filter { subjectOf(it) == null }

    fun servantsOf(subject: String): List<String> =
        settings.servants.filter { subjectOf(it) == subject }

    fun autoAssignFromEntries(): Int {
        var n = 0
        unassignedServants().forEach { name ->
            val subs = entries.filter { it.name.trim() == name.trim() }
                .map { it.subject }.filter { it.isNotBlank() }
                .groupingBy { it }.eachCount()
            val best = subs.maxByOrNull { it.value }?.key
            if (best != null) { assignSubject(name, best); n++ }
        }
        return n
    }

    /* ===== مسح الأسئلة ===== */
    fun clearAllQuestions(): Int {
        var n = 0
        entries.forEach { n += it.questions.size; it.questions.clear() }
        entries.removeAll { it.questions.isEmpty() }
        save()
        return n
    }

    fun clearMatch(mid: String): Int {
        var n = 0
        entries.forEach { e ->
            val before = e.questions.size
            e.questions.removeAll { it.matchId == mid }
            n += before - e.questions.size
        }
        entries.removeAll { it.questions.isEmpty() }
        save()
        return n
    }

    /* ===== الأسئلة التجريبية — 64 سؤال معتمد يغطوا كل الفقرات ===== */
    private const val KEY_DEMO_SEEDED = "demo_seeded_14"
    /** هل اتزرع الماتش التجريبي قبل كده؟ (عشان ما نرجعش نزرعه لو المستخدم مسح أسئلته بنفسه) */
    private fun demoSeedDone() = sp.getBoolean(KEY_DEMO_SEEDED, false)
    private fun markDemoSeeded() { sp.edit().putBoolean(KEY_DEMO_SEEDED, true).apply() }

        private fun ensureDemoMatch(): MatchDef? {
        val stage = stages.firstOrNull()
        if (stage == null) return null
        val existing = matches.find { it.name.contains("تجريبي") }
        if (existing != null) return existing
        val m = MatchDef(uid(), stage.id, "🎬 ماتش تجريبي — عرض كامل").apply {
            teamR = "فريق الرجاء"
            teamL = "فريق الإيمان"
        }
        matches.add(m)
        return m
    }

    private fun seedDemoQuestions(target: MatchDef? = null) {
        val m = target
            ?: ensureDemoMatch()
            ?: matches.find { it.name.contains("ابتدائي") }
            ?: matches.firstOrNull()
            ?: return
        val mid = m.id

        /* 🧹 الماتش التجريبي بس: نمسح أسئلته القديمة الأول عشان مايتكرروش لو اتعاد الزرع */
        if (m.name.contains("تجريبي"))
            entries.forEach { e -> e.questions.removeAll { it.matchId == mid } }

        /* نربط أسماء المواد التجريبية بالمواد الفعلية عند المستخدم — عشان تظهر فعلاً في العرض
           حتى لو غيّر اسم «كتاب مقدس» أو أي مادة */
        val subs = settings.subjects
        fun keyOf(n: String) = n.replace("؟", "").replace("?", "").replace(" ", "")
        fun realSubject(sub: String): String? = when {
            subs.contains(sub) -> sub
            sub == "كتاب مقدس" && subs.contains(BIBLE) -> BIBLE
            sub == BIBLE && subs.contains("كتاب مقدس") -> "كتاب مقدس"
            else -> subs.firstOrNull { keyOf(it) == keyOf(sub) }
        }

        fun ent(sub: String): Entry {
            val nm = "أسئلة تجريبية"
            return entries.find { it.name == nm && it.subject == sub }
                ?: Entry(uid(), nm, sub).also { entries.add(it) }
        }
        fun fill(sub: String, sec: String, q: String, ans: String) {
            val real = realSubject(sub) ?: return
            val s = sections.find { it.name == sec } ?: return
            ent(real).questions.add(Question("subject", m.stageId, mid, s.id, s.name,
                "fill", q, mutableListOf("", "", "", ""), -1, ans, "approved", "", "تجريبي"))
        }
        fun mc(sub: String, sec: String, q: String, o: List<String>, c: Int) {
            val real = realSubject(sub) ?: return
            val s = sections.find { it.name == sec } ?: return
            ent(real).questions.add(Question("subject", m.stageId, mid, s.id, s.name,
                "mc", q, o.toMutableList(), c, o[c], "approved", "", "تجريبي"))
        }

        /* ⚡ سؤال السرعة */
        mc("معلومات عامة", "سؤال السرعة", "ما أول كلمة في إنجيل يوحنا؟",
            listOf("في البداية", "الحكمة", "المجد", "النور"), 0)

        /* كتاب مقدس */
        mc("كتاب مقدس", "المعلومات والمعرفة", "مين كتب سفر التكوين؟",
            listOf("موسى", "داود", "بولس", "بطرس"), 0)
        mc("كتاب مقدس", "المعلومات والمعرفة", "كم عدد وصايا موسى؟",
            listOf("7", "10", "12", "14"), 1)
        fill("كتاب مقدس", "ضربات الجزاء", "مين هو أول إنسان خلق؟", "آدم")
        fill("كتاب مقدس", "تحت الضغط", "كم عدد أيام الخلق؟", "6")
        fill("كتاب مقدس", "عجلة الحظ", "مين بنى الفلك؟", "نوح")
        mc("كتاب مقدس", "عجلة الحظ", "كم عدد الأوصياء؟",
            listOf("10", "11", "12", "13"), 2)
        fill("كتاب مقدس", "عجلة الحظ", "مين هو نبي بطن الحوت؟", "يونان")
        mc("كتاب مقدس", "عجلة الحظ", "ما أول كتاب في الكتاب المقدس؟",
            listOf("التكوين", "الخروج", "المزامير", "الرؤيا"), 0)
        fill("كتاب مقدس", "ما هذا؟", "لغز: اتكتب على حجرين ومتخزن في تابوت — إيه هو؟", "الوصايا العشر")

        /* اجبية */
        mc("اجبية", "المعلومات والمعرفة", "مين هو ابن يعقوب المفضل؟",
            listOf("روبين", "يوسف", "يهوذا", "لاوي"), 1)
        mc("اجبية", "المعلومات والمعرفة", "مين أطول إنسان عاش في الكتاب؟",
            listOf("متى", "متوشالح", "هنوك", "نوح"), 1)
        fill("اجبية", "ضربات الجزاء", "مين القوي اللي شال بوابات غزة؟", "شمشون")
        fill("اجبية", "تحت الضغط", "كم عدد الإنجيل الكنسية؟", "4")
        fill("اجبية", "عجلة الحظ", "مين اللي حلمن سبع سنين خصب وسبع جدب؟", "يوسف")
        mc("اجبية", "عجلة الحظ", "ما أطول سفر في الكتاب المقدس؟",
            listOf("التكوين", "المزامير", "إشعياء", "الخروج"), 1)
        fill("اجبية", "عجلة الحظ", "مين هو النبي اللي مسح داود ملك؟", "صموئيل")
        mc("اجبية", "عجلة الحظ", "كم عدد أسفار التوراة؟",
            listOf("3", "4", "5", "6"), 2)
        fill("اجبية", "ما هذا؟", "لغز: بيت من غير سقف وشبابيك نور، والمسيح سكنه — إيه هو؟", "الكنيسة")

        /* عقيدة */
        mc("عقيدة", "المعلومات والمعرفة", "كم عدد أسرار الكنيسة؟",
            listOf("5", "6", "7", "8"), 2)
        mc("عقيدة", "المعلومات والمعرفة", "ما أول سر من أسرار الكنيسة؟",
            listOf("الميرون", "المعمودية", "التوبة", "التناول"), 1)
        fill("عقيدة", "ضربات الجزاء", "كم عدد أقانيم الثالوث القدوس؟", "3")
        fill("عقيدة", "تحت الضغط", "مين هو ثالث أقنوم في الثالوث؟", "الروح القدس")
        fill("عقيدة", "عجلة الحظ", "مين كتب معظم رسائل العهد الجديد؟", "بولس الرسول")
        mc("عقيدة", "عجلة الحظ", "ما هو السر اللي بيتم فيه جسد ودم المسيح؟",
            listOf("الزيتون", "التناول", "الاعتراف", "الزيارة"), 1)
        fill("عقيدة", "ما هذا؟", "لغز: صخرة بنى المسيح عليها كنيسته — مين هو؟", "بطرس")

        /* تاريخ كنيسة */
        mc("تاريخ كنيسة", "المعلومات والمعرفة", "أين تأسست أول مدرسة لاهوتية مسيحية؟",
            listOf("أنطاكية", "الإسكندرية", "روما", "أورشليم"), 1)
        fill("تاريخ كنيسة", "المعلومات والمعرفة", "في أي سنة استقلت مصر؟", "1952")
        fill("تاريخ كنيسة", "ضربات الجزاء", "مين البابا المعروف بالعمود المثبت؟", "أثناسيوس الرسولي")
        fill("تاريخ كنيسة", "تحت الضغط", "مين بنى أهرامات الجيزة؟", "الفراعنة")
        fill("تاريخ كنيسة", "عجلة الحظ", "مين هو مؤسس الرهبنة في العالم؟", "الأنبا أنطونيوس")
        mc("تاريخ كنيسة", "عجلة الحظ", "مين أول بطريرك للكنيسة الإسكندرية؟",
            listOf("مار مرقس", "أثناسيوس", "كيرلس", "دميانة"), 0)
        fill("تاريخ كنيسة", "عجلة الحظ", "الكنيسة القبطية اتأسست في أي قرن؟", "الأول")
        mc("تاريخ كنيسة", "عجلة الحظ", "كم عدد المجامع المسكونية؟",
            listOf("2", "3", "4", "5"), 1)
        fill("تاريخ كنيسة", "ما هذا؟", "لغز: صليب على قبة ووحش على جبل — إيه المكان؟", "دير الأنبا أنطونيوس")

        /* تراث قبطي */
        mc("تراث قبطي", "المعلومات والمعرفة", "من هو أبو الشهداء؟",
            listOf("مار جرجس", "مار مرقس", "مار منصا", "الأنبا أنطونيوس"), 1)
        fill("تراث قبطي", "المعلومات والمعرفة", "ما اسم أول شهر قبطي؟", "توت")
        fill("تراث قبطي", "ضربات الجزاء", "كم عدد أشهر السنة القبطية؟", "12")
        fill("تراث قبطي", "تحت الضغط", "ما اسم الشهر اللي فيه عيد الميلاد؟", "كيهك")
        fill("تراث قبطي", "عجلة الحظ", "إيه هو التقويم اللي الكنيسة بتحسب بيه أعيادها؟", "القبطي")
        mc("تراث قبطي", "عجلة الحظ", "كم عدد أيام الشهر الصغير القبطي؟",
            listOf("3", "4", "5", "6"), 3)
        fill("تراث قبطي", "عجلة الحظ", "ما اسم آخر شهر قبطي؟", "مسرى")
        mc("تراث قبطي", "عجلة الحظ", "الشهر القبطي اللي فيه عيد النيروز؟",
            listOf("توت", "بابه", "هاتور", "كيهك"), 0)
        fill("تراث قبطي", "ما هذا؟", "لغز: بيت من وبر الجمل بناموا فيه في السفر — إيه هو؟", "الخيمة")

        /* معلومات عامة */
        mc("معلومات عامة", "المعلومات والمعرفة", "كم قارة في العالم؟",
            listOf("5", "6", "7", "8"), 2)
        fill("معلومات عامة", "المعلومات والمعرفة", "ما أطول نهر في العالم؟", "النيل")
        fill("معلومات عامة", "ضربات الجزاء", "ما عاصمة مصر؟", "القاهرة")
        mc("معلومات عامة", "تحت الضغط", "2 + 2 × 3 = ؟",
            listOf("8", "10", "6", "12"), 0)
        fill("معلومات عامة", "عجلة الحظ", "ما أكبر محيط في العالم؟", "المحيط الهادي")
        mc("معلومات عامة", "عجلة الحظ", "ما أكبر دولة في العالم؟",
            listOf("الصين", "روسيا", "أمريكا", "الهند"), 1)
        fill("معلومات عامة", "عجلة الحظ", "كم عدد ألوان قوس قزح؟", "7")
        mc("معلومات عامة", "عجلة الحظ", "ما أصغر دولة في العالم؟",
            listOf("موناكو", "الفاتيكان", "مالطا", "سنغافورة"), 1)
        fill("معلومات عامة", "ما هذا؟", "لغز: عندي أجنحة ومش بطير، وصفحات ومش مجلة — أنا إيه؟", "الكتاب")

        /* معلومات رياضية */
        mc("معلومات رياضية", "المعلومات والمعرفة", "كم لاعب في فريق كرة القدم؟",
            listOf("9", "10", "11", "12"), 2)
        fill("معلومات رياضية", "المعلومات والمعرفة", "كم دقيقة مدة الشوط في كرة القدم؟", "45")
        fill("معلومات رياضية", "ضربات الجزاء", "كم لاعب داخل ملعب فريق كرة السلة؟", "5")
        fill("معلومات رياضية", "تحت الضغط", "ما أسرع حيوان بري؟", "الفهد")
        fill("معلومات رياضية", "عجلة الحظ", "كم عدد أشواط مباراة كرة القدم؟", "2")
        mc("معلومات رياضية", "عجلة الحظ", "كم نقطة تساوي الرمية الحرة في السلة؟",
            listOf("1", "2", "3", "4"), 0)
        fill("معلومات رياضية", "عجلة الحظ", "كم لاعب في فريق الكرة الطائرة؟", "6")
        mc("معلومات رياضية", "عجلة الحظ", "كل قد إيه بيحصل كأس العالم؟",
            listOf("سنة", "سنتين", "4 سنين", "5 سنين"), 2)
        fill("معلومات رياضية", "ما هذا؟", "لغز: بيضرب بالرجل والدنيا بتصقفله — إيه هو؟", "كرة القدم")

        save()
    }

    /* ===== باقي الدوال ===== */
    fun snapshot(): String = sp.getString("data", "") ?: ""

    fun restore(json: String, c: Context): Boolean {
        if (json.isBlank()) return false
        try { JSONObject(json) } catch (_: Exception) { return false }
        val prev = sp.getString("data", null)
        sp.edit().putString("data", json).commit()
        init(c)
        if (loadFailed) {
            /* الملف سليم كـ JSON لكن مش بيانات التطبيق — نرجّع اللي كان موجود ومنضيعش حاجة */
            val e = sp.edit()
            if (prev == null) e.remove("data") else e.putString("data", prev)
            e.remove("data_corrupt").commit()
            init(c)
            return false
        }
        return true
    }

    /* أنواع الفقرات الثابتة — الخادم يلاقي فقرته بالنوع بتاعها بس:
       السرعة والمعلومات = اختيار • ضربات الجزاء وتحت الضغط = اكمل •
       عجلة الحظ = اختر أو اكمل • ما هذا؟ = صورة أو لغز (2 من كل مادة) */
    private fun buildDefaults(): List<SectionDef> {
        val all = settings.subjects.toList()
        return listOf(
            SectionDef(uid(), "سؤال السرعة", "⚡", "سؤال واحد — معلومات عامة — أسرع فريق يجاوب", 1, 1, 10, 0, false, true,
                listOf(MENTAL_OWNER), emptyList(), 0, 10, "mc", false),
            SectionDef(uid(), "المعلومات والمعرفة", "🧠", "14 سؤال — 2 من كل مادة", 2, 14, 10, 0, false, true, all,
                emptyList(), 0, 5, "mc", false),
            SectionDef(uid(), "ما هذا؟", "❓", "2 من كل مادة — سؤال بصورة أو لغز — 10 ثواني", 2, 2 * all.size, 10, 0, true, true,
                all, emptyList(), 0, 10, "img", false),
            SectionDef(uid(), "ضربات الجزاء", "⚽", "7 أسئلة — سؤال من كل مادة — أسرع زرار يجاوب", 1, 7, 10, 0, false, true, all,
                emptyList(), 0, 10, "fill", false),
            SectionDef(uid(), "تحت الضغط", "⏱️", "7 أسئلة — سؤال من كل مادة — 60 ثانية للفقرة كلها", 1, 7, 0, 60, false, true, all,
                emptyList(), 0, 10, "fill", false),
            SectionDef(uid(), "عجلة الحظ", "🎡", "32 سؤال — 4 من كل مجال (المواد + قدرات ذهنية)", 4, 32, 15, 0, false, true,
                all, listOf(MENTAL), 0, 20, "mix", false))
    }

    fun defaultSections() {
        sections.clear()
        sections.addAll(buildDefaults())
    }

    /* ترقية البيانات القديمة: أعداد الفقرات الجديدة + مجال قدرات ذهنية في العجلة (نفس الـ id عشان الأسئلة تفضل مربوطة) */
    private fun migrateV2() {
        fun key(n: String) = n.replace("؟", "").replace("?", "").replace(" ", "")
        buildDefaults().forEach { d ->
            val i = sections.indexOfFirst { key(it.name) == key(d.name) }
            if (i >= 0) sections[i] = d.copy(id = sections[i].id, locks = sections[i].locks)
            else sections.add(d)
        }
        save()
    }

    /* ترقية V5: فقرة «ما هذا؟» (الصورة/اللغز) بقت مفتوحة لكل المواد — كل خادم يكتب 2
       بنفس مطابقة الأسماء عشان الأسئلة القديمة تفضل مربوطة بفقراتها */
    private fun migrateV5() {
        fun key(n: String) = n.replace("؟", "").replace("?", "").replace(" ", "")
        buildDefaults().forEach { d ->
            val i = sections.indexOfFirst { key(it.name) == key(d.name) }
            if (i >= 0) sections[i] = sections[i].copy(
                qtype = d.qtype, adminOnly = d.adminOnly, only = d.only,
                desc = d.desc, perSubject = d.perSubject, totalTarget = d.totalTarget)
        }
        save()
    }

    /* ترقية V4: كل فقرة بتاخد نوع سؤالها الثابت — فقرة الصور بقت للأدمن بس.
       نفس مطابقة الأسماء بتاعة V2 عشان الأسئلة القديمة تفضل مربوطة بفقراتها */
    private fun migrateV4() {
        fun key(n: String) = n.replace("؟", "").replace("?", "").replace(" ", "")
        buildDefaults().forEach { d ->
            val i = sections.indexOfFirst { key(it.name) == key(d.name) }
            if (i >= 0) sections[i] = sections[i].copy(qtype = d.qtype, adminOnly = d.adminOnly)
        }
        save()
    }

    /* ترقية V3: طاقم الخدام الجديد + ربط المواد + حساب الأدمن الفرعي + نقاط الفقرات */
    private fun migrateV3() {
        val old = settings.servants.toList()
        settings.servants = DEFAULT_SERVANTS.toMutableList()
        old.filter { it.trim() !in settings.servants && OLD_DEMO_SERVANTS.none { d -> d == it.trim() } }
            .forEach { settings.servants.add(it) }
        DEFAULT_BINDINGS.forEach { (n, s) ->
            if (!settings.servantSubject.containsKey(n)) settings.servantSubject[n] = s }
        seedAdmins()
        /* نقاط الفقرات الموجودة تتظبط على القيم الجديدة — التايمرات والإعدادات زي ما هي */
        fun key(n: String) = n.replace("؟", "").replace("?", "").replace(" ", "")
        buildDefaults().forEach { d ->
            val i = sections.indexOfFirst { key(it.name) == key(d.name) }
            if (i >= 0) sections[i] = sections[i].copy(pts = d.pts)
        }
        save()
    }

    /* تظبير أسماء الطاقم — بتشتغل دايماً وآمنة على التكرار: بصلح أسماء نسخ قديمة فيها أخطاء مطبعية */
    private fun fixServantNames() {
        val renames = mapOf("جلاء سمير" to "نجلاء سمير", "سامح" to "سامح تراث", "ايمين" to "ايمن")
        var touched = false
        val fixedServants = settings.servants.map { renames[it.trim()] ?: it }.toMutableList()
        if (fixedServants != settings.servants) { settings.servants = fixedServants; touched = true }
        val fixedBind = linkedMapOf<String, String>()
        settings.servantSubject.forEach { (k, v) -> fixedBind[renames[k.trim()] ?: k.trim()] = v }
        if (fixedBind != settings.servantSubject) {
            settings.servantSubject.clear(); settings.servantSubject.putAll(fixedBind); touched = true }
        entries.forEach { e -> renames[e.name.trim()]?.let { e.name = it; touched = true } }
        admins.forEach { a -> renames[a.name.trim()]?.let { a.name = it; touched = true } }
        if (touched) save()
    }

    /* حسابات الأدمن — نسيم سمير أدمن فرعي بدون رمز افتراضي.
       الأدمن الرئيسي هو اللي يحددله رمزه من شاشة «الأدمن الفرعي». */
    private fun seedAdmins() {
        if (admins.none { it.name == "نسيم سمير" }) {
            val a = AdminAccount("نسيم سمير", "")
            a.canQuestions = true; a.canReview = true; a.canMatches = true; a.canStages = true
            admins.add(a)
        }
    }

    /* مين بيكتب في الفقرة دي */
    fun sectionSubjects(sec: SectionDef): List<String> =
        if (sec.only.isEmpty()) settings.subjects.toList()
        else sec.only.filter { settings.subjects.contains(it) }

    /* المطلوب من مادة في فقرة: العدد العادي + مجالات إضافية (قدرات ذهنية) لخدام معلومات عامة */
    fun sectionNeed(sec: SectionDef, subject: String): Int {
        var n = if (sectionSubjects(sec).contains(subject)) sec.perSubject else 0
        if (subject == MENTAL_OWNER && settings.subjects.contains(MENTAL_OWNER)) n += sec.perSubject * sec.domains.size
        return n
    }

    /* ═══ أنواع الفقرات والقفل ═══
       كل فقرة ليها نوع سؤال ثابت — الخادم يكتب بنوع فقرته هو بس،
       وفقرة الصور (ما هذا؟) كل خادم يكتب حصته منها،
       والفقرة اللي أسئلتها مش كاملة تفضل مقفولة على العرض. */
    fun qtypeLabel(qt: String): String = when (qt) {
        "fill" -> "أكمل"
        "mix" -> "اختر أو أكمل"
        "img" -> "أكمل مع صورة"
        else -> "اختيار من متعدد"
    }

    /* المطلوب من خادم المادة في الفقرة — فقرات الأدمن (الصور) مش في حصته */
    fun servantNeed(sec: SectionDef, subject: String): Int =
        if (sec.adminOnly) 0 else sectionNeed(sec, subject)

    /* فقرات الخادم في مادته — من غير فقرات الأدمن خالص */
    fun servantSections(subject: String): List<SectionDef> =
        sections.filter { !it.adminOnly && (it.only.isEmpty() || subject in it.only) }

    /* الناقص في فقرة من الماتش (مجموع حصص كل المواد فيها) */
    fun sectionMissing(matchId: String, sec: SectionDef): Int {
        val have = sectionReadiness(matchId, sec.id)
        return sectionSubjects(sec).sumOf { s ->
            maxOf(0, sectionNeed(sec, s) - (have[s] ?: 0)) }
    }

    /* الفقرة مقفولة على العرض لحد ما كل حصص المواد فيها تتكتب */
    fun sectionLocked(matchId: String, sec: SectionDef): Boolean =
        sectionMissing(matchId, sec) > 0

    /* المطلوب من مادة في الماتش كله */
    fun subjectNeed(subject: String): Int = sections.sumOf { sectionNeed(it, subject) }

    fun expectedPerMatch(): Int = settings.subjects.sumOf { subjectNeed(it) }

    /* مجالات العجلة اللي بتظهر في العرض: المواد + قدرات ذهنية */
    fun wheelSubjects(): List<String> = settings.subjects + MENTAL

    /* المادة الحقيقية اللي أسئلة المجال ده متخزنة تحتها */
    fun realSubject(display: String): String = if (display == MENTAL) MENTAL_OWNER else display

    fun stageById(id: String) = stages.find { it.id == id }
    fun matchById(id: String) = matches.find { it.id == id }
    fun sectionById(id: String) = sections.find { it.id == id }
    fun entryFor(name: String, subject: String) =
        entries.find { it.name.trim() == name.trim() && it.subject == subject }

    /* ═══ مارك مجدي = الأدمن الرئيسي الوحيد — بيدخل أي مادة براحته ═══ */
    fun isMainAdmin(name: String): Boolean = name.trim() == MAIN_ADMIN

    /* مين اللي ضاف أسئلة المادة دي في الماتش — عشان الاسم يتكتب فوق المادة */
    fun addedBy(matchId: String, subject: String): List<String> =
        entries.filter { it.subject == subject }
            .flatMap { e -> e.questions.filter { it.matchId == matchId }.map { e.name } }
            .distinct()

    fun addedByAll(matchId: String): List<String> =
        entries.flatMap { e -> e.questions.filter { it.matchId == matchId }.map { e.name } }.distinct()

    /* نقاط الإجابة الصح في الفقرة — من إعدادات الأدمن (0 أو فاضية = 10) */
    fun sectionPts(secId: String?): Int =
        sections.find { it.id == secId }?.pts?.takeIf { it > 0 } ?: 10

    fun adminByPin(pin: String): String? {
        /* رمز فاضي عمره ما يفتح أي حساب — مهم بعد إلغاء الرموز الافتراضية */
        if (pin.isBlank()) return null
        if (settings.pin.isNotBlank() && pin == settings.pin) return "root"
        admins.find { it.pin.isNotBlank() && it.pin == pin }?.let { return it.name }
        return null
    }
    fun adminByName(n: String): AdminAccount? = admins.find { it.name == n }

    /* ═══ بوابة الأدمن — قواعد فتح اللوحة ═══
       • الرمز الرئيسي (settings.pin) يفتح اللوحة الرئيسية — لمارك مجدي وحده
       • رمز الأدمن الفرعي يفتح لصاحبه هو بس — كل واحد بيدخل برمزه اللي الرئيسي فتحهوله
       الناتج: (اتفتحت؟) ومعاها الدور لو فتحت، أو رسالة غلطة واضحة لو لأ */
    fun gateTry(pin: String, forName: String): Pair<Boolean, String> {
        if (pin.isBlank()) return false to "اكتب الرمز الأول"
        if (pin == settings.pin)
            return if (isMainAdmin(forName)) true to "root"
            else false to "🔒 الرمز ده بتاع اللوحة الرئيسية — للأدمن الرئيسي مارك مجدي بس"
        val acc = admins.find { it.pin == pin } ?: return false to "الرمز غلط ⚠️ حاول تاني"
        return if (acc.name.trim() == forName.trim()) true to acc.name
        else false to "🛡 الرمز ده مسجّل باسم أ/ " + acc.name + " — كل واحد بيدخل برمزه هو"
    }
    fun isRoot() = Session.adminRole == "root"
    /* الأدمن الرئيسي (مارك) — الوحيد اللي ليه فقرات الأدمن وكل المواد؛ الفرعي بيكتب كخادم في مادته */
    fun isBossSession() = isRoot() || isMainAdmin(Session.name)
    /* أسماء الصلاحيات الممنوحة للأدمن الفرعي الحالي — للعرض في شريط الوضع */
    fun adminPermLabels(): List<String> {
        val a = adminByName(Session.adminRole) ?: return emptyList()
        val out = mutableListOf<String>()
        if (a.canServants) out.add("الخدام"); if (a.canStages) out.add("المراحل")
        if (a.canMatches) out.add("الماتشات"); if (a.canQuestions) out.add("الأسئلة")
        if (a.canReview) out.add("الاعتماد"); if (a.canImport) out.add("متابعة الماتشات")
        if (a.canLogo) out.add("الشعار"); if (a.canPin) out.add("الأدمن الفرعي")
        if (a.canExport) out.add("العرض والتصدير")
        if (a.canTeams) out.add("الفرق"); if (a.canRegs) out.add("التسجيلات")
        return out
    }
    fun can(key: String): Boolean {
        if (isRoot()) return true
        val a = adminByName(Session.adminRole) ?: return false
        return when (key) {
            "servants" -> a.canServants; "stages" -> a.canStages
            "matches" -> a.canMatches; "questions" -> a.canQuestions
            "review" -> a.canReview
            "import" -> a.canImport; "logo" -> a.canLogo
            "pin" -> a.canPin; "export" -> a.canExport
            "teams" -> a.canTeams; "regs" -> a.canRegs
            else -> false
        }
    }

    fun matchItems(matchId: String, includePending: Boolean = false): List<MatchItem> {
        val out = mutableListOf<MatchItem>()
        fun ok(q: Question) =
            if (includePending) q.status != "rejected"
            else q.status != "rejected" && q.status != "reviewed" && q.status != "new"
        sections.forEach { sec ->
            entries.forEach { e -> e.questions.filter { it.matchId == matchId && it.sectionId == sec.id && it.cat == BIBLE && ok(it) }
                .forEach { q -> out.add(MatchItem(BIBLE, q.section, q.type, e.name, q.q, q.opts, q.c, q.answer, q.image, q.domain)) } }
            settings.subjects.forEach { s ->
                entries.filter { it.subject == s }.forEach { e ->
                    e.questions.filter { it.matchId == matchId && it.sectionId == sec.id && it.cat != BIBLE && ok(it) }
                        .forEach { q -> out.add(MatchItem(s, q.section, q.type, e.name, q.q, q.opts, q.c, q.answer, q.image, q.domain)) } } }
        }
        return out
    }

    fun matchStatus(matchId: String): MutableMap<String, Int> {
        val m = LinkedHashMap<String, Int>()
        m["new"] = 0; m["reviewed"] = 0; m["approved"] = 0; m["rejected"] = 0
        entries.forEach { e -> e.questions.filter { it.matchId == matchId }
            .forEach { if (m.containsKey(it.status)) m[it.status] = m[it.status]!! + 1 } }
        return m
    }

    /* ═══ 📜 سجل الاستيراد — كل ملف أسئلة وصل من خادم بيتسجل هنا باسمه ووقته
       وكل حاجة عملها (جديد • معدّل • محذوف • صور) — عشان شاشة عرض الخدام ═══ */
    class ImportRec(val at: Long, val from: String, val added: Int,
                    val updated: Int, val removed: Int, val imgs: Int)

    private val importLog = mutableListOf<ImportRec>()
    private const val IMPORT_KEY = "mqs_import_log"
    private const val IMPORT_MAX = 80

    /** تسجيل عملية استيراد في السجل — بيتنادى تلقائياً من SyncPackage عند وصول ملف أسئلة */
    fun logImport(from: String, added: Int, updated: Int, removed: Int, imgs: Int) {
        if (added == 0 && updated == 0 && removed == 0 && imgs == 0) return
        importLog.add(0, ImportRec(System.currentTimeMillis(), from.trim(), added, updated, removed, imgs))
        while (importLog.size > IMPORT_MAX) importLog.removeAt(importLog.size - 1)
        saveImportLog()
    }

    /** السجل جاهز للعرض — الأحدث الأول */
    fun importHistory(): List<ImportRec> = importLog.toList()

    /** آخر مرة وصل فيها ملف من خادم معين (0 = عمره ما بعت) */
    fun lastImportAt(name: String): Long =
        importLog.firstOrNull { it.from.equals(name.trim(), ignoreCase = true) }?.at ?: 0L

    private fun saveImportLog() {
        try {
            val arr = org.json.JSONArray()
            importLog.forEach { r ->
                arr.put(org.json.JSONObject().put("at", r.at).put("from", r.from)
                    .put("a", r.added).put("u", r.updated).put("d", r.removed).put("i", r.imgs))
            }
            sp.edit().putString(IMPORT_KEY, arr.toString()).apply()
        } catch (_: Exception) { }
    }

    private fun loadImportLog() {
        importLog.clear()
        try {
            val arr = org.json.JSONArray(sp.getString(IMPORT_KEY, "") ?: "")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                importLog.add(ImportRec(o.optLong("at"), o.optString("from"),
                    o.optInt("a"), o.optInt("u"), o.optInt("d"), o.optInt("i")))
            }
        } catch (_: Exception) { }
    }

    fun readiness(matchId: String): Pair<Int, MutableMap<String, Int>> {
        var bible = 0
        val per = LinkedHashMap<String, Int>()
        settings.subjects.forEach { per[it] = 0 }
        entries.forEach { e -> e.questions.filter { it.matchId == matchId }.forEach { q ->
            if (q.cat == BIBLE) bible++
            else if (per.containsKey(e.subject)) per[e.subject] = per[e.subject]!! + 1 } }
        return bible to per
    }

    fun sectionReadiness(matchId: String, sectionId: String): MutableMap<String, Int> {
        val per = LinkedHashMap<String, Int>()
        settings.subjects.forEach { per[it] = 0 }
        entries.forEach { e -> e.questions.filter { it.matchId == matchId && it.sectionId == sectionId }
            .forEach { if (per.containsKey(e.subject)) per[e.subject] = per[e.subject]!! + 1 } }
        return per
    }
}

class QDraft(var section: String = "", var type: String = "mc", var q: String = "",
             val opts: MutableList<String> = mutableListOf("", "", "", ""), var c: Int = -1,
             var answer: String = "")

object Session {
    var name = ""; var subject = ""; var stageId = ""; var matchId = ""; var sectionId = ""
    var adminRole = ""
    val team = mutableListOf<String>()
    val bible = mutableListOf<QDraft>()
    val subj = mutableListOf<QDraft>()
}
