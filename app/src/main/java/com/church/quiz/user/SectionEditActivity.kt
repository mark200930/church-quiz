package com.church.quiz.user

import android.app.Activity
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.CountDownTimer
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextView
import com.church.quiz.common.*

class SectionEditActivity : Activity() {
    private lateinit var sec: SectionDef
    private lateinit var match: MatchDef
    private var timerTv: TextView? = null
    private var cd: CountDownTimer? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        sec = Store.sectionById(intent.getStringExtra("sectionId") ?: Session.sectionId)
            ?: run { finish(); return }
        match = Store.matchById(Session.matchId) ?: run { finish(); return }
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(C.BG)
            setPadding(dp(16), dp(14), dp(16), dp(20)) }

        val bar = backBar(sec.name) { cd?.cancel(); finish() }
        bar.addView(Space(this), lp(w = 0, weight = 1f))
        timerTv = TextView(this).apply {
            textSize = 15f; setTextColor(C.RED)
            setTypeface(appFont(), android.graphics.Typeface.BOLD) }
        bar.addView(timerTv, lp(w = W, l = 8))
        root.addView(bar, lp(b = 6))

        root.addView(TextView(this).apply {
            text = "الماتش: " + match.name + " — مادتك: " + Session.subject
            textSize = 12.5f; setTextColor(C.GOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(0x14C9A227.toInt()); cornerRadius = dpf(99)
                setStroke(dp(1), 0x60C9A227.toInt())
            }
            setPadding(dp(16), dp(5), dp(16), dp(5))
        }, lp(w = W, t = 6, b = 8))

        root.addView(tv(sec.desc, 12.5f, false, C.GREY), lp(b = 12))

        val scroll = ScrollView(this)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(box)
        root.addView(scroll, lp(h = 0, weight = 1f))
        setContentView(root)

        renderMine(box)
    }

    private fun renderMine(box: LinearLayout) {
        box.removeAllViews()
        val e = Store.entryFor(Session.name, Session.subject) ?: Entry(uid(), Session.name, Session.subject)

        /* لو سؤاله متسجل في الفقرة دي → مقفول */
        val existing = e.questions.find { it.matchId == match.id && it.sectionId == sec.id && it.cat != Store.BIBLE }
        if (existing != null) {
            val locked = card()
            locked.addView(tv("سؤالك مقفول 🔒", 17f, true, C.NAVY))
            locked.addView(tv("تم بواسطة أ/" + e.name, 12.5f, true, C.GOLD), lp(t = 2, b = 10))
            locked.addView(tv(existing.q, 15.5f, true, C.INK), lp(b = 8))
            if (existing.type == "mc") existing.opts.forEachIndexed { j, o ->
                locked.addView(tv(LET[j] + ") " + o, 13.5f, j == existing.c,
                    if (j == existing.c) C.NAVY else C.INK).apply {
                    if (j == existing.c) background = rounded(C.SELBG, 8)
                }, lp(t = 4, l = 10)) }
            else locked.addView(tv("الإجابة: " + existing.answer, 13.5f, true, C.NAVY)
                .apply { background = rounded(C.SELBG, 8) }, lp(t = 4, l = 10))
            box.addView(locked, lp(b = 12))
            locked.entrance()
            return
        }

        /* مفتوح → نموذج */
        val open = card()
        open.gravity = Gravity.CENTER_HORIZONTAL
        open.addView(tv("سؤالك لسه فاضي — يلا اكتبه ✏️", 15.5f, true, C.NAVY))
        open.addView(tv("نوع السؤال: " + (if (sec.isImage) "على صورة/لغز" else "اختر أو أكمل"),
            12.5f, false, C.GREY), lp(t = 4, b = 12))
        open.addView(btn("ابدأ كتابة سؤالي 📝", bg = C.GOLD, fg = C.INK, r = 14) {
            startActivity(Intent(this, QuestionsActivity::class.java))
        }, lp(t = 10, l = 30, r = 30))
        open.addView(chipBtn("▶️ جرب مؤقت الفقرة (" +
                (if (sec.timerTotal > 0) "" + sec.timerTotal + " ثانية" else "" + sec.timerPerQ + " لكل سؤال") + ")") {
            startTimer()
        }, lp(t = 10, l = 30, r = 30))
        box.addView(open, lp(b = 12))
        open.entrance()
    }

    private fun startTimer() {
        cd?.cancel()
        val total = if (sec.timerTotal > 0) sec.timerTotal * 1000L else sec.timerPerQ * 1000L
        cd = object : CountDownTimer(total, 250) {
            override fun onTick(ms: Long) {
                val s = (ms / 1000).toInt() + 1
                timerTv?.text = "⏱ " + s + " ث"
                timerTv?.setTextColor(if (s <= 10) C.RED else C.GOLD)
            }
            override fun onFinish() { timerTv?.text = "انتهى الوقت!"; toast("انتهى الوقت ⏰") }
        }.start()
    }

    public override fun onDestroy() { cd?.cancel(); super.onDestroy() }
}