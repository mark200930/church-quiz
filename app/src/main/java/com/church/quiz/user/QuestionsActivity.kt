package com.church.quiz.user

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.widget.doAfterTextChanged
import com.church.quiz.common.*

class QuestionsActivity : Activity() {
    private lateinit var box: LinearLayout
    private lateinit var qin: EditText
    private val optIns = mutableListOf<EditText>()
    private val optRows = mutableListOf<LinearLayout>()
    private var qType = "mc"
    private var correct = 0
    private lateinit var tMc: TextView
    private lateinit var tFill: TextView
    private lateinit var sec: SectionDef
    private lateinit var match: MatchDef

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        sec = Store.sectionById(Session.sectionId) ?: run { finish(); return }
        match = Store.matchById(Session.matchId) ?: run { finish(); return }
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(C.BG)
            setPadding(dp(16), dp(14), dp(16), dp(18)) }
        root.addView(backBar(sec.name + " — " + match.name) { finish() }, lp(b = 6))
        root.addView(tv("مادة: " + Session.subject, 13f, true, C.GOLD), lp(b = 10))

        val scroll = ScrollView(this)
        box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(box)
        root.addView(scroll, lp(h = 0, weight = 1f))
        setContentView(root)

        render()
    }

    private fun render() {
        box.removeAllViews()
        optIns.clear(); optRows.clear()

        val card = card()
        card.addView(tv("سؤال مادة " + Session.subject, 16f, true, C.NAVY), lp(b = 10))

        card.addView(tv("نوع السؤال", 12f, true, C.GREY), lp(b = 6))
        val typeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tMc = chipBtn("اختر") { }
        tFill = chipBtn("أكمل") { }
        fun st(t: TextView, on: Boolean) {
            t.ripple(rounded(if (on) C.NAVY else C.PAPER, 12, if (on) 0 else 2, C.LINE))
            t.setTextColor(if (on) C.PAPER else C.GREY)
        }
        tMc.setOnClickListener { if (qType != "mc") { qType = "mc"; render() } }
        tFill.setOnClickListener { if (qType != "fill") { qType = "fill"; render() } }
        st(tMc, qType == "mc"); st(tFill, qType == "fill")
        typeRow.addView(tMc, lp(w = 0, weight = 1f, l = 3, r = 3))
        typeRow.addView(tFill, lp(w = 0, weight = 1f, l = 3, r = 3))
        card.addView(typeRow)

        card.addView(tv("السؤال", 12f, true, C.GREY), lp(t = 14, b = 6))
        qin = edt(if (qType == "fill") "اكتب السؤال اللي فيه فراغ…" else "اكتب السؤال هنا…", lines = 2)
        card.addView(qin, lp())

        if (qType == "mc") {
            card.addView(tv("دوس على الدايرة جنب الإجابة الصح", 12f, true, C.GREY), lp(t = 14, b = 6))
            (0..3).forEach { j ->
                val rb = RadioButton(this)
                rb.buttonTintList = ColorStateList.valueOf(C.NAVY)
                rb.isChecked = j == correct
                val oin = EditText(this).apply {
                    textSize = 14.5f; setTextColor(C.INK); typeface = appFont()
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    hint = "الاختيار " + LET[j]
                    setHintTextColor(C.GREY); setPadding(0, dp(6), 0, dp(6)) }
                rb.setOnCheckedChangeListener { _, c -> if (c) correct = j }
                val r = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = if (j == correct) rounded(C.SELBG, 12, 2, C.NAVY) else rounded(C.PAPER, 12, 2, C.LINE)
                    setPadding(dp(10), dp(4), dp(10), dp(4)) }
                r.addView(rb, lp(w = W))
                r.addView(oin, lp(w = 0, weight = 1f, l = 8))
                optIns.add(oin); optRows.add(r)
                card.addView(r, lp(t = 6))
            }
        } else {
            card.addView(tv("الإجابة الصحيحة (املأها في أول خانة)", 12f, true, C.GREY), lp(t = 14, b = 6))
            (0..3).forEach { j ->
                val oin = edt(if (j == 0) "الإجابة الصحيحة…" else "")
                if (j > 0) oin.visibility = View.GONE
                optIns.add(oin)
                card.addView(oin, lp(t = 6))
            }
        }
        box.addView(card, lp(b = 12))
        card.entrance()
    }

    private fun save() {
        val q = qin.text.toString().trim()
        if (q.isEmpty()) { toast("اكتب السؤال"); return }

        val en = Store.entryFor(Session.name, Session.subject)
            ?: Entry(uid(), Session.name, Session.subject).also { Store.entries.add(it) }

        if (en.questions.any { it.matchId == Session.matchId && it.sectionId == sec.id && it.cat != Store.BIBLE }) {
            toast("سؤالك متسجل قبل كده في الفقرة دي"); return
        }

        val newQ: Question
        if (qType == "mc") {
            val opts = optIns.map { it.text.toString().trim() }
            if (opts.any { it.isEmpty() }) { toast("املأ الاختيارات الأربعة"); return }
            newQ = Question("subject", Session.stageId, Session.matchId, sec.id, sec.name, "mc",
                q, opts.toMutableList(), correct, opts[correct])
        } else {
            val ans = optIns[0].text.toString().trim()
            if (ans.isEmpty()) { toast("اكتب الإجابة الصحيحة"); return }
            newQ = Question("subject", Session.stageId, Session.matchId, sec.id, sec.name, "fill",
                q, mutableListOf("", "", "", ""), -1, ans)
        }
        en.questions.add(newQ)
        Store.save()
        toast("تم حفظ سؤالك وقفل")
        finish()
    }
}