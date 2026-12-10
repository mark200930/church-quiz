package com.church.quiz.user

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.CountDownTimer
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.church.quiz.common.*

/* ═══════════════════════════════════════════════════════════════════
   ✨ مساحة الخادم — الشاشة الواحدة الفخمة (نسخة الأكورديون)
   • هيرو فخم: لوجو بحلقة دهبية بتلف + ترحيب متوهج + شارة المادة
   • 🏁 أكورديون المراحل: كل مرحلة الأدمن عاملها = كارت حلو بأيقونة
     وعدد ماتشاتها الحقيقي — تدوس على المرحلة تنفتح لك ماتشاتها تحتها
     على طول (متسلسلة: مرحلة → ماتشاتها تحت بعض)، تدوس على الماتش
     يتحدد بعلامة ✓ وتحته فقراته على طول
   • فقرات الماتش بنفس الكروت الحلوة — دوس على الفقرة واكتب على طول
   • القاعدة الذهبية في كل سطر أفقي: العنصر الممتد بـweight، وكل
     الأخوات عرضها WRAP — عشان مستحيل نص يتنضغط لصفر تاني
   ═══════════════════════════════════════════════════════════════════ */
class SubjectActivity : FxActivity() {

    private var matchId = ""
    private var stageId = ""
    private var subj = ""
    private var ready = false
    private var celebrated = ""
    /* 🎉 الفقرات اللي اكتملت — الرسالة تظهر مرة واحدة وقت الإكمال فقط */
    private val doneSecs = HashSet<String>()
    private val primedMatches = HashSet<String>()
    private val cheers = listOf(
        "أحسنت — اكتملت هذه الفقرة",
        "عمل ممتاز — فقرة جديدة اكتملت",
        "رائع — خطوة أقرب لجاهزية الماتش",
        "تم بنجاح — الفقرة مكتملة")
    private var expandedStage = ""      /* المرحلة المفتوحة دلوقتي في الأكورديون */

    private lateinit var dynHold: LinearLayout
    private lateinit var stagesHold: LinearLayout
    private lateinit var secsCard: LinearLayout
    private lateinit var rootScroll: ScrollView
    private var subjectBox: ChooserBox? = null
    private lateinit var tryBtn: TextView

    /* 🎨 أيقونات المراحل بتتبدل بالترتيب + تدرج أزرق/دهبي بالتبادل — شكل حي */
    private val stageIcons = listOf("🏟", "⚽", "🏆", "🎯", "🥇", "🎖", "📣", "🧠")

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        /* 🚪 تأكيد الخروج — الشاشة الرئيسية للخادم: تسجيل الخروج أو الخروج من البرنامج */
        exitConfirmEnabled = true
        exitClosesApp = false
        exitActionLabel = "تسجيل الخروج"
        exitTitle = "تأكيد الخروج"
        exitMessage = "عايز تسيب جلستك؟ اختار تسجيل الخروج، أو اقفل البرنامج كلها."
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        if (Session.name.isBlank()) { toast("ادخل باسمك الأول من شاشة الدخول"); finish(); return }
        Sfx.loadMuted(this)

        /* المادة: مقفولة باسم الخادم — subjectOf بترمّع الربط لوحده لو ضاع */
        subj = Store.subjectOf(Session.name) ?: Session.subject
        val boss = Store.isMainAdmin(Session.name) || Store.isRoot()

        rootScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            background = vgrad3() }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(22), dp(16), dp(34)) }

        /* ── الهيرو الفخم: لوجو بحلقة دهبية بتلف + ترحيب متوهج + شارة المادة ── */
        content.addView(hero(boss), lp(b = 14))

        /* ═══ الخادم العادي ومادته مش موجودة خالص — رسالة واضحة من غير قايمة ═══ */
        if (subj.isBlank() && !boss) {
            val lockCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(0xFFFFF6DC.toInt(), 18, 1, C.GOLD)
                setPadding(dp(18), dp(16), dp(18), dp(16)) }
            lockCard.addView(tv("لم يتم ربط اسمك بمادة بعد", 15f, true, C.NAVYD))
            lockCard.addView(tv("تواصل مع الأدمن الرئيسي (مارك مجدي) لربط اسمك بمادتك، ثم أعد فتح التطبيق وهتجد مادتك في انتظارك.",
                    13f, false, C.GREY), lp(t = 6))
            lockCard.addView(btn("خروج", bg = C.NAVY, r = 14) { requestExit() }, lp(t = 12))
            content.addView(lockCard)
            rootScroll.addView(content)
            setContentView(rootScroll)
            rootScroll.applySystemBarsPadding()
            lockCard.entrance(120L)
            return
        }

        /* ── الأدمن الرئيسي بس: يختار أي مادة — الخادم مادته ثابتة باسمه ── */
        if (boss) {
            val sBox = ChooserBox(this, "📚", "المادة").apply {
                emptyText = "لا توجد مواد — تواصل مع الأدمن الرئيسي"
                onSelect = { it ->
                    subj = it.id; Session.subject = subj
                    Sfx.tick()
                    autoPick(); expandedStage = stageId
                    buildStages(cardAnim = true, rowAnim = false); rebuildDyn() } }
            subjectBox = sBox
            content.addView(sBox, lp(b = 14))
        }

        /* ═══ 🏁 كارت أكورديون المراحل — مربوط باللي الأدمن عاملها بجد ═══
           كل مرحلة كارت بأيقونة واسمها الحقيقي وعدد ماتشاتها الحقيقي،
           وتدوس عليها تنفتح ماتشاتها تحتها متصفّفة — من غير قوايم مخفية */
        val stagesCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.WHITE, 22)
            elevation = dpf(6)
            setPadding(dp(14), dp(16), dp(14), dp(16)) }
        stagesCard.addView(tv("🏁 المراحل والماتشات", 14.5f, true, C.NAVY))
        stagesCard.addView(tv("اضغط على المرحلة لتفتح ماتشاتها، ثم اختر الماتش الذي ستكتب فيه",
                10.5f, false, C.GREY), lp(t = 2, b = 12))
        stagesHold = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        stagesCard.addView(stagesHold, lp())
        content.addView(stagesCard, lp(b = 14))

        /* ═══ كارت الفقرات — بيتحدّث لوحده مع كل ماتش بتختاره ═══ */
        secsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.WHITE, 22)
            elevation = dpf(6)
            setPadding(dp(14), dp(16), dp(14), dp(16)) }
        dynHold = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        secsCard.addView(dynHold, lp())
        content.addView(secsCard, lp(b = 14))

        /* ── معاينة التايمر ── */
        tryBtn = btn("▶️ تجربة مؤقت الفقرة", bg = C.SELBG, fg = C.NAVY, r = 18) { timerPreview() }
        content.addView(tryBtn, lp(b = 10))

        /* ── خروج ── */
        content.addView(btn("📤 إرسال أسئلتي إلى الأدمن", bg = C.GOLD, fg = C.NAVYD, r = 16) { SyncPackage.shareQuestions(this) }, lp(b = 10))
        content.addView(chipBtn("🚪 خروج — العودة إلى شاشة الدخول", bg = 0x14B03A2E.toInt(), fg = C.RED) { requestExit() },
                lp(w = M))

        rootScroll.addView(content)
        setContentView(rootScroll)
        rootScroll.applySystemBarsPadding()

        autoPick()
        expandedStage = stageId
        subjectBox?.setItems(Store.settings.subjects.map { ChooserBox.Item(it, it) }, subj)
        ready = true
        buildStages(cardAnim = true, rowAnim = false)
        rebuildDyn()
        tryBtn.entrance(160L)
    }

    override fun onResume() {
        super.onResume()
        Cloud.autoServant(this, true)
        if (!ready) return
        /* راجع من شاشة الكتابة؟ — العدادات وشارات الزملاء تتحديث لوحدها */
        buildStages(cardAnim = false, rowAnim = false)
        rebuildDyn()
    }

    /* ═══ الهيرو الفخم — لوجو بحلقة دهبية بتلف + ترحيب متوهج + شارة المادة ═══ */
    private fun hero(boss: Boolean): View {
        val h = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF1B3564.toInt(), 0xFF0F2040.toInt())).apply {
                cornerRadius = dpf(24); setStroke(dp(1), 0x59C9A227.toInt()) }
            elevation = dpf(8)
            setPadding(dp(18), dp(18), dp(18), dp(16)) }

        val hold = FrameLayout(this)
        val dash = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.TRANSPARENT)
                setStroke(dp(2), C.GOLD, dpf(7), dpf(5)) } }
        hold.addView(dash, FrameLayout.LayoutParams(dp(76), dp(76), Gravity.CENTER))
        dash.startAnimation(android.view.animation.RotateAnimation(0f, 360f,
            android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f,
            android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f).apply {
            duration = 14000; repeatCount = android.view.animation.Animation.INFINITE
            interpolator = android.view.animation.LinearInterpolator() })
        val lg = AppLogo.view(this, 56)
        lg.background = rounded(Color.WHITE, 99); lg.clipToOutline = true; lg.elevation = dpf(8)
        hold.addView(lg, FrameLayout.LayoutParams(dp(56), dp(56), Gravity.CENTER))
        val topRow = FrameLayout(this)
        topRow.addView(hold, FrameLayout.LayoutParams(dp(76), dp(76), Gravity.CENTER))
        topRow.addView(notifBell(42), FrameLayout.LayoutParams(dp(42), dp(42), Gravity.TOP or Gravity.END))
        h.addView(topRow, lp(w = M, h = dp(80)))
        lg.pulse()

        val hello = tv("مرحباً أ/ ${Session.name}", 18f, true, Color.WHITE)
            .apply { gravity = Gravity.CENTER }
        hello.glowPulse()
        h.addView(hello, lp(t = 10))
        h.addView(tv("مساحة كتابة الأسئلة",
                11.5f, false, 0xB3FFFFFF.toInt()).apply { gravity = Gravity.CENTER }, lp(t = 2))

        val chipTxt = when {
            subj.isBlank() -> "لم يتم ربط اسمك بمادة بعد"
            boss -> "المادة: $subj — صلاحية الكتابة في كل المواد"
            else -> "المادة: $subj"
        }
        h.addView(TextView(this).apply {
            text = chipTxt; textSize = 12.5f; setTextColor(C.GOLDL)
            setTypeface(appFont(), Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(0x22FFFFFF.toInt()); cornerRadius = dpf(99)
                setStroke(dp(1), 0x80C9A227.toInt()) }
            setPadding(dp(16), dp(6), dp(16), dp(6)) }, lp(t = 10))
        h.entrance(30L)
        return h
    }

    private fun logout() {
        Session.name = ""; Session.subject = ""; Session.stageId = ""
        Session.matchId = ""; Session.sectionId = ""; Session.adminRole = ""
        Sfx.whoosh()
        startActivity(Intent(this, LoginActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }

    /* الماتش بيتفتح لوحده: آخر ماتش كنت فيه لو لسه ناقص — وإلا أول ماتش ناقص لمادتك */
    private fun autoPick() {
        if (Store.matches.isEmpty()) {
            matchId = ""
            stageId = Store.stages.firstOrNull()?.id ?: ""
        } else {
            val pick = Store.firstOpenMatch(subj, Session.name)
            matchId = pick
            stageId = Store.matchById(pick)?.stageId ?: Store.stages.firstOrNull()?.id ?: ""
        }
        Session.stageId = stageId; Session.matchId = matchId
    }

    /* صياغة عدد الماتشات بالعربية الرسمية الصحيحة */
    private fun matchWord(n: Int) = when {
        n == 1 -> "ماتش واحد"
        n == 2 -> "ماتشان"
        n <= 10 -> "$n ماتشات"
        else -> "$n ماتشاً"
    }

    /* كارت فاضي حلو — لما مفيش مراحل أصلاً */
    private fun emptyCard(t: String, d: String): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = rounded(0xFFFFF6DC.toInt(), 16, 1, C.GOLD)
            setPadding(dp(14), dp(14), dp(14), dp(14)) }
        c.addView(tv(t, 14f, true, C.NAVYD).apply { gravity = Gravity.CENTER })
        c.addView(tv(d, 11.5f, false, C.GREY).apply { gravity = Gravity.CENTER }, lp(t = 4))
        return c
    }

    /* ═══ 🏁 بناء الأكورديون: كارت لكل مرحلة الأدمن عاملها — بالاسم الحقيقي
       وعدد الماتشات الحقيقي. cardAnim = دخول متدرج للكروت (أول مرة)،
       rowAnim = دخول متدرج لماتشات المرحلة المفتوحة (لما تفتح مرحلة) ═══ */
    private fun buildStages(cardAnim: Boolean, rowAnim: Boolean) {
        stagesHold.removeAllViews()
        if (Store.stages.isEmpty()) {
            stagesHold.addView(emptyCard("🛠 لا توجد مراحل بعد",
                "تُنشأ المراحل والماتشات من الأدمن — وستظهر هنا مباشرة"))
            return
        }
        /* لو المرحلة المفتوحة اختفت من الأدمن — افتح أول واحدة موجودة */
        if (expandedStage.isNotBlank() && Store.stageById(expandedStage) == null) expandedStage = ""
        if (expandedStage.isBlank()) expandedStage = Store.stages.firstOrNull()?.id ?: ""

        Store.stages.forEachIndexed { i, st ->
            val ms = Store.matches.filter { it.stageId == st.id }
            val card = stageCard(st, ms, i, cardAnim, rowAnim)
            stagesHold.addView(card, lp(t = if (i == 0) 0 else 8))
        }
    }

    /* ── كارت مرحلة واحد: راس بتتداس + شريط ماتشاتها بيفتح تحته ── */
    private fun stageCard(st: StageDef, ms: List<MatchDef>, i: Int,
                          cardAnim: Boolean, rowAnim: Boolean): LinearLayout {
        val open = st.id == expandedStage
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(if (open) 0x16C9A227.toInt() else Color.WHITE, 18, 1,
                if (open) 0x99C9A227.toInt() else C.LINE)
            elevation = dpf(if (open) 4 else 2)
            setPadding(dp(12), dp(11), dp(12), if (open) dp(12) else dp(11)) }

        /* ── راس الكارت: أيقونة متدرجة + الاسم + شارة العدد + سهم بيلف ── */
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val grad = if (i % 2 == 0)
            GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF29ABE2.toInt(), 0xFF1189C4.toInt()))
        else
            GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFFC9A227.toInt(), 0xFF9A7A18.toInt()))
        grad.cornerRadius = dpf(14)
        head.addView(TextView(this).apply {
            text = stageIcons[i % stageIcons.size]; textSize = 16f; gravity = Gravity.CENTER
            background = grad }, lp(w = dp(40), h = dp(40)))

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(st.name, 14.5f, true, C.INK).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        val busy = matchId.isNotBlank() && ms.any { it.id == matchId }
        col.addView(tv(when {
                ms.isEmpty() -> "لا توجد ماتشات بعد"
                busy -> "⚔️ ${matchWord(ms.size)} — الماتش الحالي داخلها"
                else -> "⚔️ ${matchWord(ms.size)} — اضغط للفتح" },
            10.5f, true, if (ms.isEmpty()) C.GREY else 0xFF8A6D1A.toInt()), lp(t = 1))
        /* ⚖️ القاعدة الذهبية: العمود middle بـweight والأخوات WRAP — مستحيل ينضغط */
        head.addView(col, lp(w = 0, weight = 1f, l = 10))
        val arrow = tv("▾", 17f, true, C.GOLD)
        if (open) arrow.rotation = 180f
        head.addView(arrow, lp(w = W, l = 8))
        card.addView(head)

        head.setOnClickListener {
            Sfx.tick()
            val wasOpen = open
            expandedStage = if (wasOpen) "" else st.id
            buildStages(cardAnim = false, rowAnim = !wasOpen)
        }
        head.pressScale()

        /* ── شريط ماتشات المرحلة — بيفتح تحت الراس على طول ── */
        if (open) {
            val strip = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(0xFFF6F7FB.toInt(), 14)
                setPadding(dp(7), dp(7), dp(7), dp(7)) }
            if (ms.isEmpty()) {
                strip.addView(tv("لا توجد ماتشات في «${st.name}» بعد — ستُضاف لاحقاً",
                        11.5f, false, C.GREY).apply {
                        gravity = Gravity.CENTER
                        setPadding(dp(6), dp(8), dp(6), dp(8)) }, lp())
            } else {
                strip.addView(tv("🎯 ماتشات «${st.name}» — اختر الماتش:",
                        11f, true, C.NAVY).apply {
                        setPadding(dp(4), dp(2), dp(4), dp(2)) }, lp(b = 4))
                ms.forEachIndexed { j, m ->
                    val my = Store.servantCountAll(m.id, Session.name)
                    val row = matchRow(m, my, m.id == matchId)
                    strip.addView(row, lp(t = if (j == 0) 0 else 6))
                    if (rowAnim) row.entrance((60L + 40L * j).coerceAtMost(320L), 18f)
                }
            }
            card.addView(strip, lp(t = 10))
        }
        if (cardAnim) card.entrance((40L * i).coerceAtMost(240L), 22f)
        return card
    }

    /* ── صف ماتش واحد جوه المرحلة: الاسم + شارة سجلك + ✓ لو هو المختار ── */
    private fun matchRow(m: MatchDef, my: Int, sel: Boolean): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(if (sel) 0x1FC9A227.toInt() else Color.WHITE, 14, 1,
                if (sel) 0x99C9A227.toInt() else C.LINE)
            elevation = dpf(if (sel) 3 else 1)
            setPadding(dp(10), dp(9), dp(10), dp(9)) }
        row.addView(TextView(this).apply {
            text = "⚔️"; textSize = 13f; gravity = Gravity.CENTER
            background = rounded(if (sel) 0x26C9A227.toInt() else C.SELBG, 99) },
            lp(w = dp(30), h = dp(30)))
        row.addView(tv(m.name, 13f, true, C.INK).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END },
            lp(w = 0, weight = 1f, l = 8))
        row.addView(tv(if (my > 0) "$my سؤال مكتوب" else "جديد", 10f, true,
                if (my > 0) 0xFF8A6D1A.toInt() else 0xFF1B6FA8.toInt()).apply {
                background = rounded(if (my > 0) 0x1AC9A227.toInt() else 0x141B6FA8.toInt(), 99, 1,
                    if (my > 0) 0x4DC9A227.toInt() else 0x331B6FA8.toInt())
                setPadding(dp(8), dp(3), dp(8), dp(3)) }, lp(w = W, l = 6))
        if (sel) row.addView(tv("✓", 14f, true, C.GOLD), lp(w = W, l = 6))
        row.setOnClickListener {
            Sfx.go()
            matchId = m.id; stageId = m.stageId
            Session.stageId = stageId; Session.matchId = matchId
            Store.rememberMatch(matchId)
            buildStages(cardAnim = false, rowAnim = false)
            rebuildDyn()
            /* انزل بنعومة على الفقرات — تشوف اللي هتكتب فيه على طول */
            rootScroll.post { rootScroll.smoothScrollTo(0, (secsCard.top - dp(10)).coerceAtLeast(0)) }
        }
        row.pressScale()
        return row
    }

    /* فقرات الماتش للمادة دي: الخادم = فقراته بس من غير فقرات الأدمن — الأدمن = الكل */
    private fun mySecs(): List<SectionDef> =
        if (Store.isMainAdmin(Session.name) || Store.isRoot())
            Store.sections.filter { it.only.isEmpty() || subj in it.only }
        else Store.servantSections(subj)

    /* حصة المادة دي في الفقرة — فقرة الأدمن مش في حساب الخادم */
    private fun needOf(s: SectionDef): Int =
        if (Store.isMainAdmin(Session.name) || Store.isRoot()) Store.sectionNeed(s, subj)
        else Store.servantNeed(s, subj)

    private fun myCount(sectionId: String) =
        if (matchId.isBlank()) 0 else Store.servantCount(matchId, Session.name, sectionId)

    /* ── إعادة بناء: كارت العدادات + كروت الفقرات بشارات الزملاء ── */
    private fun rebuildDyn() {
        dynHold.removeAllViews()
        if (matchId.isBlank()) {
            dynHold.addView(tv("لا يوجد ماتش مختار — افتح مرحلة من الأعلى واختر الماتش لعرض فقراته",
                    12.5f, false, C.GREY).apply {
                    gravity = Gravity.CENTER
                    background = rounded(0xFFF6F7FB.toInt(), 14, 1, C.LINE)
                    setPadding(dp(12), dp(12), dp(12), dp(12)) }, lp(t = 4))
            tryBtn.text = "▶️ تجربة مؤقت الفقرة"
            return
        }
        val boss = Store.isMainAdmin(Session.name) || Store.isRoot()
        val list = mySecs()
        val total = Store.servantCountAll(matchId, Session.name)
        val allTotal = Store.servantTotal(Session.name)
        val needSum = list.sumOf { needOf(it) }
        var missing = 0
        list.forEach { s -> missing += maxOf(0, needOf(s) - myCount(s.id)) }

        /* كارت العدادات الكبير — بيزيد لوحده مع كل سؤال بتكتبه أو زميلك يكتبه */
        val statCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(13), dp(14), dp(13)) }
        if (needSum > 0) {
            if (missing > 0) {
                statCard.background = rounded(0xFFFFF6DC.toInt(), 16, 1, C.GOLD)
                statCard.addView(tv("المتبقي عليك $missing سؤال في هذا الماتش", 14f, true, C.NAVYD))
            } else {
                statCard.background = rounded(0xFFE8F5E9.toInt(), 16, 1, 0xFF2E7D32.toInt())
                statCard.addView(tv("اكتملت أسئلتك في هذا الماتش", 14f, true, 0xFF2E7D32.toInt()))
            }
        } else {
            statCard.background = rounded(C.SELBG, 16, 1, C.LINE)
            statCard.addView(tv("لا توجد أسئلة مطلوبة منك في هذا الماتش", 14f, true, C.NAVYD))
        }
        val barBg = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; weightSum = 1f
            background = rounded(C.LINE, 99) }
        val ratio = if (needSum > 0) (total.toDouble() / needSum).coerceIn(0.0, 1.0) else 0.0
        val fill = View(this).apply { background = rounded(
            if (ratio >= 1.0 && needSum > 0) 0xFF2E7D32.toInt() else C.GOLD, 99) }
        barBg.addView(fill, LinearLayout.LayoutParams(0, dp(8),
            (if (ratio < 0.02 && total > 0) 0.02 else ratio).toFloat()))
        statCard.addView(barBg, LinearLayout.LayoutParams(M, W).apply { topMargin = dp(8) })
        val done = needSum > 0 && ratio >= 1.0
        val numRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val bigNum = tv("0", 25f, true, if (done) 0xFF2E7D32.toInt() else C.GOLD)
        numRow.addView(bigNum, lp(w = W))
        numRow.addView(tv(if (needSum > 0) " من $needSum سؤال في هذا الماتش"
                          else " سؤال في هذا الماتش", 12.5f, false, C.GREY), lp(w = W, l = 6))
        statCard.addView(numRow, lp(t = 10))
        bigNum.countUp(total)
        statCard.addView(tv("إجمالي ما كتبته في كل الماتشات: $allTotal سؤال", 11.5f, false, C.GREY), lp(t = 4))
        dynHold.addView(statCard, lp(t = 2, b = 12))
        if (needSum > 0 && missing == 0 && celebrated != matchId) {
            celebrated = matchId
            Sfx.fanfare()
            sparkBurst(statCard)
        }

        /* كروت الفقرات — دوس على الفقرة واكتب بنوعها على طول (من غير زرار في النص) */
        dynHold.addView(tv("فقرات الماتش — اضغط على الفقرة لإضافة أسئلتك", 13.5f, true, C.NAVY), lp(b = 8))
        if (list.isEmpty()) {
            dynHold.addView(tv("لا توجد فقرات مفتوحة لمادة «$subj» في هذا الماتش", 13f, false, C.GREY), lp())
        }
        list.forEachIndexed { i, s ->
            val my = myCount(s.id); val need = needOf(s)
            val writers = writersOf(matchId, s.id, subj, Session.name)
            val card = sectionCardView(s, my, need, boss && s.adminOnly, writers,
                peerStatusOf(matchId, s.id, subj, Session.name)) {
                Sfx.go()
                startActivity(Intent(this, QuestionEditorActivity::class.java)
                    .putExtra("matchId", matchId).putExtra("subject", subj)
                    .putExtra("secId", s.id))
            }
            dynHold.addView(card, LinearLayout.LayoutParams(M, W).apply { topMargin = dp(7) })
            card.entrance((40L * i).coerceAtMost(240L), 22f)
            val key = matchId + ":" + s.id
            if (need > 0 && my >= need) {
                if (doneSecs.add(key) && primedMatches.contains(matchId)) {
                    Sfx.fanfare(); sparkBurst(card)
                    toast(cheers[(key.hashCode() and 0x7fffffff) % cheers.size])
                }
            } else doneSecs.remove(key)
        }
        primedMatches.add(matchId)

        dynHold.addView(tv("ملاحظة: لا تُفتح الفقرة في الماتش إلا بعد أن يُكمل الخدام عدد الأسئلة المطلوب فيها.",
                11f, false, C.GREY), lp(t = 12))

        /* زرار التايمر بيقول الفقرة والتايمر بتاعها */
        val tSec = list.firstOrNull { it.timerPerQ > 0 } ?: list.firstOrNull()
        if (tSec != null) {
            val tq = if (tSec.timerPerQ > 0) tSec.timerPerQ else 10
            tryBtn.text = "▶️ تجربة مؤقت «${tSec.name}» ($tq ثوانٍ للسؤال)"
        }
    }

    /* ── معاينة عدّاد السؤال قبل الكتابة ── */
    private fun timerPreview() {
        val list = mySecs()
        if (list.isEmpty()) { Sfx.wrong(); toast("لا توجد فقرات لمادتك"); return }
        val tSec = list.firstOrNull { it.timerPerQ > 0 } ?: list.first()
        val tq = if (tSec.timerPerQ > 0) tSec.timerPerQ else 10
        val d = Dialog(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = rounded(Color.WHITE, 24); setPadding(dp(24), dp(22), dp(24), dp(20)) }
        box.addView(tv("${tSec.icon} ${tSec.name}", 15f, true, C.NAVY), lp(b = 8))
        val num = tv("$tq", 54f, true, C.GOLD)
        num.gravity = Gravity.CENTER
        box.addView(num, lp(w = M))
        box.addView(tv("ثانية للسؤال الواحد", 12.5f, false, C.GREY), lp(b = 14))
        box.addView(btn("إيقاف", bg = C.NAVY, r = 14) { d.dismiss() }, lp())
        d.setContentView(box)
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.show()
        val cd = object : CountDownTimer(tq * 1000L, 1000L) {
            override fun onTick(ms: Long) { num.text = "${ms / 1000}"; Sfx.tick() }
            override fun onFinish() { num.text = "انتهى!"; Sfx.timeUp() }
        }
        cd.start()
        d.setOnDismissListener { cd.cancel() }
    }
}
