package com.church.quiz.user

import android.app.Activity
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextView
import androidx.core.content.FileProvider
import com.church.quiz.admin.MatchActivity
import com.church.quiz.common.*

class StageContentActivity : Activity() {
    private lateinit var stage: StageDef
    private lateinit var match: MatchDef
    private var adminMode = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        stage = Store.stageById(intent.getStringExtra("stageId") ?: Session.stageId)
            ?: run { finish(); return }
        match = Store.matchById(Session.matchId) ?: run { finish(); return }
        /* الأدمن الحقيقي = اللي دخل بكود PIN (الجلسة نفسها عندها صلاحية)
           — الإكسترا لوحدها مش كفاية، الخادم العادي عمره ما يبقى أدمن */
        adminMode = intent.getBooleanExtra("admin", false) && Session.adminRole.isNotBlank()
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(C.BG)
            setPadding(dp(16), dp(14), dp(16), dp(20)) }

        val bar = backBar(match.name + " — " + stage.name) { finish() }
        bar.addView(Space(this), lp(w = 0, weight = 1f))
        bar.addView(chipBtn(if (adminMode) "أدمن" else "🙋 " + Session.name) { })
        root.addView(bar, lp(b = 6))

        val heroSub = PTextView(this).apply {
            text = "مادتك: " + Session.subject
            textSize = 13f; setTextColor(C.GOLD)
            setTypeface(appFont(), android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(0x14C9A227.toInt()); cornerRadius = dpf(99)
                setStroke(dp(1), 0x60C9A227.toInt())
            }
            setPadding(dp(18), dp(5), dp(18), dp(5))
        }
        root.addView(heroSub, lp(w = W, t = 8, b = 16))

        val scroll = ScrollView(this)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(box)
        root.addView(scroll, lp(h = 0, weight = 1f))
        setContentView(root)

        if (adminMode) renderAdmin(box) else renderServant(box)
    }

    /* ---------- الخادم: الفقرات الست ---------- */
    private fun renderServant(box: LinearLayout) {
        box.addView(tv("اختار الفقرة اللي هتضيف فيها", 15.5f, true, C.NAVY)
            .apply { gravity = Gravity.CENTER }, lp(w = W, b = 14))

        Store.sections.forEachIndexed { i, sec ->
            box.addView(sectionRow(sec, i), lp(w = M, b = 12))
        }
        box.addView(tv("كل خادم بيضيف سؤال مادته بس — وبعد الإضافة بيتقفل",
            12f, false, C.GREY).apply { gravity = Gravity.CENTER }, lp(w = W, t = 10))

        /* 👁️ معاينة قراءة فقط — أسئلته هو بس، خافتة ومن غير أي أزرار */
        box.addView(View(this).apply {
            background = rounded(0x14000000.toInt(), 99) },
            lp(w = W, h = dp(1), t = 14, b = 18))
        renderPreview(box)
    }

    /* ---------- معاينة أسئلة الخادم — قراءة فقط ---------- */
    private fun renderPreview(box: LinearLayout) {
        val e = Store.entryFor(Session.name, Session.subject)
        val mine = e?.questions?.filter { it.matchId == match.id } ?: emptyList()

        box.addView(tv("أسئلتك في الماتش — عرض بس", 15.5f, true, C.NAVY),
            lp(w = W, b = 4))
        box.addView(tv("دي نسخة للقراءة بس — الإضافة والتعديل من الفقرات فوق",
            11.5f, false, C.GREY).apply { gravity = Gravity.CENTER }, lp(w = W, b = 12))

        if (mine.isEmpty()) {
            box.addView(tv("لسه مضفتش أسئلة في الماتش ده — اختار فقرة من فوق وابدأ",
                12.5f, false, C.GREY).apply { gravity = Gravity.CENTER },
                lp(w = W, b = 14))
            return
        }

        mine.forEachIndexed { i, q ->
            box.addView(questionCard(q, i), lp(w = M, b = 10))
        }
    }

    /* كارت سؤال خافت — عرض بس: مفيش كليك ولا أزرار خالص */
    private fun questionCard(q: Question, index: Int): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(C.PAPER, 14, 1, C.LINE)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            alpha = 0.92f   /* الخفوت — إحساس إن دي معاينة */
        }

        /* رأس الكارت: الفقرة + حالة المراجعة */
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(PTextView(this).apply { text = "👁️"; textSize = 12f }, lp(w = W, r = 6))
        head.addView(tv(Store.sections.firstOrNull { it.id == q.sectionId }?.name
            ?: q.section, 12f, true, C.NAVY), lp(w = 0, weight = 1f))
        head.addView(tv(statusLabel(q.status), 10.5f, true, statusColor(q.status)))
        card.addView(head)

        /* نص السؤال */
        card.addView(tv(q.q, 14f, true, C.INK), lp(w = W, t = 8))

        /* صورة لو فيه */
        if (q.image.isNotBlank()) {
            card.addView(tv("السؤال ده عليه صورة", 11.5f, false, C.GREY), lp(w = W, t = 4))
        }

        /* الاختيارات */
        if (q.type == "mc" && q.opts.isNotEmpty()) {
            q.opts.forEach { opt ->
                card.addView(tv("•  " + opt, 12.5f, false, C.GREY), lp(w = W, t = 3))
            }
        }

        /* الإجابة الصحيحة */
        card.addView(tv("الإجابة: " + q.answer, 12.5f, true, 0xFF1E7D3C.toInt()),
            lp(w = W, t = 6))

        /* دومين عجلة الحظ لو موجود */
        if (q.domain.isNotBlank()) {
            card.addView(tv("🎡 " + q.domain, 11.5f, false, C.GREY), lp(w = W, t = 4))
        }

        /* ملاحظة المراجع لو مرفوض */
        if (q.status == "rejected" && q.note.isNotBlank()) {
            card.addView(tv("ملاحظة المراجع: " + q.note,
                11.5f, false, 0xFFC0392B.toInt()), lp(w = W, t = 6))
        }

        card.entrance(60L * index, 30f)
        return card
    }

    private fun statusLabel(s: String) = when (s) {
        "approved" -> "مقبول"
        "rejected" -> "مرفوض"
        "reviewed" -> "اتراجع"
        else -> "جديد"
    }

    private fun statusColor(s: String) = when (s) {
        "approved" -> 0xFF1E7D3C.toInt()
        "rejected" -> 0xFFC0392B.toInt()
        "reviewed" -> 0xFFB07D0A.toInt()
        else -> C.GREY
    }

    private fun sectionRow(sec: SectionDef, index: Int): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

        val icon = PTextView(this).apply {
            text = sec.icon; textSize = 24f; gravity = Gravity.CENTER
            background = circle(0xFF142E52.toInt(), 2, 0xFF8E1526.toInt())
            elevation = dpf(6)
        }
        val holder = FrameLayout(this)
        holder.addView(icon, FrameLayout.LayoutParams(dp(60), dp(60), Gravity.CENTER))
        row.addView(holder, lp(w = dp(66), h = dp(66), l = 4, r = 8))

        row.addView(View(this).apply { background = triGold(dp(14), dp(24)) },
            lp(w = dp(14), h = dp(24)))

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0xFF29ABE2.toInt(), 0xFF1189C4.toInt())).apply {
                cornerRadii = floatArrayOf(
                    dp(16).toFloat(), dp(16).toFloat(), dp(16).toFloat(), dp(16).toFloat(),
                    0f, 0f, 0f, 0f)
            }
            elevation = dpf(5)
        }
        bar.addView(PTextView(this).apply {
            text = sec.name
            textSize = 17f; setTextColor(0xFFFFFFFF.toInt())
            setTypeface(appFont(), android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        bar.addView(PTextView(this).apply {
            text = sec.desc
            textSize = 10.5f; setTextColor(0xE6FFFFFF.toInt())
            gravity = Gravity.CENTER
        }, lp(t = 1))

        val e = Store.entryFor(Session.name, Session.subject)
        val mine = e?.questions?.count { it.matchId == match.id && it.sectionId == sec.id } ?: 0
        val expected = sec.perSubject
        if (expected > 0 && mine >= expected) {
            bar.addView(PTextView(this).apply {
                text = "مقفول تم بواسطة " + Session.name
                textSize = 10.5f; setTextColor(0xFFD8F5E0.toInt())
                setTypeface(appFont(), android.graphics.Typeface.BOLD)
                gravity = Gravity.CENTER
            }, lp(t = 3))
        } else if (expected > 0) {
            bar.addView(PTextView(this).apply {
                text = "سؤالك: مفتوح (" + mine + "/" + expected + ")"
                textSize = 10.5f; setTextColor(0xFFFFF3C4.toInt())
                gravity = Gravity.CENTER
            }, lp(t = 3))
        }

        bar.setOnClickListener {
            Session.sectionId = sec.id
            startActivity(Intent(this, SectionEditActivity::class.java))
        }
        bar.pressScale()
        row.addView(bar, lp(w = 0, weight = 1f, h = dp(74)))
        row.entrance(120L * index, 50f)
        return row
    }

    /* ---------- الأدمن: العرض + البوربوينت + جاهزية الفقرات ---------- */
    private fun renderAdmin(box: LinearLayout) {
        val total = Store.matchItems(match.id).size

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = vgrad(C.NAVY, C.NAVYD, bbr = 24, bbl = 24)
            elevation = dpf(8); setPadding(dp(18), dp(20), dp(18), dp(20)) }
        hero.addView(tv("📦", 30f).apply { gravity = Gravity.CENTER }, lp(w = W))
        hero.addView(tv("ماتش: " + match.name, 19f, true, C.GOLDL)
            .apply { gravity = Gravity.CENTER }, lp(w = W, t = 8))
        hero.addView(tv(if (total > 0) "" + total + " سؤال جاهز — الفقرات بالترتيب"
        else "الماتش لسه فاضي — استورد أسئلة الخدام",
            12.5f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = W, t = 4))
        if (total > 0) {
            hero.addView(btn("عرض مباشر على الشاشة", bg = C.GOLD, fg = C.NAVYD, r = 14) {
                startActivity(Intent(this, MatchActivity::class.java).putExtra("matchId", match.id))
            }, lp(t = 14, l = 20, r = 20))
            hero.addView(btn("سحب البوربوينت جاهز (.pptx)", bg = C.PAPER, fg = C.NAVY, r = 14) {
                exportPptx() }, lp(t = 8, l = 20, r = 20))
        }
        box.addView(hero, lp(b = 16))
        hero.entrance()

        box.addView(tv("جاهزية الفقرات", 15.5f, true, C.NAVY), lp(b = 10))
        Store.sections.forEach { sec ->
            val per = Store.sectionReadiness(match.id, sec.id)
            val n = per.values.sum()
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = rounded(C.PAPER, 14); elevation = dpf(3)
                setPadding(dp(14), dp(10), dp(14), dp(10)) }
            r.addView(PTextView(this).apply {
                text = sec.icon; textSize = 17f }, lp(w = W, r = 8))
            r.addView(tv(sec.name, 14.5f, true, C.INK), lp(w = 0, weight = 1f))
            r.addView(tv("" + n + " / " + sec.totalTarget, 13f, true,
                if (n >= sec.totalTarget && sec.totalTarget > 0) C.NAVY else C.GREY))
            box.addView(r, lp(b = 8))
        }
    }

    private fun exportPptx() {
        val items = Store.matchItems(match.id)
        if (items.isEmpty()) { toast("الماتش ده لسه مفيهوش أسئلة"); return }
        val teams = Store.settings.subjects.mapNotNull { s ->
            val names = Store.entries.filter { it.subject == s && it.team.isNotEmpty() &&
                    it.questions.any { q -> q.matchId == match.id } }
                .joinToString(" • ") { it.team.joinToString("، ") }
            if (names.isEmpty()) null else s to names
        }.toMap()
        try {
            val f = Pptx.export(this, Store.settings.compName, match.name, items, teams)
            val uri = FileProvider.getUriForFile(this, "$packageName.fp", f)
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(i, "ابعت أو احفظ البوربوينت"))
        } catch (_: Exception) { toast("حصلت مشكلة في التصدير") }
    }
}