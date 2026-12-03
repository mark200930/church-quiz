package com.church.quiz.user

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.church.quiz.common.*

class GuideActivity : Activity() {
    private lateinit var body: LinearLayout
    private lateinit var dots: LinearLayout
    private lateinit var prev: TextView
    private lateinit var next: TextView
    private var step = 0
    private var helpMode = false

    private class St(val emoji: String, val title: String, val desc: String, val mock: View?)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        helpMode = intent.getBooleanExtra("help", false)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(C.BG)
            setPadding(dp(16), dp(14), dp(16), dp(20)) }
        root.addView(backBar("إرشاد سريع") { finish() }, lp(b = 14))
        body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(body, lp(h = 0, weight = 1f))
        dots = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        root.addView(dots, lp(b = 12))
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        prev = btn("السابق", bg = C.PAPER, fg = C.NAVY, r = 14) { if (step > 0) { step--; show() } }
        prev.ripple(rounded(C.PAPER, 14, 2, C.LINE)); prev.elevation = dpf(2)
        next = btn("التالي", bg = C.GOLD, fg = C.INK, r = 14) { onNext() }
        nav.addView(prev, lp(w = 0, weight = 1f, l = 4, r = 4))
        nav.addView(next, lp(w = 0, weight = 1f, l = 4, r = 4))
        root.addView(nav)
        setContentView(root)
        show()
    }

    private fun steps() = listOf(
        St("📝", "لكل سؤال: فقرة ونوع", "اكتب الفقرة (مثلا: سفر التكوين) واختار النوع: اختر أو أكمل", mock("في أي مدينة وُلد يسوع؟", 0)),
        St("☑️", "نوع «اختر»", "اكتب 4 اختيارات ودوس على الدايرة جنب الإجابة الصح", mock("مين اللي بنى التابوت؟", 0)),
        St("✍️", "نوع «أكمل»", "اكتب السؤال اللي فيه فراغ وإجابته النصية — هتظهر بضغطة في العرض", mock("«في البدء خلق الله......»", 0)),
        St("📨", "ابعت للأدمن", "دوس «تم — ابعت» وهتطلعلك كود تبعته واتساب بضغطة واحدة", null))

    private fun mock(q: String, sel: Int): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(C.BG, 16)
            setPadding(dp(14), dp(12), dp(14), dp(12)) }
        card.addView(tv(q, 14f, true, C.INK), lp(b = 8))
        listOf("اختيار أ", "اختيار ب", "اختيار ج", "اختيار د").forEachIndexed { j, o ->
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = if (j == sel) rounded(C.SELBG, 10, 2, C.NAVY) else rounded(C.PAPER, 10, 2, C.LINE)
                setPadding(dp(10), dp(7), dp(10), dp(7)) }
            r.addView(View(this).apply {
                background = rounded(if (j == sel) C.NAVY else C.LINE, 99) },
                lp(w = dp(14), h = dp(14), l = 4, r = 8))
            r.addView(tv(o, 12.5f, j == sel, if (j == sel) C.NAVY else C.GREY))
            card.addView(r, lp(t = 5))
        }
        return card
    }

    private fun show() {
        val st = steps()[step]
        body.removeAllViews()
        val card = card()
        card.gravity = Gravity.CENTER_HORIZONTAL
        card.addView(tv(st.emoji, 40f).apply { gravity = Gravity.CENTER }, lp(w = W, t = 6))
        card.addView(tv(st.title, 19f, true, C.NAVY).apply { gravity = Gravity.CENTER }, lp(w = W, t = 10))
        card.addView(tv(st.desc, 13.5f, false, C.GREY).apply { gravity = Gravity.CENTER }, lp(w = W, t = 4, b = 14))
        st.mock?.let { card.addView(it, lp(w = W)) }
        body.addView(card, lp())
        card.entrance()
        dots.removeAllViews()
        repeat(steps().size) { i ->
            dots.addView(View(this).apply {
                background = rounded(if (i == step) C.GOLD else C.LINE, 99) },
                lp(w = dp(if (i == step) 22 else 9), h = dp(9), l = 3, r = 3)) }
        prev.visibility = if (step == 0) View.INVISIBLE else View.VISIBLE
        next.text = if (step == steps().size - 1) (if (helpMode) "تمام، فهمت" else "يلا نبدأ") else "التالي"
    }

    private fun onNext() {
        if (step < steps().size - 1) { step++; show() }
        else if (helpMode) finish()
        else startActivity(Intent(this, QuestionsActivity::class.java))
    }
}