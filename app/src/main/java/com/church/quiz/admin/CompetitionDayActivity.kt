package com.church.quiz.admin

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.os.CountDownTimer
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.church.quiz.common.*

/* 🎬 يوم المسابقة — بيرث FxActivity عشان ياخد الانتقالات الناعمة وتأكيد الرجوع زي باقي الشاشات */
class CompetitionDayActivity : FxActivity() {
    private lateinit var frame: FrameView
    private lateinit var content: LinearLayout
    private val okGreen = 0xFF2E8B57.toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        /* زرار الرجوع بيرجع للوحة الأدمن — من غير نافذة خروج */
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val root = FrameLayout(this)
        root.background = vgrad(0xFF0F2040.toInt(), 0xFF1B3564.toInt())

        frame = FrameView(this)
        root.addView(frame, FrameLayout.LayoutParams(M, M))

        val overlay = FrameLayout(this)
        root.addView(overlay, FrameLayout.LayoutParams(M, M))

        val back = PTextView(this).apply {
            text = "→"; textSize = 19f; setTextColor(C.GOLDL); gravity = Gravity.CENTER
            background = rounded(0x22FFFFFF.toInt(), 99, 1, 0x60C9A227.toInt())
            setTypeface(appFont(), Typeface.BOLD)
            minHeight = dp(44); minWidth = dp(44)
        }
        back.setOnClickListener { finish() }; back.pressScale()
        val lpB = FrameLayout.LayoutParams(dp(44), dp(44))
        lpB.gravity = Gravity.TOP or Gravity.END
        lpB.setMargins(0, dp(24), dp(24), 0)
        overlay.addView(back, lpB)

        val scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(34), dp(56), dp(34), dp(60))
        }
        scroll.addView(content, FrameLayout.LayoutParams(M, W))
        overlay.addView(scroll, FrameLayout.LayoutParams(M, M))

        setContentView(root)
        fillContent()
    }

    private fun fillContent() {
        content.removeAllViews()

        val matches = Store.matches.filter { m -> Store.stages.any { it.id == m.stageId } }
        val subjects = Store.settings.subjects
        val exp = Store.expectedPerMatch()
        fun isReady(m: MatchDef) = exp > 0 && subjects.all { s ->
            cellCount(m.id, s) >= Store.subjectNeed(s) }
        val readyCount = matches.count { isReady(it) }

        /* الهيرو */
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = rounded(0x24FFFFFF.toInt(), 26, 1, 0x80C9A227.toInt())
            elevation = dpf(12); setPadding(dp(20), dp(22), dp(20), dp(20)) }
        val halo = FrameLayout(this)
        val glow = View(this).apply { background = rounded(0x14C9A227.toInt(), 125) }
        halo.addView(glow, FrameLayout.LayoutParams(dp(100), dp(100), Gravity.CENTER))
        val icon = PTextView(this).apply {
            text = "🎬"; textSize = 30f; gravity = Gravity.CENTER
            background = circle(0x22FFFFFF, 2, 0x90C9A227.toInt())
            minHeight = dp(76); minWidth = dp(76) }
        halo.addView(icon, FrameLayout.LayoutParams(dp(76), dp(76), Gravity.CENTER))
        hero.addView(halo, lp(w = M, h = W))
        glow.pulse()
        hero.addView(tv("وضع يوم المسابقة", 23f, true, C.GOLDL)
            .apply { gravity = Gravity.CENTER }, lp(w = M, h = W, t = 10))
        hero.addView(tv("وصّل الموبايل بالبروجيكتور وابدأ — العرض من التطبيق مباشرة",
            12f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = M, h = W, t = 4))
        content.addView(hero, lp(w = M, h = W, b = 18))
        hero.entrance(0L, 24f)

        if (matches.isEmpty()) {
            val ec = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(0xF7FFFFFF.toInt(), 22, 1, 0x60C9A227.toInt())
                elevation = dpf(8); setPadding(dp(20), dp(24), dp(20), dp(24)) }
            val circ = PTextView(this).apply {
                text = "📽"; textSize = 30f; gravity = Gravity.CENTER
                background = rounded(0xFFEDF0F6.toInt(), 99)
                minHeight = dp(76); minWidth = dp(76) }
            ec.addView(circ, lp(w = dp(76), h = dp(76)))
            ec.addView(tv("لسه مفيش ماتشات", 16f, true, C.NAVY)
                .apply { gravity = Gravity.CENTER }, lp(w = M, h = W, t = 12))
            content.addView(ec, lp(w = M, h = W))
            return
        }

        val sorted = matches.sortedByDescending { m ->
            val (b, p) = Store.readiness(m.id)
            b + p.values.sum()
        }

        sorted.forEachIndexed { i, m ->
            val (bible, per) = Store.readiness(m.id)
            val total = bible + per.values.sum()
            val pct = if (exp > 0) total * 100 / exp else 0
            val ready = isReady(m)
            val stageName = Store.stageById(m.stageId)?.name ?: ""

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(0xF7FFFFFF.toInt(), 22, 2,
                    if (ready) 0x902E8B57.toInt() else 0x60C9A227.toInt())
                elevation = dpf(8); setPadding(dp(16), dp(16), dp(16), dp(16)) }

            val head = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            head.addView(pill(if (ready) "جاهز للعرض" else "جاري التجميع",
                if (ready) 0x142E8B57.toInt() else 0x14C9A227.toInt(),
                if (ready) 0xFF1D5C3C.toInt() else 0xFF8A6D1A.toInt(), 11f))
            head.addView(View(this), lp(w = 0, weight = 1f, h = 1))
            head.addView(pill(stageName, 0xFFF1F3F8.toInt(), C.GREY, 10.5f))
            card.addView(head, lp(w = M, h = W))
            card.addView(tv(m.name, 19f, true, C.NAVY), lp(w = M, h = W, t = 8))

            val p = pct.coerceIn(0, 100)
            val pRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            pRow.addView(tv("" + p + "%", 24f, true,
                if (ready) 0xFF1D5C3C.toInt() else 0xFF8A6D1A.toInt()), lp(w = W, h = W, r = 12))
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val track = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; background = rounded(0xFFEDF0F6.toInt(), 99) }
            track.addView(View(this).apply {
                background = rounded(if (ready) okGreen else C.GOLD, 99) },
                LinearLayout.LayoutParams(0, dp(8), p.toFloat()))
            track.addView(View(this), LinearLayout.LayoutParams(0, dp(8), (100 - p).toFloat()))
            col.addView(track, lp(w = M, h = W))
            col.addView(tv("" + total + " من " + exp + " سؤال", 10.5f, false, C.GREY), lp(w = M, h = W, t = 3))
            pRow.addView(col, lp(w = 0, weight = 1f, h = W))
            card.addView(pRow, lp(w = M, h = W, t = 10))

            if (ready && Store.can("export")) {
                card.addView(bigBtn("🎬", "ابدأ العرض المباشر على البروجيكتور", okGreen, Color.WHITE) {
                    Sfx.go()   /* ✨ جرس الانطلاق مع أول ضغطة */
                    startActivity(Intent(this@CompetitionDayActivity, MatchSetupActivity::class.java)
                        .putExtra("matchId", m.id))
                }, lp(w = M, h = W, t = 14))
            } else {
                card.addView(bigBtn("👁", "افحص واعتمد الأسئلة (" + p + "%)",
                    0xFFF1F3F8.toInt(), C.NAVY) {
                    startActivity(Intent(this@CompetitionDayActivity, MatchInspectorActivity::class.java)
                        .putExtra("matchId", m.id))
                }, lp(w = M, h = W, t = 14))
            }

            val more = LinearLayout(this).apply { gravity = Gravity.CENTER }
            more.addView(chipBtn("تصدير", bg = C.SELBG, fg = C.NAVY) {
                exportSheet(m, ready) })
            more.addView(chipBtn("فحص", bg = C.SELBG, fg = C.NAVY) {
                startActivity(Intent(this@CompetitionDayActivity, MatchInspectorActivity::class.java)
                    .putExtra("matchId", m.id)) }, lp(l = 8))
            card.addView(more, lp(w = M, t = 10))

            content.addView(card, lp(w = M, h = W, b = 14))
            card.entrance(90L * i, 40f)
        }
    }

    /* ═══ شيت التصدير الفخم ═══ */
    private fun exportSheet(m: MatchDef, ready: Boolean) {
        val d = Dialog(this)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedCorners(Color.WHITE, 28, 28, 0, 0)
            setPadding(0, dp(10), 0, dp(18)) }

        outer.addView(View(this).apply { background = rounded(C.LINE, 99) },
            lp(w = dp(44), h = dp(5), b = 12).apply { gravity = Gravity.CENTER_HORIZONTAL })

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(4), dp(20), dp(8)) }
        head.addView(tv("📤", 20f).apply {
            gravity = Gravity.CENTER; background = circle(0x22C9A227, 1, 0x80C9A227.toInt())
        }, lp(w = dp(46), h = dp(46), r = 12))
        val hcol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        hcol.addView(tv("تصدير الماتش", 17f, true, C.NAVY))
        hcol.addView(tv(m.name, 12f, false, C.GREY), lp(t = 2))
        head.addView(hcol, lp(w = 0, weight = 1f))
        outer.addView(head, lp(w = M))

        if (!ready) {
            val warn = PTextView(this).apply {
                text = "الماتش مش معتمد بالكامل — التصدير هيطلع بالمعتمد بس"
                textSize = 12f; setTextColor(0xFFB03A2E.toInt())
                setTypeface(appFont(), Typeface.BOLD); gravity = Gravity.CENTER
                background = rounded(0x14B03A2E.toInt(), 12)
                setPadding(dp(12), dp(8), dp(12), dp(8)) }
            outer.addView(warn, lp(w = M, t = 4, l = 20, r = 20))
        }

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(12), dp(18), 0) }

        fun row(icon: String, label: String, sub: String, accent: Int, onClick: () -> Unit) {
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = rounded(C.BG, 16)
                setPadding(dp(12), dp(12), dp(12), dp(12)) }
            r.ripple(rounded(Color.WHITE, 16, 1, C.LINE))
            r.addView(PTextView(this).apply {
                text = icon; textSize = 16f; gravity = Gravity.CENTER
                background = circle(accent)
                minHeight = dp(44); minWidth = dp(44) }, lp(w = dp(44), h = dp(44), r = 12))
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(tv(label, 14.5f, true, C.INK))
            col.addView(tv(sub, 11f, false, C.GREY), lp(t = 2))
            r.addView(col, lp(w = 0, weight = 1f))
            r.addView(tv("‹", 20f, true, C.GREY))
            r.setOnClickListener { d.dismiss(); onClick() }
            r.pressScale()
            body.addView(r, lp(w = M, b = 10))
        }

        row("🎬", "عداد 10 ثواني ثم عرض حي",
            "الفريقين على البروجيكتور — من التطبيق مباشرة", 0xFF2E8B57.toInt()) {
            startActivity(Intent(this@CompetitionDayActivity, MatchSetupActivity::class.java)
                .putExtra("matchId", m.id))
        }
        row("📄", "بوربوينت (PPTX)",
            "تصميم كامل — غلاف + فقرات + أسئلة وإجابات", 0xFF1B3564.toInt()) {
            cdThen("بوربوينت") { exportPptx(m) }
        }
        row("📑", "ملف PDF",
            "تصميم مطبوع — غلاف + أسئلة وإجابات جاهزة للطباعة", 0xFFB03A2E.toInt()) {
            cdThen("PDF") { exportPdf(m) }
        }

        outer.addView(body, lp(w = M))
        outer.addView(btn("إغلاق", bg = C.SELBG, fg = C.NAVY, r = 14) { d.dismiss() },
            lp(w = M, t = 14, l = 18, r = 18))
        d.setContentView(outer)
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT)
        d.window?.setGravity(Gravity.BOTTOM)
        d.window?.setDimAmount(0.55f)
        d.window?.decorView?.layoutDirection = View.LAYOUT_DIRECTION_RTL
        d.show()
    }

    /* ✅ عداد 10 ثواني قبل أي تصدير */
    /* ✅ عداد 10 ثواني قبل أي تصدير */
    private fun cdThen(kind: String, onDone: () -> Unit) {
        val d = Dialog(this)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        d.setCanceledOnTouchOutside(false)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = rounded(0xFFF6F7FB.toInt(), 24)
            setPadding(dp(28), dp(24), dp(28), dp(24)) }
        box.addView(tv("تجهيز " + kind, 16f, true, C.NAVY)
            .apply { gravity = Gravity.CENTER }, lp(w = M))
        box.addView(tv("اكتب أسماء الفريقين — هتتحط في الملف",
            12f, false, C.GREY).apply { gravity = Gravity.CENTER }, lp(w = M, t = 3))
        val rIn = EditText(this).apply {
            hint = "اسم الفريق الأيمن"; typeface = appFont(); textSize = 15f
            gravity = Gravity.CENTER
            background = rounded(C.BG, 12, 1, C.LINE); setPadding(dp(12), dp(12), dp(12), dp(12)) }
        box.addView(rIn, lp(w = M, t = 12))
        val lIn = EditText(this).apply {
            hint = "اسم الفريق الأيسر"; typeface = appFont(); textSize = 15f
            gravity = Gravity.CENTER
            background = rounded(C.BG, 12, 1, C.LINE); setPadding(dp(12), dp(12), dp(12), dp(12)) }
        box.addView(lIn, lp(w = M, t = 10))
        val num = PTextView(this).apply {
            textSize = 46f; setTextColor(C.NAVY)
            setTypeface(appFont(), Typeface.BOLD); gravity = Gravity.CENTER
            visibility = View.GONE; minHeight = dp(80) }
        box.addView(num, lp(w = M, t = 12))

        var started = false
        box.addView(btn("ابدأ العد", bg = C.GOLD, fg = C.NAVYD, r = 14) {
            if (started) return@btn
            val r = rIn.text.toString().trim()
            val l = lIn.text.toString().trim()
            if (r.isEmpty() || l.isEmpty()) { toast("اكتب اسمي الفريقين"); return@btn }
            started = true
            rIn.visibility = View.GONE; lIn.visibility = View.GONE
            num.visibility = View.VISIBLE
            object : CountDownTimer(10_000L, 1000L) {
                override fun onTick(ms: Long) { num.text = ((ms / 1000).toInt() + 1).toString() }
                override fun onFinish() {
                    d.dismiss()
                    Store.rightTeam = r; Store.leftTeam = l; Store.resetScore()
                    onDone()
                }
            }.start()
        }, lp(w = M, t = 14))

        d.setContentView(box)
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.window?.setLayout((resources.displayMetrics.widthPixels * 0.9f).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT)
        d.window?.decorView?.layoutDirection = View.LAYOUT_DIRECTION_RTL
        d.show()
    }
    private fun pill(text: String, bg: Int, fg: Int, size: Float = 11f): TextView =
        tv(text, size, true, fg).apply {
            background = rounded(bg, 99)
            setPadding(dp(10), dp(3), dp(10), dp(3))
        }

    private fun bigBtn(icon: String, label: String, bg: Int, fg: Int = Color.WHITE, onClick: () -> Unit): View {
        val b = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = rounded(bg, 16)
            setPadding(dp(14), dp(16), dp(14), dp(16))
            elevation = dpf(6)
        }
        b.addView(PTextView(this).apply { text = icon; textSize = 22f },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(10) })
        b.addView(tv(label, 16f, true, fg), LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        b.setOnClickListener { onClick() }
        b.pressScale()
        return b
    }

    private fun cellCount(mid: String, subject: String): Int =
        Store.entries.filter { it.subject == subject }
            .sumOf { e -> e.questions.count { it.matchId == mid } }

    private fun exportPptx(m: MatchDef) {
        val list = Store.matchItems(m.id)
        if (list.isEmpty()) { toast("الماتش فاضي"); return }
        val teams = mapOf("" to "")
        try {
            val f = Pptx.export(this, Store.settings.compName, m.name, list, teams)
            val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.fp", f)
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(i, "ابعت أو احفظ البوربوينت"))
        } catch (e: Exception) { toast("مشكلة في التصدير: " + (e.message ?: "")) }
    }

    /* ═══ PDF حقيقي بتصميم كامل ═══ */
    private fun exportPdf(m: MatchDef) {
        val list = Store.matchItems(m.id)
        if (list.isEmpty()) { toast("الماتش فاضي"); return }
        try {
            val doc = android.graphics.pdf.PdfDocument()
            val PW = 595; val PH = 842  /* A4 نقطة */
            val navy = 0xFF1B3564.toInt(); val gold = 0xFFC9A227.toInt()
            val cream = 0xFFFAF3E3.toInt(); val ink = 0xFF27324A.toInt()

            val tTitle = android.graphics.Paint().apply {
                color = Color.WHITE; textSize = 22f; isFakeBoldText = true
                textAlign = android.graphics.Paint.Align.CENTER }
            val tBig = android.graphics.Paint().apply {
                color = navy; textSize = 16f; isFakeBoldText = true }
            val tQ = android.graphics.Paint().apply {
                color = ink; textSize = 13f; isFakeBoldText = true }
            val tOpt = android.graphics.Paint().apply { color = ink; textSize = 12f }
            val tSub = android.graphics.Paint().apply {
                color = gold; textSize = 11f; isFakeBoldText = true }

            fun wrap(p: android.graphics.Paint, text: String, maxW: Float): List<String> {
                val words = text.split(" ")
                val lines = ArrayList<String>()
                var cur = ""
                words.forEach { w ->
                    val test = if (cur.isEmpty()) w else cur + " " + w
                    if (p.measureText(test) <= maxW) cur = test
                    else { if (cur.isNotEmpty()) lines.add(cur); cur = w }
                }
                if (cur.isNotEmpty()) lines.add(cur)
                return lines.ifEmpty { listOf("") }
            }

            var page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo
                .Builder(PW, PH, 1).create())
            var c = page.canvas
            var y = 0f

            /* ── الغلاف ── */
            c.drawRect(0f, 0f, PW.toFloat(), PH.toFloat(), android.graphics.Paint().apply { color = navy })
            c.drawRect(14f, 14f, PW - 14f, PH - 14f, android.graphics.Paint().apply {
                style = android.graphics.Paint.Style.STROKE; color = gold; strokeWidth = 2f })
            c.drawText(Store.settings.compName, PW / 2f, 300f, tTitle)
            c.drawText(m.name, PW / 2f, 340f, android.graphics.Paint().apply {
                color = gold; textSize = 18f; isFakeBoldText = true
                textAlign = android.graphics.Paint.Align.CENTER })
            c.drawText("الفريق الأيمن: " + Store.rightTeam, PW / 2f, 420f,
                android.graphics.Paint().apply { color = 0xFFE7C568.toInt(); textSize = 14f
                    textAlign = android.graphics.Paint.Align.CENTER })
            c.drawText("الفريق الأيسر: " + Store.leftTeam, PW / 2f, 450f,
                android.graphics.Paint().apply { color = 0xFFE7C568.toInt(); textSize = 14f
                    textAlign = android.graphics.Paint.Align.CENTER })
            c.drawText("عدد الأسئلة: " + list.size, PW / 2f, 490f,
                android.graphics.Paint().apply { color = 0xFFE7C568.toInt(); textSize = 12f
                    textAlign = android.graphics.Paint.Align.CENTER })
            doc.finishPage(page)

            /* ── صفحات الأسئلة ── */
            var pageNo = 1
            y = 60f
            page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo
                .Builder(PW, PH, ++pageNo).create())
            c = page.canvas

            fun newPage() {
                c.drawText("مسابقة عباقرة الكنيسة", PW / 2f, PH - 20f,
                    android.graphics.Paint().apply { color = gold; textSize = 9f
                        textAlign = android.graphics.Paint.Align.CENTER })
                doc.finishPage(page)
                page = doc.startPage(android.graphics.pdf.PdfDocument.PageInfo
                    .Builder(PW, PH, ++pageNo).create())
                c = page.canvas
                y = 60f
            }

            var curSec = ""
            list.forEachIndexed { i, m2 ->
                if (m2.section != curSec) {
                    curSec = m2.section
                    y += 18f
                    c.drawRect(30f, y, PW - 30f, y + 24f, android.graphics.Paint().apply { color = navy })
                    c.drawText("📌 " + curSec, PW - 40f, y + 17f, tTitle.apply { textSize = 13f })
                    y += 36f
                    if (y > PH - 120) newPage()
                }
                if (y > PH - 140) newPage()

                /* رأس السؤال */
                c.drawText("سؤال " + (i + 1), PW - 40f, y, tSub)
                c.drawText("[" + m2.subject + "]", 40f, y, tSub)
                y += 8f
                /* السؤال */
                val qlines = wrap(tQ, m2.q, PW - 90f)
                qlines.forEach { l -> y += 18f; c.drawText(l, PW - 40f, y, tQ) }
                /* الاختيارات */
                if (m2.type == "mc") {
                    m2.opts.forEachIndexed { j, o ->
                        if (o.isBlank()) return@forEachIndexed
                        y += 16f
                        c.drawText(LET[j] + ") " + o, PW - 52f, y, tOpt)
                    }
                }
                /* الإجابة */
                val ans = if (m2.type == "mc") {
                    val li = LET.getOrNull(m2.c) ?: ""
                    li + ") " + (m2.opts.getOrNull(m2.c) ?: "")
                } else m2.answer
                y += 6f
                c.drawRect(30f, y - 12f, PW - 30f, y + 12f,
                    android.graphics.Paint().apply { color = cream })
                y += 4f
                c.drawText("✓ الإجابة: " + ans, PW - 40f, y, tQ.apply { color = 0xFF1D5C3C.toInt() })
                tQ.color = ink
                y += 24f
            }
            c.drawText("مسابقة عباقرة الكنيسة", PW / 2f, PH - 20f,
                android.graphics.Paint().apply { color = gold; textSize = 9f
                    textAlign = android.graphics.Paint.Align.CENTER })
            doc.finishPage(page)

            val dir = java.io.File(cacheDir, "exports"); dir.mkdirs()
            val safeName = m.name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val f = java.io.File(dir, safeName + ".pdf")
            doc.writeTo(java.io.FileOutputStream(f))
            doc.close()
            if (!f.exists() || f.length() == 0L) { toast("الملف اتصفر — جرّب تاني"); return }
            val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.fp", f)
            val i2 = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"; putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(i2, "احفظ أو ابعت ملف PDF"))
        } catch (e: Exception) {
            toast("مشكلة في الـ PDF: " + (e.message ?: "غير معروف"))
        }
    }

    private inner class FrameView(ctx: Context) : View(ctx) {
        private val goldP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; color = C.GOLD }
        private val thinP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; color = 0x66C9A227.toInt() }
        private val deco = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; color = C.GOLD; strokeWidth = 3f }
        private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = C.GOLD }

        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val m = dp(12).toFloat()
            goldP.strokeWidth = dp(3).toFloat()
            c.drawRoundRect(m, m, w - m, h - m, dp(18).toFloat(), dp(18).toFloat(), goldP)
            val r = dp(30).toFloat()
            c.drawArc(m - r * 0.2f, m - r * 0.2f, m + r, m + r, 180f, 90f, false, deco)
            c.drawArc(w - m - r, m - r * 0.2f, w - m + r * 0.2f, m + r, 270f, 90f, false, deco)
            c.drawArc(m - r * 0.2f, h - m - r, m + r, h - m + r * 0.2f, 90f, 90f, false, deco)
            c.drawArc(w - m - r, h - m - r, w - m + r * 0.2f, h - m + r * 0.2f, 0f, 90f, false, deco)
            val i2 = m + dp(8).toFloat()
            thinP.strokeWidth = dp(1).toFloat()
            c.drawRoundRect(i2, i2, w - i2, h - i2, dp(12).toFloat(), dp(12).toFloat(), thinP)
            c.drawCircle(m, m, dp(3).toFloat(), dot)
            c.drawCircle(w - m, m, dp(3).toFloat(), dot)
            c.drawCircle(m, h - m, dp(3).toFloat(), dot)
            c.drawCircle(w - m, h - m, dp(3).toFloat(), dot)
        }
    }
}