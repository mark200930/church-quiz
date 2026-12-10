package com.church.quiz.admin

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.church.quiz.common.*
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * شاشة الفرق (لوحة الأدمن الرئيسي):
 *  - إضافة أسماء الفرق مسبقاً → بتظهر تلقائياً في القايمة المنسدلة لما تفتح أي عرض
 *  - بعد كل ماتش: درجات كل فريق بتتحفظ جنبه (كل ماتش جاب كام)
 *  - نظام الإقصاء: اللي يخسر بيتقفل «مش مكمل» واللي يكسب يفضل «لسه مستمر»
 */
class TeamsActivity : FxActivity() {

    private val gold = 0xFFC9A227.toInt()
    private val goldL = 0xFFE7C568.toInt()
    private val navyCard = 0xFF14274D.toInt()
    private val green = 0xFF2E8B57.toInt()
    private val red = 0xFFB03A2E.toInt()
    private val AV_COLORS = intArrayOf(0xFF2A62C9.toInt(), 0xFFC0392B.toInt(), 0xFF2E8B57.toInt(),
        0xFF8E44AD.toInt(), 0xFFD68910.toInt(), 0xFF16A085.toInt(), 0xFFC2185B.toInt(),
        0xFF5D6D7E.toInt(), 0xFF7D6608.toInt(), 0xFF2874A6.toInt())

    private lateinit var root: FrameLayout
    private lateinit var sc: ScrollView
    private lateinit var col: LinearLayout
    private lateinit var statsRow: LinearLayout
    private lateinit var addIn: EditText
    private lateinit var teamsBox: LinearLayout
    private lateinit var stageRow: LinearLayout
    private var stageId: String = ""
    private var paintStagesRef: (() -> Unit)? = null
    private lateinit var stageScroll: android.widget.HorizontalScrollView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        Sfx.loadMuted(this)

        root = FrameLayout(this)
        root.background = vgrad(0xFF0F2040.toInt(), 0xFF1D3A6B.toInt())

        sc = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false; isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER }
        col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(24)) }

        /* ═══ الرأس ═══ */
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val back = TextView(this).apply {
            text = "→"; textSize = 20f; setTextColor(goldL); gravity = Gravity.CENTER
            background = rounded(0x22FFFFFF.toInt(), 99, 1, 0x60C9A227.toInt())
            setTypeface(appFont(), Typeface.BOLD) }
        back.setOnClickListener { finish() }; back.pressScale()
        head.addView(back, lp(w = dp(44), h = dp(44)))
        val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        mid.addView(tv("الفرق", 21f, true, Color.WHITE).apply { gravity = Gravity.CENTER }, lp(w = M))
        mid.addView(tv("نظام الإقصاء — الخسران مش مكمل", 11.5f, false, goldL)
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))
        head.addView(mid, lp(w = 0, weight = 1f))
        val badge = FrameLayout(this).apply {
            background = rounded(0x33C9A227.toInt(), 99, 2, 0x80C9A227.toInt()) }
        badge.addView(ico("trophy", goldL, 2f), FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
        head.addView(badge, lp(w = dp(44), h = dp(44)))
        col.addView(head, lp(w = M))
        if (Store.can("regs")) {
            val regBtn = tv("📝  ولّي بياناتك بنفسك / QR", 13f, true, Color.WHITE).apply {
                gravity = Gravity.CENTER
                background = rounded(0x332E8B57.toInt(), 99, 1, 0x66C9A227.toInt())
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener { startActivity(android.content.Intent(this@TeamsActivity,
                    com.church.quiz.admin.RegistrationActivity::class.java)) }
            }
            regBtn.pressScale()
            col.addView(regBtn, lp(w = M, t = 8))
        }
        head.entrance(0L, -24f)

        mid.getChildAt(0).let { if (it is TextView) it.text = "الفرق حسب المرحلة" }
        mid.getChildAt(1).let { if (it is TextView) it.text = "كل مرحلة تصفياتها لوحدها" }

        /* اختيار المرحلة — ابتدائي / إعدادي / ... */
        stageRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        stageScroll = android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            layoutDirection = View.LAYOUT_DIRECTION_RTL; clipToPadding = false }
        stageScroll.addView(stageRow, FrameLayout.LayoutParams(W, W))
        col.addView(stageScroll, lp(w = M, t = 14))
        val stages = Store.stages
        if (stages.isEmpty()) {
            stageId = ""
        } else {
            stageId = intent.getStringExtra("stageId") ?: stages.first().id
        }
        fun paintStages() {
            stageRow.removeAllViews()
            stages.forEach { st ->
                val on = st.id == stageId
                val chip = tv(st.name, 12.5f, true, if (on) C.NAVYD else Color.WHITE).apply {
                    gravity = Gravity.CENTER; maxLines = 1; isSingleLine = true
                    background = rounded(if (on) gold else 0x22FFFFFF.toInt(), 99, 1, if (on) gold else 0x40C9A227.toInt())
                    setPadding(dp(16), dp(9), dp(16), dp(9))
                    setOnClickListener { stageId = st.id; paintStages(); refresh() }
                }
                stageRow.addView(chip, lp(w = W, h = W, l = 4, r = 4))
                chip.pressScale()
            }
            stageScroll.post {
                val sel = (0 until stageRow.childCount).firstOrNull { stages[it].id == stageId }
                if (sel != null) stageScroll.smoothScrollTo(stageRow.getChildAt(sel).left - dp(40), 0)
            }
        }
        paintStages()
        paintStagesRef = { paintStages() }

        /* ═══ عدّادات سريعة ═══ */
        statsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        col.addView(statsRow, lp(w = M, t = 12))
        statsRow.entrance(80L, 20f)

        /* ═══ إضافة فريق ═══ */
        val addCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0x22FFFFFF.toInt(), 20, 1, 0x40C9A227.toInt()); elevation = dpf(8)
            setPadding(dp(14), dp(12), dp(14), dp(12)) }
        addIn = EditText(this).apply {
            hint = "اكتب اسم الفريق الجديد"; textSize = 16f
            typeface = appFont(); setTextColor(Color.WHITE); setHintTextColor(0x66FFFFFF.toInt())
            maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            background = rounded(0x22FFFFFF.toInt(), 14, 1, 0x40FFFFFF.toInt())
            setPadding(dp(12), dp(12), dp(12), dp(12)) }
        addCard.addView(addIn, lp(w = M))
        val addBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = rounded(gold, 99); elevation = dpf(8)
            setPadding(dp(18), dp(10), dp(18), dp(10)) }
        addBtn.addView(ico("plus", 0xFF0F2040.toInt(), 2.6f), lp(w = dp(18), h = dp(18), l = 8))
        addBtn.addView(tv("إضافة فريق", 15.5f, true, 0xFF0F2040.toInt()), lp(w = W))
        addBtn.setOnClickListener { addTeam() }; addBtn.pressScale()
        addCard.addView(addBtn, lp(w = M, t = 10).apply { gravity = Gravity.CENTER_HORIZONTAL })
        addCard.addView(tv("الفرق هنا خاصة بالمرحلة المختارة — تصفيات كل مرحلة منفصلة",
            10.5f, false, 0xAAF7EFDC.toInt()).apply { gravity = Gravity.CENTER }, lp(w = M, t = 8))
        addCard.addView(tv("مشاركة قائمة كل الفرق (أعضاء وتليفونات)", 12f, true, goldL).apply {
            gravity = Gravity.CENTER
            background = rounded(0x22FFFFFF.toInt(), 99, 1, 0x60C9A227.toInt())
            setPadding(dp(14), dp(9), dp(14), dp(9))
            setOnClickListener { shareTeams() }; pressScale() }, lp(w = M, t = 10))
        col.addView(addCard, lp(w = M, t = 12))
        addCard.entrance(140L, 24f)

        /* ═══ قايمة الفرق ═══ */
        teamsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(teamsBox, lp(w = M, t = 4))

        val maxW = dp(640)
        val dm = resources.displayMetrics.widthPixels
        sc.addView(col, FrameLayout.LayoutParams(if (dm > maxW) maxW else M, W, Gravity.CENTER_HORIZONTAL))
        root.addView(sc, FrameLayout.LayoutParams(M, M))
        setContentView(root)
        refresh()
    }

    /* ═══════════════ الإضافة ═══════════════ */
    private fun addTeam() {
        val n = addIn.text.toString().trim()
        if (n.isEmpty()) { toast("اكتب اسم الفريق الأول"); Sfx.wrong(); return }
        if (stageId.isBlank() && Store.stages.isNotEmpty()) {
            toast("اختار المرحلة الأول"); Sfx.wrong(); return
        }
        if (!TeamsStore.add(this, n, stageId)) {
            toast("الاسم موجود بالفعل في فرق هذه المرحلة"); Sfx.wrong(); return
        }
        addIn.setText("")
        (getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)
            ?.hideSoftInputFromWindow(addIn.windowToken, 0)
        Sfx.go()
        toast("الفريق اتضاف — كمّل بياناته")
        refresh(n)
        TeamsStore.byStage(this, stageId).firstOrNull { it.name.equals(n, ignoreCase = true) }
            ?.let { profileSheet(it) }
    }

    /* ═══════════════ البناء ═══════════════ */
    private fun refresh(highlight: String? = null) {
        val teams = TeamsStore.byStage(this, stageId)
        val alive = teams.filter { it.alive }.sortedByDescending { it.pts }
        val out = teams.filter { !it.alive }

        /* العدّادات */
        statsRow.removeAllViews()
        statsRow.addView(cell(ico("users", goldL, 2.2f), "" + teams.size, "فرق المرحلة"),
            lp(w = 0, weight = 1f, l = 4, r = 4))
        statsRow.addView(cell(ico("bolt", 0xFFBFE8CE.toInt(), 2.2f), "" + alive.size, "لسه مستمرة"),
            lp(w = 0, weight = 1f, l = 4, r = 4))
        statsRow.addView(cell(ico("x", 0xFFF1A7A0.toInt(), 2.4f), "" + out.size, "خسرانة"),
            lp(w = 0, weight = 1f, l = 4, r = 4))
        statsRow.post { statsRow.entrance(0L, 16f) }

        teamsBox.removeAllViews()

        /* ⚠️ فرق قديمة من غير مرحلة — لازم تتوزع عشان التقسيمة تبقى صح */
        val ghosts = TeamsStore.unassigned(this)
        if (ghosts.isNotEmpty()) {
            val gc = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(0x33C9A227.toInt(), 18, 1, gold); elevation = dpf(6)
                setPadding(dp(14), dp(12), dp(14), dp(12)) }
            gc.addView(tv("⚠️ " + ghosts.size + " فريق مش مخصصين لأي مرحلة", 14f, true, goldL), lp(w = M))
            gc.addView(tv("الأسماء دي كانت متسجلة قبل تقسيمة المراحل — وزّعهم على مراحلهم عشان كل مرحلة بترى فرقها هي بس",
                11f, false, 0xDDF7EFDC.toInt()), lp(w = M, t = 2))
            val gb = tv("وزّعهم دلوقتي", 13f, true, 0xFF0F2040.toInt()).apply {
                gravity = Gravity.CENTER; background = rounded(gold, 99)
                setPadding(dp(16), dp(9), dp(16), dp(9)) }
            gb.setOnClickListener { assignSheet() }; gb.pressScale()
            gc.addView(gb, lp(w = W, t = 10).apply { gravity = Gravity.CENTER_HORIZONTAL })
            teamsBox.addView(gc, lp(w = M, t = 12))
            gc.entrance(60L, 18f)
        }

        if (teams.isEmpty()) {
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(0x22FFFFFF.toInt(), 22, 1, 0x30C9A227.toInt())
                setPadding(dp(20), dp(26), dp(20), dp(26)) }
            empty.addView(ico("users", goldL, 1.8f), lp(w = dp(44), h = dp(44)).apply { gravity = Gravity.CENTER_HORIZONTAL })
            empty.addView(tv("لسه مفيش فرق", 17f, true, Color.WHITE)
                .apply { gravity = Gravity.CENTER }, lp(w = M, t = 8))
            empty.addView(tv("ضيف أول فريق من الخانة اللي فوق\nهيسجل هنا وبيظهر في القايمة المنسدلة لما تفتح أي عرض",
                12f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = M, t = 4))
            teamsBox.addView(empty, lp(w = M, t = 14))
            empty.entrance(120L, 26f)
            return
        }

        /* ═══ لسه مستمرة ═══ */
        teamsBox.addView(sectionRow("bolt", "لسه مستمرة في المسابقة", alive.size, green), lp(w = M, t = 12))
        if (alive.isEmpty()) {
            teamsBox.addView(tv("محدش فاضل مستمر — رجّع فريق من زرار ⋯ جنبه أو ضيف فريق جديد",
                11.5f, false, 0xCCF7EFDC.toInt()).apply { gravity = Gravity.CENTER }, lp(w = M, t = 8))
        } else alive.forEachIndexed { i, t ->
            teamsBox.addView(teamRow(t, i, highlight, i + 1), lp(w = M, t = 8))
        }

        /* ═══ الخسرانة ═══ */
        teamsBox.addView(sectionRow("x", "الخسرانة — مش مكملة", out.size, red), lp(w = M, t = 16))
        if (out.isEmpty()) {
            teamsBox.addView(tv("محدش خسر لسه — كل الفرق مكملة",
                11.5f, false, 0xCCF7EFDC.toInt()).apply { gravity = Gravity.CENTER }, lp(w = M, t = 8))
        } else out.forEachIndexed { i, t ->
            teamsBox.addView(teamRow(t, i, highlight), lp(w = M, t = 8))
        }

        teamsBox.addView(tv("بعد كل ماتش: درجات الفريقين بتتحفظ هنا لوحدها — اللي يكسب يكمّل واللي يخسر بيتقفل",
            10.5f, false, 0x99F7EFDC.toInt()).apply { gravity = Gravity.CENTER }, lp(w = M, t = 18, b = 8))
    }

    private fun sectionRow(icon: String, title: String, count: Int, tint: Int): View {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(tint, 99, 1, 0x40C9A227.toInt())
            setPadding(dp(12), dp(7), dp(12), dp(7)) }
        r.addView(ico(icon, Color.WHITE, 2.4f), lp(w = dp(18), h = dp(18), l = 8))
        r.addView(tv(title, 13.5f, true, Color.WHITE), lp(w = 0, weight = 1f))
        r.addView(tv("" + count, 13f, true, goldL).apply {
            background = circle(0x30C9A227.toInt(), 1, 0x60C9A227.toInt()); gravity = Gravity.CENTER
            minWidth = dp(30); minHeight = dp(30) }, lp(w = dp(30), h = dp(30)))
        return r
    }

    /* ═══════════════ كارت الفريق ═══════════════ */
    private fun teamRow(t: TeamsStore.Team, i: Int, highlight: String?, rank: Int = 0): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0x22FFFFFF.toInt(), 18, 1, if (t.alive) 0x30C9A227.toInt() else 0x40B03A2E.toInt())
            elevation = dpf(6)
            setPadding(dp(12), dp(10), dp(12), dp(12)) }

        /* تاريخ الماتشات — بيتعمل هنا عشان زرار «تفاصيل» يقدر يفتحه */
        val histBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val letter = t.name.trim().take(1).uppercase()
        val rankTxt = if (t.alive && rank > 0) rank.toString() else ""
        if (rankTxt.isNotEmpty()) row.addView(tv(rankTxt, 13f, true, goldL).apply { gravity = Gravity.CENTER },
            lp(w = dp(22), h = W, l = 4))
        row.addView(TextView(this).apply {
            text = letter; textSize = 17f; gravity = Gravity.CENTER
            setTypeface(appFont(), Typeface.BOLD); setTextColor(Color.WHITE)
            background = circle(colorFor(t.name), 1, 0x55FFFFFF.toInt())
        }, lp(w = dp(44), h = dp(44), l = 10))

        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        info.addView(tv(t.name, 15.5f, true, Color.WHITE).apply { maxLines = 1 }, lp(w = M))
        /* المرحلة ظاهرة على الكارت دايماً — مش محتاجة تفتح التفاصيل */
        info.addView(tv("🏷 " + stageNameOf(t.stageId), 10.5f, false, goldL).apply { maxLines = 1 },
            lp(w = M, t = 1))
        val statLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        statLine.addView(TextView(this).apply {
            text = if (t.alive) "مستمر" else "خسران"
            textSize = 10f; setTypeface(appFont(), Typeface.BOLD); setTextColor(Color.WHITE)
            background = rounded(if (t.alive) green else red, 99)
            setPadding(dp(8), dp(2), dp(8), dp(3))
        }, lp(w = W, r = 6))
        statLine.addView(tv("لعب " + t.games + " • كسب " + t.wins + " • خسر " + t.losses,
            10.5f, false, 0xBBF7EFDC.toInt()), lp(w = W))
        val prof = TeamsStore.profileOf(this, t.name, t.stageId)
        if (prof.firstTime != 0) statLine.addView(TextView(this).apply {
            text = if (prof.firstTime == 1) "أول مرة" else "مشترك قبل كده"
            textSize = 10f; setTypeface(appFont(), Typeface.BOLD); setTextColor(Color.WHITE)
            background = rounded(if (prof.firstTime == 1) 0xFF2A62C9.toInt() else 0xFF8E44AD.toInt(), 99)
            setPadding(dp(8), dp(2), dp(8), dp(3))
        }, lp(w = W, l = 6))
        info.addView(statLine, lp(w = M, t = 3))
        row.addView(info, lp(w = 0, weight = 1f))

        val ptsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = rounded(navyCard, 14, 1, 0x40C9A227.toInt())
            setPadding(dp(10), dp(5), dp(10), dp(6)) }
        ptsCard.addView(tv("الدرجات", 9f, false, 0x99F7EFDC.toInt()).apply { gravity = Gravity.CENTER }, lp(w = M))
        ptsCard.addView(tv("" + t.pts, 19f, true, goldL).apply { gravity = Gravity.CENTER }, lp(w = M))
        row.addView(ptsCard, lp(w = W, l = 8))

        row.addView(TextView(this).apply {
            text = "تفاصيل"; textSize = 10f; setTextColor(goldL); gravity = Gravity.CENTER
            setTypeface(appFont(), Typeface.BOLD)
            background = rounded(0x22FFFFFF.toInt(), 99, 1, 0x40C9A227.toInt())
            setPadding(dp(8), dp(4), dp(8), dp(4))
            setOnClickListener {
                val show = histBox.visibility == View.GONE
                histBox.visibility = if (show) View.VISIBLE else View.GONE
                if (show) histBox.entrance(0L, 14f)
            }
            pressScale()
        }, lp(w = W, l = 6))

        row.addView(TextView(this).apply {
            text = "⋯"; textSize = 19f; setTextColor(goldL); gravity = Gravity.CENTER
            background = rounded(0x22FFFFFF.toInt(), 99, 1, 0x40C9A227.toInt())
            setOnClickListener { teamSheet(t) }
            pressScale()
        }, lp(w = dp(34), h = dp(34), l = 8))
        card.addView(row)

        /* تاريخ الماتشات — بيفتح بالضغطة على الكارت */
        /* بيانات التسجيل: الأعضاء والتليفونات */
        val reg = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0x14FFFFFF.toInt(), 12)
            setPadding(dp(10), dp(8), dp(10), dp(8)) }
        reg.addView(tv("المرحلة: " + stageNameOf(t.stageId) +
            (if (prof.firstTime == 2 && prof.seasons.isNotBlank()) " • مواسم سابقة: " + prof.seasons else ""),
            11f, true, goldL), lp(w = M))
        if (prof.leaderName.isNotBlank()) {
            val lr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            lr.addView(tv("ليدر: " + prof.leaderName, 12.5f, true, goldL), lp(w = 0, weight = 1f))
            if (prof.leaderPhone.isNotBlank()) {
                lr.addView(tv(prof.leaderPhone, 12f, false, 0xDDF7EFDC.toInt()).apply {
                    textDirection = View.TEXT_DIRECTION_LTR }, lp(w = W, l = 8))
                lr.addView(tv("اتصال", 10.5f, true, 0xFF0F2040.toInt()).apply {
                    gravity = Gravity.CENTER; background = rounded(gold, 99)
                    setPadding(dp(10), dp(3), dp(10), dp(4))
                    setOnClickListener {
                        try { startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL,
                            android.net.Uri.parse("tel:" + prof.leaderPhone.filter { it.isDigit() || it == '+' }))) }
                        catch (_: Exception) { toast("مفيش تطبيق اتصال") } } }, lp(w = W))
            }
            reg.addView(lr, lp(w = M, t = 6))
        }
        if (prof.members.isEmpty()) {
            reg.addView(tv("لسه مفيش أعضاء متسجلين — من ⋯ اختار «بيانات الفريق»", 10.5f, false, 0x99F7EFDC.toInt()),
                lp(w = M, t = 4))
        } else prof.members.forEach { m ->
            val mr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            mr.addView(tv(m.name, 12.5f, true, Color.WHITE), lp(w = 0, weight = 1f))
            if (m.phone.isNotBlank()) {
                mr.addView(tv(m.phone, 12f, false, 0xDDF7EFDC.toInt()).apply {
                    textDirection = View.TEXT_DIRECTION_LTR }, lp(w = W, l = 8))
                mr.addView(tv("اتصال", 10.5f, true, 0xFF0F2040.toInt()).apply {
                    gravity = Gravity.CENTER; background = rounded(gold, 99)
                    setPadding(dp(10), dp(3), dp(10), dp(4))
                    setOnClickListener {
                        try { startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL,
                            android.net.Uri.parse("tel:" + m.phone.filter { it.isDigit() || it == '+' }))) }
                        catch (_: Exception) { toast("مفيش تطبيق اتصال") } } }, lp(w = W))
            }
            reg.addView(mr, lp(w = M, t = 5))
        }
        histBox.addView(reg, lp(w = M, t = 10))
        if (t.hist.isEmpty()) {
            histBox.addView(tv("لسه ما لعبش ماتشات — أول ما يخلص ماتش هتلاقي درجته هنا",
                11f, false, 0x99F7EFDC.toInt()), lp(w = M, t = 10, l = 4))
        } else t.hist.forEach { h ->
            val hr = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = rounded(0x14FFFFFF.toInt(), 12)
                setPadding(dp(10), dp(7), dp(10), dp(7)) }
            val (rt, rc) = when (h.r) { "w" -> Pair("فاز", green); "l" -> Pair("خسر", red); else -> Pair("تعادل", 0xFF5D6D7E.toInt()) }
            hr.addView(tv(rt, 10f, true, Color.WHITE).apply {
                gravity = Gravity.CENTER; background = rounded(rc, 99)
                setPadding(dp(8), dp(2), dp(8), dp(3)) }, lp(w = W, l = 8))
            hr.addView(tv("" + h.my + " : " + h.opp, 14f, true, Color.WHITE), lp(w = W, r = 8))
            val hc = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            hc.addView(tv(h.matchName, 12f, true, goldL).apply { maxLines = 1 }, lp(w = M))
            hc.addView(tv("ضد " + h.oppName + " • " + fmt(h.ts), 10f, false, 0x99F7EFDC.toInt()), lp(w = M))
            hr.addView(hc, lp(w = 0, weight = 1f))
            histBox.addView(hr, lp(w = M, t = 6))
        }
        card.addView(histBox)

        card.setOnClickListener {
            val show = histBox.visibility == View.GONE
            histBox.visibility = if (show) View.VISIBLE else View.GONE
            if (show) histBox.entrance(0L, 14f)
        }
        card.pressScale()
        card.entrance((70L * i).coerceAtMost(420L), 24f)
        if (highlight != null && highlight.equals(t.name, ignoreCase = true)) card.pop(120L)
        return card
    }

    private fun cell(icon: View, num: String, label: String): View {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = rounded(0x22FFFFFF.toInt(), 16, 1, 0x30C9A227.toInt())
            setPadding(dp(8), dp(8), dp(8), dp(8)) }
        c.addView(icon, lp(w = dp(22), h = dp(22)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        c.addView(tv(num, 19f, true, goldL).apply { gravity = Gravity.CENTER }, lp(w = M))
        c.addView(tv(label, 10f, false, 0xBBF7EFDC.toInt()).apply { gravity = Gravity.CENTER }, lp(w = M))
        return c
    }

    private fun colorFor(n: String): Int =
        AV_COLORS[(n.hashCode() and 0x7FFFFFFF) % AV_COLORS.size]

    private fun fmt(ts: Long): String =
        SimpleDateFormat("d/M", Locale.US).format(java.util.Date(ts))

    /* ═══════════════ منيو الفريق (⋯) ═══════════════ */
    private fun teamSheet(t: TeamsStore.Team) {
        val d = Dialog(this); d.setCanceledOnTouchOutside(true)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xFF152A52.toInt(), 24, 2, gold); elevation = dpf(16)
            setPadding(dp(16), dp(16), dp(16), dp(14)) }
        box.addView(tv(t.name, 17f, true, goldL).apply { gravity = Gravity.CENTER }, lp(w = M))
        box.addView(tv(if (t.alive) "مستمر في المسابقة • " + t.pts + " درجة" else "خسران — مش مكمل • " + t.pts + " درجة",
            11f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))

        val items = mutableListOf<Pair<String, () -> Unit>>()
        if (t.alive) {
            items.add(Pair("أقصِه من المسابقة (خسران)") {
                TeamsStore.setStatus(this, t.name, false)
                toast("«" + t.name + "» بقى خسران — مش مكمل"); refresh()
            })
        } else {
            items.add(Pair("رجّعه كمّل في المسابقة") {
                TeamsStore.setStatus(this, t.name, true)
                toast("«" + t.name + "» رجع مستمر في المسابقة"); refresh()
            })
        }
        items.add(Pair("بيانات الفريق (الأعضاء والتليفونات)") { profileSheet(t) })
        items.add(Pair("تغيير اسم الفريق") { renameDialog(t) })
        items.add(Pair("نقل لمرحلة تانية") { moveSheet(t) })
        items.add(Pair("صفّر درجاته وتاريخه") {
            confirm("تصفير «" + t.name + "»؟", "هتمسح كل درجاته وماتشاته وهيرجع مستمر من أول") {
                TeamsStore.resetStats(this, t.name)
                toast("درجات «" + t.name + "» اتصفّرت"); refresh()
            }
        })
        items.add(Pair("امسح الفريق خالص") {
            confirm("مسح «" + t.name + "»؟", "هيتشال من السجل ومن القايمة المنسدلة في العروض") {
                TeamsStore.remove(this, t.name)
                toast("الفريق اتمسح"); refresh()
            }
        })

        items.forEachIndexed { i, item ->
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = rounded(0x22FFFFFF.toInt(), 14, 1, 0x30C9A227.toInt())
                setPadding(dp(12), dp(10), dp(12), dp(10)) }
            r.addView(tv(item.first, 13.5f, true, Color.WHITE), lp(w = 0, weight = 1f))
            r.addView(TextView(this).apply { text = "‹"; textSize = 14f; setTextColor(goldL) }, lp(w = W))
            r.setOnClickListener { d.dismiss(); item.second() }
            r.pressScale()
            box.addView(r, lp(w = M, t = if (i == 0) 12 else 7))
            r.entrance((60L * i).coerceAtMost(300L), 18f)
        }
        box.addView(tv("إغلاق", 12.5f, true, 0x99FFFFFF.toInt()).apply {
            gravity = Gravity.CENTER; setPadding(dp(8), dp(12), dp(8), dp(2))
            setOnClickListener { d.dismiss() } }, lp(w = M))

        d.setContentView(box)
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.window?.setLayout((resources.displayMetrics.widthPixels * 0.72f).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        d.show()
    }

    private fun stageNameOf(id: String): String = Store.stages.firstOrNull { it.id == id }?.name ?: "غير محددة"

    /** مشاركة قائمة كل الفرق (بالمراحل والأعضاء والتليفونات) — واتساب أو أي تطبيق */
    private fun shareTeams() {
        val sb = StringBuilder()
        Store.stages.forEach { st ->
            val ts = TeamsStore.byStage(this, st.id)
            if (ts.isEmpty()) return@forEach
            sb.append("== ").append(st.name).append(" (").append(ts.size).append(" فريق) ==\n")
            ts.forEachIndexed { i, t ->
                val pr = TeamsStore.profileOf(this, t.name, t.stageId)
                sb.append(i + 1).append(". ").append(t.name)
                when (pr.firstTime) {
                    1 -> sb.append(" — أول مرة")
                    2 -> sb.append(" — مشترك قبل كده").append(if (pr.seasons.isNotBlank()) " (" + pr.seasons + ")" else "")
                }
                sb.append("\n")
                if (pr.leaderName.isNotBlank()) sb.append("   ليدر: ").append(pr.leaderName)
                    .append(if (pr.leaderPhone.isNotBlank()) "  " + pr.leaderPhone else "").append("\n")
                pr.members.forEach { m -> sb.append("   - ").append(m.name).append(if (m.phone.isNotBlank()) "  " + m.phone else "").append("\n") }
            }
            sb.append("\n")
        }
        if (sb.isEmpty()) { toast("مفيش فرق لسه"); return }
        val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, sb.toString()) }
        startActivity(android.content.Intent.createChooser(i, "مشاركة قائمة الفرق"))
    }

    /** نافذة بيانات الفريق: المرحلة + أول مرة/مشترك قبل كده + الأعضاء (اسم + تليفون) */
    private fun profileSheet(t: TeamsStore.Team) {
        val pr = TeamsStore.profileOf(this, t.name, t.stageId)
        var sid = t.stageId
        var ft = pr.firstTime
        val d = Dialog(this); d.setCanceledOnTouchOutside(false)
        d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xFF152A52.toInt(), 24, 2, gold); elevation = dpf(16)
            setPadding(dp(16), dp(16), dp(16), dp(14)) }
        outer.addView(tv("بيانات الفريق", 17f, true, goldL).apply { gravity = Gravity.CENTER }, lp(w = M))
        outer.addView(tv(t.name, 12f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))

        val sc2 = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER }
        val inner = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        fun label(s2: String) = tv(s2, 12f, true, goldL)
        fun field(hintTxt: String, phone: Boolean, initV: String): EditText = EditText(this).apply {
            hint = hintTxt; textSize = 14f; typeface = appFont(); setText(initV)
            setTextColor(Color.WHITE); setHintTextColor(0x66FFFFFF.toInt()); maxLines = 1
            inputType = if (phone) InputType.TYPE_CLASS_PHONE else InputType.TYPE_CLASS_TEXT
            if (phone) { textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.CENTER }
            background = rounded(0x22FFFFFF.toInt(), 12, 1, 0x40FFFFFF.toInt())
            setPadding(dp(10), dp(10), dp(10), dp(10)) }

        /* المرحلة العمرية */
        inner.addView(label("المرحلة العمرية"), lp(w = M, t = 12))
        val stRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val stScroll = android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        stScroll.addView(stRow, FrameLayout.LayoutParams(W, W))
        fun paintSt() {
            stRow.removeAllViews()
            Store.stages.forEach { st ->
                val on = st.id == sid
                val c2 = tv(st.name, 12f, true, if (on) C.NAVYD else Color.WHITE).apply {
                    gravity = Gravity.CENTER; maxLines = 1; isSingleLine = true
                    background = rounded(if (on) gold else 0x22FFFFFF.toInt(), 99, 1, if (on) gold else 0x40C9A227.toInt())
                    setPadding(dp(14), dp(8), dp(14), dp(8))
                    setOnClickListener { sid = st.id; paintSt() } }
                stRow.addView(c2, lp(w = W, h = W, l = 4, r = 4))
            }
        }
        paintSt()
        inner.addView(stScroll, lp(w = M, t = 6))

        /* أول مرة ولا اشترك قبل كده */
        inner.addView(label("المشاركة في المسابقة"), lp(w = M, t = 14))
        val ftRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val seasonsEd = field("أنهي مواسم؟ مثال: الأول والتاني", false, pr.seasons)
        fun paintFt() {
            ftRow.removeAllViews()
            listOf(1 to "أول مرة يشترك", 2 to "اشترك في مواسم فاتت").forEach { (v, lbl) ->
                val on = ft == v
                val c2 = tv(lbl, 12f, true, if (on) C.NAVYD else Color.WHITE).apply {
                    gravity = Gravity.CENTER; maxLines = 1
                    background = rounded(if (on) gold else 0x22FFFFFF.toInt(), 99, 1, if (on) gold else 0x40C9A227.toInt())
                    setPadding(dp(10), dp(9), dp(10), dp(9))
                    setOnClickListener { ft = v; paintFt() } }
                ftRow.addView(c2, lp(w = 0, weight = 1f, l = 4, r = 4))
            }
            seasonsEd.visibility = if (ft == 2) View.VISIBLE else View.GONE
        }
        paintFt()
        inner.addView(ftRow, lp(w = M, t = 6))
        inner.addView(seasonsEd, lp(w = M, t = 8))

        /* ليدر الفريق */
        inner.addView(label("ليدر الفريق (المسؤول عنهم)"), lp(w = M, t = 14))
        val ldRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val leaderNameEd = field("اسم الليدر", false, pr.leaderName)
        val leaderPhoneEd = field("رقم تليفون الليدر", true, pr.leaderPhone)
        ldRow.addView(leaderNameEd, lp(w = 0, weight = 1.1f, r = 6))
        ldRow.addView(leaderPhoneEd, lp(w = 0, weight = 1f))
        inner.addView(ldRow, lp(w = M, t = 6))

        /* الأعضاء */
        inner.addView(label("أعضاء الفريق (الاسم + رقم التليفون)"), lp(w = M, t = 14))
        val membersBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        inner.addView(membersBox, lp(w = M))
        val rows = ArrayList<Triple<View, EditText, EditText>>()
        fun addMemberRow(n: String, ph: String) {
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val ne = field("اسم العضو", false, n)
            val pe = field("رقم التليفون", true, ph)
            val rm = FrameLayout(this).apply {
                background = circle(0x33B03A2E.toInt(), 1, 0x80B03A2E.toInt()) }
            rm.addView(ico("x", Color.WHITE, 2.4f), FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER))
            r.addView(ne, lp(w = 0, weight = 1.1f, r = 6))
            r.addView(pe, lp(w = 0, weight = 1f, r = 6))
            r.addView(rm, lp(w = dp(32), h = dp(32)))
            val tri = Triple<View, EditText, EditText>(r, ne, pe)
            rm.setOnClickListener { membersBox.removeView(r); rows.remove(tri) }
            rows.add(tri)
            membersBox.addView(r, lp(w = M, t = 8))
        }
        if (pr.members.isEmpty()) addMemberRow("", "") else pr.members.forEach { addMemberRow(it.name, it.phone) }
        val addM = tv("+ إضافة عضو", 13f, true, goldL).apply {
            gravity = Gravity.CENTER
            background = rounded(0x22FFFFFF.toInt(), 99, 1, 0x60C9A227.toInt())
            setPadding(dp(14), dp(9), dp(14), dp(9))
            setOnClickListener { addMemberRow("", "") } }
        addM.pressScale()
        inner.addView(addM, lp(w = M, t = 10))
        sc2.addView(inner, FrameLayout.LayoutParams(M, W))
        outer.addView(sc2, LinearLayout.LayoutParams(M, 0, 1f).apply { topMargin = dp(4) })

        val btns = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val cancel = tv("إلغاء", 14f, true, Color.WHITE).apply {
            gravity = Gravity.CENTER; background = rounded(0x33FFFFFF.toInt(), 99)
            setPadding(dp(14), dp(10), dp(14), dp(10)); setOnClickListener { d.dismiss() } }
        val save = tv("حفظ", 14f, true, 0xFF0F2040.toInt()).apply {
            gravity = Gravity.CENTER; background = rounded(gold, 99)
            setPadding(dp(14), dp(10), dp(14), dp(10)) }
        save.setOnClickListener {
            if (ft == 0) { toast("اختار: أول مرة ولا اشترك في مواسم فاتت"); Sfx.wrong(); return@setOnClickListener }
            val lnm = leaderNameEd.text.toString().trim(); val lph = leaderPhoneEd.text.toString().trim()
            if (lph.isNotEmpty() && lnm.isEmpty()) { toast("اكتب اسم الليدر"); Sfx.wrong(); return@setOnClickListener }
            if (lph.isNotEmpty() && lph.count { it.isDigit() } < 8) {
                toast("رقم تليفون الليدر غير صحيح"); Sfx.wrong(); return@setOnClickListener }
            val ms = ArrayList<TeamsStore.Member>()
            for ((_, ne, pe) in rows) {
                val nm = ne.text.toString().trim(); val ph = pe.text.toString().trim()
                if (nm.isEmpty() && ph.isEmpty()) continue
                if (nm.isEmpty()) { toast("اكتب اسم صاحب الرقم " + ph); Sfx.wrong(); return@setOnClickListener }
                if (ph.isNotEmpty() && ph.count { it.isDigit() } < 8) {
                    toast("رقم تليفون «" + nm + "» غير صحيح"); Sfx.wrong(); return@setOnClickListener }
                ms.add(TeamsStore.Member(nm, ph))
            }
            if (sid != t.stageId) {
                if (!TeamsStore.moveStage(this, t.name, sid)) {
                    toast("فيه فريق بنفس الاسم في المرحلة دي"); Sfx.wrong(); return@setOnClickListener }
                stageId = sid; paintStagesRef?.invoke()
            }
            TeamsStore.saveProfile(this, t.name, sid,
                TeamsStore.Profile(ms, ft, if (ft == 2) seasonsEd.text.toString().trim() else "", lnm, lph))
            Sfx.go(); toast("اتحفظت بيانات الفريق"); d.dismiss(); refresh(t.name)
        }
        save.pressScale()
        btns.addView(cancel, lp(w = 0, weight = 1f, l = 4))
        btns.addView(save, lp(w = 0, weight = 1.4f, r = 4))
        outer.addView(btns, lp(w = M, t = 12))

        d.setContentView(outer)
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.window?.setLayout((resources.displayMetrics.widthPixels * 0.94f).toInt(),
            (resources.displayMetrics.heightPixels * 0.82f).toInt())
        d.show()
    }

    private fun renameDialog(t: TeamsStore.Team) {
        val d = Dialog(this); d.setCanceledOnTouchOutside(true)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xFF152A52.toInt(), 24, 2, gold); elevation = dpf(16)
            setPadding(dp(18), dp(16), dp(18), dp(14)) }
        box.addView(tv("تغيير اسم الفريق", 16f, true, goldL).apply { gravity = Gravity.CENTER }, lp(w = M))
        val ed = EditText(this).apply {
            setText(t.name); setSelection(t.name.length); textSize = 16f
            typeface = appFont(); setTextColor(Color.WHITE); maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT
            background = rounded(0x22FFFFFF.toInt(), 14, 1, 0x40FFFFFF.toInt())
            setPadding(dp(12), dp(12), dp(12), dp(12)) }
        box.addView(ed, lp(w = M, t = 12))
        val ok = tv("حفظ", 14f, true, 0xFF0F2040.toInt()).apply {
            gravity = Gravity.CENTER; background = rounded(gold, 99)
            setPadding(dp(14), dp(10), dp(14), dp(10)) }
        ok.setOnClickListener {
            if (TeamsStore.rename(this, t.name, ed.text.toString())) {
                d.dismiss(); toast("اتغير الاسم"); refresh(ed.text.toString().trim())
            } else { toast("الاسم فاضي أو مستخدم لفريق تاني"); Sfx.wrong() }
        }
        ok.pressScale()
        box.addView(ok, lp(w = M, t = 14))
        d.setContentView(box)
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.window?.setLayout((resources.displayMetrics.widthPixels * 0.8f).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        d.show()
    }

    private fun moveSheet(t: TeamsStore.Team) {
        val d = Dialog(this); d.setCanceledOnTouchOutside(true)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xFF152A52.toInt(), 24, 2, gold); elevation = dpf(16)
            setPadding(dp(16), dp(16), dp(16), dp(14)) }
        box.addView(tv("نقل «" + t.name + "» إلى", 16f, true, goldL).apply { gravity = Gravity.CENTER }, lp(w = M))
        Store.stages.forEachIndexed { i, st ->
            val cur = st.id == t.stageId
            val r = tv(st.name + if (cur) "  (الحالية)" else "", 13.5f, true,
                if (cur) goldL else Color.WHITE).apply {
                gravity = Gravity.CENTER
                background = rounded(if (cur) 0x33C9A227.toInt() else 0x22FFFFFF.toInt(), 14, 1, 0x30C9A227.toInt())
                setPadding(dp(12), dp(11), dp(12), dp(11)) }
            r.setOnClickListener {
                if (cur) { d.dismiss(); return@setOnClickListener }
                if (TeamsStore.moveStage(this, t.name, st.id)) {
                    d.dismiss(); stageId = st.id; paintStagesRef?.invoke(); toast("اتنقل إلى " + st.name); refresh(t.name)
                } else { toast("فيه فريق بنفس الاسم في المرحلة دي"); Sfx.wrong() }
            }
            r.pressScale()
            box.addView(r, lp(w = M, t = if (i == 0) 12 else 7))
        }
        box.addView(tv("إغلاق", 12.5f, true, 0x99FFFFFF.toInt()).apply {
            gravity = Gravity.CENTER; setPadding(dp(8), dp(12), dp(8), dp(2))
            setOnClickListener { d.dismiss() } }, lp(w = M))
        d.setContentView(box)
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.window?.setLayout((resources.displayMetrics.widthPixels * 0.78f).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        d.show()
    }

    /* ═══ توزيع الفرق اللي ملهاش مرحلة — عشان التقسيمة تبقى صح ═══ */
    private fun assignSheet() {
        val d = Dialog(this); d.setCanceledOnTouchOutside(true)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xFF152A52.toInt(), 24, 2, gold); elevation = dpf(16)
            setPadding(dp(16), dp(16), dp(16), dp(14)) }
        box.addView(tv("وزّع الفرق على المراحل", 16.5f, true, goldL).apply { gravity = Gravity.CENTER }, lp(w = M))
        box.addView(tv("دوس على اسم المرحلة اللي تحب الفريق يمشي فيها — هينتقل بيها ويختفي من باقي المراحل",
            11f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))
        val scc = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER }
        val gcol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val ghosts = TeamsStore.unassigned(this)
        ghosts.forEachIndexed { gi, g ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(0x22FFFFFF.toInt(), 16, 1, 0x30C9A227.toInt())
                setPadding(dp(12), dp(10), dp(12), dp(10)) }
            card.addView(tv(g.name, 14.5f, true, Color.WHITE), lp(w = M))
            val hr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            Store.stages.forEachIndexed { si, st ->
                val chip = tv(st.name, 11f, true, Color.WHITE).apply {
                    gravity = Gravity.CENTER; maxLines = 1
                    background = rounded(0x22FFFFFF.toInt(), 99, 1, 0x40C9A227.toInt())
                    setPadding(dp(10), dp(6), dp(10), dp(6)) }
                chip.setOnClickListener {
                    if (TeamsStore.moveStage(this, g.name, st.id)) {
                        Sfx.go(); toast("«" + g.name + "» راح مرحلة " + st.name)
                        d.dismiss(); refresh()
                    } else { toast("فيه فريق بنفس الاسم في المرحلة دي"); Sfx.wrong() }
                }
                chip.pressScale()
                hr.addView(chip, lp(w = W, h = W, l = if (si == 0) 0 else 5, t = 6))
            }
            card.addView(hr)
            gcol.addView(card, lp(w = M, t = if (gi == 0) 12 else 8))
        }
        scc.addView(gcol, FrameLayout.LayoutParams(M, W))
        box.addView(scc, LinearLayout.LayoutParams(M, 0, 1f).apply { topMargin = dp(4) })
        box.addView(tv("إغلاق", 12.5f, true, 0x99FFFFFF.toInt()).apply {
            gravity = Gravity.CENTER; setPadding(dp(8), dp(12), dp(8), dp(2))
            setOnClickListener { d.dismiss() } }, lp(w = M))
        d.setContentView(box)
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.window?.setLayout((resources.displayMetrics.widthPixels * 0.72f).toInt(),
            (resources.displayMetrics.heightPixels * 0.72f).toInt())
        d.show()
    }

    /* ═══════════════ تأكيد ═══════════════ */
    private fun confirm(title: String, msg: String, onYes: () -> Unit) {
        val d = Dialog(this); d.setCanceledOnTouchOutside(true)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xFF152A52.toInt(), 24, 2, red); elevation = dpf(16)
            setPadding(dp(18), dp(16), dp(18), dp(14)) }
        box.addView(tv(title, 16f, true, Color.WHITE).apply { gravity = Gravity.CENTER }, lp(w = M))
        box.addView(tv(msg, 12f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = M, t = 4))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val no = TextView(this).apply {
            text = "إلغاء"; textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = rounded(0x33FFFFFF.toInt(), 99)
            setPadding(dp(14), dp(10), dp(14), dp(10)) }
        no.setOnClickListener { d.dismiss() }; no.pressScale()
        row.addView(no, lp(w = 0, weight = 1f, l = 4))
        val yes = TextView(this).apply {
            text = "أيوه كمّل"; textSize = 14f; setTypeface(appFont(), Typeface.BOLD)
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = rounded(red, 99); setPadding(dp(14), dp(10), dp(14), dp(10)) }
        yes.setOnClickListener { d.dismiss(); onYes() }; yes.pressScale()
        row.addView(yes, lp(w = 0, weight = 1f, r = 4))
        box.addView(row, lp(w = M, t = 14))
        d.setContentView(box)
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.window?.setLayout((resources.displayMetrics.widthPixels * 0.78f).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        d.show()
    }
}
