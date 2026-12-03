package com.church.quiz.admin

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.*
import com.church.quiz.common.*

class MatchActivity : Activity() {
    private lateinit var items: List<MatchItem>
    private var idx = 0; private var revealed = false
    private lateinit var startV: LinearLayout; private lateinit var qV: LinearLayout; private lateinit var endV: LinearLayout
    private lateinit var chipSub: TextView; private lateinit var chipName: TextView; private lateinit var counter: TextView
    private lateinit var qText: TextView; private lateinit var typeChip: TextView; private lateinit var optsBox: LinearLayout
    private lateinit var nextB: TextView; private lateinit var prevB: TextView
    private lateinit var qCard: LinearLayout
    private val optRows = mutableListOf<LinearLayout>()
    private var fillRow: LinearLayout? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val mid = intent.getStringExtra("matchId") ?: ""
        val md = Store.matchById(mid)
        if (md == null) { toast("افتح ماتش من صفحته الأول"); finish(); return }
        items = Store.matchItems(mid)
        if (items.isEmpty()) { toast("الماتش ده لسه مفيهوش أسئلة — استورد أكواد الخدام"); finish(); return }
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(C.NAVYD)
            setPadding(dp(14), dp(12), dp(14), dp(14)) }

        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        chipSub = tv("…", 12f, true, C.NAVYD).apply { background = rounded(C.GOLD, 99); setPadding(dp(11), dp(4), dp(11), dp(4)) }
        chipName = tv("…", 12f, true, C.CREAM).apply { background = rounded(0x30FFFFFF.toInt(), 99); setPadding(dp(11), dp(4), dp(11), dp(4)) }
        top.addView(chipSub, lp(w = W, r = 6)); top.addView(chipName, lp(w = W))
        top.addView(Space(this), lp(w = 0, weight = 1f))
        counter = tv("", 13f, true, C.GOLDL); top.addView(counter, lp(w = W, l = 8, r = 8))
        top.addView(chipBtn("خروج ✕", bg = 0x30FFFFFF.toInt(), fg = C.CREAM) {
            choiceDialog("تأكيد الخروج", "هل تريد الخروج من الماتش؟",
                listOf(ChoiceBtn("خروج", 0xFFB03A2E.toInt(), android.graphics.Color.WHITE) { finish() }), "متابعة الماتش")
        })
        root.addView(top, lp())

        startV = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val badge = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = rounded(C.PAPER, 24); elevation = dpf(10)
            setPadding(dp(10), dp(10), dp(10), dp(10)) }
        val logo = Logo.view(this, 100)
        badge.addView(logo, lp(w = W))
        startV.addView(badge, lp(w = W))
        startV.addView(tv(md.name, 26f, true, C.GOLDL).apply { gravity = Gravity.CENTER }, lp(w = W, t = 16))
        startV.addView(tv("من مسابقة " + Store.settings.compName, 13.5f, false, 0xFFD8CFB4.toInt())
            .apply { gravity = Gravity.CENTER }, lp(w = W, t = 6))
        startV.addView(tv("جاهزين بـ " + items.size + " سؤال", 15f, true, C.CREAM)
            .apply { gravity = Gravity.CENTER }, lp(w = W, t = 10))
        startV.addView(btn("يلا نبدأ", bg = C.GOLD, fg = C.NAVYD, r = 16) { showQ(0) }, lp(t = 20, l = 46, r = 46))

        qV = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        qCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(C.PAPER, 20)
            elevation = dpf(6); setPadding(dp(18), dp(16), dp(18), dp(16)) }
        qText = tv("", 18.5f, true, C.INK); qCard.addView(qText)
        typeChip = tv("", 12f, true, C.NAVY).apply {
            background = rounded(C.SELBG, 99); setPadding(dp(10), dp(4), dp(10), dp(4)) }
        qCard.addView(typeChip, lp(t = 8))
        qV.addView(qCard, lp())
        optsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        qV.addView(optsBox, lp(t = 14))
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        prevB = btn("السابق", bg = 0x30FFFFFF.toInt(), fg = C.CREAM, r = 14) { if (idx > 0) showQ(idx - 1) }
        nextB = btn("التالي", bg = C.GOLD, fg = C.NAVYD, r = 14) { goNext() }
        nav.addView(prevB, lp(w = 0, weight = 1f, r = 6)); nav.addView(nextB, lp(w = 0, weight = 1f))
        qV.addView(nav, lp(t = 14))

        endV = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        endV.addView(tv("🏆", 46f).apply { gravity = Gravity.CENTER }, lp(w = W))
        endV.addView(tv("ألف مبروك", 30f, true, C.GOLDL).apply { gravity = Gravity.CENTER }, lp(w = W, t = 10))
        endV.addView(tv("شكراً لمشاركتكم — ربنا يبارك تعبكم", 14f, false, 0xFFD8CFB4.toInt())
            .apply { gravity = Gravity.CENTER }, lp(w = W, t = 6))
        endV.addView(btn("قفل العرض", bg = C.GOLD, fg = C.NAVYD, r = 14) { finish() }, lp(t = 18, l = 46, r = 46))

        root.addView(startV, lp(h = 0, weight = 1f))
        root.addView(qV, lp(h = 0, weight = 1f))
        root.addView(endV, lp(h = 0, weight = 1f))
        root.addView(tv("دوس على الاختيار (أو على البطاقة) عشان تظهر الإجابة", 11f, false, 0x88F7EFDC.toInt())
            .apply { gravity = Gravity.CENTER }, lp(t = 6))
        setContentView(root)
        startV.visibility = View.VISIBLE; qV.visibility = View.GONE; endV.visibility = View.GONE

        badge.pop()
        startV.getChildAt(1).entrance(260L); startV.getChildAt(2).entrance(400L)
        startV.getChildAt(3).entrance(500L); startV.getChildAt(4).entrance(600L)
    }

    private fun showQ(i: Int) {
        idx = i; revealed = false; fillRow = null
        val m = items[i]
        startV.visibility = View.GONE; endV.visibility = View.GONE; qV.visibility = View.VISIBLE
        chipSub.text = m.subject + " • " + m.section; chipName.text = m.name
        counter.text = (i + 1).toString() + " / " + items.size
        qText.text = m.q
        if (m.type == "fill") {
            typeChip.text = "أكمل الفراغ"
            typeChip.background = rounded(C.GOLD, 99); typeChip.setTextColor(C.INK)
        } else {
            typeChip.text = "اختر الإجابة الصحيحة"
            typeChip.background = rounded(C.SELBG, 99); typeChip.setTextColor(C.NAVY)
        }
        qCard.entrance()
        optsBox.removeAllViews(); optRows.clear()
        if (m.type == "mc") {
            m.opts.forEachIndexed { j, o ->
                val r = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                val badgeL = tv(LET[j], 13.5f, true, C.GOLDL).apply {
                    background = rounded(C.NAVY, 99); gravity = Gravity.CENTER; minHeight = dp(30); minWidth = dp(30) }
                r.addView(badgeL, lp(w = dp(30), h = dp(30), l = 2, r = 10))
                r.addView(tv(o, 14.5f, true, C.INK))
                r.ripple(rounded(C.PAPER, 16, 2, C.LINE)); r.elevation = dpf(3)
                r.setPadding(dp(12), dp(10), dp(12), dp(10))
                r.setOnClickListener { if (!revealed) reveal(j) }
                optsBox.addView(r, lp(t = 8)); optRows.add(r)
                r.entrance(70L * j, 30f)
            }
        } else {
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(C.PAPER, 16, 2, C.LINE); elevation = dpf(3)
                setPadding(dp(14), dp(16), dp(14), dp(16)) }
            r.addView(tv("اضغط هنا لإظهار الإجابة", 14.5f, true, C.GREY)
                .apply { gravity = Gravity.CENTER }, lp(w = W))
            r.setOnClickListener { if (!revealed) revealFill() }
            optsBox.addView(r, lp(t = 8))
            r.entrance()
            fillRow = r
        }
        prevB.isEnabled = i > 0; prevB.alpha = if (i > 0) 1f else 0.4f
        nextB.isEnabled = false; nextB.alpha = 0.4f
        nextB.text = if (i == items.size - 1) "نهاية العرض" else "التالي"
    }

    private fun reveal(j: Int) {
        revealed = true
        val m = items[idx]
        for (k in 0 until optRows.size) {
            val r = optRows[k]
            if (k == m.c) {
                r.ripple(rounded(C.GOLD, 16)); r.elevation = dpf(6)
                (r.getChildAt(0) as TextView).apply { setTextColor(C.NAVYD); background = rounded(C.PAPER, 99) }
                r.animate().scaleX(1.03f).scaleY(1.03f).setDuration(260)
                    .setInterpolator(OvershootInterpolator(2f)).start()
            } else if (k == j) {
                r.ripple(rounded(C.RED, 16))
                (r.getChildAt(0) as TextView).apply { setTextColor(C.PAPER); background = rounded(0x50FFFFFF.toInt(), 99) }
            } else r.animate().alpha(0.35f).setDuration(250).start()
        }
        nextB.isEnabled = true; nextB.alpha = 1f
    }

    private fun revealFill() {
        revealed = true
        val m = items[idx]
        fillRow?.let { r ->
            r.removeAllViews()
            r.background = rounded(C.GOLD, 16); r.elevation = dpf(6)
            r.addView(tv("الإجابة: " + m.answer, 16f, true, C.NAVYD)
                .apply { gravity = Gravity.CENTER }, lp(w = W))
            r.animate().scaleX(1.02f).scaleY(1.02f).setDuration(240)
                .setInterpolator(OvershootInterpolator(1.8f)).start()
        }
        nextB.isEnabled = true; nextB.alpha = 1f
    }

    private fun goNext() {
        if (!revealed) return
        if (idx < items.size - 1) showQ(idx + 1)
        else { qV.visibility = View.GONE; endV.visibility = View.VISIBLE; endV.getChildAt(0).pop() }
    }
}