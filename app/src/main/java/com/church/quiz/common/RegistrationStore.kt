package com.church.quiz.common

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 📝 سجل تسجيلات الفرق — بيستقبل من رابط التسجيل المحلي (QR) أو من CSV جوجل فورم.
 * كل تسجيل فيه: الاسم الثلاثي، التليفون، صلة التليفون، المرحلة العمرية، اسم الفريق، ليدر الفريق.
 * التسجيل بيتحوّل تلقائياً لفريق + عضو في [TeamsStore] أول ما يتطبّق.
 */
object RegistrationStore {

    data class Reg(
        val id: String,
        val name: String,
        val phone: String,
        val relation: String,
        val ageStage: String,
        val teamName: String,
        val leaderName: String,
        val createdAt: Long,
        val applied: Boolean = false,
        val source: String = "link",
        val photo: String = "",
        val rejected: Boolean = false
    )

    /** تجميع تسجيلات المخدومين في كارت فريق واحد */
    data class TeamGroup(
        val team: String,
        val stage: String,
        val regs: List<Reg>
    ) {
        val approved: Boolean get() = regs.any { it.applied }
        val pending: Int get() = regs.count { !it.applied && !it.rejected }
        val rejectedAll: Boolean get() = regs.isNotEmpty() && regs.all { it.rejected }
    }

    private fun p(c: Context) =
        c.applicationContext.getSharedPreferences("mqs_registration", Context.MODE_PRIVATE)

    @Synchronized
    fun all(c: Context): MutableList<Reg> {
        val out = mutableListOf<Reg>()
        try {
            val arr = JSONArray(p(c).getString("regs_v1", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(Reg(
                    o.optString("id"), o.optString("n"), o.optString("ph"),
                    o.optString("rel"), o.optString("age"), o.optString("team"),
                    o.optString("lead"), o.optLong("at"), o.optBoolean("ok"),
                    o.optString("src", "link"), o.optString("img", ""),
                    o.optBoolean("rej", false)
                ))
            }
        } catch (_: Exception) { }
        return out
    }

    @Synchronized
    private fun save(c: Context, list: List<Reg>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject()
                .put("id", r.id).put("n", r.name).put("ph", r.phone)
                .put("rel", r.relation).put("age", r.ageStage).put("team", r.teamName)
                .put("lead", r.leaderName).put("at", r.createdAt)
                .put("ok", r.applied).put("src", r.source).put("img", r.photo)
                .put("rej", r.rejected))
        }
        p(c).edit().putString("regs_v1", arr.toString()).apply()
    }

    /** إضافة تسجيل — لو نفس الاسم/التليفون/الفريق موجود بيرجع الموجود بدل التكرار */
    @Synchronized
    fun add(c: Context, name: String, phone: String, relation: String, ageStage: String,
            teamName: String, leaderName: String, source: String = "link", photo: String = ""): Reg? {
        val n = name.trim(); val ph = phone.trim(); val tm = teamName.trim()
        if (n.isBlank() || ph.isBlank() || tm.isBlank()) return null
        val list = all(c)
        val key = (ph + "|" + tm + "|" + n).lowercase()
        val existing = list.find {
            (it.phone.trim() + "|" + it.teamName.trim() + "|" + it.name.trim()).lowercase() == key
        }
        if (existing != null) return existing
        val r = Reg(uid(), n, ph, relation.trim(), ageStage.trim(), tm,
            leaderName.trim(), System.currentTimeMillis(), false, source, photo)
        list.add(0, r)
        save(c, list)
        return r
    }

    @Synchronized
    fun remove(c: Context, id: String) {
        val list = all(c).filter { it.id != id }.toMutableList()
        save(c, list)
    }

    @Synchronized
    fun clear(c: Context) = save(c, emptyList())

    @Synchronized
    fun mark(c: Context, id: String, applied: Boolean) {
        val list = all(c)
        list.forEachIndexed { i, r -> if (r.id == id) list[i] = r.copy(applied = applied) }
        save(c, list)
    }

    @Synchronized
    fun markRejected(c: Context, id: String, rejected: Boolean) {
        val list = all(c)
        list.forEachIndexed { i, r ->
            if (r.id == id) list[i] = r.copy(rejected = rejected, applied = if (rejected) false else r.applied)
        }
        save(c, list)
    }

    /** كل تسجيلات الفرق مجمّعة — الكارت بيظهر باسم الفريق والمرحلة */
    @Synchronized
    fun teamGroups(c: Context): List<TeamGroup> {
        val list = all(c).filter { it.teamName.isNotBlank() }
        val out = list.groupBy { r ->
            r.teamName.trim().lowercase() + "|" + norm(Store.canonicalStageName(r.ageStage))
        }.map { (_, regs) ->
            val sorted = regs.sortedByDescending { it.createdAt }
            val first = sorted.first()
            TeamGroup(first.teamName.trim(), Store.canonicalStageName(first.ageStage), sorted)
        }
        val order = Store.stages.map { norm(it.name) }
        return out.sortedWith(compareBy(
            { order.indexOf(norm(it.stage)).let { i -> if (i < 0) 999 else i } },
            { it.team.lowercase() }
        ))
    }

    /** اعتماد فريق بالكامل (كل تسجيلاته غير المرفوضة) — الفريق يظهر في البرنامج بعد كده */
    @Synchronized
    fun approveTeam(c: Context, team: String, stage: String): Int {
        val canon = norm(Store.canonicalStageName(stage))
        var n = 0
        all(c).filter {
            it.teamName.trim().equals(team.trim(), ignoreCase = true) &&
                (canon.isBlank() || norm(Store.canonicalStageName(it.ageStage)) == canon) &&
                !it.rejected && !it.applied
        }.forEach { if (apply(c, it)) n++ }
        return n
    }

    /** رفض فريق — التسجيلات تفضل للسجل بس الفريق مايظهرش في البرنامج */
    @Synchronized
    fun rejectTeam(c: Context, team: String, stage: String) {
        val canon = norm(Store.canonicalStageName(stage))
        val list = all(c)
        list.forEachIndexed { i, r ->
            if (r.teamName.trim().equals(team.trim(), ignoreCase = true) &&
                (canon.isBlank() || norm(Store.canonicalStageName(r.ageStage)) == canon) &&
                !r.applied) {
                list[i] = r.copy(rejected = true)
            }
        }
        save(c, list)
    }

    /** المرحلة العمرية → مرحلة المسابقة (بالاسم أو بالاحتواء — مع تجاهل الهمزات والمسافات) */
    fun stageIdFor(c: Context, age: String): String {
        val raw = age.trim()
        if (raw.isBlank()) return ""
        val a = norm(Store.canonicalStageName(raw))
        val stages = Store.stages
        stages.firstOrNull { norm(it.name) == a }?.let { return it.id }
        stages.firstOrNull {
            it.name.trim().contains(raw, ignoreCase = true) || raw.contains(it.name.trim(), ignoreCase = true)
        }?.let { return it.id }
        stages.firstOrNull {
            val sn = norm(it.name).replace("ماتشات", "").replace("مباريات", "")
            sn.isNotBlank() && (sn.contains(a) || a.contains(sn))
        }?.let { return it.id }
        return ""
    }

    /** تطبيع أسماء المراحل في التسجيلات القديمة — مرة واحدة */
    @Synchronized
    fun migrateStageNames(c: Context) {
        if (p(c).getBoolean("mig_stage_names_v17", false)) return
        try {
            var changed = false
            val out = all(c).map { r ->
                val canon = Store.canonicalStageName(r.ageStage)
                if (canon != r.ageStage) { changed = true; r.copy(ageStage = canon) } else r
            }
            if (changed) save(c, out)
        } catch (_: Exception) { }
        p(c).edit().putBoolean("mig_stage_names_v17", true).apply()
    }

    /** تحويل تسجيل لفريق وعضو — بيرجع true لو اتطبّق */
    @Synchronized
    fun apply(c: Context, r: Reg): Boolean {
        if (r.name.isBlank() || r.teamName.isBlank()) return false
        var sid = stageIdFor(c, r.ageStage)
        if (sid.isBlank()) {
            /* لو الفريق موجود قبل كده في مرحلة، استخدم مرحلته بدل ما نعمل فريق مكرر بدون مرحلة */
            TeamsStore.all(c).firstOrNull {
                it.name.trim().equals(r.teamName.trim(), ignoreCase = true) && it.stageId.isNotBlank()
            }?.let { sid = it.stageId }
        }
        /* لو المرحلة العمرية دي مش موجودة في البرنامج? نضيفها تلقائيًا عشان الفريق يترتب صح */
        val stageName = Store.canonicalStageName(r.ageStage)
        if (sid.isBlank() && stageName.isNotBlank()) {
            val st = Store.stages.firstOrNull { it.name.trim().equals(stageName, ignoreCase = true) }
                ?: StageDef(uid(), stageName).also { Store.stages.add(it); Store.save() }
            sid = st.id
        }
        TeamsStore.add(c, r.teamName, sid)
        val pr = TeamsStore.profileOf(c, r.teamName, sid)
        val members = pr.members.toMutableList()
        val at = members.indexOfFirst {
            (it.phone.isNotBlank() && it.phone.trim() == r.phone.trim()) ||
                it.name.trim().equals(r.name.trim(), ignoreCase = true)
        }
        if (at >= 0) {
            val old = members[at]
            members[at] = TeamsStore.Member(
                if (old.name.isBlank()) r.name else old.name,
                if (old.phone.isBlank()) r.phone else old.phone,
                if (old.relation.isBlank()) r.relation else old.relation)
        } else {
            members.add(TeamsStore.Member(r.name, r.phone, r.relation))
        }
        val leader = if (r.leaderName.isNotBlank()) r.leaderName else pr.leaderName
        TeamsStore.saveProfile(c, r.teamName, sid,
            TeamsStore.Profile(members, pr.firstTime, pr.seasons, leader, pr.leaderPhone))
        mark(c, r.id, true)
        return true
    }

    /** تطبيق كل التسجيلات الجديدة — بيرجع عدد اللي اتطبّق */
    @Synchronized
    fun applyAllNew(c: Context): Int {
        var n = 0
        all(c).filter { !it.applied && !it.rejected }.forEach { if (apply(c, it)) n++ }
        return n
    }

    /** قراءة CSV جوجل فورم — بيرجع (عدد الصفوف، عدد الجديد) */
    @Synchronized
    fun importCsv(c: Context, text: String): Pair<Int, Int> {
        val rows = parseCsv(text)
        if (rows.isEmpty()) return 0 to 0
        val header = rows.first().map { norm(it) }
        val hasHeader = header.any {
            it.contains("اسم") || it.contains("تليفون") || it.contains("هاتف") ||
                it.contains("فريق") || it.contains("مرحلة") || it.contains("phone") ||
                it.contains("name") || it.contains("team")
        }
        fun col(vararg keys: String): Int =
            header.indexOfFirst { h -> keys.any { k -> h.contains(norm(k)) } }
        val iName = if (hasHeader) col("الاسم الثلاثي", "الاسم", "name") else 0
        val iPhone = if (hasHeader) col("رقم التليفون", "التليفون", "الهاتف", "phone", "mobile") else 1
        val iRel = if (hasHeader) col("صلة", "relation") else 2
        val iAge = if (hasHeader) col("المرحلة العمرية", "المرحلة", "stage", "age") else 3
        val iTeam = if (hasHeader) col("اسم الفريق", "الفريق", "team") else 4
        val iLead = if (hasHeader) col("ليدر", "قائد", "leader") else 5
        fun cell(r: List<String>, i: Int): String = if (i >= 0 && i < r.size) r[i].trim() else ""

        val before = all(c).size
        var count = 0
        val data = if (hasHeader) rows.drop(1) else rows
        data.forEach { row ->
            val name = cell(row, iName)
            val phone = cell(row, iPhone)
            val team = cell(row, iTeam)
            if (name.isBlank() || phone.isBlank() || team.isBlank()) return@forEach
            add(c, name, phone, cell(row, iRel), cell(row, iAge), team, cell(row, iLead), "form")
            count++
        }
        val after = all(c).size
        return count to (after - before)
    }

    fun exportCsv(c: Context): String {
        val sb = StringBuilder("\uFEFF")
        sb.append("الاسم الثلاثي,رقم التليفون,صلة التليفون,المرحلة العمرية,اسم الفريق,ليدر الفريق,الحالة\n")
        all(c).forEach { r ->
            sb.append(csv(r.name)).append(',').append(csv(r.phone)).append(',')
                .append(csv(r.relation)).append(',').append(csv(r.ageStage)).append(',')
                .append(csv(r.teamName)).append(',').append(csv(r.leaderName)).append(',')
                .append(if (r.applied) "معتمد" else if (r.rejected) "مرفوض" else "جديد").append('\n')
        }
        return sb.toString()
    }

    /* ───────────── أدوات CSV ───────────── */

    private fun norm(s: String): String = s.trim().lowercase()
        .replace("أ", "ا").replace("إ", "ا").replace("آ", "ا")
        .replace("ة", "ه").replace("ى", "ي").replace("ـ", "")
        .replace(" ", "")

    private fun csv(s: String): String {
        val v = s.replace("\r", " ").replace("\n", " ")
        return if (v.contains(',') || v.contains('"')) "\"" + v.replace("\"", "\"\"") + "\"" else v
    }

    /** CSV parser يدعم علامات التنصيص والفواصل الجديدة داخل الحقول */
    private fun parseCsv(raw: String): List<List<String>> {
        val text = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        if (text.isBlank()) return emptyList()
        val firstLine = text.lineSequence().firstOrNull() ?: return emptyList()
        val delim = when {
            firstLine.count { it == '\t' } > firstLine.count { it == ',' } -> '\t'
            firstLine.count { it == ';' } > firstLine.count { it == ',' } -> ';'
            else -> ','
        }
        val rows = mutableListOf<MutableList<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { cell.append('"'); i++ }
                    else quoted = false
                } else cell.append(ch)
            } else {
                when (ch) {
                    '"' -> quoted = true
                    delim -> { row.add(cell.toString()); cell.setLength(0) }
                    '\n' -> {
                        row.add(cell.toString()); cell.setLength(0)
                        rows.add(row); row = mutableListOf()
                    }
                    else -> cell.append(ch)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); rows.add(row) }
        return rows.filter { r -> r.any { it.isNotBlank() } }
    }
}
