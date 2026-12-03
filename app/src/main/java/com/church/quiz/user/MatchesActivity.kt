package com.church.quiz.user

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import com.church.quiz.admin.MatchHistoryActivity
import com.church.quiz.admin.MatchInspectorActivity
import com.church.quiz.common.*

class MatchesActivity : FxActivity() {
    private lateinit var stage: StageDef
    private var adminMode = false
    /* 🛡 تعديل الماتشات والفرق: الرئيسي دايماً — والفرعي بصلاحية «الماتشات» أو «المراحل» بس */
    private var canManage = false
    /* 📜 نتايج الماتشات من السجل — بتتقرا مرة واحدة لكل فتحة بدل مرة لكل كارت */
    private var logs: Map<String, MatchLog.Meta> = emptyMap()

    private val white = 0xFFFFFFFF.toInt()
    private val rightC = 0xFFC0392B.toInt()
    private val leftC = 0xFF2A62C9.toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        /* شاشة الماتشات للأدمن بس — الخادم له شاشة واحدة فيها كل حاجة */
        if (!Store.isAdminSession()) {
            toast("الماتشات والمراحل للأدمن — استخدم مساحتك الخاصة")
            startActivity(Intent(this, SubjectActivity::class.java))
            finish(); return
        }
        val sid = intent.getStringExtra("stageId") ?: Session.stageId
        stage = Store.stageById(sid) ?: run { finish(); return }
        /* الأدمن الحقيقي = اللي دخل بكود PIN (الجلسة نفسها عندها صلاحية)
           — الإكسترا لوحدها مش كفاية */
        adminMode = intent.getBooleanExtra("admin", false) && Session.adminRole.isNotBlank()
        canManage = adminMode && (Store.can("matches") || Store.can("stages"))
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        Sfx.loadMuted(this)

        val root = ScrollView(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF1B3564.toInt(), 0xFF2A4B85.toInt(), 0xFFF5F6FA.toInt()))
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(26), dp(18), dp(28)) }

        /* الترويسة — الماتشات والفرق */
        content.addView(PTextView(this).apply {
            text = "الماتشات والفرق"
            textSize = 21f; setTextColor(C.GOLDL)
            setTypeface(appFont(), Typeface.BOLD)
            gravity = Gravity.CENTER
        }, lp(w = W))

        content.addView(PTextView(this).apply {
            text = "مرحلة: " + stage.name
            textSize = 14f; setTextColor(C.GOLDL)
            setTypeface(appFont(), Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(0x22FFFFFF.toInt()); cornerRadius = dpf(99)
                setStroke(dp(1), 0x80C9A227.toInt())
            }
            setPadding(dp(18), dp(5), dp(18), dp(5))
        }, lp(w = W, t = 8))

        if (!adminMode) {
            content.addView(PTextView(this).apply {
                text = "أهلاً بحضرتك أ/ " + Session.name + "   • مادتك: " + Session.subject
                textSize = 12.5f; setTextColor(0xCCFFFFFF.toInt())
                gravity = Gravity.CENTER
            }, lp(w = W, t = 8))
        }

        /* زرار إضافة ماتش — للأدمن صاحب الصلاحية فقط */
        if (canManage) {
            content.addView(btn("إضافة ماتش جديد", bg = C.GOLD, fg = C.NAVYD, r = 14) {
                val inp = EditText(this).apply { hint = "مثال: الماتش الأول" }
                AlertDialog.Builder(this).setTitle("ماتش جديد").setView(inp)
                    .setPositiveButton("إضافة") { _, _ ->
                        val n = inp.text.toString().trim()
                        if (n.isNotEmpty()) {
                            Store.matches.add(MatchDef(uid(), stage.id, n))
                            Store.save(); recreate()
                        }
                    }.setNegativeButton("إلغاء", null).show()
            }, lp(t = 14, l = 40, r = 40))
        }

        /* سجل الماتشات — كل الماتشات اللي اتلعبت ومين كسب إيه */
        content.addView(chipBtn("سجل الماتشات — نتائج الأسئلة",
            bg = 0x22FFFFFF.toInt(), fg = C.GOLDL) {
            Sfx.go()
            startActivity(Intent(this, MatchHistoryActivity::class.java))
        }, lp(w = M, t = 10, l = 40, r = 40))

        content.addView(PTextView(this).apply {
            text = if (canManage) "اختر الماتش وحدّد الفرق المشاركة"
            else if (adminMode) "اختر الماتش لمتابعة جاهزيته"
            else "اختر الماتش الذي ستضيف فيه أسئلة مادتك"
            textSize = 15.5f; setTextColor(C.PAPER)
            setTypeface(appFont(), Typeface.BOLD)
            gravity = Gravity.CENTER
        }, lp(w = W, t = 18, b = 16))

        /* الماتشات */
        logs = MatchLog.all(this).associateBy { it.id }
        val list = Store.matches.filter { it.stageId == stage.id }
        if (list.isEmpty()) {
            content.addView(PTextView(this).apply {
                text = if (canManage) "لا توجد ماتشات — اضغط «إضافة ماتش جديد»"
                else "لم يضف الأدمن ماتشات في هذه المرحلة بعد"
                textSize = 13.5f; setTextColor(0xAAFFFFFF.toInt())
                gravity = Gravity.CENTER
            }, lp(w = W, b = 10))
        }
        list.forEachIndexed { i, m ->
            content.addView(matchRow(m, i), lp(w = M, b = 12))
        }

        /* 👑 مؤشر وضع الأدمن — زرار الأدمن نفسه اتنقل لشاشة المراحل (StagesActivity) */
        if (adminMode) {
            content.addView(tv(if (canManage) "أنت في وضع الأدمن" else "أنت في وضع الأدمن — عرض فقط، ليست لديك صلاحية تعديل الماتشات", 12.5f, true, C.NAVY)
                .apply { gravity = Gravity.CENTER }, lp(w = M, t = 16))
        }

        root.addView(content)
        setContentView(root)
    }

    private var firstShow = true
    override fun onResume() {
        super.onResume()
        /* لما نرجع من لعب ماتش — الدرجات والفايز يتحدثوا */
        if (firstShow) firstShow = false else recreate()
    }

    /* ═══ كارت الماتش: رقم + سهم دهبي + شريط فيه الفرق والمستوى والحالة ═══ */
    private fun matchRow(m: MatchDef, index: Int): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

        row.addView(PTextView(this).apply {
            text = (index + 1).toString()
            textSize = 20f; setTextColor(C.GOLDL)
            setTypeface(appFont(), Typeface.BOLD)
            gravity = Gravity.CENTER
            background = circle(0xFF142E52.toInt(), 2, 0xFFC9A227.toInt())
            elevation = dpf(6)
        }, lp(w = dp(56), h = dp(56), l = 4, r = 8))

        row.addView(View(this).apply { background = triGold(dp(14), dp(24)) },
            lp(w = dp(14), h = dp(24)))

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = hgradBlue()
            elevation = dpf(5)
            setPadding(dp(10), dp(12), dp(10), dp(12))
        }

        val hasTeams = m.teamR.isNotBlank() && m.teamL.isNotBlank()
        val res = if (hasTeams) TeamsStore.resultOf(this, m.id) else "" to false
        val winner = res.first
        val finished = res.second

        if (hasTeams) {
            /* صف الفرق: كارت اليمين + VS دهبي + كارت الشمال — الفايز عليه تاج 👑 */
            val lg = logs[m.id]
            val played = lg != null && (lg.done || lg.qs.isNotEmpty())
            bar.addView(teamsRow(m.teamR, m.teamL, winner, finished,
                if (played) lg!!.sr else null, if (played) lg!!.sl else null), lp(w = M))
            /* شارة حالة الماتش */
            bar.addView(statusChip(m, finished, winner), lp(w = W, t = 8))
        } else {
            bar.addView(PTextView(this).apply {
                text = m.name
                textSize = 17f; setTextColor(white)
                setTypeface(appFont(), Typeface.BOLD)
                gravity = Gravity.CENTER
            }, lp(w = M))
            bar.addView(tv(if (canManage) "حدد الفرق أولاً" else "في انتظار تحديد الفرق",
                10.5f, true, 0xFFFFF3C4.toInt()).apply { gravity = Gravity.CENTER }, lp(w = M, t = 3))
        }

        /* شارة الأسئلة + مين اللي ضاف — الاسم مكتوب فوقيها */
        if (!adminMode) {
            val e = Store.entryFor(Session.name, Session.subject)
            val mine = e?.questions?.count { it.matchId == m.id } ?: 0
            val others = Store.addedBy(m.id, Session.subject)
                .filter { it.trim() != Session.name.trim() }
            bar.addView(PTextView(this).apply {
                text = "" + mine + " سؤال منك" +
                    if (others.isNotEmpty()) "\nأضافها: " + others.joinToString("، ") else ""
                textSize = 10.5f; setTextColor(0xFFFFF3C4.toInt())
                gravity = Gravity.CENTER
                setPadding(dp(6), 0, dp(6), 0)
            }, lp(t = 4))
        } else {
            val total = Store.entries.sumOf { e -> e.questions.count { it.matchId == m.id } }
            val by = Store.addedByAll(m.id)
            bar.addView(PTextView(this).apply {
                text = "" + total + " سؤال جاهز" +
                    if (by.isNotEmpty()) "\n✍️ " + by.joinToString("، ") else ""
                textSize = 10.5f; setTextColor(0xFFD8F5E0.toInt())
                gravity = Gravity.CENTER
                setPadding(dp(6), 0, dp(6), 0)
            }, lp(t = 4))
        }

        /* حذف للأدمن صاحب الصلاحية — ضغطة طويلة على الشريط */
        if (canManage) {
            bar.setOnLongClickListener {
                AlertDialog.Builder(this).setMessage("حذف الماتش «" + m.name + "»؟")
                    .setPositiveButton("حذف") { _, _ ->
                        Store.matches.remove(m); Store.save(); recreate()
                    }.setNegativeButton("إلغاء", null).show()
                true
            }
        }

        /* اختيار الفرق — للأدمن صاحب الصلاحية */
        if (canManage) {
            bar.addView(chipBtn(if (hasTeams) "تغيير الفرق" else "اختيار الفرق",
                bg = 0x33FFFFFF.toInt(), fg = white) { teamPickDialog(m) },
                lp(t = 6, b = 2))
        }

        bar.setOnClickListener {
            Session.matchId = m.id
            /* الأدمن بيفتح مركز الماتش: جاهزية كل فقرة + 🔒 على الناقص + زرار العرض */
            startActivity(Intent(this, MatchInspectorActivity::class.java)
                .putExtra("matchId", m.id))
        }
        bar.pressScale()
        row.addView(bar, lp(w = 0, weight = 1f))
        row.entrance(120L * index, 50f)
        return row
    }

    /* صف الفرق داخل الكارت: كارت فريق يمين + VS + كارت فريق شمال */
    private fun teamsRow(teamR: String, teamL: String, winner: String, finished: Boolean,
                         scoreR: Int? = null, scoreL: Int? = null): View {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        r.addView(teamCell(teamR, rightC, finished && winner == teamR, scoreR), lp(w = 0, weight = 1f))
        r.addView(PTextView(this).apply {
            text = "VS"; textSize = 11f; setTextColor(C.NAVYD)
            setTypeface(appFont(), Typeface.BOLD); gravity = Gravity.CENTER
            background = circle(C.GOLDL, 2, C.GOLD); elevation = dpf(4)
        }, lp(w = dp(38), h = dp(38), l = 5, r = 5))
        r.addView(teamCell(teamL, leftC, finished && winner == teamL, scoreL), lp(w = 0, weight = 1f))
        return r
    }

    /* كارت فريق صغير: الاسم + تاج الفايز + شريط المستوى */
    private fun teamCell(name: String, color: Int, crowned: Boolean, score: Int? = null): View {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = rounded(0x26FFFFFF.toInt(), 14, 1, color)
            setPadding(dp(6), dp(7), dp(6), dp(7)) }
        c.addView(PTextView(this).apply {
            text = (if (crowned) "الفائز · " else "") + name
            textSize = 14.5f; setTextColor(white)
            setTypeface(appFont(), Typeface.BOLD)
            gravity = Gravity.CENTER; maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }, lp(w = M))
        if (score != null) {
            /* 🔢 درجة الفريق في الماتش ده */
            c.addView(PTextView(this).apply {
                text = score.toString()
                textSize = 22f; setTextColor(if (crowned) C.GOLDL else white)
                setTypeface(appFont(), Typeface.BOLD); gravity = Gravity.CENTER
            }, lp(w = M, t = 2))
        }
        val lv = TeamsStore.levelOf(this, name)
        c.addView(PTextView(this).apply {
            text = "مستوى " + lv.first + " • " + TeamsStore.levelTitle(lv.first) + " • " + lv.second + " فوز"
            textSize = 9f; setTextColor(0xCCFFFFFF.toInt())
            gravity = Gravity.CENTER
        }, lp(w = M, t = 2))
        return c
    }

    /* شارة حالة الماتش: خلص / جاهز / ناقص أسئلة / فاضي */
    private fun statusChip(m: MatchDef, finished: Boolean, winner: String): View {
        val approved = Store.matchStatus(m.id)["approved"] ?: 0
        val expected = Store.expectedPerMatch()
        val hasTeams = m.teamR.isNotBlank() && m.teamL.isNotBlank()
        val label: String; val bg: Int
        if (finished) {
            label = if (winner.isNotEmpty()) "انتهى — الفائز: " + winner
                    else "انتهى — تعادل"
            bg = 0xFF2E8B57.toInt()
        } else if (!hasTeams) {
            label = if (canManage) "حدد الفرق أولاً" else "في انتظار الفرق"
            bg = 0x66FFFFFF.toInt()
        } else if (approved > 0 && approved >= expected) {
            label = "جاهزة للعرض"
            bg = 0xFF2E8B57.toInt()
        } else if (approved > 0) {
            label = "ناقص — " + approved + " من " + expected + " معتمد"
            bg = 0xFF9A6B14.toInt()
        } else {
            label = "لا توجد أسئلة معتمدة بعد"
            bg = 0xFF6E7890.toInt()
        }
        return tv(label, 10.5f, true, white).apply {
            gravity = Gravity.CENTER
            background = rounded(bg, 99)
            setPadding(dp(12), dp(3), dp(12), dp(4))
        }
    }

    /* اختيار الفرق اللي بتلعب الماتش — من سجل الفرق (المستمرة الأول 🔥) */
    private fun teamPickDialog(m: MatchDef) {
        /* تقسيمة المراحل: الماتش ما يشوفش غير فرق مرحلته هو */
        val stageName = Store.stages.firstOrNull { it.id == m.stageId }?.name ?: ""
        val teams = TeamsStore.byStage(this, m.stageId)
        if (teams.isEmpty()) {
            AlertDialog.Builder(this).setMessage(
                if (stageName.isEmpty()) "مفيش فرق مسجلة — ضيف الفرق من لوحة الأدمن ← «الفرق» الأول"
                else "مفيش فرق في مرحلة «" + stageName + "» — ضيف فرق المرحلة من لوحة الأدمن ← «الفرق»")
                .setPositiveButton("تمام", null).show()
            return
        }
        val ordered = teams.sortedWith(compareByDescending { it.alive })
        val labels = ordered.map { (if (it.alive) "🔥 " else "💀 ") + it.name }
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(14), dp(22), 0) }
        wrap.addView(tv("الفريق الأيمن (اليمين)", 13f, true, C.NAVY))
        val spR = Spinner(this)
        spR.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
        wrap.addView(spR)
        wrap.addView(tv("الفريق الأيسر (الشمال)", 13f, true, C.NAVY), lp(t = 10))
        val spL = Spinner(this)
        spL.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
        wrap.addView(spL)
        val ir = ordered.indexOfFirst { it.name == m.teamR }; if (ir >= 0) spR.setSelection(ir)
        val il = ordered.indexOfFirst { it.name == m.teamL }; if (il >= 0) spL.setSelection(il)
        AlertDialog.Builder(this).setTitle(
            if (stageName.isEmpty()) "فرق: " + m.name
            else "فرق: " + m.name + " — مرحلة " + stageName)
            .setView(wrap)
            .setPositiveButton("حفظ") { _, _ ->
                val tr = ordered[spR.selectedItemPosition].name
                val tl = ordered[spL.selectedItemPosition].name
                if (tr == tl) { toast("اختار فريقين مختلفين"); return@setPositiveButton }
                m.teamR = tr; m.teamL = tl
                Store.save(); toast("اتحفظت الفرق")
                recreate()
            }
            .setNegativeButton("إلغاء", null).show()
    }
}
