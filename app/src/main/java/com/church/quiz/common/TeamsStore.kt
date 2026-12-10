package com.church.quiz.common

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * سجل الفرق — نظام الإقصاء (الخسران مش مكمل، اللي يكسب يكمل).
 *
 * بيتخزن في نفس SharedPreferences «mqs_teams» بتاعة شاشة الماتش عشان القايمة
 * المنسدلة «اختر من الفرق المحفوظة» في MatchSetupActivity تقرأ نفس القايمة.
 *   - teams_v1 : JSON array — {"n": اسم الفريق, "s": "in"/"out" (مستمر/خسران),
 *                "h": [ سجل كل ماتش: {"m": matchId, "mn": اسم الماتش,
 *                      "s": درجتي, "o": درجة الخصم, "on": اسم الخصم,
 *                      "r": "w"/"l"/"d", "t": وقت} ] }
 *   - names    : قايمة الأسماء البسيطة (الأحدث فوق) — نفس مفتاح MatchSetupActivity
 *
 * الدرجات بتتسجل تلقائياً لما الماتش يخلص (TeamsStore.recordResult من MatchPlayActivity)،
 * و«إعادة الماتش» آمنة: تسجيل نفس الماتش تاني بيستبدل أثره القديم مش بيهسب مرتين.
 */
object TeamsStore {

    /** سجل ماتش واحد لفريق */
    class Hist(val matchId: String, val matchName: String, val my: Int, val opp: Int,
               val oppName: String, val r: String, val ts: Long)

    /** فريق: الاسم + المرحلة + حالته + تاريخ ماتشاته */
    class Team(val name: String, val alive: Boolean, val hist: List<Hist>,
               val stageId: String = "") {
        val pts: Int get() = hist.sumOf { it.my }
        val games: Int get() = hist.size
        val wins: Int get() = hist.count { it.r == "w" }
        val losses: Int get() = hist.count { it.r == "l" }
    }

    /** عضو في الفريق: الاسم + رقم التليفون */
    class Member(val name: String, val phone: String, val relation: String = "")

    /** بيانات تسجيل الفريق: الأعضاء + أول مرة ولا اشترك قبل كده (0 لسه مختارش، 1 أول مرة، 2 اشترك قبل كده) */
    class Profile(val members: List<Member> = emptyList(), val firstTime: Int = 0, val seasons: String = "",
                  val leaderName: String = "", val leaderPhone: String = "")

    private fun pkey(name: String, stageId: String) = stageId + "|" + name.trim().lowercase()

    private fun loadProfiles(c: Context): JSONObject =
        try { JSONObject(p(c).getString("profiles_v1", "{}") ?: "{}") } catch (_: Exception) { JSONObject() }

    fun profileOf(c: Context, name: String, stageId: String): Profile {
        val o = loadProfiles(c).optJSONObject(pkey(name, stageId)) ?: return Profile()
        val ms = mutableListOf<Member>()
        val a = o.optJSONArray("m")
        if (a != null) for (i in 0 until a.length()) {
            val m = a.optJSONObject(i) ?: continue
            ms.add(Member(m.optString("n"), m.optString("p"), m.optString("r")))
        }
        return Profile(ms, o.optInt("f", 0), o.optString("x", ""), o.optString("ln", ""), o.optString("lp", ""))
    }

    fun saveProfile(c: Context, name: String, stageId: String, pr: Profile) {
        val all = loadProfiles(c)
        val a = JSONArray()
        pr.members.forEach { a.put(JSONObject().put("n", it.name).put("p", it.phone).put("r", it.relation)) }
        all.put(pkey(name, stageId), JSONObject().put("m", a).put("f", pr.firstTime).put("x", pr.seasons)
            .put("ln", pr.leaderName).put("lp", pr.leaderPhone))
        p(c).edit().putString("profiles_v1", all.toString()).apply()
    }

    private fun rekeyProfile(c: Context, oldName: String, oldSid: String, newName: String, newSid: String) {
        val all = loadProfiles(c)
        val ok = pkey(oldName, oldSid)
        val v = all.optJSONObject(ok) ?: return
        all.remove(ok); all.put(pkey(newName, newSid), v)
        p(c).edit().putString("profiles_v1", all.toString()).apply()
    }

    private fun p(c: Context) =
        c.applicationContext.getSharedPreferences("mqs_teams", Context.MODE_PRIVATE)

    /* ═══════════════ قراءة ═══════════════ */

    /** كل الفرق — بيجمع كمان أي أسماء اتكتبت من شاشة الماتش ولسه ملهاش سجل */
    fun all(c: Context): MutableList<Team> {
        val list = mutableListOf<Team>()
        try {
            val arr = JSONArray(p(c).getString("teams_v1", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val n = o.optString("n").trim()
                if (n.isEmpty()) continue
                val h = mutableListOf<Hist>()
                val ha = o.optJSONArray("h")
                if (ha != null) for (j in 0 until ha.length()) {
                    val e = ha.optJSONObject(j) ?: continue
                    h.add(Hist(e.optString("m"), e.optString("mn"), e.optInt("s"),
                        e.optInt("o"), e.optString("on"), e.optString("r", "d"), e.optLong("t")))
                }
                list.add(Team(n, o.optString("s", "in") != "out", h, o.optString("sid", "")))
            }
        } catch (_: Exception) { }
        /* أسماء اتسجلت من شاشة الماتش (rememberTeam) ومعدّيةش من هنا — نعرضها كفرق جديدة */
        val known = HashSet<String>()
        list.forEach { known.add(it.name.lowercase()) }
        val names = p(c).getString("names", "") ?: ""
        names.split("\n").filter { it.isNotBlank() }.forEach { raw ->
            val n = raw.trim()
            if (n.isNotEmpty() && !known.contains(n.lowercase())) {
                known.add(n.lowercase())
                list.add(Team(n, true, emptyList(), ""))
            }
        }
        return list
    }

    /** حالة الفريق: true = لسه مستمر / false = خسران ومش مكمل (أي اسم جديد = مستمر) */
    fun statusOf(c: Context, name: String): Boolean {
        val n = name.trim().lowercase()
        if (n.isEmpty()) return true
        all(c).forEach { if (it.name.lowercase() == n) return it.alive }
        return true
    }

    /**
     * نتيجة ماتش متسجل — (اسم الفايز، true لو الماتش خلص ومتسجل).
     * الفايز فاضي = تعادل 🤝. بيتقرا من سجل الفرق (recordResult بيسجله أول ما الماتش يخلص).
     */
    fun resultOf(c: Context, matchId: String): Pair<String, Boolean> {
        var any = false; var winner = ""
        all(c).forEach { t -> t.hist.forEach { h ->
            if (h.matchId == matchId) { any = true; if (h.r == "w") winner = t.name } } }
        return winner to any
    }

    /** مستوى الفريق: (المستوى = الانتصارات + 1، عدد الانتصارات) — كل فوز بينقّيه مستوى */
    fun levelOf(c: Context, name: String): Pair<Int, Int> {
        val n = name.trim().lowercase()
        if (n.isEmpty()) return 1 to 0
        all(c).forEach { if (it.name.lowercase() == n) return (it.wins + 1) to it.wins }
        return 1 to 0
    }

    /** لقب المستوى — رحلة الفريق من أول المسابقة لحد الكأس */
    fun levelTitle(lv: Int): String = when {
        lv >= 6 -> "الأسطورة"; lv >= 5 -> "البطل"; lv >= 4 -> "النجم"
        lv >= 3 -> "المحترف"; lv >= 2 -> "الصاعد"; else -> "البداية"
    }

    /* ═══════════════ إضافة / حذف ═══════════════ */

    /** إضافة فريق جديد من لوحة الأدمن — بيرجع false لو الاسم فاضي أو متكرر */
    fun add(c: Context, name: String, stageId: String = ""): Boolean {
        val n = name.trim()
        if (n.isEmpty()) return false
        val list = all(c)
        // نفس الاسم مسموح في مرحلة تانية، ممنوع تكراره جوه نفس المرحلة
        list.forEach {
            if (it.name.lowercase() == n.lowercase() && it.stageId == stageId) return false
        }
        list.add(0, Team(n, true, emptyList(), stageId))
        save(c, list)
        return true
    }

    /**
     * فرق مرحلة واحدة بس — تقسيمة صحيحة: كل مرحلة بترى فرقها هي بس.
     * (الفرق القديمة اللي ملهاش مرحلة بتظهر في شاشة الفرق بتنبيه «وزّعهم دلوقتي»)
     */
    fun byStage(c: Context, stageId: String): MutableList<Team> {
        if (stageId.isBlank()) return all(c)
        return all(c).filter { it.stageId == stageId }.toMutableList()
    }

    /** فرق اتسجلت قبل تقسيمة المراحل — ملهاش مرحلة، لازم الأدمن يوزعها من شاشة الفرق */
    fun unassigned(c: Context): List<Team> = all(c).filter { it.stageId.isBlank() }

    /** حذف فريق نهائياً (من السجل ومن قايمة الأسماء) */
    fun remove(c: Context, name: String) {
        val n = name.trim().lowercase()
        if (n.isEmpty()) return
        dropName(c, n)
        val list = all(c).filter { it.name.lowercase() != n }.toMutableList()
        save(c, list)
        val pf = loadProfiles(c)
        pf.keys().asSequence().toList().filter { it.endsWith("|" + n) }.forEach { pf.remove(it) }
        p(c).edit().putString("profiles_v1", pf.toString()).apply()
    }

    /** شيل الاسم من قايمة «names» عشان ما يرجعش يظهر بعد الحذف أو التغيير */
    private fun dropName(c: Context, lower: String) {
        val kept = (p(c).getString("names", "") ?: "").split("\n")
            .filter { it.isNotBlank() && it.trim().lowercase() != lower }
        p(c).edit().putString("names", kept.joinToString("\n")).apply()
    }

    /** نقل فريق لمرحلة تانية (بتاريخه ودرجاته) — بيرجع false لو فيه فريق بنفس الاسم هناك */
    fun moveStage(c: Context, name: String, newStageId: String): Boolean {
        val n = name.trim().lowercase()
        val list = all(c)
        if (list.any { it.name.lowercase() == n && it.stageId == newStageId }) return false
        var done = false
        list.forEachIndexed { i, t ->
            if (!done && t.name.lowercase() == n) {
                val oldSid = t.stageId
                list[i] = Team(t.name, t.alive, t.hist, newStageId); done = true
                rekeyProfile(c, t.name, oldSid, t.name, newStageId)
            }
        }
        if (done) save(c, list)
        return done
    }

    /** تغيير اسم فريق — بيحدّث اسمه عند الخصوم في تاريخ الماتشات كمان. false لو الاسم فاضي أو مستخدم */
    fun rename(c: Context, oldName: String, newName: String): Boolean {
        val o = oldName.trim(); val nn = newName.trim()
        if (nn.isEmpty()) return false
        if (!o.equals(nn, ignoreCase = true) && all(c).any { it.name.equals(nn, ignoreCase = true) }) return false
        val list = all(c)
        list.forEachIndexed { i, t ->
            val hh = t.hist.map { h ->
                if (h.oppName.equals(o, ignoreCase = true))
                    Hist(h.matchId, h.matchName, h.my, h.opp, nn, h.r, h.ts) else h }
            list[i] = if (t.name.equals(o, ignoreCase = true)) Team(nn, t.alive, hh, t.stageId)
                      else Team(t.name, t.alive, hh, t.stageId)
        }
        dropName(c, o.lowercase())
        save(c, list)
        all(c).filter { it.name.equals(nn, ignoreCase = true) }.forEach { rekeyProfile(c, o, it.stageId, nn, it.stageId) }
        return true
    }

    /* ═══════════════ الحالة (نظام الإقصاء) ═══════════════ */

    /** تغيير حالة فريق يدوياً: alive=true «رجّعه للمسابقة» / false «أقصِه» */
    fun setStatus(c: Context, name: String, alive: Boolean) {
        val n = name.trim().lowercase()
        if (n.isEmpty()) return
        val list = all(c)
        var changed = false
        list.forEachIndexed { i, t ->
            if (t.name.lowercase() == n && t.alive != alive) {
                list[i] = Team(t.name, alive, t.hist, t.stageId); changed = true
            }
        }
        if (changed) save(c, list)
    }

    /** تصفير درجات وتاريخ فريق (وبيرجع مستمر في المسابقة تلقائياً) */
    fun resetStats(c: Context, name: String) {
        val n = name.trim().lowercase()
        if (n.isEmpty()) return
        val list = all(c)
        list.forEachIndexed { i, t ->
            if (t.name.lowercase() == n) list[i] = Team(t.name, true, emptyList(), t.stageId)
        }
        save(c, list)
    }

    /* ═══════════════ تسجيل نتيجة ماتش ═══════════════ */

    /**
     * بيتنادى أوتوماتيك من MatchPlayActivity لما الماتش يخلص.
     * - بيسجل لكل فريق درجته في الماتش ده (الفايز w والخسران l والتعادل d)
     * - نظام الإقصاء: اللي يكسب يفضل مستمر، واللي يخسر بيتقفل من المسابقة
     * - «إعادة الماتش» آمنة: لو نفس الماتش اتسجل قبل كده بيتشال أثره القديم الأول
     *   (الدرجات والتاريخ بتتحدث للنتيجة الجديدة مش بتهسب مرتين)
     */
    fun recordResult(c: Context, matchId: String, matchName: String,
                     rightTeam: String, rightScore: Int, leftTeam: String, leftScore: Int) {
        val rn = rightTeam.trim(); val ln = leftTeam.trim()
        if (rn.isEmpty() || ln.isEmpty() || rn.equals(ln, ignoreCase = true)) return
        /* مرحلة الماتش — أي فريق من غير مرحلة بيتخصص تلقائياً لمرحلة الماتش اللي بيلعبها */
        val sid = try { Store.matchById(matchId)?.stageId ?: "" } catch (_: Exception) { "" }
        ensure(c, rn, sid); ensure(c, ln, sid)
        val list = all(c)
        if (sid.isNotBlank()) {
            val both = setOf(rn.lowercase(), ln.lowercase())
            list.forEachIndexed { i, t ->
                if (t.name.lowercase() in both && t.stageId.isBlank())
                    list[i] = Team(t.name, t.alive, t.hist, sid)
            }
        }
        val now = System.currentTimeMillis()
        val rRes = when { rightScore > leftScore -> "w"; leftScore > rightScore -> "l"; else -> "d" }
        val lRes = when (rRes) { "w" -> "l"; "l" -> "w"; else -> "d" }

        /* إعادة الماتش: نمسح أثر نفس الماتش من الفريقين الأول */
        fun dropOld(name: String) {
            val k = name.lowercase()
            list.forEachIndexed { i, t ->
                if (t.name.lowercase() == k) {
                    list[i] = Team(t.name, t.alive, t.hist.filter { it.matchId != matchId }, t.stageId)
                }
            }
        }
        dropOld(rn); dropOld(ln)

        fun addEntry(name: String, h: Hist) {
            val k = name.lowercase()
            list.forEachIndexed { i, t ->
                if (t.name.lowercase() == k) {
                    val nh = t.hist.toMutableList(); nh.add(0, h) /* آخر ماتش فوق */
                    list[i] = Team(t.name, t.alive, nh, t.stageId)
                }
            }
        }
        addEntry(rn, Hist(matchId, matchName, rightScore, leftScore, ln, rRes, now))
        addEntry(ln, Hist(matchId, matchName, leftScore, rightScore, rn, lRes, now))

        /* نظام الإقصاء: الفايز يكمل والخسران يتقفل (التعادل = محدش بيتغير) */
        if (rRes == "w") { setStatus(list, rn, true); setStatus(list, ln, false) }
        else if (rRes == "l") { setStatus(list, ln, true); setStatus(list, rn, false) }
        save(c, list)
    }

    /* ═══════════════ داخلي ═══════════════ */

    /** ضمان إن الاسم موجود في السجل (لو اتكتب من شاشة الماتش من غير ما يتحط من الأدمن) — بياخد مرحلة الماتش */
    private fun ensure(c: Context, name: String, stageId: String = "") {
        val n = name.trim()
        if (n.isEmpty()) return
        val list = all(c)
        list.forEach { if (it.name.lowercase() == n.lowercase()) return }
        list.add(0, Team(n, true, emptyList(), stageId))
        save(c, list)
    }

    private fun setStatus(list: MutableList<Team>, name: String, alive: Boolean) {
        val k = name.lowercase()
        list.forEachIndexed { i, t ->
            if (t.name.lowercase() == k) list[i] = Team(t.name, alive, t.hist, t.stageId)
        }
    }

    /** كتابة السجل + مزامنة قايمة الأسماء «names» عشان القايمة المنسدلة في الماتش */
    private fun save(c: Context, list: List<Team>) {
        try {
            val arr = JSONArray()
            list.forEach { t ->
                val o = JSONObject()
                o.put("n", t.name)
                o.put("s", if (t.alive) "in" else "out")
                o.put("sid", t.stageId)
                val ha = JSONArray()
                t.hist.forEach { h ->
                    val e = JSONObject()
                    e.put("m", h.matchId); e.put("mn", h.matchName)
                    e.put("s", h.my); e.put("o", h.opp); e.put("on", h.oppName)
                    e.put("r", h.r); e.put("t", h.ts)
                    ha.put(e)
                }
                o.put("h", ha)
                arr.put(o)
            }
            /* مزامنة «names»: أسماء السجل أولاً (بنفس ترتيبه) + أي أسماء قديمة زيادة، حد أقصى 40 */
            val names = LinkedHashSet<String>()
            list.forEach { names.add(it.name) }
            (p(c).getString("names", "") ?: "").split("\n").forEach { raw ->
                val n = raw.trim()
                if (n.isNotEmpty()) {
                    var found = false
                    for (x in names) if (x.equals(n, ignoreCase = true)) { found = true; break }
                    if (!found) names.add(n)
                }
            }
            val capped = names.take(40)
            p(c).edit()
                .putString("teams_v1", arr.toString())
                .putString("names", capped.joinToString("\n"))
                .apply()
        } catch (_: Exception) { }
    }
}
