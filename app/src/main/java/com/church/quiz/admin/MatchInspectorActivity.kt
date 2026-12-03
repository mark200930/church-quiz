package com.church.quiz.admin

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.widget.ImageView
import java.io.File
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.church.quiz.common.*

class MatchInspectorActivity : FxActivity() {
    private lateinit var match: MatchDef
    private lateinit var box: LinearLayout
    private var filter = "all"
    private var secFilter = ""

    private val OK = 0xFF2E8B57.toInt()
    private val OK_BG = 0xFFE8F1E4.toInt()
    private val DANGER = 0xFFB03A2E.toInt()
    private val DANGER_BG = 0xFFF7E9E7.toInt()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        /* 🚧 مركز الماتش للأدمن بس — الخادم له شاشة واحدة فيها كل حاجة */
        if (!Store.isAdminSession()) {
            toast("مركز الماتش للأدمن — مساحتك فيها كل حاجة")
            finish(); return
        }
        match = Store.matchById(intent.getStringExtra("matchId") ?: Session.matchId)
            ?: run { finish(); return }
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = vgrad(0xFF0F2040.toInt(), 0xFF1B3564.toInt())
            setPadding(dp(14), dp(14), dp(14), dp(20)) }

        /* ===== الهيدر الملكي ===== */
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val back = PTextView(this).apply {
            text = "→"; textSize = 19f; setTextColor(C.GOLDL); gravity = Gravity.CENTER
            background = rounded(0x22FFFFFF.toInt(), 99, 1, 0x60C9A227.toInt())
            setTypeface(appFont(), Typeface.BOLD) }
        back.setOnClickListener { finish() }; back.pressScale()
        head.addView(back, lp(w = dp(44), h = dp(44)))

        val tcol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        tcol.addView(tv("مركز الماتش", 17f, true, Color.WHITE).apply { gravity = Gravity.CENTER }, lp(w = W))
        tcol.addView(tv(Store.stageById(match.stageId)?.name ?: "", 11f, false, C.GOLDL)
            .apply { gravity = Gravity.CENTER }, lp(w = W, t = 2))
        head.addView(tcol, lp(w = 0, weight = 1f))

        if (Store.can("export")) {
            val live = PTextView(this).apply {
                text = "عرض"; textSize = 13f; setTextColor(C.NAVYD)
                setTypeface(appFont(), Typeface.BOLD); gravity = Gravity.CENTER
                background = rounded(C.GOLD, 99)
                minHeight = dp(40); setPadding(dp(16), 0, dp(16), 0) }
            live.setOnClickListener {
                startActivity(Intent(this, MatchSetupActivity::class.java).putExtra("matchId", match.id)) }
            live.pressScale(); live.pulse()
            head.addView(live, lp(w = dp(84), h = dp(40)))
        }
        root.addView(head, lp(b = 12))
        head.entrance(0L, -20f)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER }
        box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(box)
        root.addView(scroll, lp(h = 0, weight = 1f))
        setContentView(root)

        render()
    }

    /* ================================================================ */
    private fun render() {
        box.removeAllViews()

        val (bible, per) = Store.readiness(match.id)
        val total = bible + per.values.sum()
        val subjects = Store.settings.subjects
        val exp = Store.expectedPerMatch()
        val pct = if (exp > 0) total * 100 / exp else 0
        val ready = exp > 0 && subjects.all { s -> cellCount(match.id, s) >= Store.subjectNeed(s) }
        val st = Store.matchStatus(match.id)

        /* ═══════ الهيرو الزجاجي المزخرف ═══════ */
        val hero = FrameLayout(this)
        val heroBody = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0x24FFFFFF.toInt(), 24, 1, 0x80C9A227.toInt())
            elevation = dpf(12); setPadding(dp(20), dp(20), dp(20), dp(20)) }

        if (ready) {
            val done = PTextView(this).apply {
                text = "الماتش مكتمل ومجهز للعرض"
                textSize = 12.5f; setTextColor(0xFF14213D.toInt())
                setTypeface(appFont(), Typeface.BOLD); gravity = Gravity.CENTER
                background = rounded(C.GOLD, 99); setPadding(dp(14), dp(6), dp(14), dp(6)) }
            heroBody.addView(done, lp(w = W, b = 12))
        }

        heroBody.addView(tv(match.name, 21f, true, C.GOLDL))

        heroBody.addView(tv("" + total + " من " + exp + " سؤال جاهز للعرض",
            12.5f, false, C.CREAM), lp(t = 3, b = 12))

        /* النسبة الضخمة + شريط التقدم */
        val pctRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        pctRow.addView(tv("" + pct.coerceIn(0, 100) + "%", 44f, true, Color.WHITE).apply {
            setTypeface(appFont(), Typeface.BOLD) }, lp(w = W, r = 14))
        val barCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val pp = pct.coerceIn(0, 100)
        val track = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; background = rounded(0x30FFFFFF.toInt(), 99) }
        track.addView(View(this).apply { background = rounded(if (ready) OK else C.GOLD, 99) },
            LinearLayout.LayoutParams(0, dp(10), pp.toFloat()))
        track.addView(View(this), LinearLayout.LayoutParams(0, dp(10), (100 - pp).toFloat()))
        barCol.addView(track, lp(w = M, h = dp(10)))
        barCol.addView(tv(if (pct >= 100) "اكتمل التجميع ✓" else "باقي " + (exp - total).coerceAtLeast(0) + " سؤال",
            10.5f, false, 0xAAFFFFFF.toInt()), lp(t = 4))
        pctRow.addView(barCol, lp(w = 0, weight = 1f))
        heroBody.addView(pctRow, lp(b = 14))

        /* بلاطات الحالات */
        val tiles = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun tile(num: String, label: String, accent: Int, first: Boolean = false) {
            val t = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(0x1FFFFFFF.toInt(), 16, 1, 0x30FFFFFF.toInt())
                setPadding(dp(6), dp(10), dp(6), dp(10)) }
            t.addView(tv(num, 20f, true, accent).apply { gravity = Gravity.CENTER }, lp(w = M))
            t.addView(tv(label, 10f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))
            tiles.addView(t, lp(w = 0, weight = 1f, l = if (first) 0 else 6))
        }
        tile(st["new"].toString(), "جديد", C.GOLDL, first = true)
        tile(st["reviewed"].toString(), "مراجع", Color.WHITE)
        tile(st["approved"].toString(), "معتمد", 0xFFB8E6C5.toInt())
        tile(st["rejected"].toString(), "مرفوض", 0xFFF3B6B0.toInt())
        heroBody.addView(tiles)

        /* معاينة البوربوينت — بكل الأسئلة غير المرفوضة */
        if (Store.can("export") || Store.can("review")) {
            heroBody.addView(chipBtn("معاينة البوربوينت (فتح الملف على الجهاز)",
                bg = 0x33C9A227, fg = C.GOLDL) { openPreview() }, lp(w = M, t = 12))
        }

        /* زرار التحميل: PDF / PowerPoint / Excel */
        if (Store.can("export")) {
            heroBody.addView(chipBtn("تحميل", bg = C.GOLD, fg = C.NAVYD) { downloadSheet() },
                lp(w = M, t = 8))
        }

        val deco1 = View(this).apply { background = rounded(0x14FFFFFF.toInt(), 99) }
        hero.addView(deco1, FrameLayout.LayoutParams(dp(130), dp(130), Gravity.START).apply {
            setMargins(-dp(40), -dp(50), 0, 0) })
        val deco2 = View(this).apply { background = rounded(0x00FFFFFF.toInt(), 99, 2, 0x40C9A227.toInt()) }
        hero.addView(deco2, FrameLayout.LayoutParams(dp(90), dp(90), Gravity.END).apply {
            setMargins(0, 0, -dp(25), -dp(35)) })
        hero.addView(heroBody, FrameLayout.LayoutParams(M, W))
        box.addView(hero, lp(b = 14))
        hero.entrance(0L, 30f)

        /* ═══════ مصفوفة جاهزية المواد ═══════ */
        if (subjects.isNotEmpty() && exp > 0) {
            val sc = whiteCard()
            sc.addView(miniHeader("📊", "جاهزية المواد", "المطلوب من كل مادة حسب الفقرات — الإجمالي " + exp + " سؤال"), lp(b = 10))
            subjects.filter { Store.subjectNeed(it) > 0 }.forEach { s ->
                val have = cellCount(match.id, s)
                val need = Store.subjectNeed(s)
                val p = if (need > 0) (have * 100 / need).coerceIn(0, 100) else 0
                val r = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(6), 0, dp(6)) }
                r.addView(tv(s, 12.5f, true, C.INK).apply { maxLines = 1 }, lp(w = dp(96)))
                val tr = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; background = rounded(0xFFEDF0F6.toInt(), 99) }
                tr.addView(View(this).apply { background = rounded(if (p >= 100) OK else C.GOLD, 99) },
                    LinearLayout.LayoutParams(0, dp(7), p.toFloat()))
                tr.addView(View(this), LinearLayout.LayoutParams(0, dp(7), (100 - p).toFloat()))
                r.addView(tr, lp(w = 0, weight = 1f, l = 8, r = 8))
                r.addView(tv(if (p >= 100) "✓" else "" + have + "/" + need, 11.5f, true,
                    if (p >= 100) OK else C.GREY).apply { gravity = Gravity.CENTER }, lp(w = dp(40)))
                sc.addView(r)
            }
            box.addView(sc, lp(b = 12))
            sc.entrance(80L, 26f)
        }

        /* ═══════ أزرار المراجعة السريعة ═══════ */
        if (Store.can("review") && st["new"]!! > 0) {
            val act = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            act.addView(chipBtn("اعتماد " + st["new"] + " جديد", bg = OK, fg = Color.WHITE) { bulkApprove() },
                lp(w = 0, weight = 1f, r = 4))
            act.addView(chipBtn("كشف التكرار", bg = C.GOLD, fg = C.NAVYD) { findDuplicates() },
                lp(w = 0, weight = 1f, l = 4))
            box.addView(act, lp(b = 12))
        }

        /* ═══════ الفلاتر — Segmented Control ═══════ */
        val counts = mapOf(
            "all" to st.values.sum(), "new" to st["new"]!!,
            "approved" to st["approved"]!!, "rejected" to st["rejected"]!!)
        val seg = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(0x22FFFFFF.toInt(), 16)
            setPadding(dp(4), dp(4), dp(4), dp(4)) }
        fun segB(key: String, label: String, last: Boolean = false) {
            val on = filter == key
            val b = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(if (on) C.GOLD else Color.TRANSPARENT, 13)
                setPadding(dp(4), dp(8), dp(4), dp(8)) }
            b.addView(tv(label, 12.5f, true, if (on) C.NAVYD else C.CREAM)
                .apply { gravity = Gravity.CENTER }, lp(w = M))
            b.addView(tv(counts[key].toString(), 11f, true, if (on) C.NAVY else C.GOLDL)
                .apply { gravity = Gravity.CENTER }, lp(w = M, t = 1))
            b.setOnClickListener { filter = key; render() }
            seg.addView(b, lp(w = 0, weight = 1f, r = if (last) 0 else 4))
        }
        segB("all", "الكل"); segB("new", "الجديد"); segB("approved", "المعتمد"); segB("rejected", "المرفوض", last = true)
        box.addView(seg, lp(b = 14))

        /* ═══════ الخدام المشاركين ═══════ */
        val participants = Store.entries.filter { e -> e.questions.any { it.matchId == match.id } }
        if (participants.isNotEmpty()) {
            val pc = whiteCard()
            pc.addView(miniHeader("👥", "الخدام المشاركين", "" + participants.size + " خادم بعتوا أسئلة للماتش ده"), lp(b = 8))
            participants.forEachIndexed { i, e ->
                val mine = e.questions.count { it.matchId == match.id }
                val r = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(7), 0, dp(7)) }
                r.addView(avatar(e.name.trim().take(1),
                    if (i % 2 == 0) 0xFF1B3564.toInt() else 0xFF2A4B85.toInt(), 36), lp(w = W, r = 10))
                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                col.addView(tv(e.name, 13.5f, true, C.INK))
                col.addView(tv(e.subject + " • " + mine + " سؤال", 10.5f, false, C.GREY), lp(t = 1))
                r.addView(col, lp(w = 0, weight = 1f))
                r.addView(pill("+" + mine, 0xFFEDE9D8.toInt(), 0xFF8A6D1A.toInt(), 11f))
                pc.addView(r)
            }
            box.addView(pc, lp(b = 12))
            pc.entrance(120L, 26f)
        }

        /* ═══════ فلتر الفقرات ═══════ */
        val secScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER }
        val secRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun secChip(key: String, label: String) {
            val on = secFilter == key
            secRow.addView(chipBtn(label, bg = if (on) C.GOLD else 0x22FFFFFF,
                fg = if (on) C.NAVYD else C.CREAM) { secFilter = key; render() }, lp(w = W, r = 6))
        }
        secChip("", "كل الفقرات")
        Store.sections.forEach { sec ->
            val subs = Store.sectionSubjects(sec)
            val have = subs.sumOf { s -> qsIn(sec, s).size }
            val need = subs.sumOf { s -> Store.sectionNeed(sec, s) }
            /* 🔒 الفقرة اللي أسئلتها مش كاملة بتظهر مقفولة */
            val lk = need > 0 && have < need
            secChip(sec.id, (if (lk) "🔒 " else "") + sec.icon + " " + sec.name + "  " + have + "/" + need)
        }
        secScroll.addView(secRow)
        box.addView(secScroll, lp(b = 14))

        /* ═══════ الأسئلة — فقرة فقرة، ومادة مادة، وتحتها كروت ═══════ */
        var any = false
        Store.sections.filter { secFilter.isEmpty() || it.id == secFilter }.forEach { sec ->
            val subs = Store.sectionSubjects(sec)
            val extra = Store.entries.filter { e ->
                e.subject !in subs && e.questions.any { it.matchId == match.id && it.sectionId == sec.id }
            }.map { it.subject }.distinct()
            val all = subs + extra
            val have = all.sumOf { s -> qsIn(sec, s).size }
            val need = subs.sumOf { s -> Store.sectionNeed(sec, s) }
            val lk = need > 0 && have < need
            box.addView(ornHeader(sec.icon, sec.name,
                "" + have + " من " + need + " سؤال" + if (lk) "  — لسه مقفولة" else ""), lp(t = 4, b = 10))
            if (lk) {
                val lb = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        setColor(0x2EB03A2E.toInt()); cornerRadius = dpf(14)
                        setStroke(dp(1), 0x99B03A2E.toInt()) }
                    setPadding(dp(12), dp(9), dp(12), dp(9)) }
                lb.addView(tv("الفقرة دي مقفولة على العرض لحد ما كل حصص المواد تتكتب — باقي " +
                        (need - have).coerceAtLeast(0) + " سؤال", 12f, true, 0xFFFFD9D4.toInt()))
                box.addView(lb, lp(b = 10))
            }
            all.forEach { s ->
                val list = qsIn(sec, s)
                val sNeed = Store.sectionNeed(sec, s)
                if (sNeed > 0 || list.isNotEmpty()) box.addView(subjectStrip(s, list.size, sNeed), lp(b = 8))
                list.filter { filter == "all" || it.second.status == filter }.forEach { (e, q) ->
                    any = true
                    box.addView(questionCard(e, q), lp(b = 10))
                }
                if (filter == "all" && list.size < sNeed) {
                    any = true
                    box.addView(missingCard(sec, s, sNeed - list.size), lp(b = 10))
                }
            }
        }
        if (!any) {
            val ec = whiteCard(); ec.gravity = Gravity.CENTER
            val circ = PTextView(this).apply {
                text = if (filter == "all") "📭" else "🔍"
                textSize = 30f; gravity = Gravity.CENTER
                background = rounded(0xFFEDF0F6.toInt(), 99)
                minHeight = dp(76); minWidth = dp(76) }
            ec.addView(circ, lp(w = dp(76), h = dp(76)))
            ec.addView(tv(if (filter == "all") "مفيش أسئلة في الماتش ده لسه"
            else "مفيش أسئلة بالفلتر المختار", 15f, true, C.NAVY)
                .apply { gravity = Gravity.CENTER }, lp(w = M, t = 12))
            ec.addView(tv(if (filter == "all")
                "الأسئلة هتظهر هنا أول ما الخدام يبعتوها\nوتقدر تعتمدها أو ترفضها من هنا"
            else "جرّب فلتر تاني", 12f, false, C.GREY)
                .apply { gravity = Gravity.CENTER }, lp(w = M, t = 4))
            if (filter != "all") ec.addView(chipBtn("شوف الكل", bg = C.SELBG, fg = C.NAVY) {
                filter = "all"; render() }, lp(t = 12))
            box.addView(ec, lp(t = 6))
            ec.pop()
        }
    }

    /* أسئلة الماتش في فقرة ومادة معيّنة */
    private fun qsIn(sec: SectionDef, subject: String): List<Pair<Entry, Question>> {
        val out = ArrayList<Pair<Entry, Question>>()
        Store.entries.filter { it.subject == subject }.forEach { e ->
            e.questions.filter { it.matchId == match.id && it.sectionId == sec.id }
                .forEach { out.add(e to it) }
        }
        return out
    }

    private fun subjectStrip(subject: String, have: Int, need: Int): View {
        val done = need > 0 && have >= need
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), 0) }
        r.addView(tv("📚 " + subject, 13f, true, C.GOLDL), lp(w = 0, weight = 1f))
        r.addView(pill(if (need > 0) "" + have + " / " + need else "" + have,
            if (done) OK else 0x33FFFFFF, if (done) Color.WHITE else C.CREAM, 10.5f))
        return r
    }

    /* خانة ناقصة: الخادم لسه ما كتبهاش */
    private fun missingCard(sec: SectionDef, subject: String, count: Int): View {
        val owners = Store.servantsOf(subject)
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(0x14FFFFFF); cornerRadius = dpf(16)
                setStroke(dp(1), 0x99C9A227.toInt(), dpf(6), dpf(4)) }
            setPadding(dp(14), dp(12), dp(14), dp(12)) }
        c.addView(tv("⏳", 20f), lp(w = W, r = 10))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv("ناقص " + count + " سؤال — " + subject, 13.5f, true, Color.WHITE))
        col.addView(tv(if (owners.isEmpty()) "مفيش خادم محدد للمادة دي" else "عند: " + owners.joinToString("، "),
            11f, false, C.GOLDL), lp(t = 2))
        c.addView(col, lp(w = 0, weight = 1f))
        if (owners.isNotEmpty()) c.addView(chipBtn("ذكّر", bg = C.GOLD, fg = C.NAVYD) {
            val msg = "يا " + owners.joinToString(" و ") + "\nناقص " + count + " سؤال في مادة " + subject +
                    " — فقرة " + sec.name + " — " + match.name + "\nربنا يباركك"
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"; putExtra(Intent.EXTRA_TEXT, msg) }, "ابعت التذكير"))
        })
        return c
    }

    private fun decodeSmall(f: File, maxDim: Int): android.graphics.Bitmap? {
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, b)
        var s = 1
        while (maxOf(b.outWidth, b.outHeight) / s > maxDim) s *= 2
        return BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = s })
    }

    /* ================= مكوّنات التصميم ================= */
    private fun whiteCard(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(0xF7FFFFFF.toInt(), 22, 1, 0x60C9A227.toInt())
        elevation = dpf(8); setPadding(dp(16), dp(16), dp(16), dp(16)) }

    private fun pill(text: String, bg: Int, fg: Int, size: Float = 11f): TextView =
        tv(text, size, true, fg).apply {
            background = rounded(bg, 99); setPadding(dp(10), dp(3), dp(10), dp(3)) }

    private fun avatar(letter: String, bg: Int, size: Int = 46): TextView = PTextView(this).apply {
        text = letter; textSize = 15f; setTextColor(Color.WHITE)
        setTypeface(appFont(), Typeface.BOLD); gravity = Gravity.CENTER
        background = circle(bg, 2, 0x60C9A227.toInt())
        minHeight = dp(size); minWidth = dp(size); elevation = dpf(3) }

    private fun miniHeader(icon: String, title: String, sub: String?): View {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        r.addView(PTextView(this).apply {
            text = icon; textSize = 16f; gravity = Gravity.CENTER
            background = circle(0x22C9A227, 1, 0x60C9A227.toInt())
        }, lp(w = dp(40), h = dp(40), r = 10))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(title, 16f, true, C.NAVY))
        if (sub != null) col.addView(tv(sub, 11f, false, C.GREY), lp(t = 1))
        r.addView(col, lp(w = 0, weight = 1f))
        return r
    }

    /* عنوان فقرة مزخرف بمعينين دهبيين */
    private fun ornHeader(icon: String, title: String, sub: String?): View {
        val v = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(View(this).apply { background = rounded(0x50C9A227.toInt(), 99) }, lp(w = dp(30), h = dp(1)))
        row.addView(tv("✦", 9f, true, C.GOLD).apply { setPadding(dp(7), 0, dp(7), 0) })
        row.addView(tv(icon + " " + title, 16.5f, true, C.GOLDL))
        row.addView(tv("✦", 9f, true, C.GOLD).apply { setPadding(dp(7), 0, dp(7), 0) })
        row.addView(View(this).apply { background = rounded(0x50C9A227.toInt(), 99) }, lp(w = dp(30), h = dp(1)))
        v.addView(row)
        if (sub != null) v.addView(tv(sub, 10.5f, false, 0xAAFFFFFF.toInt())
            .apply { gravity = Gravity.CENTER }, lp(t = 2))
        return v
    }

    private fun cellCount(mid: String, subject: String): Int =
        Store.entries.filter { it.subject == subject }
            .sumOf { e -> e.questions.count { it.matchId == mid } }

    /* ================= الشيت السفلي ================= */
    private class MaxHeightScroll(c: android.content.Context, private val maxH: Int) : ScrollView(c) {
        override fun onMeasure(w: Int, h: Int) {
            super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST))
        }
    }

    private fun openSheet(icon: String, title: String, sub: String?,
                          build: (LinearLayout, LinearLayout, Dialog) -> Unit): Dialog {
        val dlg = Dialog(this)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedCorners(Color.WHITE, 28, 28, 0, 0)
            setPadding(0, dp(8), 0, 0) }
        outer.addView(View(this).apply { background = rounded(C.LINE, 99) },
            lp(w = dp(44), h = dp(5), b = 10).apply { gravity = Gravity.CENTER_HORIZONTAL })
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(4), dp(20), dp(10)) }
        head.addView(tv(icon, 20f).apply {
            gravity = Gravity.CENTER; background = circle(0x22C9A227, 1, 0x80C9A227.toInt())
        }, lp(w = dp(46), h = dp(46), r = 12))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(title, 17f, true, C.NAVY).apply { maxLines = 2 })
        if (sub != null) col.addView(tv(sub, 12f, false, C.GREY), lp(t = 2))
        head.addView(col, lp(w = 0, weight = 1f))
        outer.addView(head, lp())
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(4), dp(18), dp(10)) }
        val sc = MaxHeightScroll(this, (resources.displayMetrics.heightPixels * 0.72f).toInt()).apply {
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER }
        sc.addView(content, FrameLayout.LayoutParams(M, W))
        outer.addView(sc, lp())
        val foot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(4), dp(18), dp(14)) }
        outer.addView(foot, lp())
        build(content, foot, dlg)
        dlg.setContentView(outer)
        dlg.window?.let { w ->
            w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            w.setGravity(Gravity.BOTTOM); w.setDimAmount(0.55f)
            w.setWindowAnimations(android.R.style.Animation_InputMethod)
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            w.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL }
        ViewCompat.setOnApplyWindowInsetsListener(outer) { v, wi ->
            val bottom = wi.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            v.setPadding(0, dp(8), 0, bottom); wi }
        dlg.show()
        return dlg
    }

    private fun confirm(msg: String, onYes: () -> Unit) {
        val danger = msg.contains("تمسح") || msg.contains("هترفض")
        openSheet(if (danger) "⚠️" else "❓", "تأكيد", null) { content, foot, dlg ->
            content.addView(tv(msg, 14.5f, false, C.INK).apply { setLineSpacing(0f, 1.25f) }, lp(b = 4))
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(chipBtn("أيوه", bg = if (danger) DANGER else C.GOLD,
                fg = if (danger) Color.WHITE else C.NAVYD) { dlg.dismiss(); onYes() },
                lp(w = 0, weight = 1f, r = 6))
            row.addView(chipBtn("لا", bg = C.SELBG, fg = C.NAVY) { dlg.dismiss() },
                lp(w = 0, weight = 1f, l = 6))
            foot.addView(row, lp())
        }
    }

    /* ================= كارت السؤال — التصميم الجديد ================= */
    private fun questionCard(e: Entry, q: Question): View {
        val canReview = Store.can("review")
        val canEdit = Store.can("questions")

        val card = whiteCard().apply { setPadding(dp(16), dp(14), dp(16), dp(14)) }

        /* الرأس: أفاتار + الاسم + بادج الحالة */
        val by = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val avColor = when (q.status) {
            "approved" -> OK; "rejected" -> DANGER; "reviewed" -> 0xFF4A6FA5.toInt(); else -> C.NAVY }
        by.addView(avatar(e.name.trim().take(1), avColor, 32), lp(w = W, r = 9))
        by.addView(tv("أ/" + e.name, 12.5f, true, C.INK), lp(w = 0, weight = 1f))
        when (q.status) {
            "new" -> by.addView(pill("جديد", 0x14C9A227.toInt(), 0xFF8A6D1A.toInt(), 10.5f))
            "reviewed" -> by.addView(pill("مراجع", 0xFFE9EFF7.toInt(), 0xFF4A6FA5.toInt(), 10.5f))
            "approved" -> by.addView(pill("معتمد", OK_BG, 0xFF1D5C3C.toInt(), 10.5f))
            "rejected" -> by.addView(pill("مرفوض", DANGER_BG, DANGER, 10.5f))
        }
        card.addView(by, lp(b = 4))
        card.addView(tv(e.subject, 10.5f, false, C.GREY), lp(l = 41))

        if (q.status == "rejected" && q.note.isNotBlank())
            card.addView(tv("📝 " + q.note, 11.5f, true, DANGER)
                .apply { background = rounded(DANGER_BG, 10); setPadding(dp(10), dp(6), dp(10), dp(6)) },
                lp(t = 8))

        /* نص السؤال */
        card.addView(tv(q.q, 15.5f, true, C.INK).apply { setLineSpacing(0f, 1.15f) }, lp(t = 10, b = 8))

        /* صورة السؤال (فقرة ما هذا؟) */
        if (q.image.isNotBlank()) {
            val imf = File(filesDir, "qimg/" + q.image)
            val bmp = if (imf.exists()) try { decodeSmall(imf, 900) } catch (_: Exception) { null } else null
            if (bmp != null) {
                card.addView(ImageView(this).apply {
                    setImageBitmap(bmp); adjustViewBounds = true
                    scaleType = ImageView.ScaleType.FIT_CENTER; maxHeight = dp(210)
                    background = rounded(0xFFF4F6FA.toInt(), 12); setPadding(dp(6), dp(6), dp(6), dp(6))
                }, lp(w = M, b = 8))
            }
        }

        /* الاختيارات — صفوف دائرية */
        if (q.type == "mc") {
            q.opts.forEachIndexed { j, o ->
                val correct = j == q.c
                val r = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = rounded(if (correct) OK_BG else 0xFFF4F6FA.toInt(), 12)
                    setPadding(dp(9), dp(8), dp(9), dp(8)) }
                r.addView(PTextView(this).apply {
                    text = LET[j]; textSize = 11f
                    setTextColor(if (correct) Color.WHITE else C.GREY)
                    setTypeface(appFont(), Typeface.BOLD); gravity = Gravity.CENTER
                    background = circle(if (correct) OK else 0xFFE4E9F2.toInt())
                    minHeight = dp(24); minWidth = dp(24) }, lp(w = W, r = 10))
                r.addView(tv(o, 13.5f, correct, if (correct) 0xFF1D5C3C.toInt() else C.INK),
                    lp(w = 0, weight = 1f))
                if (correct) r.addView(tv("✓", 14f, true, OK))
                card.addView(r, lp(t = 4))
            }
        } else {
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = rounded(OK_BG, 12); setPadding(dp(10), dp(9), dp(10), dp(9)) }
            r.addView(tv("✍", 13f), lp(w = W, r = 8))
            r.addView(tv(q.answer, 13.5f, true, 0xFF1D5C3C.toInt()), lp(w = 0, weight = 1f))
            card.addView(r, lp(t = 4))
        }

        /* الأزرار — تحت فاصل رفيع */
        if (canReview || canEdit) {
            card.addView(View(this).apply { background = rounded(0xFFEDF0F6.toInt(), 99) },
                lp(w = M, h = dp(1), t = 12, b = 10))
            val acts = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            fun ab(kind: String, label: String, bg: Int, fg: Int, act: () -> Unit) {
                val bt = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                    background = rounded(bg, 14); setPadding(dp(6), dp(11), dp(6), dp(11)) }
                bt.addView(ico(kind, fg, 2.4f), lp(w = dp(17), h = dp(17), l = 5))
                bt.addView(tv(label, 12.5f, true, fg), lp(w = W))
                bt.setOnClickListener { act() }; bt.pressScale()
                acts.addView(bt, lp(w = 0, weight = 1f, l = 3, r = 3))
            }
            fun ib(kind: String, bg: Int, fg: Int, act: () -> Unit) {
                val bt = FrameLayout(this).apply { background = rounded(bg, 14) }
                bt.addView(ico(kind, fg, 2.2f), FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER))
                bt.setOnClickListener { act() }; bt.pressScale()
                acts.addView(bt, lp(w = dp(44), h = dp(42), l = 3, r = 3))
            }
            if (canReview) {
                ab("check", "اعتماد", if (q.status == "approved") OK_BG else OK,
                    if (q.status == "approved") 0xFF1D5C3C.toInt() else Color.WHITE) {
                    q.status = "approved"; q.note = ""; q.reviewedBy = Session.adminRole
                    Store.save(); render(); toast("اعتمدت السؤال")
                }
                ab("eye", "مراجع", C.SELBG, C.NAVY) {
                    q.status = "reviewed"; q.reviewedBy = Session.adminRole
                    Store.save(); render()
                }
                ab("x", "رفض", if (q.status == "rejected") DANGER else DANGER_BG,
                    if (q.status == "rejected") Color.WHITE else DANGER) { rejectSheet(e, q) }
            }
            if (canEdit) {
                ib("edit", C.SELBG, C.NAVY) { editSheet(e, q) }
                ib("trash", DANGER_BG, DANGER) {
                    confirm("تمسح السؤال ده؟ (بواسطة أ/" + e.name + ")") {
                        e.questions.remove(q); Store.save(); render(); toast("اتمسح") } }
            }
            card.addView(acts)
        }
        card.entrance()
        return card
    }

    /* ================= المراجعة ================= */
    private fun rejectSheet(e: Entry, q: Question) {
        openSheet("❌", "رفض السؤال",
            "هترفض سؤال أ/" + e.name + " — " + q.q.take(40) + "…") { content, foot, dlg ->
            val inp = EditText(this).apply {
                setHint("اكتب ملاحظة الرفض (هتظهر للخادم)…"); typeface = appFont(); textSize = 14f
                setTextColor(C.INK)
                background = rounded(C.BG, 12, 2, C.LINE); setPadding(dp(12), dp(10), dp(12), dp(10))
                minLines = 2; gravity = Gravity.TOP or Gravity.START }
            content.addView(inp, lp())
            foot.addView(chipBtn("رفض السؤال", bg = DANGER, fg = Color.WHITE) {
                q.status = "rejected"; q.note = inp.text.toString().trim()
                q.reviewedBy = Session.adminRole
                Store.save(); dlg.dismiss(); render(); toast("اترفض السؤال")
            }, lp())
        }
    }

    private fun bulkApprove() {
        confirm("هتعتمد كل الأسئلة الجديدة (" +
                Store.matchStatus(match.id)["new"] + " سؤال) في الماتش ده؟") {
            Store.entries.forEach { e ->
                e.questions.filter { it.matchId == match.id && it.status == "new" }
                    .forEach { it.status = "approved"; it.reviewedBy = Session.adminRole }
            }
            Store.save(); render(); toast("اعتمدت الكل")
        }
    }

    private fun findDuplicates() {
        val all = ArrayList<Pair<Entry, Question>>()
        Store.entries.forEach { e -> e.questions.forEach { all.add(e to it) } }
        val seen = ArrayList<Pair<Entry, Question>>()
        val dups = ArrayList<Triple<Entry, Question, Question>>()
        all.forEach { (e1, q1) ->
            seen.forEach { (e2, q2) ->
                if (q1.q.isNotBlank() && similar(q1.q, q2.q)) dups.add(Triple(e1, q1, q2)) }
            seen.add(e1 to q1)
        }
        if (dups.isEmpty()) {
            openSheet("✅", "مفيش تكرار", "فحصت كل الأسئلة") { content, foot, dlg ->
                content.addView(tv("مفيش أسئلة متشابهة — شغل نضيف",
                    14.5f, true, OK).apply { gravity = Gravity.CENTER },
                    lp(w = M, t = 10, b = 10))
                foot.addView(chipBtn("تمام", bg = C.GOLD, fg = C.NAVYD) { dlg.dismiss() }, lp())
            }
            return
        }
        openSheet("🔍", "لقيت " + dups.size + " تكرار",
            "الأسئلة دي شبه بعض — امسح المكرر") { content, foot, dlg ->
            dups.take(10).forEach { (e, q, o) ->
                val r = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = rounded(DANGER_BG, 14); setPadding(dp(12), dp(10), dp(12), dp(10)) }
                r.addView(tv("«" + q.q.take(50) + "»", 12.5f, true, C.INK))
                r.addView(tv("بواسطة أ/" + e.name + " — شبيه بـ «" + o.q.take(40) + "»",
                    10.5f, false, C.GREY), lp(t = 2))
                r.addView(chipBtn("امسح المكرر", bg = Color.WHITE, fg = DANGER) {
                    e.questions.remove(q); Store.save()
                    r.visibility = View.GONE; toast("اتمسح")
                }, lp(t = 6))
                content.addView(r, lp(b = 8))
            }
            foot.addView(chipBtn("قفل", bg = C.SELBG, fg = C.NAVY) { dlg.dismiss() }, lp())
        }
    }

    private fun similar(a: String, b: String): Boolean {
        val na = a.replace(" ", "").replace("؟", "").trim()
        val nb = b.replace(" ", "").replace("؟", "").trim()
        if (na == nb) return true
        if (na.length > 10 && nb.length > 10 && (na.contains(nb) || nb.contains(na))) return true
        return false
    }

    /* ================= تعديل السؤال ================= */
    private fun editSheet(e: Entry, q: Question) {
        openSheet("✏️", "تعديل السؤال", "بواسطة أ/" + e.name) { content, foot, dlg ->
            val qin = EditText(this).apply {
                setHint("السؤال"); setText(q.q); typeface = appFont(); textSize = 14.5f
                setTextColor(C.INK)
                background = rounded(C.BG, 12, 1, C.LINE); setPadding(dp(12), dp(10), dp(12), dp(10))
                gravity = Gravity.TOP or Gravity.START; minLines = 2 }
            content.addView(qin, lp())
            val optIns = mutableListOf<EditText>()
            if (q.type == "mc") {
                content.addView(tv("الاختيارات — اختار الصح", 12.5f, true, C.NAVY), lp(t = 14, b = 6))
                q.opts.forEachIndexed { j, o ->
                    val rb = android.widget.RadioButton(this)
                    rb.buttonTintList = android.content.res.ColorStateList.valueOf(C.NAVY)
                    rb.isChecked = j == q.c
                    rb.setOnCheckedChangeListener { _, c -> if (c) q.c = j }
                    val oin = EditText(this).apply {
                        setHint("الاختيار " + LET[j]); setText(o); typeface = appFont(); textSize = 14f
                        setTextColor(C.INK)
                        background = rounded(Color.WHITE, 10, 1, C.LINE); setPadding(dp(10), dp(8), dp(10), dp(8)) }
                    optIns.add(oin)
                    val r = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        background = rounded(C.BG, 12); setPadding(dp(8), dp(4), dp(8), dp(4)) }
                    r.addView(rb, lp())
                    r.addView(oin, lp(w = 0, weight = 1f, l = 6))
                    content.addView(r, lp(t = 5))
                }
            } else {
                content.addView(tv("الإجابة الصحيحة", 12.5f, true, C.NAVY), lp(t = 14, b = 6))
                val ain = EditText(this).apply {
                    setHint("الإجابة"); setText(q.answer); typeface = appFont(); textSize = 14f
                    setTextColor(C.INK)
                    background = rounded(C.BG, 12, 1, C.LINE); setPadding(dp(12), dp(10), dp(12), dp(10)) }
                optIns.add(ain)
                content.addView(ain, lp())
            }
            foot.addView(chipBtn("حفظ التعديل", bg = C.GOLD, fg = C.NAVYD) {
                val nq = qin.text.toString().trim()
                if (nq.isEmpty()) { toast("السؤال فاضي — متحفظش"); return@chipBtn }
                q.q = nq
                if (q.type == "mc") {
                    val newOps = optIns.map { it.text.toString().trim() }.toMutableList()
                    q.opts.clear(); q.opts.addAll(newOps)
                    if (q.c !in q.opts.indices) q.c = 0
                    q.answer = q.opts.getOrNull(q.c) ?: ""
                } else q.answer = optIns[0].text.toString().trim()
                Store.save(); dlg.dismiss(); render(); toast("اتعدل")
            }, lp())
        }
    }

    /* ================= التصدير ================= */
    private fun exportPptx() {
        val list = Store.matchItems(match.id)
        if (list.isEmpty()) { toast("الماتش فاضي — اعتمد أسئلة الأول"); return }
        val teams = Store.settings.subjects.mapNotNull { s ->
            val names = Store.entries.filter { it.subject == s && it.team.isNotEmpty() &&
                    it.questions.any { q -> q.matchId == match.id } }
                .joinToString(" • ") { it.team.joinToString("، ") }
            if (names.isEmpty()) null else s to names
        }.toMap()
        try {
            val f = Pptx.export(this, Store.settings.compName, match.name, list, teams)
            tplNotice()
            val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.fp", f)
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            startActivity(Intent.createChooser(i, "ابعت أو احفظ البوربوينت"))
        } catch (e: Exception) { toast("مشكلة في التصدير: " + (e.message ?: e.javaClass.simpleName)) }
    }

    private val REQ_TPL = 771
    private fun tplNotice() {
        if (!Pptx.usedTemplate)
            toast("اتعمل بشكل بسيط — " + (if (!Pptx.hasTemplate(this)) "اختار قالب البوربوينت الأول من خيار (قالب البوربوينت)"
                                           else Pptx.lastError))
    }

    private fun pickTemplate() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }
        try { startActivityForResult(i, REQ_TPL) } catch (_: Exception) { toast("مفيش مدير ملفات") }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_TPL && resultCode == RESULT_OK) {
            val u = data?.data
            if (u != null) toast(if (Pptx.installTemplate(this, u)) "اتحفظ القالب — جرّب البوربوينت تاني"
                                 else "الملف ده مش بوربوينت صالح")
        }
    }

    /* معاينة: ملف بوربوينت بكل الأسئلة غير المرفوضة بيتفتح على الجهاز */
    private fun openPreview() {
        val list = Store.matchItems(match.id, true)
        if (list.isEmpty()) { toast("الماتش لسه فاضي — مفيش أسئلة تتعاين"); return }
        try {
            val f = Pptx.export(this, Store.settings.compName, match.name + " (معاينة)", list, emptyMap())
            tplNotice()
            val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.fp", f)
            val i = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.openxmlformats-officedocument.presentationml.presentation")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            try { startActivity(Intent.createChooser(i, "افتح المعاينة بـ")) }
            catch (_: android.content.ActivityNotFoundException) {
                toast("مفيش برنامج بيفتح البوربوينت — ثبّت PowerPoint أو WPS أو Google Slides") }
        } catch (_: Exception) { toast("حصلت مشكلة في عمل المعاينة") }
    }

    /* ثلاث اختيارات للتحميل */
    private fun downloadSheet() {
        openSheet("⬇️", "تحميل الماتش", match.name) { content, _, dlg ->
            fun opt(icon: String, title: String, sub: String, onClick: () -> Unit) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = rounded(C.SELBG, 16); setPadding(dp(14), dp(12), dp(14), dp(12)) }
                row.addView(tv(icon, 22f).apply { gravity = Gravity.CENTER
                    background = circle(Color.WHITE) }, lp(w = dp(48), h = dp(48), r = 12))
                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                col.addView(tv(title, 15f, true, C.NAVY))
                col.addView(tv(sub, 11.5f, false, C.GREY), lp(t = 2))
                row.addView(col, lp(w = 0, weight = 1f))
                row.addView(tv("‹", 22f, true, C.GOLD))
                row.setOnClickListener { dlg.dismiss(); onClick() }; row.pressScale()
                content.addView(row, lp(b = 10))
            }
            opt("📄", "PDF", "صفحة لكل سؤال — السؤال والإجابة مع بعض بتصميم المسابقة") { exportPdf() }
            opt("📊", "PowerPoint", "بتصميم العرض المتفق عليه — جاهز لليوم") { exportPptx() }
            opt("🎨", "قالب البوربوينت", if (Pptx.hasTemplate(this)) "القالب متحدد ✓ — اضغط لتغييره (اختار ملف .pptx)" else "لازم تختار ملف القالب مرة واحدة (ملف .pptx)") { pickTemplate() }
            opt("📗", "Excel", "الأسئلة بترتيب الفقرات + نوع السؤال + الخادم + مين اعتمده") { exportXlsx() }
        }
    }

    private fun shareFile(f: java.io.File, mime: String, title: String) {
        val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.fp", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = mime; putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        startActivity(Intent.createChooser(i, title))
    }

    private fun exportPdf() {
        try {
            val f = Exporter.pdf(this, Store.settings.compName, match.name, match.id)
            shareFile(f, "application/pdf", "احفظ أو ابعت الـ PDF")
        } catch (e: IllegalStateException) { toast("الماتش مفيهوش أسئلة معتمدة — اعتمد أسئلة الأول")
        } catch (e: Exception) { toast("مشكلة في الـ PDF: " + (e.message ?: e.javaClass.simpleName)) }
    }

    private fun exportXlsx() {
        try {
            val f = Exporter.xlsx(this, match.name, match.id)
            shareFile(f, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "احفظ أو ابعت شيت الإكسيل")
        } catch (e: Exception) { toast("مشكلة في الإكسيل: " + (e.message ?: e.javaClass.simpleName)) }
    }
}
