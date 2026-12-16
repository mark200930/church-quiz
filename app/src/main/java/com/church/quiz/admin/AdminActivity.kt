package com.church.quiz.admin

import android.app.Activity
import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import com.church.quiz.common.*

class AdminActivity : FxActivity() {
    private val panes = HashMap<String, ScrollView>()
    private val boxes = HashMap<String, LinearLayout>()
    private val tabBtns = HashMap<String, LinearLayout>()
    private val tabIcons = HashMap<String, IconView>()
    private val tabLabels = HashMap<String, TextView>()
    private val tabIcoKind = mapOf("home" to "home", "servants" to "users", "teams" to "users",
        "admins" to "crown", "stages" to "trophy", "inbox" to "list", "subjects" to "sliders")
    private lateinit var tabsRow: LinearLayout
    private lateinit var flip: FrameLayout
    private var servantQuery = ""
    private var servantFilter = "all"
    private var servantSubFilter = ""
    private var currentTab = ""
    private var teamStageFilter = ""
    private val openStages = HashSet<String>()
    private var stagesInit = false
    private var stagesAnim = true
    private val OK_GREEN = 0xFF2E8B57.toInt()
    private lateinit var statsRow: LinearLayout
    private lateinit var undoBar: LinearLayout
    private lateinit var undoMsg: TextView
    private var undoAction: (() -> Unit)? = null
    private val undoHide = Runnable { hideUndo() }

    private val ALLTABS = listOf(
        "home" to Pair("الرئيسية", null),
        "servants" to Pair("الخدام", "servants"),
        "teams" to Pair("الفرق", "regs"),
        "admins" to Pair("الأدمنات", null),
        "stages" to Pair("المراحل", "stages"),
        "inbox" to Pair("الماتشات", "import"),
        "subjects" to Pair("الإعدادات", null))

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        /* 🚪 تأكيد الخروج — لوحة الأدمن: تسجيل الخروج أو الخروج من البرنامج أو إلغاء */
        exitConfirmEnabled = true
        exitClosesApp = false
        exitActionLabel = "تسجيل الخروج"
        exitTitle = "تأكيد الخروج"
        exitMessage = "عايز تسيب لوحة الأدمن؟ اختار تسجيل الخروج، أو اقفل البرنامج كلها."
        /* 🔒 حماية اللوحة الرئيسية — مارك بس: أي جلسة مش رئيسية بتقفل على طول،
           مهما كان الطريق اللي جاي منها (زرار أو نشاط قديم أو حاجة أخرى) */
        if (!Store.isRoot()) {
            toast("اللوحة الرئيسية للأدمن الرئيسي بس 🔒")
            Sfx.wrong()
            finish(); return
        }
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = vgrad3()
            setPadding(dp(14), dp(12), dp(14), dp(18))
        }

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        val back = TextView(this).apply {
            text = "→"; textSize = 19f; setTextColor(C.GOLDL); gravity = Gravity.CENTER
            background = rounded(0x22FFFFFF.toInt(), 99, 1, 0x60C9A227.toInt())
            setTypeface(appFont(), Typeface.BOLD); elevation = dpf(2)
        }
        back.setOnClickListener { finish() }; back.pressScale()
        head.addView(back, lp(w = dp(44), h = dp(44)))

        val titleBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        }
        titleBox.addView(tv(
            if (Store.isRoot()) "لوحة الأدمن الرئيسي" else "لوحة " + Session.adminRole,
            17f, true, Color.WHITE).apply { gravity = Gravity.CENTER }, lp(w = W))
        titleBox.addView(tv(Store.settings.seasonName + " • لوحة التحكم", 11f, false, C.GOLDL)
            .apply { gravity = Gravity.CENTER }, lp(w = W, t = 2))
        head.addView(titleBox, lp(w = 0, weight = 1f))

        /* 🔔 مركز الإشعارات */
        head.addView(notifBell(44), lp(w = dp(44), h = dp(44), r = 8))

        /* 🖼 شعار المسابقة في الهيدر — نفس هوية أيقونة التطبيق */
        val badge = FrameLayout(this)
        badge.addView(View(this).apply {
            background = circle(0x1FC9A227, 2, C.GOLD)
        }, FrameLayout.LayoutParams(dp(50), dp(50), Gravity.CENTER))
        val badgeLogo = AppLogo.view(this, 42)
        badge.addView(badgeLogo, FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER))
        badge.addView(TextView(this).apply {
            text = if (Store.isRoot()) "👑" else "🛡"
            textSize = 9f; gravity = Gravity.CENTER
            background = circle(C.GOLD)
            elevation = dpf(3)
        }, FrameLayout.LayoutParams(dp(19), dp(19), Gravity.BOTTOM or Gravity.START))
        head.addView(badge, lp(w = dp(50), h = dp(50)))
        root.addView(head, lp(b = 10))
        head.entrance(0L, -24f)
        badgeLogo.pulse()

        statsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        refreshStats()
        root.addView(statsRow, lp(b = 10))
        statsRow.entrance(80L, 20f)

        tabsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(0xFF14274D.toInt(), 26, 1, 0x70C9A227.toInt())
            elevation = dpf(14); setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        flip = FrameLayout(this)
        root.addView(flip, lp(h = 0, weight = 1f, t = 6))
        root.addView(tabsRow, lp(w = M, t = 8))
        val shell = FrameLayout(this)
        shell.addView(root, FrameLayout.LayoutParams(M, M))
        shell.addView(buildUndoBar(), FrameLayout.LayoutParams(M, W, Gravity.BOTTOM).apply {
            setMargins(dp(14), 0, dp(14), dp(96)) })
        setContentView(shell)
        root.applySystemBarsPadding { _, bottom ->
            (undoBar.layoutParams as FrameLayout.LayoutParams).bottomMargin = dp(96) + bottom
            undoBar.requestLayout()
        }

        buildTabs(); selectFirst(); renderAll()
        /* فتح مباشر من إشعار «تسجيل جديد» أو من أي مكان بيبعت tab=teams */
        if (intent?.getStringExtra("tab") == "teams" && tabBtns.containsKey("teams")) selectTab("teams")
        backupBar = statsRow
        backupOwner = false
        startAutoBackup()

        /* 🔐 لو الرمز الافتراضي رجع من نسخة قديمة/استيراد — تغييره إجباري للرئيسي */
        if (Store.isRoot() && Store.settings.pin == "1234") {
            android.app.AlertDialog.Builder(this)
                .setTitle("تغيير الرمز الافتراضي")
                .setMessage("رمز الأدمن الرئيسي ما زال الرمز الافتراضي المعروف. لازم تغيّره الآن لحماية البيانات.")
                .setPositiveButton("تغيير الآن") { _, _ -> pinSheet() }
                .setCancelable(false)
                .show()
        }
    }

    /* ================= مكوّنات مشتركة ================= */
    private fun statChip(icon: String, num: Int, label: String, onTap: (() -> Unit)? = null): View {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = rounded(0x1AFFFFFF.toInt(), 18, 1, 0x40C9A227.toInt())
            setPadding(dp(6), dp(10), dp(6), dp(10))
            if (onTap != null) {
                isClickable = true
                setOnClickListener { Sfx.tick(); onTap() }
                pressScale()
            }
        }
        c.addView(TextView(this).apply {
            text = icon; textSize = 12f; gravity = Gravity.CENTER
            background = circle(0x26C9A227, 1, 0x66C9A227.toInt())
        }, lp(w = dp(28), h = dp(28)))
        val n = tv("0", 18f, true, C.GOLDL).apply { gravity = Gravity.CENTER }
        n.countUp(num)
        c.addView(n, lp(w = W, t = 5))
        c.addView(tv(label, 10.5f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = W, t = 1))
        return c
    }

    private fun pill(text: String, bg: Int, fg: Int, size: Float = 11f): TextView =
        tv(text, size, true, fg).apply {
            background = rounded(bg, 99)
            setPadding(dp(10), dp(3), dp(10), dp(3))
        }

    private fun emptyCard(icon: String, title: String, sub: String? = null): View {
        val e = glassCard()
        e.gravity = Gravity.CENTER
        e.addView(tv(icon, 34f).apply { gravity = Gravity.CENTER }, lp(w = W))
        e.addView(tv(title, 14.5f, true, C.GREY).apply { gravity = Gravity.CENTER }, lp(w = W, t = 6))
        if (sub != null) e.addView(tv(sub, 12f, false, C.GREY).apply { gravity = Gravity.CENTER }, lp(w = W, t = 4))
        e.pop()
        return e
    }

    private fun fullGrad(): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(C.NAVY, C.NAVYD)).apply {
            cornerRadius = dpf(22)
        }

    private fun glassCard(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(0xF7FFFFFF.toInt(), 22, 1, 0x60C9A227.toInt())
        elevation = dpf(8)
        setPadding(dp(18), dp(18), dp(18), dp(18))
    }

    private fun sectionHeader(icon: String, title: String, sub: String? = null): View {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        r.addView(TextView(this).apply {
            text = icon; textSize = 17f; gravity = Gravity.CENTER
            background = circle(0x22C9A227, 1, 0x60C9A227.toInt())
        }, lp(w = dp(40), h = dp(40), r = 10))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(title, 16.5f, true, C.NAVY))
        if (sub != null) col.addView(tv(sub, 11.5f, false, C.GREY), lp(t = 1))
        r.addView(col, lp(w = 0, weight = 1f))
        return r
    }

    private fun progress(pct: Int, color: Int = C.GOLD): View {
        val p = pct.coerceIn(0, 100)
        val track = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; background = rounded(C.LINE, 99)
        }
        track.addView(View(this).apply { background = rounded(color, 99) },
            lp(w = 0, h = dp(7), weight = p.toFloat()))
        track.addView(View(this), lp(w = 0, h = dp(7), weight = (100 - p).toFloat()))
        return track
    }

    private fun avatar(letter: String, bg: Int, size: Int = 46): TextView = TextView(this).apply {
        text = letter
        textSize = size * 0.36f; setTextColor(Color.WHITE)
        setTypeface(appFont(), Typeface.BOLD)
        gravity = Gravity.CENTER
        background = circle(bg, 2, 0x60C9A227.toInt())
        minHeight = dp(size); minWidth = dp(size)
        elevation = dpf(3)
    }

    private val AV_COLORS = intArrayOf(
        0xFF1B3564.toInt(), 0xFF2A4B85.toInt(), 0xFF7A4B9C.toInt(),
        0xFF2E8B57.toInt(), 0xFFB5651D.toInt(), 0xFF1F7A8C.toInt())

    private fun colorFor(n: String): Int = AV_COLORS[(n.hashCode() and 0x7FFFFFFF) % AV_COLORS.size]

    /* ================= الشيتات السفلية ================= */
    /* ⭕ حلقة الجاهزية الكبيرة في بطاقة الرئيسية */
    private class BigRing(ctx: Context) : View(ctx) {
        private val d = ctx.resources.displayMetrics.density
        private val track = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE; strokeWidth = 8f * d; color = 0x33FFFFFF }
        private val arc = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.STROKE; strokeWidth = 8f * d
            strokeCap = android.graphics.Paint.Cap.ROUND; color = C.GOLD }
        private val txt = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = android.graphics.Paint.Align.CENTER; isFakeBoldText = true
            textSize = 19f * d; color = C.GOLDL; typeface = ctx.appFont() }
        private val box = android.graphics.RectF()
        private var shown = 0f
        private var label = "0%"
        fun bind(pct: Int) {
            val to = pct.coerceIn(0, 100) / 100f
            label = pct.coerceIn(0, 100).toString() + "%"
            android.animation.ValueAnimator.ofFloat(0f, to).apply {
                duration = 800
                addUpdateListener { shown = it.animatedValue as Float; invalidate() }
            }.start()
        }
        override fun onDraw(c: android.graphics.Canvas) {
            val pad = arc.strokeWidth / 2f + 1f
            box.set(pad, pad, width - pad, height - pad)
            c.drawOval(box, track)
            if (shown > 0f) c.drawArc(box, -90f, 360f * shown, false, arc)
            val y = height / 2f - (txt.descent() + txt.ascent()) / 2f
            c.drawText(label, width / 2f, y, txt)
        }
    }

    private class MaxHeightScroll(c: Context, private val maxH: Int) : ScrollView(c) {
        override fun onMeasure(w: Int, h: Int) {
            super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST))
        }
    }

    private class Tgl(val view: View, val get: () -> Boolean, val set: (Boolean) -> Unit)

    private class PermDef(val id: String, val icon: String, val label: String, val desc: String,
                          val get: () -> Boolean, val set: (Boolean) -> Unit)

    private fun openSheet(icon: String, title: String, sub: String?,
                          build: (LinearLayout, LinearLayout, Dialog) -> Unit): Dialog {
        val dlg = Dialog(this)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedCorners(Color.WHITE, 28, 28, 0, 0)
            setPadding(0, dp(10), 0, 0)
        }
        outer.addView(View(this).apply { background = rounded(C.LINE, 99) },
            lp(w = dp(44), h = dp(5), b = 12).apply { gravity = Gravity.CENTER_HORIZONTAL })

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(4), dp(20), dp(12))
        }
        head.addView(tv(icon, 20f).apply {
            gravity = Gravity.CENTER; background = circle(0x22C9A227, 1, 0x80C9A227.toInt())
        }, lp(w = dp(46), h = dp(46), r = 12))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(title, 17f, true, C.NAVY).apply { maxLines = 2 })
        if (sub != null) col.addView(tv(sub, 12f, false, C.GREY), lp(t = 2))
        head.addView(col, lp(w = 0, weight = 1f))
        outer.addView(head, lp(w = M))
        outer.addView(View(this).apply { background = rounded(C.LINE, 99) },
            lp(w = M, h = dp(1), l = 20, r = 20, b = 6))

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), dp(10))
        }
        val scroll = MaxHeightScroll(this, (resources.displayMetrics.heightPixels * 0.68f).toInt()).apply {
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
        }
        scroll.addView(content, FrameLayout.LayoutParams(M, W))
        outer.addView(scroll, lp(w = M, h = W))
        val foot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), dp(14))
        }
        outer.addView(foot, lp(w = M))

        build(content, foot, dlg)
        dlg.setContentView(outer)
        dlg.window?.let { w ->
            w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            w.setGravity(Gravity.BOTTOM)
            w.setDimAmount(0.55f)
            w.setWindowAnimations(android.R.style.Animation_InputMethod)
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            w.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        ViewCompat.setOnApplyWindowInsetsListener(outer) { v, wi ->
            val bottom = wi.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            v.setPadding(0, dp(10), 0, bottom)
            wi
        }
        dlg.show()
        return dlg
    }

    private fun confirm(msg: String, onYes: () -> Unit) {
        val danger = msg.contains("تمسح") || msg.contains("هترجّع") || msg.contains("هتتمسح")
        openSheet(if (danger) "⚠️" else "❓", "تأكيد", null) { content, foot, dlg ->
            content.addView(tv(msg, 14.5f, false, C.INK).apply { setLineSpacing(0f, 1.25f) }, lp(w = M, b = 6))
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(btn("أيوه", bg = if (danger) C.RED else C.GOLD,
                fg = if (danger) Color.WHITE else C.NAVYD, r = 14) { dlg.dismiss(); onYes() },
                lp(w = 0, weight = 1f, l = 6))
            row.addView(btn("لا", bg = C.SELBG, fg = C.NAVY, r = 14) { dlg.dismiss() },
                lp(w = 0, weight = 1f, r = 6))
            foot.addView(row, lp(w = M))
        }
    }

    private fun actionSheet(title: String, sub: String?, items: List<Triple<String, Int, () -> Unit>>) {
        openSheet("✨", title, sub) { content, foot, dlg ->
            items.forEachIndexed { i, (label, color, action) ->
                val danger = color == C.RED
                val r = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(16), dp(14), dp(16), dp(14))
                }
                r.ripple(rounded(if (danger) 0x14B03A2E else C.BG, 16, 1,
                    if (danger) 0x33B03A2E else C.LINE))
                r.addView(tv(label, 15f, true, color), lp(w = 0, weight = 1f))
                r.addView(tv("‹", 22f, true, C.GREY))
                r.setOnClickListener { dlg.dismiss(); action() }
                r.pressScale()
                content.addView(r, lp(w = M, t = if (i == 0) 0 else 8))
            }
            foot.addView(btn("إغلاق", bg = C.SELBG, fg = C.NAVY, r = 14) { dlg.dismiss() }, lp(w = M))
        }
    }

    private fun textDialog(title: String, hint: String, initial: String, ok: String, onOk: (String) -> Unit) {
        val d = openSheet("✏️", title, null) { content, foot, dlg ->
            val inp = edt(hint); inp.setText(initial); inp.setSelection(inp.text.length)
            inp.setSingleLine(true); inp.imeOptions = EditorInfo.IME_ACTION_DONE
            content.addView(inp, lp(w = M))
            fun submit() {
                val v = inp.text.toString().trim()
                if (v.isEmpty()) { toast("أدخل نصاً أولاً"); return }
                dlg.dismiss(); onOk(v)
            }
            inp.setOnEditorActionListener { _, _, _ -> submit(); true }
            foot.addView(btn(ok, bg = C.GOLD, fg = C.NAVYD, r = 14) { submit() }, lp(w = M))
            inp.requestFocus()
        }
        d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }

    private fun makeToggle(initial: Boolean, onChange: (Boolean) -> Unit): Tgl {
        val tw = dp(50); val th = dp(28); val pad = dp(3); val knob = th - pad * 2
        val f = FrameLayout(this).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR }
        val thumb = View(this).apply { background = circle(Color.WHITE); elevation = dpf(2) }
        f.addView(thumb, FrameLayout.LayoutParams(knob, knob).apply { setMargins(pad, pad, pad, pad) })
        var on = initial
        val travel = (tw - knob - pad * 2).toFloat()
        fun paint(anim: Boolean) {
            f.background = rounded(if (on) C.GOLD else 0xFFCBD2E1.toInt(), 99)
            val x = if (on) travel else 0f
            if (anim) thumb.animate().translationX(x).setDuration(170).start() else thumb.translationX = x
        }
        paint(false)
        f.setOnClickListener { on = !on; paint(true); onChange(on) }
        return Tgl(f, { on }, { v -> if (on != v) { on = v; paint(true); onChange(v) } })
    }

    /* ================= أرقام حيّة + تراجع ================= */
    private fun refreshStats() {
        statsRow.removeAllViews()
        statsRow.addView(statChip("🧑‍🤝‍🧑", Store.settings.servants.size, "خادم") {
            selectTab("servants")
        }, lp(w = 0, weight = 1f, r = 4))
        statsRow.addView(statChip("🏆", Store.stages.size, "مرحلة") {
            selectTab("stages")
        }, lp(w = 0, weight = 1f, l = 2, r = 2))
        statsRow.addView(statChip("🎮", Store.matches.size, "ماتش") {
            selectTab("inbox")
        }, lp(w = 0, weight = 1f, l = 4))
    }

    private fun buildUndoBar(): LinearLayout {
        undoBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(C.NAVYD, 18, 1, 0x80C9A227.toInt())
            elevation = dpf(14); setPadding(dp(16), dp(10), dp(10), dp(10))
            visibility = View.GONE
        }
        undoMsg = tv("", 13.5f, true, Color.WHITE)
        undoBar.addView(undoMsg, lp(w = 0, weight = 1f))
        undoBar.addView(chipBtn("↩ تراجع", bg = C.GOLD, fg = C.NAVYD) {
            val a = undoAction
            hideUndo()
            a?.invoke()
        })
        return undoBar
    }

    private fun showUndo(msg: String, onUndo: () -> Unit) {
        undoAction = onUndo
        undoMsg.text = msg
        undoBar.removeCallbacks(undoHide)
        undoBar.animate().cancel()
        undoBar.visibility = View.VISIBLE
        undoBar.alpha = 0f; undoBar.translationY = dpf(30)
        undoBar.animate().alpha(1f).translationY(0f).setDuration(260).start()
        undoBar.postDelayed(undoHide, 6000)
    }

    private fun hideUndo() {
        undoAction = null
        undoBar.removeCallbacks(undoHide)
        undoBar.animate().cancel()
        undoBar.animate().alpha(0f).translationY(dpf(30)).setDuration(200)
            .withEndAction { undoBar.visibility = View.GONE }.start()
    }

    /* ================= المراجعة والاعتماد ================= */
    private fun approvedCell(mid: String, subject: String): Int =
        Store.entries.filter { it.subject == subject }
            .sumOf { e -> e.questions.count { it.matchId == mid && it.status == "approved" } }

    private fun isShowReady(m: MatchDef): Boolean {
        val subjects = Store.settings.subjects
        return subjects.any { Store.subjectNeed(it) > 0 } &&
                subjects.all { approvedCell(m.id, it) >= Store.subjectNeed(it) }
    }

    private fun pendingCount(mid: String): Int =
        Store.entries.sumOf { e ->
            e.questions.count { it.matchId == mid && (it.status == "new" || it.status == "reviewed") }
        }

    /* ================= ربط الخادم بالمادة ================= */
    private fun pickSubject(name: String) {
        val cur = Store.subjectOf(name)
        val items = ArrayList<Triple<String, Int, () -> Unit>>()
        Store.settings.subjects.forEach { sj ->
            items.add(Triple((if (sj == cur) "✅  " else "📚  ") + sj,
                if (sj == cur) OK_GREEN else C.NAVY) { assignSubjectTo(name, sj) })
        }
        if (cur != null) items.add(Triple("➖  بدون مادة", C.RED) { assignSubjectTo(name, null) })
        if (items.isEmpty()) { toast("أضف المواد أولاً من تبويب الإعدادات"); return }
        actionSheet("مادة " + name, "اختر المادة التي يخدم فيها", items)
    }

    private fun assignSubjectTo(name: String, subject: String?) {
        Store.assignSubject(name, subject); Store.save(); renderAll()
        toast(if (subject != null) "اتحدد: " + subject + " ✅" else "اتشالت المادة")
        if (subject == null) return
        val wrong = Store.entries.filter { it.name.trim() == name.trim() && it.subject != subject }
        if (wrong.isNotEmpty()) {
            confirm("عند " + name + " " + wrong.sumOf { it.questions.size } +
                    " سؤال متسجلين في مادة تانية — تنقلهم لمادة " + subject + "؟") { fixMismatch(wrong) }
        }
    }

    private fun fixMismatch(list: List<Entry>) {
        val snap = Store.snapshot()
        var moved = 0
        list.toList().forEach { if (Store.moveEntryToAssigned(it)) moved++ }
        Store.save(); renderAll()
        if (moved > 0) showUndo("اتنقل " + moved + " إدخال لمادة صح") {
            Store.restore(snap, this); renderAll()
        }
    }

    private fun mismatchSheet() {
        val wrong = Store.mismatchedEntries()
        if (wrong.isEmpty()) { toast("لا توجد أخطاء ✅"); return }
        val items = ArrayList<Triple<String, Int, () -> Unit>>()
        items.add(Triple("🔀  نقل الكل لمادته (" + wrong.size + ")", C.NAVY) { fixMismatch(wrong) })
        wrong.take(8).forEach { e ->
            items.add(Triple("📝  " + e.name + ": " + e.subject + " ← " + Store.subjectOf(e.name), C.GOLD) {
                fixMismatch(listOf(e))
            })
        }
        actionSheet("أسئلة في مادة غلط", "مادة الإدخال غير مادة الخادم المحددة", items)
    }

    private fun unassignedSheet() {
        val items = ArrayList<Triple<String, Int, () -> Unit>>()
        if (Store.entries.isNotEmpty()) items.add(Triple("🪄  توزيع تلقائي من أسئلتهم", C.NAVY) {
            val n = Store.autoAssignFromEntries()
            Store.save(); renderAll(); toast(if (n > 0) "تم توزيع " + n + " خادم ✅" else "لا توجد بيانات كافية للتوزيع")
        })
        items.add(Triple("👆  هحدد بنفسي (عرض الخدام من غير مادة)", C.GOLD) {
            servantFilter = "nosub"; servantSubFilter = ""; selectTab("servants"); renderServants()
        })
        actionSheet("خدام من غير مادة", Store.unassignedServants().take(4).joinToString("، ") +
                (if (Store.unassignedServants().size > 4) " و…" else ""), items)
    }

    /* ================= حسابات الجاهزية ================= */
    private fun cellCount(mid: String, subject: String): Int =
        Store.entries.filter { it.subject == subject }
            .sumOf { e -> e.questions.count { it.matchId == mid } }

    private data class Gap(val servant: String, val subject: String, val lines: List<String>, val missing: Int)

    private fun gaps(): List<Gap> {
        val out = ArrayList<Gap>()
        Store.entries.forEach { e ->
            val exp = Store.subjectNeed(e.subject)
            if (exp <= 0) return@forEach
            val lines = ArrayList<String>(); var miss = 0
            Store.matches.forEach { m ->
                val have = e.questions.count { it.matchId == m.id }
                if (have < exp) {
                    lines.add(m.name + " (ناقص " + (exp - have) + ")"); miss += exp - have
                }
            }
            if (miss > 0) out.add(Gap(e.name, e.subject, lines, miss))
        }
        return out.sortedByDescending { it.missing }
    }

    private fun shareText(msg: String) {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"; putExtra(Intent.EXTRA_TEXT, msg)
        }
        startActivity(Intent.createChooser(i, "ابعت التذكير (واتساب)"))
    }

    private fun remindMsg(g: Gap): String =
        "يا أ/" + g.servant + " 🌟\nباقي عندك " + g.missing + " سؤال في مادة " + g.subject + ":\n" +
                g.lines.take(6).joinToString("\n") { "• " + it } + "\nربنا يباركك 🙏"

    private fun remindAllMsg(list: List<Gap>): String =
        "تذكير لكل الخدام 🌟\n" +
                list.joinToString("\n") { "• أ/" + it.servant + " (" + it.subject + "): ناقص " + it.missing } +
                "\nمستنيين أسئلتكم 🙏"

    /* تحميل الماتش: PDF / PowerPoint / Excel */
    private fun exportMatch(m: MatchDef) {
        fun share(f: java.io.File, mime: String, title: String) {
            val uri = FileProvider.getUriForFile(this, "$packageName.fp", f)
            val i = Intent(Intent.ACTION_SEND).apply {
                type = mime; putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(i, title))
        }
        actionSheet("تحميل الماتش", m.name, listOf(
            Triple("📄  PDF — السؤال والإجابة في صفحة", C.NAVY) {
                try { share(Exporter.pdf(this, Store.settings.compName, m.name, m.id),
                    "application/pdf", "احفظ أو ابعت الـ PDF")
                } catch (e: IllegalStateException) { toast("الماتش فارغ — اعتمد الأسئلة أولاً")
                } catch (_: Exception) { toast("حصلت مشكلة في التصدير") } },
            Triple("📊  PowerPoint — تصميم العرض", C.NAVY) {
                val list = Store.matchItems(m.id)
                if (list.isEmpty()) toast("الماتش فارغ — اعتمد الأسئلة أولاً")
                else try { share(Pptx.export(this, Store.settings.compName, m.name, list, emptyMap()),
                    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                    "ابعت أو احفظ البوربوينت")
                } catch (_: Exception) { toast("حصلت مشكلة في التصدير") } },
            Triple("📗  Excel — الفقرات والخدام والاعتماد", C.NAVY) {
                try { share(Exporter.xlsx(this, m.name, m.id),
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "احفظ أو ابعت الإكسيل")
                } catch (_: Exception) { toast("حصلت مشكلة في التصدير") } }
        ))
    }

    /* معاينة: بيطلّع ملف البوربوينت (بكل الأسئلة غير المرفوضة) ويفتحه على الجهاز */
    private fun previewPptx(m: MatchDef) {
        val list = Store.matchItems(m.id, true)
        if (list.isEmpty()) { toast("الماتش فارغ — لا توجد أسئلة للمعاينة"); return }
        try {
            val f = Pptx.export(this, Store.settings.compName, m.name + " (معاينة)", list, emptyMap())
            val uri = FileProvider.getUriForFile(this, "$packageName.fp", f)
            val i = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.openxmlformats-officedocument.presentationml.presentation")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try { startActivity(Intent.createChooser(i, "افتح المعاينة بـ")) }
            catch (_: android.content.ActivityNotFoundException) {
                toast("لا يوجد تطبيق لفتح ملفات PowerPoint — ثبّت PowerPoint أو WPS أو Google Slides")
            }
        } catch (_: Exception) { toast("حصلت مشكلة في عمل المعاينة") }
    }

    /* ================= التابات ================= */
    private fun buildTabs() {
        tabsRow.removeAllViews(); tabBtns.clear(); panes.clear(); boxes.clear(); flip.removeAllViews()

        val visible = ArrayList<Pair<String, String>>()
        ALLTABS.forEach { t ->
            val key = t.first
            val title = t.second.first
            val perm = t.second.second
            when {
                key == "admins" -> if (Store.isRoot()) visible.add(key to title)
                key == "subjects" -> visible.add(key to title)
                perm == null -> visible.add(key to title)
                else -> if (Store.can(perm)) visible.add(key to title)
            }
        }

        tabIcons.clear(); tabLabels.clear()
        visible.forEachIndexed { i, entry ->
            val k = entry.first
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(dp(4), dp(8), dp(4), dp(7)) }
            val ic = ico(tabIcoKind[k] ?: "star", C.CREAM, 2f)
            val lb = tv(entry.second, 10.5f, true, C.CREAM).apply {
                gravity = Gravity.CENTER; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
            item.addView(ic, lp(w = dp(23), h = dp(23)).apply { gravity = Gravity.CENTER_HORIZONTAL })
            item.addView(lb, lp(w = W, t = 3).apply { gravity = Gravity.CENTER_HORIZONTAL })
            item.setOnClickListener { selectTab(k) }
            item.pressScale()
            tabBtns[k] = item; tabIcons[k] = ic; tabLabels[k] = lb
            tabsRow.addView(item, lp(w = 0, weight = 1f, l = 2, r = 2))
            item.pop(40L * i)
        }

        visible.forEach { entry ->
            val k = entry.first
            val sc = ScrollView(this).apply {
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                visibility = View.GONE
            }
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(2), dp(6), dp(2), dp(24))
            }
            sc.addView(box); panes[k] = sc; boxes[k] = box
            flip.addView(sc, FrameLayout.LayoutParams(M, M))
        }
    }

    private fun selectFirst() {
        val first = ALLTABS.map { it.first }.firstOrNull { tabBtns.containsKey(it) } ?: return
        selectTab(first)
    }

    private fun selectTab(k: String) {
        val changed = currentTab != k
        currentTab = k
        panes.keys.forEach { key ->
            val p = panes[key]; val tb = tabBtns[key]
            if (p != null && tb != null) {
                p.visibility = if (key == k) View.VISIBLE else View.GONE
                val on = key == k
                tb.background = if (on) rounded(C.GOLD, 20) else rounded(0x00000000, 20)
                tb.elevation = if (on) dpf(4) else 0f
                tabIcons[key]?.set(tabIcoKind[key] ?: "star", if (on) C.NAVYD else C.CREAM)
                tabLabels[key]?.setTextColor(if (on) C.NAVYD else C.CREAM)
            }
        }
        if (k == "home") renderHome()
        if (k == "teams") { renderTeams(); pullRegsNow(false) }
        if (changed) panes[k]?.entrance(0L, 22f)
    }

    private var resumedOnce = false
    override fun onResume() {
        super.onResume()
        /* تسجيل الجهاز لاستقبال إشعار فوري (FCM) */
        FcmToken.register(this)
        /* بعد الرجوع من استيراد الأسئلة — تتحدث الأرقام والقوائم */
        Cloud.autoAdmin(this, false) { n ->
            toast("وصلت أسئلة جديدة من الخدام (" + n + " ملف)"); renderAll() }
        /* سحب فوري لتسجيلات المخدومين عند فتح اللوحة — الإشعار بيوصل بياناته على طول */
        pullRegsNow(false)
        if (resumedOnce) renderAll() else {
            resumedOnce = true
            if (Store.settings.pin == "1234" || Store.admins.any { it.pin == "2468" })
                toast("تنبيه: الرمز الافتراضي لسه شغال — غيّره من الإعدادات قبل المسابقة")
        }
    }

    /** بيتنادى من المزامنة التلقائية لما توصل أسئلة جديدة من الخدام */
    fun cloudRefresh() { if (!isFinishing) renderAll() }

    override fun onPause() {
        super.onPause()
        /* ☁️ أي تعديل في المراحل/الماتشات/الخدام بيتنشر للخدام تلقائياً */
        if (Cloud.enabled && Store.isRoot()) Cloud.publishConfig(this, false) { _, _ -> }
    }

    private fun renderAll() {
        refreshStats()
        renderHome()
        renderServants()
        renderTeams()
        if (Store.isRoot()) renderAdmins()
        renderStages()
        if (Store.can("import")) renderInbox()
        renderSubjects()
    }

    /* ================= تبويب الفرق ================= */
    /** سحب صامت — المفتاح جوه التطبيق، ومفيش أي حاجة من المستخدم */
    private fun pullRegsNow(manual: Boolean) {
        if (!Store.isAdminSession() || !Store.can("regs")) return
        if (Cloud.regKey(this).isBlank()) return
        Cloud.pullRegistrations(this, manual) { n, err ->
            if (isFinishing) return@pullRegistrations
            if (err.isBlank()) {
                /* حدّث القايمة حتى لو مفيش تسجيلات جديدة — عشان أي تغيير في الحالة يظهر */
                renderTeams(); renderHome(); refreshStats()
                if (n > 0) toast("نزّل $n تسجيل جديد ✅")
            }
        }
    }

    private fun regStages(): List<String> {
        val base = listOf("ابتدائي", "إعدادي", "ثانوي", "شباب جامعة وخريجين")
        val store = Store.stages.map { Store.canonicalStageName(it.name) }
        val fromRegs = RegistrationStore.all(this).map { Store.canonicalStageName(it.ageStage) }
        return (base + store + fromRegs)
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.contains("نهائي", ignoreCase = true) }
            .distinct()
    }

    private fun copyRegLink() {
        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("رابط التسجيل", Cloud.regUrl(this)))
            Sfx.go(); toast("اتنسخ اللينك ✅")
        } catch (_: Exception) { toast("مش قادر أنسخ — انسخ اللينك يدوي") }
    }

    private fun shareRegLink() {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "سجّل بياناتك ضروري: " + Cloud.regUrl(this@AdminActivity))
        }
        try { startActivity(Intent.createChooser(i, "ابعت اللينك")) }
        catch (_: Exception) { toast("مش قادر أشارك اللينك") }
    }

    private fun exportRegs(stage: String) {
        try {
            val f = Exporter.regsXlsx(this, stage, RegistrationStore.all(this))
            val uri = FileProvider.getUriForFile(this, "$packageName.fp", f)
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(i, "احفظ أو ابعت الإكسيل"))
        } catch (_: Exception) { toast("مش قادر أصدّر الملف") }
    }

    /* مكوّنات بنفس روح شاشة «إدارة الفرق»: كحلي/دهبي + كروت شفافة */
    private fun regDarkCard(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(0x22FFFFFF.toInt(), 20, 1, 0x60C9A227.toInt())
        elevation = dpf(8)
        setPadding(dp(14), dp(13), dp(14), dp(13))
    }

    private fun regSectionRow(icon: String, title: String, count: Int, tint: Int): View {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(tint, 99, 1, 0x40C9A227.toInt())
            setPadding(dp(12), dp(7), dp(12), dp(7))
        }
        r.addView(ico(icon, Color.WHITE, 2.3f), lp(w = dp(18), h = dp(18), l = 8))
        r.addView(tv(title, 13.5f, true, Color.WHITE), lp(w = 0, weight = 1f))
        r.addView(tv("" + count, 13f, true, C.GOLDL).apply {
            background = circle(0x30C9A227.toInt(), 1, 0x60C9A227.toInt()); gravity = Gravity.CENTER
            minWidth = dp(30); minHeight = dp(30)
        }, lp(w = dp(30), h = dp(30)))
        return r
    }

    private fun regStatCell(icon: String, num: Int, label: String): View {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = rounded(0x1AFFFFFF.toInt(), 18, 1, 0x40C9A227.toInt())
            setPadding(dp(6), dp(10), dp(6), dp(10))
        }
        c.addView(ico(icon, C.GOLDL, 2.1f), lp(w = dp(24), h = dp(24)).apply {
            gravity = Gravity.CENTER_HORIZONTAL })
        c.addView(tv("" + num, 18f, true, Color.WHITE).apply { gravity = Gravity.CENTER }, lp(w = M, t = 5))
        c.addView(tv(label, 10.5f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = M, t = 1))
        return c
    }

    private fun stageChip(label: String, on: Boolean, click: () -> Unit): View =
        tv(label, 12.5f, true, if (on) C.NAVYD else Color.WHITE).apply {
            gravity = Gravity.CENTER; maxLines = 1; isSingleLine = true
            background = rounded(if (on) C.GOLD else 0x22FFFFFF.toInt(), 99, 1,
                if (on) C.GOLD else 0x40C9A227.toInt())
            setPadding(dp(16), dp(9), dp(16), dp(9))
            setOnClickListener { click() }; pressScale()
        }

    private fun renderTeams() {
        val box = boxes["teams"] ?: return
        box.removeAllViews()
        val stages = regStages()
        if (teamStageFilter.isNotBlank() && teamStageFilter !in stages) teamStageFilter = ""
        val all = RegistrationStore.all(this)
        val regs = if (teamStageFilter.isBlank()) all
        else all.filter { Store.canonicalStageName(it.ageStage) == teamStageFilter }
        val groups = RegistrationStore.teamGroups(this).mapNotNull { g ->
            if (teamStageFilter.isBlank() || Store.canonicalStageName(g.stage) == teamStageFilter) g else null
        }
        val pending = regs.count { !it.applied && !it.rejected }
        val approved = regs.count { it.applied }

        /* ═══ لوحة الأدوات ═══ */
        val tools = regDarkCard()
        tools.addView(regSectionRow("trophy", "الفرق والبيانات", groups.size, 0x332E8B57.toInt()), lp(w = M))

        val stageRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val stageScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            layoutDirection = View.LAYOUT_DIRECTION_RTL; clipToPadding = false
        }
        stageScroll.addView(stageRow, FrameLayout.LayoutParams(M, M))
        val labels = listOf("كل المراحل") + stages
        labels.forEach { label ->
            val picked = if (label == "كل المراحل") "" else label
            stageRow.addView(stageChip(label, picked == teamStageFilter) {
                if (picked != teamStageFilter) { teamStageFilter = picked; renderTeams() }
            }, lp(w = W, h = W, l = 4, r = 4))
        }
        tools.addView(stageScroll, lp(w = M, t = 12))

        val stats = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        stats.addView(regStatCell("users", groups.size, "فرق المرحلة"), lp(w = 0, weight = 1f, l = 3, r = 3))
        stats.addView(regStatCell("bolt", pending, "بانتظار"), lp(w = 0, weight = 1f, l = 3, r = 3))
        stats.addView(regStatCell("trophy", approved, "معتمدة"), lp(w = 0, weight = 1f, l = 3, r = 3))
        tools.addView(stats, lp(w = M, t = 12))
        stats.post { stats.entrance(60L, 16f) }

        val acts1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        acts1.addView(chipBtn("📗 إكسيل المرحلة", bg = 0x33FFFFFF.toInt(), fg = C.GOLDL) {
            exportRegs(teamStageFilter) }, lp(w = 0, weight = 1f, l = 3, r = 3))
        acts1.addView(chipBtn("📗 كل البيانات", bg = 0x33FFFFFF.toInt(), fg = C.GOLDL) {
            exportRegs("") }, lp(w = 0, weight = 1f, l = 3, r = 3))
        acts1.addView(chipBtn("👁 بيانات", bg = C.GOLD, fg = C.NAVYD) {
            startActivity(Intent(this, RegDataActivity::class.java).putExtra("stage", teamStageFilter))
        }, lp(w = 0, weight = 1f, l = 3, r = 3))
        tools.addView(acts1, lp(w = M, t = 11))

        val acts2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        acts2.addView(chipBtn("📋 انسخ اللينك", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) { copyRegLink() },
            lp(w = 0, weight = 1f, l = 3, r = 3))
        acts2.addView(chipBtn("📤 ابعت اللينك", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) { shareRegLink() },
            lp(w = 0, weight = 1f, l = 3, r = 3))
        tools.addView(acts2, lp(w = M, t = 8))
        tools.addView(tv(Cloud.regUrl(this), 10.5f, false, 0xBBF7EFDC.toInt()).apply {
            textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.CENTER
            setTextIsSelectable(true)
        }, lp(w = M, t = 8))
        tools.entrance(0L, 20f)
        box.addView(tools, lp(w = M, b = 12))

        /* ═══ القايمة ═══ */
        val fresh = groups.filter { it.pending > 0 }
        val done = groups.filter { it.pending == 0 && it.approved }
        val rejected = groups.filter { !it.approved && it.rejectedAll }
        fun addSection(icon: String, title: String, tint: Int, list: List<RegistrationStore.TeamGroup>) {
            if (list.isEmpty()) return
            box.addView(regSectionRow(icon, title, list.size, tint), lp(w = M, t = 6))
            list.forEachIndexed { i, g -> box.addView(regTeamRow(g), lp(w = M, t = 8)) }
        }
        addSection("bolt", "جديدة بانتظار الاعتماد", 0xFFC9A227.toInt(), fresh)
        addSection("trophy", "معتمدة — ظاهرة في البرنامج", 0xFF2E8B57.toInt(), done)
        addSection("x", "مرفوضة", 0xFFB03A2E.toInt(), rejected)

        if (groups.isEmpty()) {
            val empty = regDarkCard()
            empty.gravity = Gravity.CENTER
            empty.addView(ico("users", C.GOLDL, 1.9f), lp(w = dp(44), h = dp(44)).apply {
                gravity = Gravity.CENTER_HORIZONTAL })
            empty.addView(tv("لسه مفيش فرق مسجلة", 17f, true, Color.WHITE).apply {
                gravity = Gravity.CENTER }, lp(w = M, t = 8))
            empty.addView(tv("اعمل Share للينك، والبيانات هتنزل هنا لوحدها من غير أي إعداد",
                12f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = M, t = 4))
            empty.entrance(120L, 26f)
            box.addView(empty, lp(w = M, t = 8))
        } else {
            box.addView(tv("اضغط «تفاصيل» في أي فريق عشان تشوف الليدر والمخدومين وتليفوناتهم",
                10.5f, false, 0x99F7EFDC.toInt()).apply { gravity = Gravity.CENTER }, lp(w = M, t = 16))
        }
    }

    private fun regTeamRow(g: RegistrationStore.TeamGroup): View {
        val card = regDarkCard().apply {
            background = rounded(0x22FFFFFF.toInt(), 18, 1,
                if (g.pending > 0) 0x66C9A227.toInt() else 0x403C8B57.toInt())
        }
        val detail = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; visibility = View.GONE
            background = rounded(0x14FFFFFF.toInt(), 12); setPadding(dp(10), dp(8), dp(10), dp(8))
        }

        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(avatar(g.team.trim().take(1).ifBlank { "ف" }, colorFor(g.team), 44), lp(w = dp(44), h = dp(44), l = 10))
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        info.addView(tv(g.team.ifBlank { "بدون فريق" }, 15.5f, true, Color.WHITE).apply { maxLines = 1 }, lp(w = M))
        info.addView(tv("🏷 " + (g.stage.ifBlank { "بدون مرحلة" }), 10.5f, false, C.GOLDL).apply { maxLines = 1 }, lp(w = M, t = 1))
        val status = when {
            g.pending > 0 -> Triple("جديد", 0xFFC9A227.toInt(), C.NAVYD)
            g.approved -> Triple("معتمد", 0xFF2E8B57.toInt(), Color.WHITE)
            else -> Triple("مرفوض", 0xFFB03A2E.toInt(), Color.WHITE)
        }
        val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        line.addView(tv(status.first, 10f, true, status.third).apply {
            background = rounded(status.second, 99); setPadding(dp(8), dp(2), dp(8), dp(3))
        }, lp(w = W, r = 6))
        line.addView(tv("لعب " + g.regs.size + " تسجيل • " + g.pending + " بانتظار",
            10.5f, false, 0xBBF7EFDC.toInt()), lp(w = W))
        info.addView(line, lp(w = M, t = 3))
        top.addView(info, lp(w = 0, weight = 1f))

        top.addView(tv("تفاصيل", 10f, true, C.GOLDL).apply {
            background = rounded(0x22FFFFFF.toInt(), 99, 1, 0x40C9A227.toInt())
            setPadding(dp(8), dp(4), dp(8), dp(4))
            setOnClickListener {
                val show = detail.visibility == View.GONE
                detail.visibility = if (show) View.VISIBLE else View.GONE
                if (show) detail.entrance(0L, 14f)
            }
            pressScale()
        }, lp(w = W, l = 6))
        if (g.pending > 0)
            top.addView(tv("اعتماد", 10f, true, C.NAVYD).apply {
                background = rounded(C.GOLD, 99); setPadding(dp(10), dp(4), dp(10), dp(4))
                setOnClickListener { approveTeamFromTab(g) }; pressScale()
            }, lp(w = W, l = 6))
        card.addView(top)

        val leader = g.regs.firstNotNullOfOrNull { it.leaderName.trim().takeIf { n -> n.isNotBlank() } }
        if (leader != null) {
            val lr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            lr.addView(tv("ليدر: " + leader, 12f, true, Color.WHITE), lp(w = 0, weight = 1f))
            val phone = g.regs.firstNotNullOfOrNull { r ->
                r.phone.trim().takeIf { p -> p.isNotBlank() && r.leaderName.trim().isNotBlank() }
            }.orEmpty()
            if (phone.isNotBlank()) lr.addView(tv(phone, 11.5f, false, C.GOLDL).apply {
                textDirection = View.TEXT_DIRECTION_LTR
                setOnClickListener {
                    try { startActivity(Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + phone.filter { it.isDigit() || it == '+' }))) }
                    catch (_: Exception) { toast("مفيش تطبيق اتصال") }
                }
            }, lp(w = W, l = 8))
            card.addView(lr, lp(w = M, t = 7))
        }

        /*═══ التفاصيل: نفس بيانات ملف الإكسيل ═══*/
        detail.addView(tv("المرحلة: " + g.stage.ifBlank { "—" }, 11f, true, C.GOLDL), lp(w = M))
        if (leader != null) detail.addView(tv("الليدر: " + leader, 11.5f, true, Color.WHITE), lp(w = M, t = 4))
        val fmt = java.text.SimpleDateFormat("d/M/yyyy", java.util.Locale.US)
        g.regs.forEachIndexed { i, r ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(5), 0, dp(5)) }
            row.addView(tv((i + 1).toString() + ". " + r.name.ifBlank { "بدون اسم" }, 12f, true, Color.WHITE), lp(w = M))
            val bits = ArrayList<String>()
            if (r.phone.isNotBlank()) bits.add("📞 " + r.phone)
            if (r.relation.isNotBlank()) bits.add("🔗 " + r.relation)
            val st = when { r.applied -> "معتمد"; r.rejected -> "مرفوض"; else -> "بانتظار" }
            bits.add(st)
            if (r.createdAt > 0) bits.add(fmt.format(java.util.Date(r.createdAt)))
            row.addView(tv(bits.joinToString("   •   "), 10.5f, false, C.CREAM), lp(w = M, t = 1))
            detail.addView(row, lp(w = M))
        }
        card.addView(detail, lp(w = M, t = 8))
        return card
    }

    private fun approveTeamFromTab(g: RegistrationStore.TeamGroup) {
        val n = RegistrationStore.approveTeam(this, g.team, g.stage)
        if (n <= 0) { toast("مفيش تسجيلات جديدة للاعتماد"); Sfx.wrong(); return }
        Sfx.go()
        toast("اتعتمد فريق " + g.team + " (" + n + " مخدوم) ✅")
        NotifStore.add(this, "فريق اتاعتمد",
            g.team + " • " + g.stage.ifBlank { "بدون مرحلة" }, "team", "teams")
        refreshStats(); renderHome(); renderTeams()
    }

    /* ================= الرئيسية ================= */
    private fun taskCard(icon: String, title: String, sub: String, accent: Int, onClick: () -> Unit): View {
        val t = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            elevation = dpf(4); setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        t.ripple(rounded(Color.WHITE, 18, 1, 0x30C9A227.toInt()))
        /* شريط جانبي بلون الأولوية */
        t.addView(View(this).apply { background = rounded(accent, 99) }, lp(w = dp(4), h = dp(36), r = 10))
        t.addView(TextView(this).apply {
            text = icon; textSize = 18f; gravity = Gravity.CENTER
            background = circle((accent and 0x00FFFFFF) or 0x22000000)
        }, lp(w = dp(42), h = dp(42), r = 12))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(title, 14f, true, C.INK))
        col.addView(tv(sub, 11.5f, false, C.GREY), lp(t = 2))
        t.addView(col, lp(w = 0, weight = 1f))
        t.addView(tv("‹", 24f, true, C.GREY))
        t.setOnClickListener { onClick() }
        t.pressScale()
        return t
    }

    private fun cellSheet(m: MatchDef, subject: String, have: Int) {
        val exp = Store.subjectNeed(subject)
        val owners = Store.entries.filter { it.subject == subject }.map { it.name }.distinct()
        val items = ArrayList<Triple<String, Int, () -> Unit>>()
        if (owners.isNotEmpty() && have < exp) {
            items.add(Triple("📲  تذكير " + owners.joinToString("، "), C.NAVY) {
                shareText("يا أ/" + owners.first() + " 🌟\nناقص " + (exp - have) + " سؤال في مادة " +
                        subject + " لـ" + m.name + "\nربنا يباركك 🙏")
            })
        }
        items.add(Triple("👁  فحص الماتش", C.NAVY) {
            startActivity(Intent(this, MatchInspectorActivity::class.java).putExtra("matchId", m.id))
        })
        actionSheet(m.name + " • " + subject,
            "" + have + " من " + exp + (if (owners.isEmpty()) " — لا يوجد خادم مسجّل لهذه المادة" else ""), items)
    }

    private fun renderHome() {
        val box = boxes["home"] ?: return; box.removeAllViews()
        val subjects = Store.settings.subjects
        val exp = Store.expectedPerMatch()
        val matches = Store.matches.filter { m -> Store.stages.any { it.id == m.stageId } }
        val canExport = Store.can("export")

        var filled = 0
        matches.forEach { m -> subjects.forEach { s -> filled += minOf(cellCount(m.id, s), Store.subjectNeed(s)) } }
        val total = matches.size * exp
        val pct = if (total > 0) filled * 100 / total else 0
        val completeMatches = matches.filter { m ->
            subjects.isNotEmpty() && exp > 0 && subjects.all { s -> cellCount(m.id, s) >= Store.subjectNeed(s) }
        }
        val readyMatches = matches.filter { isShowReady(it) }
        val pendingMatches = matches.map { it to pendingCount(it.id) }.filter { it.second > 0 }
        val gapList = gaps()
        val totalMissing = gapList.sumOf { it.missing }
        val never = Store.settings.servants.filter { n -> Store.entries.none { it.name == n } }
        val noSub = Store.unassignedServants()
        val wrongSub = Store.mismatchedEntries()

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = fullGrad(); elevation = dpf(10)
            setPadding(dp(20), dp(18), dp(20), dp(18))
        }
        /* 📊 لوحة الجاهزية: حلقة كبيرة + ثلاث مؤشرات واضحة */
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(AppLogo.view(this, 40), lp(w = dp(44), h = dp(44), r = 12))
        val txtCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        txtCol.addView(tv("جاهزية المسابقة", 15f, true, C.CREAM))
        txtCol.addView(tv(if (total > 0) "" + filled + " من " + total + " سؤالاً جاهزاً"
                          else "لم تُضف ماتشات بعد", 11.5f, false, 0xCCFFFFFF.toInt()), lp(t = 4))
        top.addView(txtCol, lp(w = 0, weight = 1f))
        val ring = BigRing(this); ring.bind(pct)
        top.addView(ring, lp(w = dp(88), h = dp(88)))
        hero.addView(top, lp(w = M))
        fun tile(num: Int, label: String): View {
            val t = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(0x1FFFFFFF, 14, 1, 0x30FFFFFF)
                setPadding(dp(6), dp(9), dp(6), dp(9)) }
            t.addView(tv("" + num, 19f, true, Color.WHITE).apply { gravity = Gravity.CENTER }, lp(w = W))
            t.addView(tv(label, 10.5f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = W, t = 1))
            return t
        }
        val hs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        hs.addView(tile(completeMatches.size, "ماتش مكتمل"), lp(w = 0, weight = 1f, l = 3, r = 3))
        hs.addView(tile(matches.size - completeMatches.size, "ماتش ناقص"), lp(w = 0, weight = 1f, l = 3, r = 3))
        hs.addView(tile(never.size, "لم يرسلوا أسئلة"), lp(w = 0, weight = 1f, l = 3, r = 3))
        hero.addView(hs, lp(w = M, t = 14))
        box.addView(hero, lp(b = 14))
        hero.entrance(0L, 30f)

        box.addView(tv("المطلوب الآن", 15f, true, Color.WHITE), lp(b = 8, l = 4))
        var tasks = 0
        val unread = try { NotifStore.unread(this) } catch (_: Exception) { 0 }
        if (unread > 0) {
            tasks++
            box.addView(taskCard("🔔", "$unread إشعار جديد", "تسجيلات مخدومين، أسئلة خدام، ورسائل الأدمن", C.GOLD) {
                startActivity(Intent(this, com.church.quiz.common.NotificationsActivity::class.java))
            }, lp(b = 10))
        }
        if (Store.matches.isEmpty() && Store.can("stages")) {
            tasks++
            box.addView(taskCard("🏗", "لا توجد ماتشات بعد", "أنشئ مرحلة وماتشاً من تبويب المراحل", C.GOLD) {
                selectTab("stages")
            }, lp(b = 10))
        }
        if (noSub.isNotEmpty() && Store.can("servants")) {
            tasks++
            box.addView(taskCard("⚠️", "" + noSub.size + " خادم من غير مادة",
                noSub.take(3).joinToString("، ") + (if (noSub.size > 3) " و…" else "") + " — اضغط لتحديد المادة",
                C.RED) { unassignedSheet() }, lp(b = 10))
        }
        if (wrongSub.isNotEmpty() && Store.can("servants")) {
            tasks++
            box.addView(taskCard("🔀", "" + wrongSub.size + " إدخال في مادة غير صحيحة",
                "أسئلة سُجّلت في مادة غير مادة الخادم — اضغط للتصحيح", C.GOLD) { mismatchSheet() }, lp(b = 10))
        }
        if (never.isNotEmpty()) {
            tasks++
            box.addView(taskCard("📭", "" + never.size + " خادم لم يرسلوا أسئلة بعد",
                never.take(3).joinToString("، ") + (if (never.size > 3) " و…" else "") + " — اضغط لإرسال تذكير",
                C.RED) {
                shareText("تذكير 🌟\nمستنيين أسئلة من: " + never.joinToString("، ") + "\nربنا يباركم 🙏")
            }, lp(b = 10))
        }
        if (gapList.isNotEmpty()) {
            tasks++
            box.addView(taskCard("✍️", "" + totalMissing + " سؤال ناقص عند " + gapList.size + " خادم",
                "اضغط لإرسال تذكير للجميع", C.GOLD) { shareText(remindAllMsg(gapList)) }, lp(b = 10))
        }
        if (readyMatches.isNotEmpty() && canExport) {
            tasks++
            box.addView(taskCard("🎬", "" + readyMatches.size + " ماتش جاهز للعرض",
                "اضغط لتصدير ملف PowerPoint", OK_GREEN) {
                actionSheet("ماتشات جاهزة", "اختر ماتشاً للتصدير",
                    readyMatches.take(6).map { m ->
                        Triple("📤  " + m.name, C.NAVY) { exportMatch(m) }
                    })
            }, lp(b = 10))
        }
        if (pendingMatches.isNotEmpty() && Store.can("review")) {
            tasks++
            box.addView(taskCard("📝", "" + pendingMatches.sumOf { it.second } + " سؤال بانتظار المراجعة والاعتماد",
                "في " + pendingMatches.size + " ماتش — اضغط لاختيار ماتش", C.GOLD) {
                actionSheet("بانتظار الاعتماد", "اختر ماتشاً لمراجعته",
                    pendingMatches.take(8).map { pm ->
                        Triple("👁  " + pm.first.name + " (" + pm.second + ")", C.NAVY) {
                            startActivity(Intent(this, MatchInspectorActivity::class.java)
                                .putExtra("matchId", pm.first.id))
                        }
                    })
            }, lp(b = 10))
        }
        if (tasks == 0) {
            val ok = glassCard()
            ok.gravity = Gravity.CENTER
            ok.addView(tv("🎉", 32f).apply { gravity = Gravity.CENTER }, lp(w = W))
            ok.addView(tv("كل شيء مكتمل — لا توجد مهام مطلوبة الآن", 13.5f, true, C.NAVY)
                .apply { gravity = Gravity.CENTER }, lp(w = W, t = 6))
            box.addView(ok, lp(b = 12))
        }

        if (Store.can("export") && Store.matches.isNotEmpty()) {
            val cd = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = vgrad(0xFFB03A2E.toInt(), 0xFF8E1526.toInt(), bbr = 22, bbl = 22)
                elevation = dpf(10); setPadding(dp(18), dp(20), dp(18), dp(20))
            }
            cd.setOnClickListener {
                startActivity(Intent(this, CompetitionDayActivity::class.java))
            }
            cd.pressScale()
            cd.addView(tv("🎬", 32f).apply { gravity = Gravity.CENTER },
                lp(w = LinearLayout.LayoutParams.MATCH_PARENT))
            cd.addView(tv("وضع يوم المسابقة", 19f, true, Color.WHITE).apply { gravity = Gravity.CENTER },
                lp(w = LinearLayout.LayoutParams.MATCH_PARENT, t = 6))
            cd.addView(tv("كل التحكم في الماتش من شاشة واحدة — أزرار ضخمة للعرض الحي",
                11.5f, false, 0xCCFFFFFF.toInt()).apply { gravity = Gravity.CENTER },
                lp(w = LinearLayout.LayoutParams.MATCH_PARENT, t = 4))
            box.addView(cd, lp(b = 14))
            cd.entrance(180L, 30f)
        }

        /* ═══ الفرق — نظام الإقصاء ═══ */
        run {
            val tAll = TeamsStore.all(this)
            val tAlive = tAll.count { it.alive }
            val tOut = tAll.size - tAlive
            val tc = glassCard()
            tc.addView(sectionHeader("🛡", "الفرق", "نظام الإقصاء — الفريق الخاسر يخرج والفائز يستمر"), lp(b = 10))
            val tp = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            tp.addView(pill("👥 " + tAll.size + " فريق", 0x33FFFFFF, Color.WHITE, 11f))
            tp.addView(pill("🔥 " + tAlive + " مستمرة في المنافسة", 0x142E8B57, 0xFFBFE8CE.toInt(), 11f), lp(w = W, r = 6))
            tp.addView(pill("💀 " + tOut + " خارج المنافسة", 0x14B03A2E, 0xFFF3C1BC.toInt(), 11f), lp(w = W))
            tc.addView(tp, lp(b = 10))
            tc.addView(chipBtn("إدارة الفرق ودرجاتها ‹", bg = C.GOLD, fg = C.NAVYD) {
                startActivity(Intent(this, TeamsActivity::class.java))
            }, lp(w = M))
            if (Store.can("regs")) {
                tc.addView(chipBtn("📝  تسجيل المخدومين والـ QR", bg = 0x332E8B57.toInt(), fg = Color.WHITE) {
                    startActivity(Intent(this, RegistrationActivity::class.java))
                }, lp(w = M, t = 6))
                if (tabBtns.containsKey("teams"))
                    tc.addView(chipBtn("👥  افتح تبويب الفرق", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) {
                        selectTab("teams")
                    }, lp(w = M, t = 6))
            }
            box.addView(tc, lp(b = 14))
            tc.entrance(160L, 30f)
        }

        val mx = glassCard()
        mx.addView(sectionHeader("🗺", "مصفوفة الجاهزية", "اضغط على أي خانة لعرض التفاصيل"), lp(b = 10))
        val legend = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        legend.addView(pill("كامل", OK_GREEN, Color.WHITE, 10.5f))
        legend.addView(pill("جزئي", 0x55C9A227, C.NAVYD, 10.5f), lp(w = W, r = 6))
        legend.addView(pill("فارغ", 0x1AB03A2E, C.RED, 10.5f), lp(w = W, r = 6))
        mx.addView(legend, lp(b = 10))

        if (matches.isEmpty() || subjects.isEmpty() || exp <= 0) {
            mx.addView(tv("ستظهر هنا بعد إضافة المواد والماتشات", 12.5f, false, C.GREY)
                .apply { gravity = Gravity.CENTER }, lp(w = M, t = 6, b = 6))
        } else {
            val hsv = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            }
            val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

            val hr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            hr.addView(Space(this), lp(w = dp(104), h = dp(36)))
            subjects.forEach { s ->
                hr.addView(tv(s.trim(), 9.5f, true, C.NAVY).apply {
                    gravity = Gravity.CENTER; maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }, lp(w = dp(52), h = dp(36), l = 2, r = 2))
            }
            grid.addView(hr)

            Store.stages.forEach { st ->
                val ms = matches.filter { it.stageId == st.id }
                if (ms.isEmpty()) return@forEach
                grid.addView(tv("🏆 " + st.name, 12f, true, C.GOLD), lp(t = 10, b = 4))
                ms.forEach { m ->
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    }
                    row.addView(tv(m.name, 12f, true, C.INK).apply {
                        maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
                        gravity = Gravity.CENTER_VERTICAL
                    }, lp(w = dp(104), h = dp(40)))
                    subjects.forEach { s ->
                        val have = cellCount(m.id, s)
                        val need = Store.subjectNeed(s)
                        val state = when { need > 0 && have >= need -> 2; have > 0 -> 1; else -> 0 }
                        val cell = TextView(this).apply {
                            text = if (state == 2) "✓" else have.toString()
                            textSize = 12.5f; gravity = Gravity.CENTER
                            setTypeface(appFont(), Typeface.BOLD)
                            setTextColor(when (state) { 2 -> Color.WHITE; 1 -> C.NAVYD; else -> C.RED })
                            background = rounded(when (state) { 2 -> OK_GREEN; 1 -> 0x55C9A227; else -> 0x1AB03A2E }, 10)
                        }
                        cell.setOnClickListener { cellSheet(m, s, have) }
                        cell.pressScale()
                        row.addView(cell, lp(w = dp(52), h = dp(36), l = 2, r = 2, t = 2, b = 2))
                    }
                    grid.addView(row)
                }
            }
            hsv.addView(grid)
            mx.addView(hsv, lp())
        }
        box.addView(mx, lp(b = 14))
        mx.entrance(80L, 30f)

        if (Store.entries.isNotEmpty() && matches.isNotEmpty() && exp > 0) {
            val fc = glassCard()
            fc.addView(sectionHeader("📲", "متابعة الخدام",
                if (gapList.isEmpty()) "الكل كامل" else "" + gapList.size + " خادم لديهم أسئلة ناقصة"), lp(b = 10))
            if (gapList.isEmpty()) {
                fc.addView(tv("🎉 كل الخدام كمّلوا المطلوب", 13.5f, true, OK_GREEN)
                    .apply { gravity = Gravity.CENTER }, lp(w = M, t = 4, b = 4))
            } else {
                fc.addView(chipBtn("📣 تذكير الجميع في رسالة واحدة", bg = C.GOLD, fg = C.NAVYD) {
                    shareText(remindAllMsg(gapList))
                }, lp(w = M, b = 6))
                gapList.take(8).forEachIndexed { i, g ->
                    val r = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = rounded(C.BG, 14); setPadding(dp(10), dp(8), dp(10), dp(8))
                    }
                    r.addView(avatar(g.servant.trim().take(1),
                        if (i % 2 == 0) C.NAVY else 0xFF2A4B85.toInt(), 38), lp(w = dp(38), h = dp(38), r = 10))
                    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    col.addView(tv(g.servant, 14f, true, C.INK))
                    col.addView(tv(g.subject + " • ناقص " + g.missing + " سؤال", 11f, false, C.GREY), lp(t = 1))
                    r.addView(col, lp(w = 0, weight = 1f))
                    r.addView(chipBtn("📲 تذكير", bg = C.SELBG, fg = C.NAVY) { shareText(remindMsg(g)) })
                    fc.addView(r, lp(t = 8))
                }
                if (gapList.size > 8) fc.addView(tv("و " + (gapList.size - 8) + " آخرين…", 11.5f, false, C.GREY)
                    .apply { gravity = Gravity.CENTER }, lp(w = M, t = 8))
            }
            box.addView(fc, lp(b = 14))
            fc.entrance(140L, 30f)
        }

        if (canExport && readyMatches.isNotEmpty()) {
            val rc = glassCard()
            rc.addView(sectionHeader("🎬", "جاهز للعرض والتصدير", "" + readyMatches.size + " ماتش مكتمل"), lp(b = 6))
            readyMatches.forEach { m ->
                val r = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = rounded(C.BG, 14); setPadding(dp(12), dp(8), dp(8), dp(8))
                }
                r.addView(tv("✅", 14f), lp(w = W, r = 8))
                r.addView(tv(m.name + " • " + (Store.stageById(m.stageId)?.name ?: ""), 13.5f, true, C.INK),
                    lp(w = 0, weight = 1f))
                r.addView(chipBtn("🎬", bg = 0x14C9A227.toInt(), fg = C.GOLD) {
                    startActivity(Intent(this, MatchSetupActivity::class.java).putExtra("matchId", m.id))
                })
                r.addView(chipBtn("📤", bg = C.SELBG, fg = C.NAVY) { exportMatch(m) }, lp(w = W, l = 4))
                rc.addView(r, lp(t = 8))
            }
            box.addView(rc, lp(b = 14))
            rc.entrance(200L, 30f)
        }
    }

    /* ================= الخدام ================= */
    private fun heroCard(icon: String, title: String, sub: String?): LinearLayout {
        val h = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = fullGrad(); elevation = dpf(10)
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        r.addView(TextView(this).apply {
            text = icon; textSize = 19f; gravity = Gravity.CENTER
            background = circle(0x33C9A227, 1, 0x80C9A227.toInt())
        }, lp(w = dp(44), h = dp(44), r = 12))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(title, 18f, true, C.GOLDL))
        if (sub != null) col.addView(tv(sub, 11.5f, false, C.CREAM), lp(t = 2))
        r.addView(col, lp(w = 0, weight = 1f))
        h.addView(r)
        return h
    }

    private fun statStrip(items: List<Pair<String, String>>): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        items.forEachIndexed { i, p ->
            val c = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(0x1AFFFFFF, 14)
                setPadding(dp(6), dp(8), dp(6), dp(8))
            }
            c.addView(tv(p.first, 19f, true, C.GOLDL).apply { gravity = Gravity.CENTER }, lp(w = W))
            c.addView(tv(p.second, 10.5f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = W, t = 1))
            row.addView(c, lp(w = 0, weight = 1f, l = if (i > 0) 6 else 0))
        }
        return row
    }

    private fun filterChips(options: List<Pair<String, String>>, current: String, onPick: (String) -> Unit): View {
        val hs = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        options.forEach { (key, label) ->
            val on = key == current
            row.addView(chipBtn(label, bg = if (on) C.GOLD else 0x22FFFFFF,
                fg = if (on) C.NAVYD else C.CREAM) { onPick(key) }, lp(w = W, r = 6))
        }
        hs.addView(row)
        return hs
    }

    private fun renderServants() {
        val box = boxes["servants"] ?: return; box.removeAllViews()
        val canEdit = Store.can("servants")
        val names = Store.settings.servants
        val sent = names.count { n -> Store.entries.any { it.name == n } }
        val adminsCount = names.count { Store.adminByName(it) != null }
        if (servantSubFilter.isNotEmpty() && !Store.settings.subjects.contains(servantSubFilter)) servantSubFilter = ""

        val hero = heroCard("🧑‍🤝‍🧑", "الخدام",
            if (canEdit) "سجّل الأسماء وتابع مين بعت أسئلته" else "عرض فقط — الصلاحية غير متاحة")
        hero.addView(statStrip(listOf(
            names.size.toString() to "خادم", adminsCount.toString() to "👑 أدمن",
            sent.toString() to "📝 أرسلوا", (names.size - sent).toString() to "📭 لم يرسلوا")), lp(t = 14))
        if (canEdit) {
            hero.addView(btn("➕ إنشاء خادم جديد", bg = C.GOLD, fg = C.NAVYD, r = 16) {
                textDialog("إنشاء خادم جديد", "اسم الخادم — مثلا: مينا صابور", "", "سجّل") { n ->
                    if (Store.settings.servants.any { it.trim() == n }) { toast("الاسم مسجّل مسبقاً"); return@textDialog }
                    Store.settings.servants.add(n); Store.save(); renderServants(); toast("اتسجل ✅ — حدد مادته")
                    pickSubject(n)
                }
            }, lp(w = LinearLayout.LayoutParams.MATCH_PARENT, t = 14))
        }
        box.addView(hero, lp(b = 12))
        hero.entrance(0L, 24f)

        if (Store.isRoot()) {
            hero.addView(chipBtn("🗑 مسح كل الأسئلة", bg = 0x14B03A2E.toInt(), fg = C.RED) {
                confirm("سيتم حذف كل الأسئلة في كل الماتشات — هل أنت متأكد؟") {
                    val n = Store.clearAllQuestions()
                    renderAll(); refreshStats()
                    toast("تم حذف " + n + " سؤال — أعد تشغيل التطبيق لعودة البيانات التجريبية")
                }
            }, lp(w = LinearLayout.LayoutParams.MATCH_PARENT, t = 8))
        }

        if (canEdit) {
            val noSubs = Store.unassignedServants()
            if (noSubs.isNotEmpty()) box.addView(taskCard("⚠️", "" + noSubs.size + " خادم من غير مادة",
                "يجب تحديد مادة لكل خادم — اضغط للتحديد", C.RED) { unassignedSheet() }, lp(b = 10))
            if (Store.mismatchedEntries().isNotEmpty()) box.addView(taskCard("🔀",
                "" + Store.mismatchedEntries().size + " إدخال في مادة غير صحيحة",
                "اضغط لنقلها إلى مادة الخادم الصحيحة", C.GOLD) { mismatchSheet() }, lp(b = 10))
        }

        val search = edt("🔍 دوّر على خادم")
        search.setText(servantQuery)
        box.addView(search, lp(b = 10))
        box.addView(filterChips(listOf(
            "all" to "📋 الكل", "admin" to "👑 الأدمنات",
            "sent" to "✅ أرسلوا", "never" to "📭 لم يرسلوا", "nosub" to "⚠️ بدون مادة"), servantFilter) {
            servantFilter = it; renderServants()
        }, lp(b = 8))
        box.addView(filterChips(
            listOf("" to "📚 كل المواد") + Store.settings.subjects.map { sj ->
                sj to (sj + " (" + Store.servantsOf(sj).size + ")") }, servantSubFilter) {
            servantSubFilter = it; renderServants()
        }, lp(b = 12))

        val listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(listBox, lp())
        fillServants(listBox, canEdit)
        search.doAfterTextChanged {
            servantQuery = it?.toString()?.trim() ?: ""
            fillServants(listBox, canEdit)
        }
    }

    private fun fillServants(listBox: LinearLayout, canEdit: Boolean) {
        listBox.removeAllViews()
        val all = Store.settings.servants
        if (all.isEmpty()) {
            listBox.addView(emptyCard("🧑‍🤝‍🧑", "لا يوجد خدام مسجّلون بعد",
                "اضغط «إنشاء خادم جديد» فوق"), lp())
            return
        }
        val filtered = all.filter { n ->
            val okQ = servantQuery.isEmpty() || n.contains(servantQuery)
            val isSent = Store.entries.any { it.name == n }
            val okF = when (servantFilter) {
                "admin" -> Store.adminByName(n) != null
                "sent" -> isSent
                "never" -> !isSent
                "nosub" -> Store.subjectOf(n) == null
                else -> true }
            val okS = servantSubFilter.isEmpty() || Store.subjectOf(n) == servantSubFilter
            okQ && okF && okS }
        if (filtered.isEmpty()) {
            listBox.addView(emptyCard("🔍", "لا توجد نتائج للبحث",
                "جرّب كلمة تانية أو شيل الفلاتر"), lp())
            return }
        filtered.forEachIndexed { i, n ->
            val subj = Store.subjectOf(n)
            val entries = Store.entries.filter { it.name == n }
            val qcnt = entries.sumOf { it.questions.size }
            val isAdm = Store.adminByName(n) != null
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(12), dp(12), dp(12)) }
            card.ripple(rounded(Color.WHITE, 18, 1, 0x30C9A227.toInt())); card.elevation = dpf(3)

            val head = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            head.addView(avatar(n.trim().take(1), colorFor(n)), lp(w = dp(46), h = dp(46), r = 10))
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val nameRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            nameRow.addView(tv(n, 15f, true, C.INK), lp(w = W))
            if (isAdm) nameRow.addView(pill("👑", 0x14C9A227.toInt(), C.GOLD, 10f), lp(w = W, l = 6))
            col.addView(nameRow)
            col.addView(tv((subj ?: "⚠️ بدون مادة") + " • " + qcnt + " سؤال",
                11.5f, false, if (subj == null) C.RED else C.GREY), lp(t = 2))
            head.addView(col, lp(w = 0, weight = 1f))
            head.addView(tv("‹", 20f, true, C.GREY), lp(w = W))
            card.addView(head)

            val exp = if (subj != null) Store.subjectNeed(subj) else 0
            if (exp > 0 && Store.matches.isNotEmpty()) {
                val have = Store.matches.minOf { m ->
                    entries.sumOf { e -> e.questions.count { it.matchId == m.id } } }
                val target = exp * Store.matches.size
                val pct = if (target > 0) have * 100 / target else 0
                card.addView(progress(pct, if (pct >= 100) OK_GREEN else C.GOLD), lp(t = 10))
            }

            card.setOnClickListener { if (canEdit) servantActions(n) else toast("عرض فقط") }
            card.pressScale()
            listBox.addView(card, lp(b = 8))
            card.entrance(24L * (i % 10), 18f)
        }
    }

    private fun servantActions(n: String) {
        val subj = Store.subjectOf(n)
        val qcnt = Store.entries.filter { it.name == n }.sumOf { it.questions.size }
        val items = ArrayList<Triple<String, Int, () -> Unit>>()
        items.add(Triple("📚  تحديد المادة" + (if (subj != null) " — حاليا: " + subj else ""), C.NAVY) {
            pickSubject(n)
        })
        items.add(Triple("✏️  تعديل الاسم", C.GOLD) {
            textDialog("تعديل الاسم", "الاسم الجديد", n, "حفظ") { nn ->
                if (nn != n && Store.settings.servants.any { it.trim() == nn }) {
                    toast("الاسم موجود مسبقاً"); return@textDialog }
                renameServant(n, nn); renderAll(); toast("اتغيّر ✅")
            }
        })
        if (Store.isRoot()) {
            val acc = Store.adminByName(n)
            if (acc != null) items.add(Triple("⚙️  صلاحيات الأدمن", C.NAVY) { adminSheet(acc) })
            else items.add(Triple("👑  تحويله إلى أدمن فرعي", C.GOLD) { adminSheet(null, n) })
        }
        items.add(Triple("🗑  حذف الخادم وكل أسئلته (" + qcnt + ")", C.RED) { deleteServant(n) })
        actionSheet(n, if (subj == null) "⚠️ لم تُحدَّد له مادة" else subj + " • " + qcnt + " سؤال", items)
    }

    private fun renameServant(old: String, new: String) {
        val i = Store.settings.servants.indexOf(old)
        if (i >= 0) Store.settings.servants[i] = new
        Store.entries.filter { it.name.trim() == old.trim() }.forEach { it.name = new }
        Store.adminByName(old)?.name = new
        Store.save()
    }

    private fun deleteServant(n: String) {
        confirm("خدمة «" + n + "» هتتمسح من قايمة الخدام ومعاها كل أسئلتها المسجلة. متأكد؟") {
            val snap = Store.snapshot()
            Store.settings.servants.remove(n)
            Store.entries.removeAll { it.name.trim() == n.trim() }
            Store.admins.removeAll { it.name == n }
            Store.save(); renderAll(); refreshStats()
            showUndo("تم حذف " + n) { Store.restore(snap, this); renderAll(); refreshStats() }
        }
    }

    /* ================= الأدمن الفرعي ================= */
    private fun permDefs(a: AdminAccount): List<PermDef> = listOf(
        PermDef("servants", "🧑‍🤝‍🧑", "الخدام", "إنشاء وتعديل الخدام وتوزيع المواد",
            { a.canServants }, { a.canServants = it }),
        PermDef("stages", "🏆", "المراحل", "إنشاء المراحل والماتشات",
            { a.canStages }, { a.canStages = it }),
        PermDef("matches", "🎮", "الماتشات", "تعديل الماتشات وإضافة الأسئلة",
            { a.canMatches }, { a.canMatches = it }),
        PermDef("questions", "❓", "الأسئلة", "إدخال وتعديل الأسئلة",
            { a.canQuestions }, { a.canQuestions = it }),
        PermDef("review", "✅", "الاعتماد", "اعتماد ورفض الأسئلة",
            { a.canReview }, { a.canReview = it }),
        PermDef("import", "📋", "قايمة الماتشات", "تاب متابعة حالة الماتشات",
            { a.canImport }, { a.canImport = it }),
        PermDef("logo", "🖼", "الشعار", "تغيير شعار المسابقة",
            { a.canLogo }, { a.canLogo = it }),
        PermDef("pin", "🛡", "الأدمن الفرعي", "إنشاء أدمن فرعي تاني",
            { a.canPin }, { a.canPin = it }),
        PermDef("export", "🎬", "العرض والتصدير", "يوم المسابقة والبوربوينت",
            { a.canExport }, { a.canExport = it }),
        PermDef("regs", "📝", "تسجيل الفرق", "مراجعة تسجيلات الفرق/QR",
            { a.canRegs }, { a.canRegs = it }))

    private fun permCount(a: AdminAccount) = permDefs(a).count { it.get() }

    private fun renderAdmins() {
        val box = boxes["admins"] ?: return; box.removeAllViews()
        val hero = heroCard("👑", "الأدمن الفرعي",
            "أدخل اسم الخادم ورمزه الخاص — يدخل الخادم من شاشة البداية باسمه ثم يكتب رمزه لفتح حساب الأدمن الفرعي.")
        hero.addView(statStrip(listOf(
            Store.admins.size.toString() to "أدمن",
            Store.admins.count { permCount(it) == permDefs(it).size }.toString() to "كامل الصلاحيات")), lp(t = 14))
        hero.addView(btn("➕ أضف أدمن فرعي", bg = C.GOLD, fg = C.NAVYD, r = 16) { adminSheet(null) },
            lp(w = LinearLayout.LayoutParams.MATCH_PARENT, t = 14))
        box.addView(hero, lp(b = 12))
        hero.entrance(0L, 24f)

        if (Store.admins.isEmpty()) {
            box.addView(emptyCard("🛡", "لا يوجد أدمن فرعي",
                "اضغط «أضف أدمن فرعي» — أو اختر خادماً من تبويب الخدام وحوّله إلى أدمن"), lp())
            return }
        Store.admins.forEachIndexed { i, a ->
            val total = permDefs(a).size
            val full = permCount(a) == total
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(12), dp(12), dp(12)) }
            card.ripple(rounded(Color.WHITE, 18, 1, 0x30C9A227.toInt())); card.elevation = dpf(3)
            val head = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            head.addView(avatar(a.name.trim().take(1), colorFor(a.name)), lp(w = dp(46), h = dp(46), r = 10))
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(tv(a.name, 15f, true, C.INK))
            col.addView(tv("رمز: ••••  •  " + permCount(a) + " من " + total + " صلاحية",
                11.5f, false, C.GREY), lp(t = 1))
            head.addView(col, lp(w = 0, weight = 1f))
            head.addView(pill(if (full) "كامل" else "محدود",
                if (full) OK_GREEN else 0x55C9A227, if (full) Color.WHITE else C.NAVYD, 10.5f))
            card.addView(head)
            card.addView(progress(permCount(a) * 100 / total, if (full) OK_GREEN else C.GOLD), lp(t = 10))
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(chipBtn("⚙️ تعديل", bg = C.SELBG, fg = C.NAVY) { adminSheet(a) },
                lp(w = 0, weight = 1f, r = 4))
            row.addView(chipBtn("🗑", bg = 0x14B03A2E.toInt(), fg = C.RED) {
                confirm("سيتم حذف حساب " + a.name + " ولن يتمكن من دخول اللوحة مرة أخرى. هل أنت متأكد؟") {
                    Store.admins.remove(a); Store.save()
                    renderAdmins(); renderServants(); refreshStats(); toast("اتشال") } }, lp(w = W))
            card.addView(row, lp(t = 10))
            box.addView(card, lp(b = 10))
            card.entrance(40L * i, 22f)
        }
    }

    private fun adminSheet(existing: AdminAccount?, preName: String = "") {
        openSheet(if (existing == null) "➕" else "⚙️",
            if (existing == null) "أدمن فرعي جديد" else "تعديل: " + existing.name,
            "هيدخل باسمه من شاشة البداية ويكتب رمزه الخاص فيفتح له الأدمن الفرعي 🛡") { content, foot, dlg ->
            val name = edt("اسم الخادم — كما يظهر في شاشة الدخول تماماً")
                .apply { setText(if (existing == null) preName else existing.name) }
            content.addView(name, lp(w = M))
            val pin = EditText(this).apply {
                setHint("رمز الأمان — 4 أرقام على الأقل")
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
                gravity = Gravity.CENTER; textSize = 16f
                setTextColor(C.INK); setHintTextColor(C.GREY)
                background = rounded(C.BG, 14, 1, C.LINE)
                setPadding(dp(14), dp(13), dp(14), dp(13)) }
            pin.setText(existing?.pin ?: "")
            content.addView(pin, lp(w = M, t = 10))
            content.addView(tv("الصلاحيات", 13f, true, C.NAVY), lp(w = M, t = 14, b = 4))

            val states = HashMap<String, Boolean>()
            permDefs(existing ?: AdminAccount("", "")).forEach { pd -> states[pd.id] = pd.get() }
            val tgls = mutableListOf<Tgl>()
            permDefs(existing ?: AdminAccount("", "")).forEach { pd ->
                val t = makeToggle(states[pd.id]!!) { states[pd.id] = it }
                tgls.add(t)
                val r = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = rounded(C.BG, 14); setPadding(dp(10), dp(8), dp(10), dp(8)) }
                r.addView(tv(pd.icon, 15f), lp(w = W, r = 10))
                val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                c.addView(tv(pd.label, 13.5f, true, C.INK))
                c.addView(tv(pd.desc, 10.5f, false, C.GREY), lp(t = 1))
                r.addView(c, lp(w = 0, weight = 1f))
                r.addView(t.view, lp(w = W))
                content.addView(r, lp(w = M, b = 6))
            }
            val quick = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            quick.addView(chipBtn("✅ الكل", bg = C.SELBG, fg = C.NAVY) { tgls.forEach { it.set(true) } },
                lp(w = 0, weight = 1f, r = 4))
            quick.addView(chipBtn("⬜ بدون", bg = C.SELBG, fg = C.NAVY) { tgls.forEach { it.set(false) } },
                lp(w = 0, weight = 1f, l = 4))
            content.addView(quick, lp(w = M, b = 6))

            foot.addView(btn("حفظ ✅", bg = C.GOLD, fg = C.NAVYD, r = 14) {
                val n = name.text.toString().trim(); val p = pin.text.toString().trim()
                when {
                    n.isEmpty() -> toast("أدخل اسم الخادم")
                    n == Store.MAIN_ADMIN -> toast("مارك مجدي هو الأدمن الرئيسي — لا يحتاج إلى حساب فرعي")
                    Store.admins.any { it.name == n && it !== existing } -> toast("هذا الاسم مسجّل كأدمن فرعي مسبقاً")
                    p.length < 4 -> toast("الرمز 4 أرقام على الأقل")
                    p == "1234" || p == "2468" -> toast("الرمز ده ضعيف ومعروف — اختر غيره")
                    p == Store.settings.pin -> toast("الرمز ده للرئيسي بس — غيّره")
                    Store.admins.any { it.pin == p && it !== existing } -> toast("هذا الرمز مستخدم — اختر رمزاً آخر")
                    else -> {
                        val acc = existing ?: AdminAccount(n, p).also { Store.admins.add(it) }
                        acc.name = n; acc.pin = p
                        permDefs(acc).forEach { pd -> pd.set(states[pd.id] ?: false) }
                        Store.save(); dlg.dismiss()
                        renderAdmins(); renderServants(); refreshStats()
                        toast(if (existing == null) "اتضاف ✅ — هيدخل باسمه ويكتب رمزه فيفتح له" else "اتحدّث ✅")
                    } } }, lp(w = M))
        }
    }

    /* ================= المراحل والماتشات ================= */
    private fun renderStages() {
        val box = boxes["stages"] ?: return; box.removeAllViews()
        val canEdit = Store.can("stages")
        val hero = heroCard("🏆", "المراحل والماتشات",
            if (canEdit) "اضغط على مرحلة لعرض ماتشاتها وإدارتها" else "عرض فقط — الصلاحية غير متاحة")
        hero.addView(statStrip(listOf(
            Store.stages.size.toString() to "مرحلة",
            Store.matches.size.toString() to "ماتش",
            Store.matches.count { pendingCount(it.id) > 0 }.toString() to "محتاجة مراجعة")), lp(t = 14))
        if (canEdit) {
            hero.addView(btn("➕ مرحلة جديدة", bg = C.GOLD, fg = C.NAVYD, r = 16) {
                textDialog("مرحلة جديدة", "اسم المرحلة", "", "إضافة") { n ->
                    if (Store.stages.any { it.name == n }) { toast("الاسم موجود مسبقاً"); return@textDialog }
                    Store.stages.add(StageDef(uid(), n)); Store.save()
                    renderStages(); refreshStats(); toast("اتضافت ✅")
                }
            }, lp(w = LinearLayout.LayoutParams.MATCH_PARENT, t = 14))
        }
        box.addView(hero, lp(b = 12))
        hero.entrance(0L, 24f)

        if (Store.stages.isEmpty()) {
            box.addView(emptyCard("🏆", "لا توجد مراحل", "اضغط «مرحلة جديدة» للبدء"), lp())
            return }

        if (!stagesInit) { Store.stages.forEach { openStages.add(it.id) }; stagesInit = true }

        Store.stages.forEachIndexed { i, st ->
            val ms = Store.matches.filter { it.stageId == st.id }
            val open = openStages.contains(st.id)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(12), dp(12), dp(12)) }
            card.ripple(rounded(Color.WHITE, 18, 1, 0x30C9A227.toInt())); card.elevation = dpf(3)
            val head = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            head.addView(TextView(this).apply {
                text = "🏆"; textSize = 17f; gravity = Gravity.CENTER
                background = circle(0x22C9A227, 1, 0x60C9A227.toInt())
            }, lp(w = dp(42), h = dp(42), r = 10))
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(tv(st.name, 15.5f, true, C.INK))
            col.addView(tv(ms.size.toString() + " ماتش", 11.5f, false, C.GREY), lp(t = 1))
            head.addView(col, lp(w = 0, weight = 1f))
            head.addView(tv(if (open) "▾" else "‹", 20f, true, C.GOLD), lp(w = W))
            card.addView(head)
            card.setOnClickListener {
                if (open) openStages.remove(st.id) else openStages.add(st.id)
                renderStages() }
            card.pressScale()
            if (open) {
                card.addView(View(this).apply { background = rounded(C.LINE, 99) },
                    lp(w = M, h = dp(1), t = dp(10), b = dp(10)))
                if (ms.isEmpty()) card.addView(tv("لا توجد ماتشات — أضف من الزر بالأسفل",
                    12.5f, false, C.GREY).apply { gravity = Gravity.CENTER }, lp(w = M, b = 8))
                ms.forEach { m ->
                    val stt = Store.matchStatus(m.id)
                    val r = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = rounded(C.BG, 14); setPadding(dp(10), dp(9), dp(10), dp(9)) }
                    r.addView(tv("🎮", 14f), lp(w = W, r = 8))
                    val c2 = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    c2.addView(tv(m.name, 13.5f, true, C.INK))
                    c2.addView(tv("✅ " + stt["approved"] + "  ⏳ " + (stt["new"]!! + stt["reviewed"]!!) +
                            "  ❌ " + stt["rejected"], 10.5f, false, C.GREY), lp(t = 1))
                    r.addView(c2, lp(w = 0, weight = 1f))
                    r.addView(tv("‹", 18f, true, C.GREY), lp(w = W))
                    r.setOnClickListener { matchActions(m) }
                    r.pressScale()
                    card.addView(r, lp(w = M, b = 6))
                }
                if (canEdit) {
                    val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                    row.addView(chipBtn("➕ ماتش", bg = 0x14C9A227.toInt(), fg = C.GOLD) {
                        textDialog("ماتش جديد في " + st.name, "اسم الماتش", "", "إضافة") { n ->
                            Store.matches.add(MatchDef(uid(), st.id, n)); Store.save()
                            renderStages(); refreshStats() } }, lp(w = W, r = 4))
                    row.addView(chipBtn("✏️ اسم", bg = C.SELBG, fg = C.NAVY) {
                        textDialog("تعديل اسم المرحلة", "الاسم", st.name, "حفظ") { n ->
                            st.name = n; Store.save(); renderStages() } }, lp(w = W, l = 4, r = 4))
                    row.addView(chipBtn("🗑", bg = 0x14B03A2E.toInt(), fg = C.RED) {
                        confirm("مرحلة «" + st.name + "» وكل ماتشاتها (" + ms.size + ") هتتمسح. متأكد؟") {
                            val snap = Store.snapshot()
                            Store.matches.removeAll { it.stageId == st.id }
                            Store.stages.remove(st); Store.save()
                            renderStages(); refreshStats()
                            showUndo("تم حذف " + st.name) {
                                Store.restore(snap, this); renderStages(); refreshStats() } } },
                        lp(w = W, l = 4))
                    card.addView(row, lp())
                }
            }
            box.addView(card, lp(b = 10))
            if (stagesAnim) card.entrance(60L * i, 26f)
        }
        stagesAnim = false
    }

    private fun matchActions(m: MatchDef) {
        val items = ArrayList<Triple<String, Int, () -> Unit>>()
        items.add(Triple("👁  فحص واعتماد الأسئلة", C.NAVY) {
            startActivity(Intent(this, MatchInspectorActivity::class.java).putExtra("matchId", m.id)) })
        items.add(Triple("📊  معاينة البوربوينت (فتح الملف)", C.GOLD) { previewPptx(m) })
        if (Store.can("export") && isShowReady(m))
            items.add(Triple("🎬  عرض مباشر", OK_GREEN) {
                startActivity(Intent(this, MatchSetupActivity::class.java).putExtra("matchId", m.id)) })
        if (Store.can("export"))
            items.add(Triple("⬇️  تحميل (PDF / بوربوينت / إكسيل)", C.NAVY) { exportMatch(m) })
        if (Store.can("stages")) {
            items.add(Triple("✏️  تعديل الاسم", C.GOLD) {
                textDialog("تعديل اسم الماتش", "الاسم", m.name, "حفظ") { n ->
                    m.name = n; Store.save(); renderStages() } })
            items.add(Triple("🗑  حذف الماتش", C.RED) {
                confirm("ماتش «" + m.name + "» سيتم حذفه. هل أنت متأكد؟") {
                    val snap = Store.snapshot()
                    Store.matches.remove(m); Store.save(); renderStages(); refreshStats()
                    showUndo("تم حذف " + m.name) {
                        Store.restore(snap, this); renderStages(); refreshStats() } } })
        }
        actionSheet(m.name, Store.stageById(m.stageId)?.name ?: "", items)
    }

    /* ================= قايمة الماتشات ================= */
    private fun renderInbox() {
        val box = boxes["inbox"] ?: return; box.removeAllViews()
        val hero = heroCard("📋", "قايمة الماتشات",
            "متابعة حالة كل ماتش: معتمد • منتظر • مرفوض")
        val ready = Store.matches.count { isShowReady(it) }
        val pend = Store.matches.sumOf { pendingCount(it.id) }
        hero.addView(statStrip(listOf(
            Store.matches.size.toString() to "ماتش",
            ready.toString() to "جاهز",
            pend.toString() to "منتظر")), lp(t = 14))
        if (Store.isRoot() || Store.can("import")) {
            val chipsRow = LinearLayout(this).apply { gravity = Gravity.CENTER }
            chipsRow.addView(chipBtn("📥 استيراد أسئلة الخدام", bg = C.GOLD, fg = C.NAVYD) {
                startActivity(Intent(this, com.church.quiz.user.ImportActivity::class.java).putExtra("pick", true))
            }, lp(w = W, r = 5))
            chipsRow.addView(chipBtn("👤 عرض الخدام", bg = C.SELBG, fg = C.NAVY) {
                servantsReviewSheet()
            }, lp(w = W, l = 5))
            hero.addView(chipsRow, lp(w = M, t = 12))
        }
        box.addView(hero, lp(b = 12))
        hero.entrance(0L, 24f)

        if (Store.matches.isEmpty()) {
            box.addView(emptyCard("📋", "لا توجد ماتشات", "أنشئ المراحل والماتشات من تبويب المراحل"), lp())
            return }
        Store.stages.forEach { st ->
            val ms = Store.matches.filter { it.stageId == st.id }
            if (ms.isEmpty()) return@forEach
            box.addView(tv("🏆 " + st.name, 13f, true, C.GOLD), lp(l = 4, b = 6))
            ms.forEachIndexed { i, m ->
                val stt = Store.matchStatus(m.id)
                val done = isShowReady(m)
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(12), dp(12), dp(12)) }
                card.ripple(rounded(Color.WHITE, 18, 1, 0x30C9A227.toInt())); card.elevation = dpf(3)
                val head = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                col.addView(tv(m.name, 14.5f, true, C.INK))
                col.addView(tv("✅ " + stt["approved"] + " معتمد  •  ⏳ " +
                        (stt["new"]!! + stt["reviewed"]!!) + " منتظر  •  ❌ " + stt["rejected"] + " مرفوض",
                    11f, false, C.GREY), lp(t = 2))
                head.addView(col, lp(w = 0, weight = 1f))
                head.addView(pill(if (done) "جاهز" else "قيد التجميع",
                    if (done) OK_GREEN else 0x55C9A227,
                    if (done) Color.WHITE else C.NAVYD, 10.5f))
                card.addView(head)
                card.setOnClickListener { matchActions(m) }
                card.pressScale()
                box.addView(card, lp(b = 8))
                card.entrance(30L * i, 18f)
            }
        }
    }

    /* ================= الإعدادات — التصميم الملكي ================= */
    private val backupTick = Runnable { autoTick() }
    private var backupOwner = false

    private fun autoTick() {
        Store.autoBackup(this)
        backupBar.postDelayed(backupTick, 60 * 60 * 1000L)
    }

    override fun onDestroy() {
        super.onDestroy()
        backupBar.removeCallbacks(backupTick)
    }

    /* أول سطر جوه onCreate بعد setContentView تقريباً — بشغّل المؤقت */
    private lateinit var backupBar: View

    private fun startAutoBackup() {
        backupOwner = true
        backupBar.post(backupTick)   /* نسخة أول ما تفتح + كل ساعة */
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 4711 && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            if (Logo.saveFromUri(this, uri)) {
                AppLogo.refresh()
                renderSubjects()
                toast("الشعار اتحدّث ✅ — هيظهر في الدخول والعرض والبوربوينت")
            } else toast("مشكلة في تحميل الصورة — جرّب صورة تانية")
        }
        /* 🎵 ملف الموسيقى المخصص من الجهاز — بيروح المكتبة ويفتح الشاشة تاني */
        if (requestCode == 4800) {
            val uri = data?.data
            if (resultCode == RESULT_OK && uri != null) {
                val sg = Sfx.importCustom(this, uri)
                if (sg != null) {
                    val sl = Store.sceneSlot(pendingScene, pendingRole)
                    sl.path = sg.path; sl.style = -1; Store.saveScenes()
                    toast("اتضافت: " + sg.name)
                } else toast("مشكلة في تحميل الملف — جرّب ملف صوت تاني")
            }
            sceneDetail(pendingScene, pendingLabel)
            return
        }
        if (requestCode == 4712 && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            val s = Sfx.importCustom(this, uri)
            if (s != null) {
                if (pendingMusicSlot == 0 || pendingMusicSlot == 1) {
                    val isAns = pendingMusicSlot == 1
                    Sfx.activateCustom(this, s.path, isAns)
                    Sfx.slotAnswer = isAns
                    Sfx.setMusicVolume(if (isAns) Store.aMusicVol else Store.qMusicVol)
                    Sfx.autoStopSec = Store.musicDurSec
                    if (Store.showMusicOn) Sfx.startMusic(this)
                    pendingMusicSlot = -1
                    renderSubjects()
                    toast("تم اختيار الملف لموسيقى " + (if (isAns) "الإجابة" else "السؤال") + " ✅")
                } else {
                    renderSubjects()
                    toast("اتضافت للمكتبة: " + s.name + " 🎵")
                }
                musicSheet()
            } else toast("مشكلة في تحميل الملف — جرّب ملف صوت تاني")
        }
        if (requestCode == 4712 && resultCode != RESULT_OK) {
            val back = pendingMusicSlot
            pendingMusicSlot = -1
            if (back >= 0) musicSheet()
        }
    }

    /* ═════════ موسيقى كل فقرة: سؤال / إجابة / وقت السؤال / عام ═════════ */
    private var pendingScene = ""
    private var pendingRole = 0

    private fun sceneList(): List<Pair<String, String>> {
        val l = ArrayList<Pair<String, String>>()
        l.addAll(Store.FIXED_SCENES)
        Store.sections.forEach { l.add(Pair(Store.sceneKey(it.name), it.name)) }
        return l
    }

    private fun slotSummary(key: String, role: Int): String {
        val sl = Store.sceneSlot(key, role)
        return when {
            sl.path.isNotEmpty() -> "ملف: " + java.io.File(sl.path).nameWithoutExtension
            sl.style >= 0 -> "ستايل: " + Sfx.STYLE_NAMES.getOrElse(sl.style) { "" }
            else -> if (role == Store.ROLE_G) "غير محدد" else "تلقائي (من الموسيقى العامة أو الإعداد الافتراضي)"
        }
    }

    private fun sceneDetail(key: String, label: String) {
        openSheet("🎼", label, "ضبط موسيقى الفقرة") { content, foot, dlg ->
            for (role in 0..3) {
                val sl = Store.sceneSlot(key, role)
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = rounded(Color.WHITE, 16, 1, 0x55C9A227.toInt())
                    setPadding(dp(12), dp(10), dp(12), dp(10)) }
                card.addView(tv(Store.ROLE_NAMES[role], 13.5f, true, C.INK))
                val src = tv(slotSummary(key, role), 10.5f, false, C.GREY)
                card.addView(src, lp(t = 2))

                /* التحكم في الصوت */
                val effective = if (sl.vol >= 0f) sl.vol else when (role) {
                    Store.ROLE_A -> Store.aMusicVol; else -> Store.qMusicVol }
                val volRow = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                val volTv = tv("الصوت " + Math.round(effective * 100) + "%", 11f, true, C.NAVY)
                fun setVol(v: Float) {
                    val nv = v.coerceIn(0f, 1f)
                    sl.vol = nv; Store.saveScenes()
                    volTv.text = "الصوت " + Math.round(nv * 100) + "%"
                    Sfx.setMusicVolume(nv)
                }
                volRow.addView(chipBtn("−", bg = 0xFFEDF0F6.toInt(), fg = C.NAVY) {
                    setVol((if (sl.vol >= 0f) sl.vol else effective) - 0.05f) })
                volRow.addView(volTv, lp(w = 0, weight = 1f))
                volRow.addView(chipBtn("+", bg = 0xFFEDF0F6.toInt(), fg = C.NAVY) {
                    setVol((if (sl.vol >= 0f) sl.vol else effective) + 0.05f) })
                card.addView(volRow, lp(w = M, t = 6))

                /* أزرار المصدر */
                val acts = LinearLayout(this).apply { gravity = Gravity.CENTER }
                acts.addView(chipBtn("إضافة من الجهاز", bg = C.GOLD, fg = C.NAVYD) {
                    pendingScene = key; pendingRole = role; dlg.dismiss()
                    pendingLabel = label
                    val i = Intent(Intent.ACTION_GET_CONTENT).apply { type = "audio/*" }
                    startActivityForResult(Intent.createChooser(i, "اختيار ملف الموسيقى"), 4800)
                }, lp(w = W, r = 4))
                acts.addView(chipBtn("من المكتبة", bg = 0x141F7A8C.toInt(), fg = C.NAVY) {
                    dlg.dismiss(); sceneLibPicker(key, label, role)
                }, lp(w = W, r = 4))
                acts.addView(chipBtn("ستايل جاهز", bg = 0x147A4B9C.toInt(), fg = C.NAVY) {
                    dlg.dismiss(); sceneStylePicker(key, label, role)
                }, lp(w = W))
                card.addView(acts, lp(w = M, t = 8))

                val acts2 = LinearLayout(this).apply { gravity = Gravity.CENTER }
                acts2.addView(chipBtn("تجربة", bg = 0x142E8B57.toInt(), fg = C.NAVY) {
                    Sfx.preview(this, sl.path, if (sl.style >= 0) sl.style else Store.qMusicStyle, effective)
                }, lp(w = W, r = 4))
                acts2.addView(chipBtn("وقف", bg = C.SELBG, fg = C.NAVY) { Sfx.pauseMusic() }, lp(w = W, r = 4))
                acts2.addView(chipBtn("إلغاء التخصيص", bg = 0x14B03A2E.toInt(), fg = C.RED) {
                    sl.path = ""; sl.style = -1; sl.vol = -1f; Store.saveScenes()
                    Sfx.pauseMusic(); dlg.dismiss(); sceneDetail(key, label)
                }, lp(w = W))
                card.addView(acts2, lp(w = M, t = 6))
                content.addView(card, lp(w = M, b = 10))
            }
            foot.addView(btn("رجوع", bg = C.SELBG, fg = C.NAVY, r = 14) {
                Sfx.pauseMusic(); dlg.dismiss(); musicSheet() }, lp(w = M))
        }
    }

    private var pendingLabel = ""

    /* اختيار مصدر لموسيقى السؤال/الإجابة: ملف من الجهاز أو من الموجود (مكتبة/ستايلات) */
    private fun pickMusicSource(isAnswer: Boolean) {
        val title = "موسيقى " + if (isAnswer) "الإجابة" else "السؤال"
        openSheet("🎼", title, "اختار من ملفات الجهاز أو من الموجود") { content, foot, dlg ->
            content.addView(btn("📁 اختيار ملف من الجهاز", bg = C.GOLD, fg = C.NAVYD, r = 14) {
                pendingMusicSlot = if (isAnswer) 1 else 0
                dlg.dismiss()
                val i = Intent(Intent.ACTION_GET_CONTENT).apply { type = "audio/*" }
                startActivityForResult(Intent.createChooser(i, "اختيار ملف الموسيقى"), 4712)
            }, lp(w = M, b = 8))
            content.addView(btn("🎼 اختيار ستايل جاهز", bg = 0x141F7A8C.toInt(), fg = Color.WHITE, r = 14) {
                dlg.dismiss(); pickStyleFor(isAnswer)
            }, lp(w = M, b = 10))

            content.addView(tv("أو اختار من مكتبتك (الملفات اللي ضفتها قبل كده):", 11.5f, true, C.INK), lp(w = M, b = 6))
            val songs = Sfx.library()
            if (songs.isEmpty()) {
                content.addView(tv("مفيش ملفات في المكتبة لسه. اختار «ملف من الجهاز» وهيتضاف تلقائياً.",
                    10.5f, false, C.GREY).apply { gravity = Gravity.CENTER; background = rounded(0xFFF1E9D2.toInt(), 12)
                    setPadding(dp(10), dp(8), dp(10), dp(8)) }, lp(w = M, b = 6))
            } else {
                songs.forEach { sg ->
                    val on = Sfx.activeName(isAnswer) == java.io.File(sg.path).name
                    val r = LinearLayout(this).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        background = rounded(C.BG, 14); setPadding(dp(12), dp(9), dp(12), dp(9)) }
                    r.addView(tv(sg.name, 12.5f, true, C.INK).apply { maxLines = 1
                        ellipsize = android.text.TextUtils.TruncateAt.END }, lp(w = 0, weight = 1f))
                    r.addView(chipBtn(if (on) "مختار" else "اختيار", bg = if (on) C.GOLD else C.SELBG, fg = C.NAVYD) {
                        Sfx.activateCustom(this, sg.path, isAnswer)
                        Sfx.slotAnswer = isAnswer
                        Sfx.setMusicVolume(if (isAnswer) Store.aMusicVol else Store.qMusicVol)
                        Sfx.autoStopSec = Store.musicDurSec
                        if (Store.showMusicOn) Sfx.startMusic(this)
                        dlg.dismiss(); musicSheet(); toast("تم الاختيار ✅")
                    }, lp(w = W, l = 8))
                    content.addView(r, lp(w = M, b = 6))
                }
            }

            val active = Sfx.activeName(isAnswer)
            if (active.isNotEmpty()) {
                content.addView(chipBtn("إرجاع للستايل الجاهز (بدل الملف)", bg = 0x14B03A2E.toInt(), fg = C.RED) {
                    Sfx.clearSlotCustom(this, isAnswer)
                    dlg.dismiss(); musicSheet(); toast("رجعنا للستايل الجاهز")
                }, lp(w = M, t = 6))
            }
            foot.addView(btn("رجوع", bg = C.SELBG, fg = C.NAVY, r = 14) { dlg.dismiss(); musicSheet() }, lp(w = M))
        }
    }

    private fun pickStyleFor(isAnswer: Boolean) {
        val title = "ستايل " + if (isAnswer) "الإجابة" else "السؤال"
        openSheet("🎼", title, "اختار ستايل جاهز") { content, foot, dlg ->
            Sfx.STYLE_NAMES.forEachIndexed { i, nm ->
                val cur = if (isAnswer) Store.aMusicStyle else Store.qMusicStyle
                val on = i == cur && Sfx.activeName(isAnswer).isEmpty()
                val r = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    background = rounded(if (on) C.SELBG else C.BG, 14); setPadding(dp(12), dp(10), dp(12), dp(10)) }
                r.addView(tv(nm, 13.5f, true, C.INK), lp(w = 0, weight = 1f))
                r.addView(chipBtn(if (on) "مفعّل" else "اختيار", bg = if (on) C.GOLD else 0xFFEDF0F6.toInt(), fg = C.NAVYD) {
                    Sfx.clearSlotCustom(this, isAnswer)
                    if (isAnswer) Store.aMusicStyle = i else Store.qMusicStyle = i
                    Store.saveUiPrefs(); Sfx.slotAnswer = isAnswer
                    Sfx.setStyle(this, i); Sfx.setMusicVolume(if (isAnswer) Store.aMusicVol else Store.qMusicVol)
                    Sfx.autoStopSec = Store.musicDurSec
                    if (Store.showMusicOn) Sfx.startMusic(this)
                    dlg.dismiss(); musicSheet(); Sfx.tick()
                }, lp(w = W, l = 8))
                content.addView(r, lp(w = M, b = 6))
            }
            foot.addView(btn("رجوع", bg = C.SELBG, fg = C.NAVY, r = 14) { dlg.dismiss(); pickMusicSource(isAnswer) }, lp(w = M))
        }
    }

    private fun sceneLibPicker(key: String, label: String, role: Int) {
        openSheet("🎵", "مكتبتي", Store.ROLE_NAMES[role] + " — " + label) { content, foot, dlg ->
            val songs = Sfx.library()
            if (songs.isEmpty()) content.addView(tv("المكتبة فاضية — استخدم «إضافة من الجهاز» الأول.", 12f, false, C.GREY)
                .apply { gravity = Gravity.CENTER }, lp(w = M, t = 8))
            songs.forEach { sg ->
                val r = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    background = rounded(C.BG, 14); setPadding(dp(12), dp(9), dp(12), dp(9)) }
                r.addView(tv(sg.name, 12.5f, true, C.INK).apply {
                    maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(w = 0, weight = 1f))
                r.addView(chipBtn("تجربة", bg = 0x142E8B57.toInt(), fg = C.NAVY) {
                    Sfx.preview(this, sg.path, 0, 0.6f) }, lp(w = W, r = 4))
                r.addView(chipBtn("اختيار", bg = C.GOLD, fg = C.NAVYD) {
                    val sl = Store.sceneSlot(key, role); sl.path = sg.path; sl.style = -1
                    Store.saveScenes(); Sfx.pauseMusic(); dlg.dismiss(); sceneDetail(key, label)
                })
                content.addView(r, lp(w = M, b = 6))
            }
            foot.addView(btn("رجوع", bg = C.SELBG, fg = C.NAVY, r = 14) {
                Sfx.pauseMusic(); dlg.dismiss(); sceneDetail(key, label) }, lp(w = M))
        }
    }

    private fun sceneStylePicker(key: String, label: String, role: Int) {
        openSheet("🎼", "ستايلات جاهزة", Store.ROLE_NAMES[role] + " — " + label) { content, foot, dlg ->
            Sfx.STYLE_NAMES.forEachIndexed { i, nm ->
                val r = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    background = rounded(C.BG, 14); setPadding(dp(12), dp(9), dp(12), dp(9)) }
                r.addView(tv(nm, 12.5f, true, C.INK), lp(w = 0, weight = 1f))
                r.addView(chipBtn("تجربة", bg = 0x142E8B57.toInt(), fg = C.NAVY) {
                    Sfx.preview(this, "", i, 0.6f) }, lp(w = W, r = 4))
                r.addView(chipBtn("اختيار", bg = C.GOLD, fg = C.NAVYD) {
                    val sl = Store.sceneSlot(key, role); sl.path = ""; sl.style = i
                    Store.saveScenes(); Sfx.pauseMusic(); dlg.dismiss(); sceneDetail(key, label)
                })
                content.addView(r, lp(w = M, b = 6))
            }
            foot.addView(btn("رجوع", bg = C.SELBG, fg = C.NAVY, r = 14) {
                Sfx.pauseMusic(); dlg.dismiss(); sceneDetail(key, label) }, lp(w = M))
        }
    }

    /* ✦ ─── عنوان ─── ✦ */
    private fun ornTitle(text: String): View {
        val v = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        v.addView(View(this).apply { background = rounded(0x50C9A227.toInt(), 99) },
            lp(w = dp(26), h = dp(1)))
        v.addView(tv("✦", 8f, true, C.GOLD).apply { setPadding(dp(6), 0, dp(6), 0) })
        v.addView(tv(text, 14.5f, true, C.GOLDL))
        v.addView(tv("✦", 8f, true, C.GOLD).apply { setPadding(dp(6), 0, dp(6), 0) })
        v.addView(View(this).apply { background = rounded(0x50C9A227.toInt(), 99) },
            lp(w = dp(26), h = dp(1)))
        return v
    }

    /* صف إعداد فخم */
    private fun setRow(icon: String, title: String, sub: String, tint: Int,
                       value: String? = null, danger: Boolean = false,
                       onClick: () -> Unit): View {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
        }
        r.ripple(rounded(if (danger) 0x14B03A2E else C.BG, 16))
        r.addView(TextView(this).apply {
            text = icon; textSize = 17f; gravity = Gravity.CENTER
            background = circle(tint, 2, 0x50C9A227.toInt())
            elevation = dpf(2)
        }, lp(w = dp(46), h = dp(46), r = 12))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(title, 14.5f, true, if (danger) C.RED else C.INK))
        if (sub.isNotEmpty()) col.addView(tv(sub, 11f, false, C.GREY), lp(t = 2))
        r.addView(col, lp(w = 0, weight = 1f, l = 12))
        if (value != null) r.addView(pill(value, 0x14C9A227.toInt(), 0xFF8A6D1A.toInt(), 10.5f), lp(w = W, r = 8))
        r.addView(tv("‹", 20f, true, if (danger) C.RED else 0x90C9A227.toInt()), lp(w = W))
        r.setOnClickListener { onClick() }
        r.pressScale()
        return r
    }

    private fun groupCard(vararg rows: View): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xF7FFFFFF.toInt(), 22, 1, 0x60C9A227.toInt())
            elevation = dpf(8)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        rows.forEachIndexed { i, r ->
            card.addView(r, lp(w = M))
            if (i < rows.size - 1)
                card.addView(View(this).apply { background = rounded(0xFFEDF0F6.toInt(), 99) },
                    lp(w = M, h = dp(1), l = 70, r = 14))
        }
        return card
    }

    /* 🚀 قائمة الانطلاق: تفحص النظام وتوصّلك لإصلاح أي نقطة بضغطة */
    private fun launchChecklist(): View {
        class Item(val ok: Boolean, val title: String, val detail: String, val act: () -> Unit)
        val st = Store.settings
        val unbound = st.servants.map { it.trim() }
            .filter { it.isNotEmpty() && !Store.isMainAdmin(it) && Store.subjectOf(it) == null }
        val noTeams = Store.matches.count { it.teamR.isBlank() || it.teamL.isBlank() }
        val lastAt = Store.history().firstOrNull()?.first ?: ""
        val recent = try {
            val t = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).parse(lastAt)
            t != null && System.currentTimeMillis() - t.time < 24L * 3600L * 1000L
        } catch (_: Exception) { false }
        val items = listOf(
            Item(st.pin.isNotBlank() && st.pin != "1234" && st.pin != "2468", "رمز الأدمن الرئيسي",
                if (st.pin.isNotBlank() && st.pin != "1234" && st.pin != "2468") "الرمز مضبوط" else "ما زال غير مضبوط — اضبطه الآن") { pinSheet() },
            Item(unbound.isEmpty(), "ربط الخدام بالمواد",
                if (unbound.isEmpty()) "كل الخدام مرتبطون بمواد" else "" + unbound.size + " خادم بلا مادة") { selectTab("servants") },
            Item(Store.matches.isNotEmpty(), "الماتشات",
                if (Store.matches.isNotEmpty()) "" + Store.matches.size + " ماتش جاهز لاستقبال الأسئلة" else "لم تُنشأ ماتشات بعد") { selectTab("stages") },
            Item(Store.matches.isEmpty() || noTeams == 0, "تحديد الفرق",
                if (Store.matches.isEmpty() || noTeams == 0) "كل الماتشات لها فريقان" else "" + noTeams + " ماتش بلا فريقين") { selectTab("stages") },
            Item(recent, "نسخة احتياطية حديثة",
                if (recent) "آخر نسخة: " + lastAt else "لا توجد نسخة خلال آخر 24 ساعة") { backupSheet() })
        val done = items.count { it.ok }
        val allOk = done == items.size
        val card = glassCard()
        card.addView(sectionHeader("🚀", "قائمة الانطلاق",
            if (allOk) "كل شيء جاهز — يمكنك البدء" else "" + done + " من " + items.size + " نقاط مكتملة"), lp(b = 10))
        card.addView(progress(done * 100 / items.size, if (allOk) OK_GREEN else C.GOLD), lp(w = M, b = 10))
        items.forEach { it0 ->
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = rounded(C.BG, 14); setPadding(dp(12), dp(10), dp(12), dp(10)) }
            r.addView(TextView(this).apply {
                text = if (it0.ok) "✓" else "!"; textSize = 14f; gravity = Gravity.CENTER
                setTextColor(Color.WHITE); setTypeface(appFont(), Typeface.BOLD)
                background = circle(if (it0.ok) OK_GREEN else 0xFFC0392B.toInt())
            }, lp(w = dp(28), h = dp(28), r = 10))
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(tv(it0.title, 13.5f, true, C.INK))
            col.addView(tv(it0.detail, 11f, false, if (it0.ok) C.GREY else C.RED), lp(t = 1))
            r.addView(col, lp(w = 0, weight = 1f))
            if (!it0.ok) r.addView(tv("‹", 20f, true, C.GOLD), lp(w = W))
            r.setOnClickListener { if (!it0.ok) it0.act() }
            r.pressScale()
            card.addView(r, lp(w = M, t = 6))
        }
        return card
    }

    private fun renderSubjects() {
        val box = boxes["subjects"] ?: return
        box.removeAllViews()
        val root = Store.isRoot()

        /* تشغيل الحفظ الأوتوماتيكي أول ما تفتح التاب */
        if (!backupOwner) {
            backupBar = box
            startAutoBackup()
        }

        /* ===== بطاقة الهوية ===== */
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = rounded(0x24FFFFFF.toInt(), 26, 1, 0x80C9A227.toInt())
            elevation = dpf(12); setPadding(dp(20), dp(24), dp(20), dp(20)) }

        val halo = FrameLayout(this)
        val glow = View(this).apply { background = rounded(0x14C9A227.toInt(), 125) }
        val ring = View(this).apply { background = rounded(0x00FFFFFF.toInt(), 95, 2, 0x90C9A227.toInt()) }
        halo.addView(glow, FrameLayout.LayoutParams(dp(112), dp(112), Gravity.CENTER))
        halo.addView(ring, FrameLayout.LayoutParams(dp(98), dp(98), Gravity.CENTER))
        val logo = AppLogo.view(this, 84)
        logo.background = rounded(Color.WHITE, 99)
        logo.clipToOutline = true
        logo.elevation = dpf(4)
        halo.addView(logo, FrameLayout.LayoutParams(dp(84), dp(84), Gravity.CENTER))
        hero.addView(halo, lp(w = W))

        hero.addView(tv(Store.settings.compName, 19f, true, C.GOLDL)
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 10))
        hero.addView(tv(Store.settings.seasonName + "  ✦  إعدادات النظام", 11.5f, false, C.CREAM)
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 3))
        hero.addView(statStrip(listOf(
            Store.settings.subjects.size.toString() to "مادة",
            Store.sections.size.toString() to "قسم",
            Store.settings.servants.size.toString() to "خادم")), lp(w = M, t = 16))
        box.addView(hero, lp(b = 16))
        hero.entrance(0L, 24f)

        /* 🚀 قائمة الجاهزية للانطلاق — للأدمن الرئيسي */
        if (root) {
            val ck = launchChecklist()
            box.addView(ck, lp(b = 16)); ck.entrance(30L, 22f)
        }

        /* ===== ✦ هوية المسابقة ===== */
        box.addView(ornTitle("هوية المسابقة"), lp(w = M, b = 8))
        val nm = Store.settings.compName
        val g1 = groupCard(
            setRow("🏛", "اسم المسابقة", "يظهر في العرض والبوربوينت", 0x14C9A227.toInt(),
                value = if (nm.length > 14) nm.take(14) + "…" else nm) {
                if (!root) { toast("متاح للأدمن الرئيسي فقط"); return@setRow }
                textDialog("اسم المسابقة", "أدخل الاسم الجديد", Store.settings.compName, "حفظ") { n ->
                    Store.settings.compName = n; Store.save(); renderSubjects(); toast("تم التحديث ✅")
                }
            },
            setRow("🗓", "اسم الموسم", "يظهر في الدخول وشاشة العرض", 0x14C9A227.toInt(),
                value = Store.settings.seasonName) {
                if (!root) { toast("متاح للأدمن الرئيسي فقط"); return@setRow }
                textDialog("اسم الموسم", "مثال: الموسم الخامس", Store.settings.seasonName, "حفظ") { n ->
                    if (n.isNotBlank()) { Store.settings.seasonName = n.trim(); Store.save(); renderSubjects(); toast("تم التحديث ✅") }
                }
            },
            setRow("✦", "سطر الافتتاحية", "شعار/آية اختيارية تظهر تحت اسم المسابقة في الغلاف", 0x14C9A227.toInt(),
                value = Store.settings.coverNote.ifBlank { "بدون" }) {
                if (!root) { toast("متاح للأدمن الرئيسي فقط"); return@setRow }
                textDialog("سطر الافتتاحية", "مثال: كلوا واشربوا لمجد الله — اتركه فاضي للإخفاء", Store.settings.coverNote, "حفظ") { n ->
                    Store.settings.coverNote = n.trim(); Store.save(); renderSubjects(); toast("تم الحفظ ✅")
                }
            },
            setRow("🖼", "شعار المسابقة", "الدخول • العرض • البوربوينت", 0x141F7A8C.toInt()) {
                if (root) logoSheet() else toast("متاح للأدمن الرئيسي فقط")
            },
            setRow("📋", "الفقرات", "ضبط وقت كل فقرة ودرجاتها وموسيقاها", 0x147A4B9C.toInt(),
                value = Store.sections.size.toString() + " فقرة") { sectionsSheet() })
        box.addView(g1, lp(b = 16))
        g1.entrance(60L, 22f)

        /* ===== ✦ الصوت وشاشة العرض — بند مستقل ═══ */
        box.addView(ornTitle("الصوت وشاشة العرض"), lp(w = M, b = 8))
        val gm = groupCard(
            setRow("🎵", "الموسيقى", "التشغيل • ملف/ستايل لكل شريحة • التعلية والتوطية • المؤثرات",
                0x147A4B9C.toInt(),
                value = if (Store.showMusicOn) "شغّالة ✓" else "مقفولة") { musicSheet() },
            setRow("🔠", "حجم خط شاشة العرض", "تكبير أو تصغير خط السؤال والإجابة في القاعة",
                0x142E8B57.toInt(),
                value = if (Store.showTextScale <= 0.95f) "صغير"
                else if (Store.showTextScale >= 1.05f) "كبير" else "عادي") { textScaleSheet() })
        box.addView(gm, lp(b = 16))
        gm.entrance(90L, 22f)

        /* ===== ✦ المواد والأمان ===== */
        box.addView(ornTitle("المواد والأمان"), lp(w = M, b = 8))
        val g2rows = mutableListOf<View>()
        g2rows.add(setRow("📚", "مواد المسابقة", "إضافة وحذف ومعاينة", 0x142E8B57.toInt(),
            value = Store.settings.subjects.size.toString() + " مواد") { subjectsSheet() })
        if (root) {
            g2rows.add(setRow("🔑", "الرمز الرئيسي", "رمز دخول لوحة الأدمن", 0xFF1B3564.toInt(),
                value = if (Store.settings.pin.isBlank() || Store.settings.pin == "1234" || Store.settings.pin == "2468")
                    "غير مضبوط" else "مضبوط ✓") { pinSheet() })
            g2rows.add(setRow("👑", "الأدمن الفرعي", "الحسابات • الصلاحيات • رموز الدخول",
                0x147A4B9C.toInt(), value = Store.admins.size.toString() + " حساب") { selectTab("admins") })
        }
        val g2 = groupCard(*g2rows.toTypedArray())
        box.addView(g2, lp(b = 16))
        g2.entrance(120L, 22f)

        /* ===== ✦ التوزيع والاستيراد — الجسر بين تليفونات الخدام وتليفونك ===== */
        run {
            val rows = mutableListOf<View>()
            if (root) rows.add(setRow("📦", "ملف المسابقة للخدام", "مراحل وماتشات وفقرات وقائمة الخدام — بدون أي رموز سرية",
                0x147A4B9C.toInt()) { SyncPackage.shareConfig(this) })
            if (root && Cloud.enabled) rows.add(setRow("☁️", "نشر التحديثات للخدام الآن", "بينزل عند الخدام أول ما يفتحوا التطبيق",
                0x142E8B57.toInt()) {
                Cloud.publishConfig(this, true) { ok, m -> toast(if (ok) "اتنشر — الخدام هياخدوه أول ما يفتحوا" else "تعذّر النشر: " + m) } })
            if (!root && Store.can("review") && Cloud.enabled) rows.add(setRow("☁️", "نشر مراجعاتي الآن", "اعتماد/رفض الأسئلة يوصل للخدام فورًا",
                0x142E8B57.toInt()) {
                Cloud.publishReviews(this) { ok, m ->
                    toast(if (ok) (if (m.isBlank()) "تم نشر مراجعاتك" else m) else "تعذّر النشر: " + m)
                } })
            if ((root || Store.can("import") || Store.can("review")) && Cloud.enabled) rows.add(setRow("☁️", "سحب أسئلة الخدام الآن", "تحديث فوري من السحابة",
                0x142E8B57.toInt()) {
                Cloud.autoAdmin(this, true) { n -> toast("اتسحبت أسئلة من " + n + " خادم"); renderAll() }
                toast("جاري السحب ...") })
            if (root || Store.can("import")) rows.add(setRow("📥", "استيراد أسئلة الخدام", "اختر ملفات .mqs التي أرسلها الخدام",
                0x142E8B57.toInt()) {
                startActivity(Intent(this, com.church.quiz.user.ImportActivity::class.java).putExtra("pick", true)) })
            if (root || Store.can("import")) rows.add(setRow("👤", "شاشة عرض الخدام", "كل خادم عمل إيه — أسئلته وتاريخ إرساله وسجل الاستيراد",
                0xFF1B3564.toInt()) { servantsReviewSheet() })
            if (rows.isNotEmpty()) {
                box.addView(ornTitle("التوزيع والاستيراد"), lp(w = M, b = 8))
                val gs = groupCard(*rows.toTypedArray())
                box.addView(gs, lp(b = 16)); gs.entrance(150L, 22f)
            }
        }

        /* ===== ✦ النسخ الاحتياطي — أوتوماتيكي + يدوي ===== */
        if (root) {
            box.addView(ornTitle("النسخ الاحتياطي"), lp(w = M, b = 8))
            val hist = Store.history()
            val g3 = groupCard(
                setRow("🛡", "النسخ الأوتوماتيكية", "نسخة تلقائية كل ساعة — آخر 10 نسخ",
                    0x141F7A8C.toInt(),
                    value = hist.size.toString() + " نسخة") { historySheet() },
                setRow("📤", "نسخة يدوية", "أرسل نسخة كاملة لنفسك واحفظها خارج الجهاز",
                    0x142E8B57.toInt()) { backupSheet() })
            box.addView(g3, lp(b = 16))
            g3.entrance(180L, 22f)
        }

        /* ===== ✦ معلومات التطبيق — الإصدار + التحديث من السحابة ===== */
        box.addView(ornTitle("معلومات التطبيق"), lp(w = M, b = 8))
        val g4 = groupCard(
            setRow("ℹ️", "عن التطبيق", "الإصدار الحالي • التحديثات • حالة المزامنة",
                0xFF1B3564.toInt(), value = "v" + appVersion()) { aboutSheet() })
        box.addView(g4, lp(b = 16))
        g4.entrance(210L, 22f)
    }

    /* 🎵 الموسيقى — بند مستقل: تشغيل • ستايل ومستوى السؤال والإجابة • المؤثرات والتايمر • المدة • مكتبة موسيقى من الجهاز */
    private var pendingMusicSlot = -1 // 0=question 1=answer

    private fun musicSheet() {
        openSheet("🎵", "الموسيقى والصوت",
            "اضبط اللي مهم بسرعة — والاختيارات التفصيلية متاحة عند الحاجة") { content, foot, dlg ->

            /* مفتاح التشغيل العام */
            val onRow = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = rounded(C.BG, 16); setPadding(dp(14), dp(12), dp(14), dp(12)) }
            onRow.addView(TextView(this).apply {
                text = "🎼"; textSize = 17f; gravity = Gravity.CENTER
                background = circle(0x22C9A227, 1, 0x60C9A227.toInt())
            }, lp(w = dp(44), h = dp(44), r = 12))
            val onCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            onCol.addView(tv("الموسيقى في شاشة العرض", 14f, true, C.INK))
            onCol.addView(tv("موسيقى السؤال وموسيقى الإجابة — كل واحدة بستايلها ومستواها",
                11f, false, C.GREY), lp(t = 1))
            onRow.addView(onCol, lp(w = 0, weight = 1f, l = 10))
            onRow.addView(makeToggle(Store.showMusicOn) { on ->
                Store.showMusicOn = on; Store.saveUiPrefs()
                if (on) {
                    Sfx.setStyle(this, Store.aMusicStyle)
                    Sfx.setMusicVolume(Store.aMusicVol)
                    Sfx.autoStopSec = Store.musicDurSec
                    Sfx.startMusic(this)
                } else Sfx.pauseMusic()
                renderSubjects()
            }.view, lp(w = W))
            content.addView(onRow, lp(w = M, b = 10))

            content.addView(tv("اضبط الأساسيات هنا. لكل حاجة زر «اختيار من ملفات الجهاز» + «اختيار من الموجود».",
                10.5f, false, C.GREY).apply { setLineSpacing(0f, 1.2f) }, lp(w = M, b = 10))

            fun slotCard(title: String, icon: String, tint: Int, isAnswer: Boolean): View {
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = rounded(C.BG, 16); setPadding(dp(14), dp(12), dp(14), dp(12)) }
                val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                top.addView(TextView(this).apply {
                    text = icon; textSize = 14f; gravity = Gravity.CENTER
                    background = circle(tint)
                }, lp(w = dp(36), h = dp(36), r = 10))
                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                col.addView(tv(title, 14f, true, C.INK))
                val active = Sfx.activeName(isAnswer)
                val styleName = Sfx.STYLE_NAMES.getOrElse(if (isAnswer) Store.aMusicStyle else Store.qMusicStyle) { "الحماسية" }
                val src = if (active.isNotEmpty()) "ملف من الجهاز: «$active»" else "ستايل جاهز: $styleName"
                col.addView(tv(src, 10.5f, false, C.GREY).apply {
                    maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(t = 2))
                top.addView(col, lp(w = 0, weight = 1f, l = 8))
                card.addView(top, lp(w = M))

                val row = LinearLayout(this).apply { gravity = Gravity.CENTER }
                row.addView(chipBtn("📁 من ملفات الجهاز", bg = C.GOLD, fg = C.NAVYD) {
                    pendingMusicSlot = if (isAnswer) 1 else 0
                    dlg.dismiss()
                    val i = Intent(Intent.ACTION_GET_CONTENT).apply { type = "audio/*" }
                    startActivityForResult(Intent.createChooser(i, "اختيار ملف الموسيقى"), 4712)
                }, lp(w = W, r = 6))
                row.addView(chipBtn("🎼 من الموجود", bg = 0x141F7A8C.toInt(), fg = C.NAVY) {
                    dlg.dismiss(); pickMusicSource(isAnswer)
                }, lp(w = W))
                card.addView(row, lp(w = M, t = 8))

                val pctNow = (((if (isAnswer) Store.aMusicVol else Store.qMusicVol) * 100).toInt()).coerceIn(0, 100)
                val vol = tv("الصوت: %$pctNow", 11.5f, true, C.NAVYD)
                card.addView(vol, lp(w = M, t = 8))
                val ctl = LinearLayout(this).apply { gravity = Gravity.CENTER }
                ctl.addView(chipBtn("◀", bg = 0xFFEDF0F6.toInt(), fg = C.NAVY) {
                    val nv = (((if (isAnswer) Store.aMusicVol else Store.qMusicVol) - 0.05f).coerceIn(0f, 1f))
                    if (isAnswer) Store.aMusicVol = nv else Store.qMusicVol = nv
                    Store.saveUiPrefs(); Sfx.setMusicVolume(nv)
                    vol.text = "الصوت: %" + (nv * 100).toInt(); Sfx.tick()
                }, lp(w = W, r = 8))
                ctl.addView(chipBtn("▶", bg = 0xFFEDF0F6.toInt(), fg = C.NAVY) {
                    val nv = (((if (isAnswer) Store.aMusicVol else Store.qMusicVol) + 0.05f).coerceIn(0f, 1f))
                    if (isAnswer) Store.aMusicVol = nv else Store.qMusicVol = nv
                    Store.saveUiPrefs(); Sfx.setMusicVolume(nv)
                    vol.text = "الصوت: %" + (nv * 100).toInt(); Sfx.tick()
                }, lp(w = W, l = 8))
                card.addView(ctl, lp(w = M, t = 4))
                card.addView(tv("اختار ملف من الجهاز أو ستايل/أغنية من الموجود — وعلّي/وطّي الصوت من هنا.",
                    9.5f, false, 0x906E7890.toInt()).apply { gravity = Gravity.CENTER }, lp(w = M, t = 6))
                return card
            }

            content.addView(slotCard("موسيقى السؤال", "🎵", 0xFF1F7A8C.toInt(), false), lp(w = M, b = 8))
            content.addView(slotCard("موسيقى الإجابة", "✅", 0xFF2E8B57.toInt(), true), lp(w = M, b = 10))

            /* مستويات الصوت المهمة — بسيطة وواضحة */
            fun volRow(title: String, sub: String, tint: Int, get: () -> Float, set: (Float) -> Unit): View {
                val b = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = rounded(C.BG, 16); setPadding(dp(14), dp(10), dp(14), dp(10)) }
                val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
                top.addView(TextView(this).apply {
                    text = "🔊"; textSize = 12f; gravity = Gravity.CENTER; background = circle(tint)
                }, lp(w = dp(30), h = dp(30), r = 10))
                val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                c.addView(tv(title, 13.5f, true, C.INK))
                c.addView(tv(sub, 10f, false, C.GREY), lp(t = 1))
                top.addView(c, lp(w = 0, weight = 1f, l = 8))
                val pct = tv("%" + (get() * 100).toInt(), 13f, true, C.NAVYD)
                top.addView(pct, lp(w = W))
                b.addView(top, lp(w = M))
                val ctl = LinearLayout(this).apply { gravity = Gravity.CENTER }
                ctl.addView(chipBtn("◀ تقليل", bg = 0xFFEDF0F6.toInt(), fg = C.NAVY) {
                    val nv = (get() - 0.05f).coerceIn(0f, 1f); set(nv); pct.text = "%" + (nv * 100).toInt(); Sfx.tick()
                }, lp(w = W, r = 8))
                ctl.addView(chipBtn("تعلية ▶", bg = 0xFFEDE4C6.toInt(), fg = C.NAVYD) {
                    val nv = (get() + 0.05f).coerceIn(0f, 1f); set(nv); pct.text = "%" + (nv * 100).toInt(); Sfx.tick()
                }, lp(w = W, l = 8))
                b.addView(ctl, lp(w = M, t = 6))
                return b
            }

            content.addView(volRow("صوت المؤثرات", "صح / غلط / تصفيق / انتقالات", 0xFFC9A227.toInt(),
                { Store.fxVol }) { v -> Store.fxVol = v; Store.saveUiPrefs(); Sfx.fxGain = v }, lp(w = M, b = 8))
            content.addView(volRow("صوت التايمر", "تكات العدّاد في آخر الثواني", 0xFFB03A2E.toInt(),
                { Store.timerVol }) { v -> Store.timerVol = v; Store.saveUiPrefs() }, lp(w = M, b = 10))

            /* خيارات متقدمة (مخفية عشان الشاشة تبقى بسيطة) */
            val adv = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = rounded(0xFFF6F1E6.toInt(), 14, 1, 0x40C9A227.toInt())
                setPadding(dp(14), dp(10), dp(14), dp(10)) }
            val advCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            advCol.addView(tv("خيارات متقدمة", 13f, true, C.INK))
            advCol.addView(tv("موسيقى كل فقرة على حدة + مدة الصوت", 10f, false, C.GREY), lp(t = 1))
            adv.addView(advCol, lp(w = 0, weight = 1f))
            adv.addView(chipBtn("فتح", bg = C.SELBG, fg = C.NAVY) { dlg.dismiss(); musicAdvancedSheet() }, lp(w = W))
            content.addView(adv, lp(w = M, b = 10))

            /* ▶️ تشغيل تجربة */
            val tryRow = LinearLayout(this).apply { gravity = Gravity.CENTER }
            tryRow.addView(chipBtn("▶️ جرّب السؤال", bg = 0x141F7A8C.toInt(), fg = C.NAVY) {
                Sfx.slotAnswer = false
                Sfx.setStyle(this, Store.qMusicStyle); Sfx.setMusicVolume(Store.qMusicVol)
                Sfx.autoStopSec = Store.musicDurSec; Sfx.startMusic(this)
            }, lp(w = W, r = 5))
            tryRow.addView(chipBtn("▶️ جرّب الإجابة", bg = 0x142E8B57.toInt(), fg = C.NAVY) {
                Sfx.slotAnswer = true
                Sfx.setStyle(this, Store.aMusicStyle); Sfx.setMusicVolume(Store.aMusicVol)
                Sfx.autoStopSec = Store.musicDurSec; Sfx.startMusic(this)
            }, lp(w = W, l = 5))
            content.addView(tryRow, lp(w = M, b = 8))
            content.addView(chipBtn("⏸ وقف الصوت", bg = C.SELBG, fg = C.NAVY) { Sfx.pauseMusic() }, lp(w = M))

            foot.addView(btn("تم ✅", bg = C.SELBG, fg = C.NAVY, r = 14) { dlg.dismiss() }, lp(w = M))
        }
    }

    /* إعدادات موسيقى متقدمة (كانت بتزحم الشاشة الرئيسية) */
    private fun musicAdvancedSheet() {
        openSheet("⚙️", "خيارات موسيقى متقدمة", "للضبط التفصيلي — مش مطلوب في العادي") { content, foot, dlg ->
            fun chips(title: String, options: List<String>, get: () -> Int, onPick: (Int) -> Unit): View {
                val b = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = rounded(C.BG, 16); setPadding(dp(14), dp(11), dp(14), dp(12)) }
                b.addView(tv(title, 13.5f, true, C.INK), lp(w = M, b = 6))
                val hr = HorizontalScrollView(this).apply {
                    isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER }
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                fun paint() {
                    row.removeAllViews()
                    val cur = get()
                    options.forEachIndexed { i, nm ->
                        val on = i == cur
                        row.addView(tv(nm, 12f, true, if (on) C.NAVYD else C.GREY).apply {
                            background = rounded(if (on) 0x14C9A227.toInt() else 0xFFEDF0F6.toInt(),
                                12, if (on) 2 else 1, if (on) C.GOLD else C.LINE)
                            setPadding(dp(10), dp(7), dp(10), dp(7))
                            setOnClickListener { onPick(i); paint() }
                        }, lp(w = W, r = 5))
                    }
                }
                paint(); hr.addView(row); b.addView(hr, lp(w = M)); return b
            }

            content.addView(chips("⏱ مدة الصوت", listOf("مستمرة", "5 ث", "10 ث", "15 ث", "20 ث", "30 ث"),
                { Store.musicDurSec }, { i ->
                    Store.musicDurSec = listOf(0, 5, 10, 15, 20, 30)[i]
                    Store.saveUiPrefs(); Sfx.autoStopSec = Store.musicDurSec
                }), lp(w = M, b = 10))

            val scHead = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                background = rounded(0x14C9A227.toInt(), 16); setPadding(dp(14), dp(10), dp(14), dp(10)) }
            scHead.addView(tv("موسيقى كل فقرة (تفصيلي)", 14f, true, C.INK), lp(w = 0, weight = 1f))
            content.addView(scHead, lp(w = M, b = 8))

            sceneList().forEach { (sKey, sLabel) ->
                val cnt = (0..3).count { Store.sceneSlot(sKey, it).isSet() }
                val scRow = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    background = rounded(C.BG, 16); setPadding(dp(14), dp(12), dp(14), dp(12)) }
                val scL = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                scL.addView(tv(sLabel, 14f, true, C.INK))
                scL.addView(tv(if (cnt == 0) "تلقائي" else "مخصص: $cnt/4", 10.5f, false, C.GREY), lp(t = 1))
                scRow.addView(scL, lp(w = 0, weight = 1f))
                scRow.addView(chipBtn("ضبط", bg = C.GOLD, fg = C.NAVYD) { dlg.dismiss(); sceneDetail(sKey, sLabel) })
                content.addView(scRow, lp(w = M, b = 8))
            }

            foot.addView(btn("رجوع", bg = C.SELBG, fg = C.NAVY, r = 14) { dlg.dismiss(); musicSheet() }, lp(w = M))
        }
    }

    /* 👤 شاشة عرض الخدام — كل اسم وكل خادم وكل حاجة عملها: أسئلة • حالات • سجل الاستيراد */
    private fun servantsReviewSheet() {
        openSheet("👤", "شاشة عرض الخدام",
            "كل خادم عمل إيه بالتفصيل — ومين بعت وامتى") { content, foot, dlg ->

            /* ── الملخص العام ── */
            val names = Store.entries.map { it.name.trim() }.filter { it.isNotEmpty() }.distinct()
            val allQ = Store.entries.flatMap { it.questions }
            val nApp = allQ.count { it.status == "approved" }
            val nPend = allQ.count { it.status == "new" || it.status == "reviewed" }
            val nRej = allQ.count { it.status == "rejected" }
            val hero = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0xFF1F3C70.toInt(), 0xFF122A52.toInt())).apply {
                    cornerRadius = dpf(18); setStroke(dp(1), 0x59C9A227.toInt()) }
                setPadding(dp(14), dp(12), dp(14), dp(12)) }
            hero.addView(tv("المنظور العام", 14.5f, true, C.GOLDL), lp(w = M))
            val strip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            fun st(v: String, l: String) = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(0x1AFFFFFF.toInt(), 12); setPadding(dp(4), dp(8), dp(4), dp(8))
                addView(tv(v, 16f, true, Color.WHITE).apply { gravity = Gravity.CENTER }, lp(w = M))
                addView(tv(l, 9f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = M, t = 1))
            }
            listOf(names.size to "خادم سجّل", allQ.size to "سؤال", nApp to "معتمد",
                nPend to "منتظر", nRej to "مرفوض").forEachIndexed { i, p2 ->
                val (v, l) = p2
                strip.addView(st(v.toString(), l), lp(w = 0, weight = 1f, l = if (i == 0) 0 else 3, r = 3))
            }
            hero.addView(strip, lp(w = M, t = 8))
            content.addView(hero, lp(w = M, b = 12))
            hero.entrance(0L, 20f)

            if (names.isEmpty()) {
                content.addView(tv("لسه مفيش أسئلة مسجلة — أول ما الخدام يبعتوا ملفاتهم\nهتلاقي كل حاجة هنا بالاسم والتاريخ",
                    12f, false, C.GREY).apply { gravity = Gravity.CENTER }, lp(w = M, b = 8))
            }

            /* ── كارت كل خادم ── */
            names.forEachIndexed { ni, nm ->
                val mine = Store.entries.filter { it.name.trim() == nm }
                val qs = mine.flatMap { it.questions }
                val a = qs.count { it.status == "approved" }
                val p = qs.count { it.status == "new" || it.status == "reviewed" }
                val rj = qs.count { it.status == "rejected" }
                val subs = mine.map { it.subject }.filter { it.isNotBlank() }.distinct()
                val lastAt = Store.lastImportAt(nm)
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = rounded(Color.WHITE, 18, 1, 0x40C9A227.toInt())
                    elevation = dpf(3); setPadding(dp(14), dp(12), dp(14), dp(12)) }
                val head = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                head.addView(TextView(this).apply {
                    text = "👤"; textSize = 16f; gravity = Gravity.CENTER
                    background = circle(0x14C9A227, 1, 0x55C9A227.toInt())
                }, lp(w = dp(40), h = dp(40), r = 10))
                val hc = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                hc.addView(tv(nm, 14.5f, true, C.INK))
                hc.addView(tv(subs.joinToString(" • ") + if (qs.isNotEmpty()) " — " + qs.size + " سؤال" else "لسه ما بعتش أسئلة",
                    10.5f, false, C.GREY).apply {
                    maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(t = 1))
                head.addView(hc, lp(w = 0, weight = 1f, l = 8))
                card.addView(head, lp(w = M))
                /* شريط الحالات */
                val pr = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                fun stt(txt: String, fg: Int, bg: Int): TextView = tv(txt, 10f, true, fg).apply {
                    background = rounded(bg, 99); setPadding(dp(9), dp(3), dp(9), dp(3)) }
                if (a > 0) pr.addView(stt("✓ " + a + " معتمد", 0xFF1D5C3C.toInt(), 0x142E8B57.toInt()), lp(w = W, r = 5))
                if (p > 0) pr.addView(stt("⏳ " + p + " منتظر", 0xFF8A6D1A.toInt(), 0x14C9A227.toInt()), lp(w = W, r = 5))
                if (rj > 0) pr.addView(stt("✕ " + rj + " مرفوض", 0xFFB03A2E.toInt(), 0x14B03A2E.toInt()), lp(w = W, r = 5))
                if (qs.isEmpty()) pr.addView(stt("لسه ما بعتش", C.GREY, 0xFFEDF0F6.toInt()), lp(w = W))
                card.addView(pr, lp(w = M, t = 7))
                if (lastAt > 0L)
                    card.addView(tv("آخر إرسال وصل: " + fmtDate(lastAt), 10f, false, C.GREY), lp(w = M, t = 4))
                /* تفاصيل الأسئلة — بتفتح بالضغط */
                val det = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
                if (qs.isNotEmpty()) {
                    val moreBtn = chipBtn("▾ عرض الأسئلة (" + qs.size + ")", bg = C.SELBG, fg = C.NAVY) { }
                    var open = false
                    fun fillDet() {
                        det.removeAllViews()
                        qs.take(50).forEachIndexed { qi, q ->
                            val row = LinearLayout(this).apply {
                                orientation = LinearLayout.VERTICAL
                                background = rounded(0xFFF8F9FC.toInt(), 12)
                                setPadding(dp(10), dp(7), dp(10), dp(7)) }
                            val rr = LinearLayout(this).apply {
                                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                            rr.addView(tv(q.q.ifBlank { "(سؤال بصورة)" }, 12f, true, C.INK).apply {
                                maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END },
                                lp(w = 0, weight = 1f))
                            val t3 = when (q.status) {
                                "approved" -> Triple("معتمد", 0xFF1D5C3C.toInt(), 0x142E8B57.toInt())
                                "rejected" -> Triple("مرفوض", 0xFFB03A2E.toInt(), 0x14B03A2E.toInt())
                                "reviewed" -> Triple("مراجَع", 0xFF1B6FA8.toInt(), 0x141B6FA8.toInt())
                                else -> Triple("منتظر", 0xFF8A6D1A.toInt(), 0x14C9A227.toInt()) }
                            rr.addView(tv(t3.first, 9.5f, true, t3.second).apply {
                                background = rounded(t3.third, 99); setPadding(dp(8), dp(2), dp(8), dp(2)) },
                                lp(w = W, l = 6))
                            row.addView(rr, lp(w = M))
                            val where = mutableListOf<String>()
                            val mn = Store.matchById(q.matchId)?.name
                            if (mn != null && mn.isNotBlank()) where.add(mn)
                            if (q.section.isNotBlank()) where.add("فقرة " + q.section)
                            if (where.isNotEmpty())
                                row.addView(tv(where.joinToString("  •  "), 9.5f, false, C.GREY), lp(w = M, t = 2))
                            det.addView(row, lp(w = M, t = if (qi == 0) 6 else 4))
                        }
                        if (qs.size > 50)
                            det.addView(tv("… و " + (qs.size - 50) + " سؤال تاني", 10f, false, C.GREY), lp(w = M, t = 4))
                    }
                    moreBtn.setOnClickListener {
                        open = !open
                        if (open && det.childCount == 0) fillDet()
                        det.visibility = if (open) View.VISIBLE else View.GONE
                        moreBtn.text = if (open) "▴ إخفاء الأسئلة" else "▾ عرض الأسئلة (" + qs.size + ")"
                        Sfx.tick()
                    }
                    card.addView(moreBtn, lp(w = M, t = 7))
                    card.addView(det, lp(w = M))
                }
                content.addView(card, lp(w = M, b = 8))
                card.entrance((40L * ni).coerceAtMost(240L), 24f)
            }

            /* ── سجل الاستيراد ── */
            content.addView(tv("📜 سجل الاستيراد — مين بعت وامتى وعمل إيه", 13.5f, true, C.NAVY),
                lp(w = M, t = 6, b = 6))
            val hist = Store.importHistory()
            if (hist.isEmpty()) {
                content.addView(tv("لسه مفيش عمليات استيراد", 11f, false, C.GREY), lp(w = M, b = 6))
            } else hist.forEachIndexed { hi, r ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = rounded(0xFFF8F9FC.toInt(), 12); setPadding(dp(10), dp(7), dp(10), dp(7)) }
                row.addView(TextView(this).apply {
                    text = "📦"; textSize = 13f; gravity = Gravity.CENTER
                    background = circle(0x14C9A227)
                }, lp(w = dp(32), h = dp(32)))
                val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                c.addView(tv(r.from + " — " + r.added + " جديد • " + r.updated + " معدّل • " +
                        r.removed + " محذوف" + (if (r.imgs > 0) " • " + r.imgs + " صورة" else ""),
                    11.5f, true, C.INK).apply {
                    maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
                c.addView(tv(fmtDate(r.at), 9.5f, false, C.GREY), lp(t = 1))
                row.addView(c, lp(w = 0, weight = 1f, l = 8))
                content.addView(row, lp(w = M, b = 4))
                row.slideIn((26L * hi).coerceAtMost(200L), fromEnd = true, dx = 36f)
            }

            foot.addView(chipBtn("📤 تصدير التقرير نصاً — ابعتها لنفسك أو للخدام", bg = C.SELBG, fg = C.NAVY) {
                dlg.dismiss(); exportReviewReport(names)
            }, lp(w = M))
            foot.addView(btn("تم ✅", bg = C.SELBG, fg = C.NAVY, r = 14) { dlg.dismiss() }, lp(w = M, t = 8))
        }
    }

    private fun fmtDate(ms: Long): String =
        java.text.SimpleDateFormat("d/M/yyyy • HH:mm", java.util.Locale.US).format(java.util.Date(ms))

    /* 📤 تقرير نصي بكل اللي سجلوه الخدام — يتشارك واتساب أو يتخزن */
    private fun exportReviewReport(names: List<String>) {
        try {
            val sb = StringBuilder()
            sb.append("تقرير أسئلة المسابقة — " + Store.settings.compName + "\n")
            sb.append(fmtDate(System.currentTimeMillis()) + "\n")
            sb.append("══════════════════\n\n")
            names.forEach { nm ->
                val mine = Store.entries.filter { it.name.trim() == nm }
                val qs = mine.flatMap { it.questions }
                sb.append("👤 " + nm + "\n")
                sb.append("المواد: " + mine.map { it.subject }.distinct().joinToString(" • ") + "\n")
                sb.append("الأسئلة: " + qs.size + " (معتمد " + qs.count { it.status == "approved" } +
                    " • منتظر " + qs.count { it.status == "new" || it.status == "reviewed" } +
                    " • مرفوض " + qs.count { it.status == "rejected" } + ")\n")
                qs.forEachIndexed { i, q -> sb.append("  " + (i + 1) + ". [" + q.status + "] " + q.q.take(80) + "\n") }
                sb.append("\n")
            }
            sb.append("══════════════════\nسجل الاستيراد:\n")
            Store.importHistory().forEach { r ->
                sb.append("• " + r.from + ": " + r.added + " جديد • " + r.updated + " معدّل • " +
                    r.removed + " محذوف" + (if (r.imgs > 0) " • " + r.imgs + " صورة" else "") +
                    " — " + fmtDate(r.at) + "\n")
            }
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, sb.toString())
            }
            startActivity(Intent.createChooser(i, "مشاركة التقرير"))
        } catch (_: Exception) { toast("تعذّر تجهيز التقرير") }
    }

    /* 🔠 حجم خط شاشة العرض — بيتطبق في أسئلة العرض */
    private fun textScaleSheet() {
        openSheet("🔠", "حجم خط شاشة العرض",
            "يكبّر أو يصغّر خط السؤال والإجابة — يناسب شاشة القاعة") { content, foot, dlg ->
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(0xFFFAF3E3.toInt(), 20, 2, 0x80C9A227.toInt())
                setPadding(dp(16), dp(14), dp(16), dp(14)) }
            val sample = tv("معاينة: من هو النبي الذي بُعث بعد موسى عليه السلام؟",
                18f * Store.showTextScale, true, C.NAVYD).apply { gravity = Gravity.CENTER }
            box.addView(sample, lp(w = M, b = 8))
            val pct = tv("%" + (Store.showTextScale * 100).toInt(), 14f, true, C.NAVYD)
                .apply { gravity = Gravity.CENTER }
            val sb = SeekBar(this).apply {
                max = 70; progress = ((Store.showTextScale - 0.8f) * 100).toInt().coerceIn(0, 70)
                thumbTintList = android.content.res.ColorStateList.valueOf(C.GOLD)
                progressTintList = android.content.res.ColorStateList.valueOf(C.GOLD)
            }
            sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, v: Int, fromUser: Boolean) {
                    val sc = 0.8f + v / 100f
                    Store.showTextScale = sc; Store.saveUiPrefs()
                    pct.text = "%" + (sc * 100).toInt()
                    sample.textSize = 18f * sc
                }
                override fun onStartTrackingTouch(s: SeekBar?) { }
                override fun onStopTrackingTouch(s: SeekBar?) { }
            })
            box.addView(sb, lp(w = M, t = 6))
            box.addView(pct, lp(w = M, t = 6))
            content.addView(box, lp(w = M, b = 8))
            content.addView(tv("الافتراضي 100% — الحجم بيتطبق من أول سؤال جديد في العرض",
                11f, false, C.GREY).apply { gravity = Gravity.CENTER }, lp(w = M))
            foot.addView(btn("تم ✅", bg = C.SELBG, fg = C.NAVY, r = 14) { dlg.dismiss() }, lp(w = M))
        }
    }

    /* 🛡 معرض النسخ الأوتوماتيكية — اختار نسخة وارجع ليها */
    private fun historySheet() {
        val hist = Store.history()
        if (hist.isEmpty()) {
            openSheet("🛡", "النسخ الأوتوماتيكية", "لا توجد نسخ بعد — اترك التطبيق مفتوحاً ساعة لتظهر") { content, foot, dlg ->
                content.addView(tv("لا توجد نسخ محفوظة",
                    14f, false, C.GREY).apply { gravity = Gravity.CENTER }, lp(w = M, t = 8))
                foot.addView(btn("إغلاق", bg = C.SELBG, fg = C.NAVY, r = 14) { dlg.dismiss() }, lp(w = M))
            }
            return
        }
        openSheet("🛡", "آخر " + hist.size + " نسخة",
            "اختر نسخة بالتاريخ والوقت — الاسترجاع آمن") { content, foot, dlg ->
            hist.forEachIndexed { i, (at, json) ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = rounded(C.BG, 16)
                    setPadding(dp(12), dp(11), dp(12), dp(11)) }
                row.addView(tv(if (i == 0) "🟢" else "🕰", 15f), lp(w = W, r = 10))
                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                col.addView(tv(if (i == 0) "أحدث نسخة" else "نسخة سابقة", 13.5f, true, C.INK))
                col.addView(tv(at, 11.5f, false, C.GREY), lp(t = 1))
                row.addView(col, lp(w = 0, weight = 1f))
                row.addView(chipBtn("استرجاع هذه النسخة", bg = C.SELBG, fg = C.NAVY) {
                    dlg.dismiss()
                    confirm("هترجع لنسخة " + at + " — كل البيانات الحالية هتتبدل بيها. متأكد؟") {
                        if (Store.restore(json, this)) {
                            toast("اترجّعت ✅"); recreate()
                        } else toast("مشكلة في النسخة ❌")
                    }
                }, lp(w = W))
                content.addView(row, lp(w = M, b = 8))
            }
            foot.addView(btn("إغلاق", bg = C.SELBG, fg = C.NAVY, r = 14) { dlg.dismiss() }, lp(w = M))
        }
    }
    /* صف جوه الشيت: أيقونة + عنوان + وصف + سهم */
    private fun sheetRow(parent: LinearLayout, icon: String, label: String, sub: String,
                         iconBg: Int, danger: Boolean = false, onClick: () -> Unit) {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(C.BG, 16)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        r.ripple(rounded(if (danger) 0x14B03A2E else Color.WHITE, 16, 1,
            if (danger) 0x33B03A2E else C.LINE))
        r.addView(TextView(this).apply {
            text = icon; textSize = 16f; gravity = Gravity.CENTER
            background = circle(iconBg)
        }, lp(w = dp(42), h = dp(42), r = 12))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(label, 14f, true, if (danger) C.RED else C.INK))
        col.addView(tv(sub, 11f, false, C.GREY), lp(t = 1))
        r.addView(col, lp(w = 0, weight = 1f))
        r.addView(tv("‹", 20f, true, if (danger) C.RED else C.GREY), lp(w = W))
        r.setOnClickListener { onClick() }
        r.pressScale()
        parent.addView(r, lp(w = M, b = 8))
    }

    /* 🖼 شعار المسابقة */
    private fun logoSheet() {
        openSheet("🖼", "شعار المسابقة",
            "يظهر في شاشة الدخول والعرض وغلاف ملف PowerPoint") { content, foot, dlg ->
            val lf = java.io.File(filesDir, "logo.png")

            val holder = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(0xFFFAF3E3.toInt(), 24, 2, 0x80C9A227.toInt())
                setPadding(dp(20), dp(20), dp(20), dp(20)) }
            if (lf.exists()) {
                val iv = ImageView(this)
                iv.setImageBitmap(android.graphics.BitmapFactory.decodeFile(lf.absolutePath))
                holder.addView(iv, lp(w = dp(150), h = dp(150)))
            } else {
                holder.addView(AppLogo.view(this, 150), lp(w = dp(150), h = dp(150)))
            }
            content.addView(holder, lp(w = M, b = 10))

            content.addView(tv(if (lf.exists()) "✅ عندك شعار مخصص"
            else "الشعار الحالي: الافتراضي",
                12.5f, true, if (lf.exists()) OK_GREEN else C.GREY)
                .apply { gravity = Gravity.CENTER }, lp(w = M, b = 14))

            content.addView(btn("📤 اختيار صورة جديدة", bg = C.GOLD, fg = C.NAVYD, r = 16) {
                dlg.dismiss()
                val i = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
                startActivityForResult(Intent.createChooser(i, "اختيار صورة الشعار"), 4711)
            }, lp(w = M))

            if (lf.exists()) {
                content.addView(btn("↩️ رجّع الشعار الافتراضي", bg = C.SELBG, fg = C.NAVY, r = 16) {
                    Logo.clear(this); AppLogo.refresh(); dlg.dismiss(); renderSubjects(); toast("رجع الافتراضي")
                }, lp(w = M, t = 10))
            }
            foot.addView(btn("إغلاق", bg = C.SELBG, fg = C.NAVY, r = 14) { dlg.dismiss() }, lp(w = M))
        }
    }

    /* 📚 المواد */
    private fun subjectsSheet() {
        val root = Store.isRoot()
        openSheet("📚", "المواد المسابقة",
            if (root) "أضف أو احذف — حذف المادة لا يحذف أسئلة الخدام" else "عرض المواد") { content, foot, dlg ->
            fun paint() {
                content.removeAllViews()
                if (Store.settings.subjects.isEmpty()) {
                    content.addView(tv("لا توجد مواد — أضف أول مادة من الزر بالأسفل",
                        13f, false, C.GREY).apply { gravity = Gravity.CENTER },
                        lp(w = M, t = 10, b = 10))
                    return }
                Store.settings.subjects.forEachIndexed { i, s ->
                    val qs = Store.entries.filter { it.subject == s }
                    val cnt = qs.sumOf { it.questions.size }
                    val sv = qs.map { it.name }.distinct().size
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = rounded(C.BG, 16)
                        setPadding(dp(12), dp(11), dp(12), dp(11)) }
                    row.addView(avatar(s.trim().take(1), colorFor(s), 40),
                        lp(w = dp(40), h = dp(40), r = 12))
                    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    col.addView(tv(s, 14.5f, true, C.INK))
                    col.addView(tv(sv.toString() + " خادم • " + cnt + " سؤال", 11f, false, C.GREY), lp(t = 1))
                    row.addView(col, lp(w = 0, weight = 1f))
                    if (root) row.addView(chipBtn("🗑", bg = 0x14B03A2E.toInt(), fg = C.RED) {
                        confirm("سيتم حذف «" + s + "» من المواد — الأسئلة نفسها هتفضل محفوظة. متأكد؟") {
                            Store.settings.subjects.remove(s); Store.save()
                            paint(); renderSubjects(); refreshStats(); toast("اتشالت")
                        } }, lp(w = W))
                    content.addView(row, lp(w = M, b = 8))
                }
            }
            paint()
            if (root) foot.addView(btn("➕ إضافة مادة جديدة", bg = C.GOLD, fg = C.NAVYD, r = 14) {
                dlg.dismiss()
                textDialog("مادة جديدة", "اسم المادة — مثلا: تراث قبطي", "", "إضافة") { n ->
                    if (Store.settings.subjects.any { it == n }) {
                        toast("المادة موجودة مسبقاً"); return@textDialog }
                    Store.settings.subjects.add(n); Store.save()
                    renderSubjects(); refreshStats(); toast("اتضافت ✅")
                }
            }, lp(w = M))
            else foot.addView(btn("إغلاق", bg = C.SELBG, fg = C.NAVY, r = 14) { dlg.dismiss() }, lp(w = M))
        }
    }

    /* 📋 الأقسام — عرض وتعديل كامل */
    private fun sectionsSheet() {
        val root = Store.isRoot()
        openSheet("📋", "أقسام المسابقة",
            if (root) "اضغط على أي قسم لتعديله — أو أضف قسماً جديداً" else "الجولات وعدد الأسئلة لكل مادة") { content, foot, dlg ->
            fun paint() {
                content.removeAllViews()
                Store.sections.forEachIndexed { i, sec ->
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = rounded(C.BG, 16)
                        setPadding(dp(12), dp(11), dp(12), dp(11)) }
                    row.addView(TextView(this).apply {
                        text = sec.icon; textSize = 17f; gravity = Gravity.CENTER
                        background = circle(0x22C9A227, 1, 0x60C9A227.toInt())
                    }, lp(w = dp(44), h = dp(44), r = 12))
                    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    col.addView(tv(sec.name, 14.5f, true, C.INK))
                    col.addView(tv(sec.desc, 11f, false, C.GREY), lp(t = 1))
                    row.addView(col, lp(w = 0, weight = 1f))
                    row.addView(pill("" + sec.perSubject + " / مادة", 0x14C9A227.toInt(), C.NAVYD, 10.5f))
                    if (root) {
                        row.addView(pill("⏱ " + sec.timerPerQ + "ث", 0x141F7A8C.toInt(), C.NAVY, 10.5f), lp(w = W, l = 4))
                        row.addView(pill("⭐ " + sec.pts, 0x142E8B57.toInt(), C.NAVY, 10.5f), lp(w = W, l = 4))
                        if (sec.music > 0) row.addView(pill("🎵 " + sec.music, 0x147A4B9C.toInt(), C.NAVY, 10.5f), lp(w = W, l = 4))
                    }
                    if (root) {
                        row.addView(tv("✏️", 14f).apply { setPadding(dp(10), 0, dp(2), 0) }, lp(w = W))
                        row.setOnClickListener { dlg.dismiss(); sectionEditSheet(sec) }
                    }
                    content.addView(row, lp(w = M, b = 8))
                }
            }
            paint()
            if (root) foot.addView(btn("➕ قسم جديد", bg = C.GOLD, fg = C.NAVYD, r = 14) {
                dlg.dismiss(); sectionEditSheet(null)
            }, lp(w = M))
            else foot.addView(btn("إغلاق", bg = C.SELBG, fg = C.NAVY, r = 14) { dlg.dismiss() }, lp(w = M))
        }
    }

    private fun sectionEditSheet(sec: SectionDef?) {
        val isNew = sec == null
        openSheet(if (isNew) "➕" else "✏️",
            if (isNew) "قسم جديد" else "تعديل: " + sec!!.name,
            "تغيير العدد بيغيّر حساب الجاهزية في كل الماتشات") { content, foot, dlg ->
            var icon = sec?.icon ?: "📝"
            val ICONS = listOf("📝", "⚡", "🧠", "❓", "🚨", "⏱️", "🎡", "🎯", "📖", "⭐", "🎲", "💡")

            fun numField(hint: String, initial: Int): EditText = edt(hint).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                setText(initial.toString()); gravity = Gravity.CENTER; textSize = 15f
                setTextColor(C.INK)
                background = rounded(C.BG, 12, 1, C.LINE)
                setPadding(dp(12), dp(11), dp(12), dp(11)) }

            content.addView(tv("الأيقونة", 12.5f, true, C.NAVY), lp(w = M, b = 6))
            val iconRow = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER }
            val ir = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            fun paintIcons() {
                ir.removeAllViews()
                ICONS.forEach { ic ->
                    val on = ic == icon
                    ir.addView(tv(ic, 17f).apply {
                        gravity = Gravity.CENTER
                        background = rounded(if (on) 0x14C9A227.toInt() else C.BG,
                            12, if (on) 2 else 1, if (on) C.GOLD else C.LINE)
                        setPadding(dp(10), dp(7), dp(10), dp(7))
                        setOnClickListener { icon = ic; paintIcons() }
                    }, lp(w = W, r = 5))
                }
            }
            paintIcons()
            iconRow.addView(ir)
            content.addView(iconRow, lp(w = M, b = 12))

            val name = edt("اسم القسم — مثلا: سؤال السرعة")
                .apply { setText(sec?.name ?: ""); textSize = 15f }
            content.addView(name, lp(w = M))
            val desc = edt("وصف قصير يظهر للخدام")
                .apply { setText(sec?.desc ?: ""); textSize = 13.5f }
            content.addView(desc, lp(w = M, t = 10))

            content.addView(tv("الأعداد", 12.5f, true, C.NAVY), lp(w = M, t = 14, b = 6))
            val rowA = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val per = numField("لكل مادة", sec?.perSubject ?: 1)
            val total = numField("الإجمالي", sec?.totalTarget ?: 1)
            rowA.addView(per, lp(w = 0, weight = 1f, r = 6))
            rowA.addView(total, lp(w = 0, weight = 1f, l = 6))
            content.addView(rowA, lp(w = M))
            content.addView(tv("«لكل مادة» = المطلوب من كل مادة في الفقرة • «الإجمالي» = مجموع الأسئلة المعروض",
                10.5f, false, C.GREY), lp(w = M, t = 4))

            /* ⭐ الدرجات والتايمر — درجة السؤال جنب التايمر بتاعه زي ما بيظهروا في العرض */
            content.addView(tv("⭐ الدرجات والتايمر — كل سؤال", 12.5f, true, C.NAVY), lp(w = M, t = 14, b = 6))
            val rowS = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val pts = numField("درجة السؤال الصح", sec?.pts ?: 10)
            val tq = numField("تايمر السؤال (ثواني)", sec?.timerPerQ ?: 10)
            rowS.addView(pts, lp(w = 0, weight = 1f, r = 6))
            rowS.addView(tq, lp(w = 0, weight = 1f, l = 6))
            content.addView(rowS, lp(w = M))
            val rowT = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val tt = numField("تايمر الفقرة كلها (0 = بدون)", sec?.timerTotal ?: 0)
            rowT.addView(tt, lp(w = 0, weight = 1f))
            content.addView(rowT, lp(w = M, t = 8))
            content.addView(tv("درجة السؤال = نقاط الإجابة الصح • تايمر السؤال = وقت التفكير لكل سؤال • 0 = بدون تايمر",
                10.5f, false, C.GREY), lp(w = M, t = 4))

            /* 📌 نوع أسئلة الفقرة — الخادم بيكتب بنوع فقرته بس
               صورة أو لغز = بتتقفل على الخدام وبتبقى للأدمن بس */
            content.addView(tv("نوع أسئلة الفقرة — يُكتب كل سؤال فيها بهذا النوع",
                12.5f, true, C.NAVY), lp(w = M, t = 14, b = 6))
            var qtypeSel = sec?.qtype ?: "mc"
            var admOnlySel = sec?.adminOnly ?: false
            val qRow = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER }
            val qr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            fun paintQtype() {
                qr.removeAllViews()
                listOf("mc" to "🔘 اختيار", "fill" to "✏️ اكمل",
                    "mix" to "🔀 اختر أو اكمل", "img" to "🖼 أكمل مع صورة").forEach { (k, lbl) ->
                    val on = k == qtypeSel
                    qr.addView(tv(lbl, 12f, true, if (on) C.NAVYD else C.GREY).apply {
                        background = rounded(if (on) 0x14C9A227.toInt() else C.BG,
                            12, if (on) 2 else 1, if (on) C.GOLD else C.LINE)
                        setPadding(dp(10), dp(7), dp(10), dp(7))
                        setOnClickListener {
                            qtypeSel = k
                            admOnlySel = (k == "img")
                            paintQtype()
                        }
                    }, lp(w = W, r = 5))
                }
                qr.addView(tv(if (admOnlySel) "👑 للأدمن بس" else "👥 الخدام والأدمن", 11f, true,
                    if (admOnlySel) 0xFF8A6D1A.toInt() else C.GREY).apply {
                        background = rounded(if (admOnlySel) 0x14C9A227.toInt() else C.BG,
                            12, 1, if (admOnlySel) C.GOLD else C.LINE)
                        setPadding(dp(10), dp(7), dp(10), dp(7))
                        setOnClickListener { admOnlySel = !admOnlySel; paintQtype() }
                    }, lp(w = W, r = 5))
            }
            paintQtype()
            qRow.addView(qr)
            content.addView(qRow, lp(w = M))

            content.addView(tv("🎵 موسيقى الفقرة — بتفعل أول ما الفقرة تبدأ في العرض",
                11.5f, true, C.NAVY), lp(w = M, t = 10, b = 6))
            var musicStyle = sec?.music ?: 0
            val mRow = HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER }
            val mr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            fun paintMusic() {
                mr.removeAllViews()
                Sfx.STYLE_NAMES.forEachIndexed { i, nm ->
                    val on = i == musicStyle
                    mr.addView(tv(nm, 12f, true, if (on) C.NAVYD else C.GREY).apply {
                        background = rounded(if (on) 0x14C9A227.toInt() else C.BG,
                            12, if (on) 2 else 1, if (on) C.GOLD else C.LINE)
                        setPadding(dp(10), dp(7), dp(10), dp(7))
                        setOnClickListener { musicStyle = i; paintMusic() }
                    }, lp(w = W, r = 5))
                }
            }
            paintMusic()
            mRow.addView(mr)
            content.addView(mRow, lp(w = M))

            foot.addView(btn(if (isNew) "إضافة القسم ✅" else "حفظ التعديل ✅", bg = C.GOLD, fg = C.NAVYD, r = 14) {
                val n = name.text.toString().trim()
                val p = per.text.toString().toIntOrNull() ?: 0
                val t = total.text.toString().toIntOrNull() ?: 0
                val t1 = tq.text.toString().toIntOrNull() ?: 0
                val t2 = tt.text.toString().toIntOrNull() ?: 0
                when {
                    n.isEmpty() -> toast("أدخل اسم القسم")
                    p < 0 || t < 0 -> toast("الأعداد لازم تكون موجبة")
                    else -> {
                        val newSec = SectionDef(sec?.id ?: uid(), n, icon,
                            desc.text.toString().trim(), p, t, t1, t2,
                            qtypeSel == "img", sec?.locks ?: true, sec?.only ?: emptyList(), sec?.domains ?: emptyList(),
                            musicStyle, (pts.text.toString().toIntOrNull() ?: 10).coerceAtLeast(0),
                            qtypeSel, admOnlySel)
                        if (isNew) Store.sections.add(newSec)
                        else Store.sections[Store.sections.indexOfFirst { it.id == sec!!.id }] = newSec
                        Store.save()
                        renderSubjects(); refreshStats()
                        toast(if (isNew) "اتضاف ✅" else "اتحدّث ✅"); dlg.dismiss()
                    } } }, lp(w = M))

            if (!isNew) {
                foot.addView(chipBtn("🗑 حذف القسم", bg = 0x14B03A2E.toInt(), fg = C.RED) {
                    dlg.dismiss()
                    confirm("سيتم حذف قسم «" + sec!!.name + "» — تبقى الأسئلة المسجلة محفوظة لكنها لن تظهر في العرض. هل أنت متأكد؟") {
                        Store.sections.removeAll { it.id == sec.id }
                        Store.save(); renderSubjects(); refreshStats(); toast("اتشال القسم")
                    }
                }, lp(w = M, t = 8))
            }
        }
    }

    /* ℹ️ إصدار التطبيق الظاهر في الإعدادات */
    private fun appVersion(): String = try {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageName, 0).versionName ?: "1.7"
    } catch (_: Exception) { "1.7" }

    /* ℹ️ معلومات التطبيق: الإصدار + فحص التحديث من السحابة */
    private fun aboutSheet() {
        val ver = appVersion()
        openSheet("ℹ️", "عن التطبيق", "مسابقة عباقرة الكنيسة • " + Store.settings.seasonName) { content, foot, dlg ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(0xFFF7F9FD.toInt(), 18, 1, 0x55C9A227.toInt())
                setPadding(dp(16), dp(18), dp(16), dp(16))
            }
            card.addView(tv("الإصدار الحالي", 11.5f, false, C.GREY))
            card.addView(tv("v$ver", 30f, true, C.NAVY), lp(t = 2))
            card.addView(tv("تسجيل المخدومين • اعتماد الفرق • مركز إشعارات", 11.5f, false, C.GREY)
                .apply { gravity = Gravity.CENTER }, lp(t = 6))
            content.addView(card, lp(w = M, b = 10))

            val sync = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = rounded(if (Cloud.enabled) 0xFFE8F5E9.toInt() else 0xFFFFF6DC.toInt(),
                    14, 1, if (Cloud.enabled) 0xFF2E7D32.toInt() else C.GOLD)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            sync.addView(tv(if (Cloud.enabled) "☁️" else "⚠️", 16f, true, C.NAVY))
            val sCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            sCol.addView(tv(if (Cloud.enabled) "المزامنة السحابية مفعّلة" else "المزامنة السحابية غير مفعّلة",
                13f, true, if (Cloud.enabled) 0xFF1D5C3C.toInt() else 0xFF8A6D1A.toInt()))
            sCol.addView(tv("أسئلتك ومراجعاتك بتوصل تلقائياً بين الأجهزة",
                10.5f, false, C.GREY), lp(t = 1))
            sync.addView(sCol, lp(w = 0, weight = 1f, l = 8))
            content.addView(sync, lp(w = M, b = 10))

            if (Cloud.enabled) {
                foot.addView(btn("🔄 التحقق من وجود تحديث", bg = C.GOLD, fg = C.NAVYD, r = 14) {
                    dlg.dismiss(); toast("بنتحقق من التحديثات..."); Cloud.checkUpdate(this)
                }, lp(w = M))
            }
            foot.addView(chipBtn("رجوع", bg = C.SELBG, fg = C.NAVY) { dlg.dismiss() },
                lp(w = M, t = 8))
        }
    }

    /* 🔑 الرمز الرئيسي */
    private fun pinSheet() {
        openSheet("🔐", "الرمز الرئيسي",
            "رمز دخول لوحة الأدمن — غيّره لرمز تعرفه انت بس") { content, foot, dlg ->
            fun field(hintTxt: String): EditText = edt(hintTxt).apply {
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
                gravity = Gravity.CENTER; textSize = 17f
                background = rounded(C.BG, 14, 1, C.LINE)
                setPadding(dp(14), dp(13), dp(14), dp(13))
            }
            val old = field("الرمز الحالي")
            val n1 = field("الرمز الجديد — 4 أرقام على الأقل")
            val n2 = field("أعد كتابة الرمز الجديد")
            content.addView(old, lp(w = M))
            content.addView(tv("↓", 14f, true, C.GREY).apply { gravity = Gravity.CENTER },
                lp(w = M, t = 6, b = 6))
            content.addView(n1, lp(w = M))
            content.addView(n2, lp(w = M, t = 10))
            old.postDelayed({ old.requestFocus() }, 250)
            foot.addView(btn("حفظ الرمز الجديد", bg = C.GOLD, fg = C.NAVYD, r = 14) {
                val o = old.text.toString().trim()
                val a = n1.text.toString().trim()
                val b2 = n2.text.toString().trim()
                when {
                    o != Store.settings.pin -> toast("الرمز الحالي غلط ❌")
                    a.length < 4 -> toast("الرمز الجديد 4 أرقام على الأقل")
                    a == "1234" || a == "2468" -> toast("الرمز ده ضعيف ومعروف — اختر غيره")
                    a != b2 -> toast("الرمزان غير متطابقين")
                    Store.admins.any { it.pin == a } -> toast("هذا الرمز مستخدم لدى أدمن فرعي — اختر رمزاً آخر")
                    else -> { Store.settings.pin = a; Store.save(); dlg.dismiss()
                        toast("اتغيّر ✅ — احفظه في مكان آمن") }
                }
            }, lp(w = M))
        }
    }

    /* 💾 النسخ الاحتياطي */
    private fun backupSheet() {
        val json = Store.snapshot()
        val kb = (json.length + 1023) / 1024
        openSheet("💾", "النسخ الاحتياطي",
            "نسخة كاملة من كل البيانات (" + kb + " KB)") { content, foot, dlg ->
            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(C.BG, 16); setPadding(dp(14), dp(12), dp(14), dp(12))
            }
            info.addView(tv("محتوى النسخة:", 12f, true, C.NAVY), lp(w = M))
            listOf("🧑‍🤝‍🧑 " + Store.settings.servants.size + " خادم",
                "❓ " + Store.entries.sumOf { it.questions.size } + " سؤال",
                "🎮 " + Store.matches.size + " ماتش في " + Store.stages.size + " مرحلة",
                "🛡 " + Store.admins.size + " أدمن فرعي").forEach {
                info.addView(tv(it, 12.5f, false, C.INK), lp(w = M, t = 4))
            }
            content.addView(info, lp(w = M, b = 12))
            sheetRow(content, "📤", "ابعت النسخة (واتساب/تليفون)",
                "توصلك كرسالة — ابعتها لنفسك واحفظها", 0x141F7A8C) {
                dlg.dismiss()
                val i = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"; putExtra(Intent.EXTRA_TEXT, json) }
                startActivity(Intent.createChooser(i, "ابعت النسخة الاحتياطية"))
            }
            sheetRow(content, "📋", "انسخ النص للحافظة", "تلزقه في ملف أو ملاحظة", 0x142E8B57) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("backup", json))
                toast("اتنسخ ✅")
            }
            foot.addView(btn("إغلاق", bg = C.SELBG, fg = C.NAVY, r = 14) { dlg.dismiss() }, lp(w = M))
        }
    }

    /* ♻️ الاستعادة */
    private fun restoreSheet() {
        openSheet("♻️", "استعادة نسخة",
            "هتستبدل كل البيانات الحالية بالنسخة الملصقة") { content, foot, dlg ->
            val inp = edt("الصق نص النسخة الاحتياطية هنا…").apply {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                minLines = 4; gravity = Gravity.TOP or Gravity.START
                background = rounded(C.BG, 14, 1, C.LINE)
                setPadding(dp(14), dp(12), dp(14), dp(12))
            }
            content.addView(inp, lp(w = M))
            foot.addView(btn("استعادة", bg = C.GOLD, fg = C.NAVYD, r = 14) {
                val j = inp.text.toString().trim()
                if (j.isEmpty()) { toast("الصق النسخة الأول"); return@btn }
                confirm("كل البيانات الحالية هتتمسح وهترجّع بالنسخة دي — متأكد؟") {
                    if (Store.restore(j, this)) {
                        dlg.dismiss(); toast("اترجّعت ✅"); recreate()
                    } else toast("هذه النسخة غير سليمة ❌")
                }
            }, lp(w = M))
        }
    }

    /* 🧨 التصفير */
    private fun resetSheet() {
        openSheet("🧨", "تصفير البيانات",
            "لا يمكن التراجع بعد التأكيد — خذ نسخة احتياطية أولاً") { content, foot, dlg ->
            sheetRow(content, "🧹", "مسح الأسئلة بس",
                "تبقى بيانات الخدام والمواد والماتشات كما هي", 0x14C9A227) {
                dlg.dismiss()
                confirm("كل الأسئلة المسجلة هتتمسح — متأكد؟") {
                    Store.entries.forEach { it.questions.clear() }
                    Store.save(); renderAll(); refreshStats(); toast("تم حذف الأسئلة")
                }
            }
            sheetRow(content, "🔥", "إعادة ضبط المصنع",
                "يحذف كل البيانات ويعيد المراحل الافتراضية", 0x14B03A2E, danger = true) {
                dlg.dismiss()
                confirm("سيتم حذف كل شيء: الخدام والأسئلة والماتشات والأدمن الفرعي. هل أنت متأكد؟") {
                    Store.sp.edit().clear().apply()
                    Store.entries.clear(); Store.stages.clear(); Store.matches.clear()
                    Store.sections.clear(); Store.admins.clear()
                    Store.init(this); toast("النظام اتصفّر"); recreate()
                }
            }
            foot.addView(btn("إلغاء", bg = C.SELBG, fg = C.NAVY, r = 14) { dlg.dismiss() }, lp(w = M))
        }
    }
}