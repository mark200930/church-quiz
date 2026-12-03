package com.church.quiz.admin

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.church.quiz.common.*
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * 📜 سجل الماتشات — أبيض وأسود بسيط ومريح للعين.
 *
 * قايمة بكل الماتشات اللي اتلعبت: النتيجة النهائية + مين كسب كل سؤال وبكام نقطة.
 * دوس على أي ماتش يتفتحلك تفصيل أسئلته، وضغطة طويلة تمسحه من السجل.
 * البيانات بتيجي من MatchLog — بيتسجل أوتوماتيك أول ما تلعب ماتش.
 */
class MatchHistoryActivity : FxActivity() {

    private val white = 0xFFFFFFFF.toInt()
    private val dim = 0x99FFFFFF.toInt()
    private val faint = 0x66FFFFFF.toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        Sfx.loadMuted(this)

        val root = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF101218.toInt(), 0xFF1B1F2C.toInt(), 0xFF101218.toInt()))
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(26), dp(18), dp(30)) }

        /* الرأس: رجوع + العنوان */
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val back = PTextView(this).apply {
            text = "→"; textSize = 19f; setTextColor(white); gravity = Gravity.CENTER
            background = rounded(0x1AFFFFFF.toInt(), 99, 1, 0x40FFFFFF.toInt())
            setTypeface(appFont(), Typeface.BOLD); elevation = dpf(2) }
        back.setOnClickListener { finish(); }; back.pressScale()
        head.addView(back, lp(w = dp(44), h = dp(44)))
        head.addView(tv("سجل الماتشات", 20f, true, white), lp(l = 12))
        content.addView(head, lp(w = M))

        content.addView(tv("كل ماتش اتلعب — النتيجة ومين كسب كل سؤال",
            12f, false, faint).apply { gravity = Gravity.CENTER }, lp(w = M, t = 6))

        val all = MatchLog.all(this).filter { it.done || it.qs.isNotEmpty() }
        if (all.isEmpty()) {
            content.addView(PTextView(this).apply {
                text = "\n\nلسه مفيش ماتشات متسجلة\n\nاتلعب أول ماتش من شاشة الماتشات\nوهيظهر هنا تلقائياً بكل تفاصيله"
                textSize = 14f; setTextColor(dim); gravity = Gravity.CENTER
                setTypeface(appFont(), Typeface.BOLD)
                background = rounded(0x12FFFFFF.toInt(), 20, 1, 0x26FFFFFF.toInt())
                setPadding(dp(20), dp(30), dp(20), dp(30))
            }, lp(w = M, t = 20))
        }
        all.forEachIndexed { i, m ->
            content.addView(matchCard(m), lp(w = M, t = if (i == 0) 16 else 0, b = 14))
        }

        root.addView(content)
        setContentView(root)
        content.entrance()
    }

    /* ═══ كارت ماتش: النتيجة النهائية + تفاصيل الأسئلة بتتفتح بالضغطة ═══ */
    private fun matchCard(m: MatchLog.Meta): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0x16FFFFFF.toInt(), 20, 1, 0x33FFFFFF.toInt())
            elevation = dpf(4)
            setPadding(dp(14), dp(12), dp(14), dp(14)) }

        /* سطر الترويسة: اسم الماتش + التاريخ */
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(tv("⚔️ " + m.name, 15.5f, true, white), lp(w = 0, weight = 1f))
        top.addView(tv(SimpleDateFormat("d/M • HH:mm", Locale.US).format(m.t),
            10f, false, faint))
        card.addView(top, lp(w = M))

        /* النتيجة: الفريق اليمين — النتيجة — الفريق الشمال (الفايز عليه تاج) */
        val sc = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(10)) }
        sc.addView(teamScore(m.r, m.sr, m.sr > m.sl, m.done), lp(w = 0, weight = 1f))
        sc.addView(tv("×", 20f, true, faint), lp(w = W, l = 8, r = 8))
        sc.addView(teamScore(m.l, m.sl, m.sl > m.sr, m.done), lp(w = 0, weight = 1f))
        card.addView(sc, lp(w = M))

        /* الحالة + مين غلب مين في الأسئلة */
        if (m.done) {
            val winner = when { m.sr > m.sl -> m.r; m.sl > m.sr -> m.l; else -> "" }
            card.addView(tv(if (winner.isNotEmpty()) "الفائز: " + winner else "تعادل",
                12.5f, true, white).apply { gravity = Gravity.CENTER }, lp(w = M))
        } else {
            card.addView(tv("لسه بتتلعب — " + m.qs.count { it.w != 0 } + " سؤال اتلعبوا لحد دلوقتي",
                11.5f, true, faint).apply { gravity = Gravity.CENTER }, lp(w = M))
        }
        if (m.qs.isNotEmpty() && m.done) {
            val wr = m.qs.count { it.w == 1 }; val wl = m.qs.count { it.w == 2 }
            if (wr != wl && maxOf(wr, wl) > 0)
                card.addView(tv("أغلب الأسئلة راحت لـ " +
                    (if (wr > wl) m.r else m.l) + " — " + maxOf(wr, wl) + " من " + (wr + wl),
                    11f, false, dim).apply { gravity = Gravity.CENTER }, lp(w = M, t = 3))
        }

        /* تفاصيل الأسئلة — بتتفتح وتتقفل بالضغطة */
        if (m.qs.isNotEmpty()) {
            val detail = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; visibility = View.GONE }
            m.qs.forEachIndexed { i, q -> detail.addView(qRow(q, i, m.r, m.l), lp(w = M, b = 5)) }
            val toggle = chipBtn("اعرض تفاصيل الأسئلة (" + m.qs.size + ")",
                bg = 0x1FFFFFFF.toInt(), fg = dim) { }
            toggle.setOnClickListener {
                val open = detail.visibility == View.VISIBLE
                detail.visibility = if (open) View.GONE else View.VISIBLE
                toggle.text = (if (open) "🔽" else "🔼") +
                    " تفاصيل الأسئلة (" + m.qs.size + ")"
                Sfx.tick()
            }
            card.addView(toggle, lp(w = M, t = 8))
            card.addView(detail, lp(w = M, t = 6))
        }

        /* ضغطة طويلة = مسح من السجل */
        card.setOnLongClickListener {
            AlertDialog.Builder(this)
                .setMessage("تمسح \"" + m.name + "\" من السجل؟ (مش هيرجع تاني)")
                .setPositiveButton("أيوه امسحه") { _, _ ->
                    MatchLog.remove(this, m.id)
                    toast("اتمسح من السجل")
                    finish(); startActivity(intent)
                }
                .setNegativeButton("سيبه", null).show()
            true
        }
        return card
    }

    /* عمود فريق في سطر النتيجة: الاسم + الرقم — الأبيض للفايز والرمادي للتاني */
    private fun teamScore(name: String, score: Int, isWinner: Boolean, done: Boolean): View {
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        c.addView(PTextView(this).apply {
            text = (if (done && isWinner && score > 0) "👑 " else "") + name
            textSize = 13.5f
            setTextColor(if (done && isWinner && score > 0) white else dim)
            setTypeface(appFont(), Typeface.BOLD)
            gravity = Gravity.CENTER; maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }, lp(w = M))
        c.addView(PTextView(this).apply {
            text = score.toString()
            textSize = 30f
            setTextColor(if (done && isWinner && score > 0) white else 0x88FFFFFF.toInt())
            setTypeface(appFont(), Typeface.BOLD); gravity = Gravity.CENTER
        }, lp(w = M, t = 2))
        return c
    }

    /* سطر سؤال واحد: رقم + الفقرة والسؤال + شارة مين كسبه */
    private fun qRow(q: MatchLog.QLog, i: Int, rName: String, lName: String): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(0x10FFFFFF.toInt(), 12, 1, 0x1FFFFFFF.toInt())
            setPadding(dp(10), dp(7), dp(10), dp(7)) }
        row.addView(tv((i + 1).toString(), 11.5f, true, faint), lp(w = dp(22)))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(q.sec, 9f, true, faint))
        col.addView(tv(q.q, 12f, true, white).apply {
            maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(t = 1))
        row.addView(col, lp(w = 0, weight = 1f, l = 6, r = 6))
        val who = when (q.w) { 1 -> rName; 2 -> lName; else -> "" }
        val label = if (who.isEmpty()) "— محدش" else "✓ " + who + (if (q.pts > 0) " +" + q.pts else "")
        val pill = tv(label, 10f, true, if (who.isEmpty()) faint else white).apply {
            gravity = Gravity.CENTER
            background = rounded(if (who.isEmpty()) 0x14FFFFFF.toInt() else 0x30FFFFFF.toInt(), 99,
                1, 0x40FFFFFF.toInt())
            setPadding(dp(9), dp(4), dp(9), dp(5)) }
        row.addView(pill)
        return row
    }
}
