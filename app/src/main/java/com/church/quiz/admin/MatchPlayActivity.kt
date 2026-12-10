package com.church.quiz.admin

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.Animation
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.RotateAnimation
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextView
import com.church.quiz.common.*
import java.io.File

/**
 * شاشة العرض الحي يوم المسابقة — بنفس تصميم البوربوينت:
 * كحلي ذهبي للفقرات والإجابات، كريمي لشرائح الأسئلة، عنابي لضربات الجزاء.
 */
class MatchPlayActivity : FxActivity() {
    override val autoInsets = false
    /* الرجوع أثناء العرض = تأكيد قبل ما الماتش يضيع */
    override fun onBackRequested() {
        choiceDialog("إنهاء العرض", "هل تريد إنهاء العرض والخروج من الماتش؟ لن تُسجَّل النتيجة قبل نهاية الماتش.",
            listOf(ChoiceBtn("إنهاء والخروج", 0xFFB03A2E.toInt(), Color.WHITE) { finish() }), "متابعة العرض")
    }
    /* الرجوع أثناء العرض = تأكيد قبل ما الماتش يضيع */
    private lateinit var match: MatchDef
    private lateinit var root: FrameLayout
    private lateinit var frame: FrameView
    private lateinit var content: LinearLayout
    private lateinit var pageNo: TextView
    private lateinit var scoreR: TextView
    private lateinit var scoreL: TextView
    private lateinit var floatLogo: View

    private val slides = ArrayList<Slide>()
    private var idx = 0
    private var ring: RingTimer? = null
    private var resultRecorded = false
    private lateinit var progFill: View
    private lateinit var muteBtn: IconView
    private var confetti: ConfettiView? = null
    private val pending = ArrayList<Runnable>()

    private val gold = 0xFFC9A227.toInt()
    private val goldL = 0xFFE7C568.toInt()
    private val navy = 0xFF1B3564.toInt()
    private val navyDeep = 0xFF12294F.toInt()
    private val okGreen = 0xFF2E8B57.toInt()
    private val rightC = 0xFFC0392B.toInt()      // الفريق الأول (يمين)
    private val leftC = 0xFF2A62C9.toInt()       // الفريق الثاني (شمال)
    private val maroon = 0xFF8E1526.toInt()
    private val teal = 0xFF1F7A7A.toInt()

    private class Theme(val top: Int, val bottom: Int, val card: Int, val cream: Boolean)
    private val NAVY_T = Theme(0xFF12294F.toInt(), 0xFF1D3A6B.toInt(), 0xFF2E4672.toInt(), false)
    private val MAROON_T = Theme(0xFF4A1220.toInt(), 0xFF6B2438.toInt(), 0xFF7A3346.toInt(), false)
    private val CREAM_T = Theme(0xFFF3ECD9.toInt(), 0xFFE6DDC4.toInt(), 0xFFFFFFFF.toInt(), true)

    private sealed class Slide
    private class SIntro(val icon: String, val label: String, val title: String, val sub: String,
                         val th: Theme) : Slide()
    private class SQ(val m: MatchItem, var team: String?, var isRight: Boolean?, val timer: Int,
                     val pts: Int, val cnt: String, val bell: Boolean, val pill: Int) : Slide()
    private class SA(val m: MatchItem, val pts: Int, var team: String?, var isRight: Boolean?,
                     val both: Boolean, val maroonTheme: Boolean, val pill: Int,
                     val starter: Boolean = false) : Slide()
    private class SPress(val items: List<MatchItem>, val seconds: Int) : Slide()
    private class SPressAns(val items: List<MatchItem>, val pts: Int = 5) : Slide()
    private class SWheelPick : Slide()
    private class SWheelNum(val subject: String) : Slide()
    private class SWheelQA(val m: MatchItem, val display: String, val num: Int, val total: Int,
                           val timer: Int) : Slide()
    private class SBonus(val sub: String, val th: Theme) : Slide()
    private class SScore(val sub: String) : Slide()
    private class SFinal : Slide()
    private class SCover : Slide()
    /* 🖼 فاصل كامل بشعار المسابقة — بين كل فقرة واللي بعدها */
    private class SLogoBreak(val nextTitle: String, val speedBreak: Boolean = false) : Slide()

    private val usedWheel = HashSet<String>()
    private var finalIdx = 0
    private var training = false
    /* ⚡ مين كسب سؤال السرعة — بيحدد مين يبدأ المسابقة (من غير نقاط) */
    private var speedStarterRight: Boolean? = null
    /* ↩️ تصحيح وقت العرض: آخر نقطة اتسجلت — نقدر نتراجع عنها ونرجع لشريحة الإجابة */
    private class LastAward(val isRight: Boolean, val pts: Int, val q: String,
                            val sec: String, val item: MatchItem?)
    private var lastAward: LastAward? = null
    private var undoWrap: FrameLayout? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL

        match = Store.matchById(intent.getStringExtra("matchId") ?: Session.matchId)
            ?: run { toast("افتح ماتش من صفحته الأول"); finish(); return }
        if (Store.rightTeam.isBlank()) { finish(); return }

        /* 📜 سجل الماتشات: صفحة نظيفة للماتش ده باسم الفريقين — كل سؤال هيتسجل وهم يتسجل فيه */
        /* ⚠️ بنمسح السجل بس لما الماتش يبدأ فعلاً — مش لما الشاشة تتعمل من جديد (لف الموبايل مثلاً) */
        /* 🧪 وضع التدريب: مفيش تسجيل في سجل الفرق ولا سجل الماتشات —
           والماتش التجريبي بيتعامل كتدريب تلقائي عشان مايأثرش على الترتيب الرسمي */
        training = intent.getBooleanExtra("training", false) || match.name.contains("تجريبي")
        MatchLog.paused = training
        if (b == null) {
            MatchLog.reset(this, match.id, match.name, Store.rightTeam, Store.leftTeam)
        }
        Sfx.loadMuted(this)

        root = FrameLayout(this)
        root.background = vgrad(NAVY_T.top, NAVY_T.bottom)
        frame = FrameView(this)
        root.addView(frame, FrameLayout.LayoutParams(M, M))

        val overlay = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(overlay, FrameLayout.LayoutParams(M, M))

        /* ═══ الشريط العلوي: رقم الصفحة | لوحة النتيجة | اللوجو ═══ */
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(22), dp(10), dp(22), dp(2)) }
        pageNo = PTextView(this).apply {
            textSize = 10f; setTextColor(0x99C9A227.toInt()); typeface = appFont() }
        topBar.addView(pageNo, lp(w = dp(50)))
        muteBtn = ico(if (Sfx.muted) "mute" else "music", goldL, 2.2f)
        val muteWrap = FrameLayout(this).apply { background = circle(0x33FFFFFF, 1, 0x66C9A227) }
        muteWrap.addView(muteBtn, FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER))
        muteWrap.setOnClickListener {
            Sfx.setMuted(this, !Sfx.muted); muteBtn.set(if (Sfx.muted) "mute" else "music", goldL)
            if (!Sfx.muted && Store.showMusicOn) Sfx.startMusic(this)
        }
        muteWrap.pressScale()
        topBar.addView(muteWrap, lp(w = dp(34), h = dp(34), r = 6))

        /* ↩️ تراجع عن آخر نقطة — بيظهر بعد أي تسجيل، للتصحيح الفوري وقت العرض */
        val undo = FrameLayout(this).apply {
            background = circle(0x33FFFFFF, 1, 0x66E7C568.toInt())
            visibility = View.INVISIBLE
        }
        undo.addView(ico("refresh", goldL, 2.2f), FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER))
        undo.setOnClickListener { undoLastAward() }
        undo.pressScale()
        undoWrap = undo
        topBar.addView(undo, lp(w = dp(34), h = dp(34), l = 6))

        val board = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = rounded(0x40000000, 99, 1, 0x80C9A227.toInt())
            setPadding(dp(8), dp(4), dp(8), dp(4)) }
        fun teamChip(name: String, color: Int, isRight: Boolean): TextView {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(color, 0xFF0B1730.toInt())).apply {
                    cornerRadius = dpf(99); setStroke(dp(1), 0xAAE7C568.toInt()) }
                setPadding(dp(16), dp(4), dp(5), dp(4)) }
            box.addView(tv(name, if (name.length > 11) 12f else 14.5f, true, Color.WHITE).apply {
                maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
                maxWidth = dp(110) }, lp(w = W, r = 8))
            val sc = tv("0", 18f, true, navyDeep).apply {
                gravity = Gravity.CENTER
                background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(0xFFF6DE93.toInt(), 0xFFC9A227.toInt())).apply { cornerRadius = dpf(99) }
                minWidth = dp(40); setPadding(dp(8), dp(2), dp(8), dp(2)) }
            box.addView(sc)
            board.addView(box, lp(w = W, l = if (isRight) 0 else 6, r = if (isRight) 6 else 0))
            return sc
        }
        scoreR = teamChip(Store.rightTeam, rightC, true)
        board.addView(tv("VS", 10f, true, goldL))
        scoreL = teamChip(Store.leftTeam, leftC, false)
        topBar.addView(board, lp(w = 0, weight = 1f).apply { gravity = Gravity.CENTER })

        floatLogo = AppLogo.view(this, 40)
        floatLogo.background = rounded(Color.WHITE, 99)
        floatLogo.clipToOutline = true
        floatLogo.elevation = dpf(6)
        topBar.addView(floatLogo, lp(w = dp(40), h = dp(40)))
        overlay.addView(topBar, lp(w = M))
        val prog = FrameLayout(this).apply { background = rounded(0x26FFFFFF, 99) }
        progFill = View(this).apply { background = rounded(gold, 99); scaleX = 0f }
        prog.addView(progFill, FrameLayout.LayoutParams(M, M))
        overlay.addView(prog, lp(w = M, h = dp(3), l = 24, r = 24))

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(30), dp(6), dp(30), dp(18)) }
        overlay.addView(content, lp(h = 0, weight = 1f))

        setContentView(root)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        immersive()

        /* ⚠️ النتيجة بتتصفّر مرة واحدة بس عند فتح الماتش — مش لو الشاشة اتعملت من جديد */
        if (b == null) { Store.resetScore(); shownR = 0; shownL = 0 }
        buildSlides()
        show((b?.getInt("slide", 0) ?: 0).coerceIn(0, slides.lastIndex))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("slide", idx)
    }

    @Suppress("DEPRECATION")
    private fun immersive() {
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }

    override fun onResume() { super.onResume(); Sfx.startMusic(this) }
    override fun onPause() { Sfx.pauseMusic(); super.onPause() }

    /* ================= بناء الشرائح ================= */
    private fun key(s: String) = s.replace("؟", "").replace("?", "").replace(" ", "")

    private fun buildSlides() {
        slides.clear(); usedWheel.clear(); awarded.clear()
        /* 🎬 افتتاحية العرض: اسم المسابقة والمرحلة والفريقين — قبل أول فقرة */
        slides.add(SCover())
        val items = Store.matchItems(match.id)
        fun qsOf(sec: String) = items.filter { key(it.section) == key(sec) }
        fun secOf(name: String) = Store.sections.find { key(it.name) == key(name) }
        fun timerOf(name: String, def: Int) = secOf(name)?.timerPerQ?.takeIf { it > 0 } ?: def
        /* ترقيم الفقرات بيتحسب على الفقرات اللي فيها أسئلة فعلاً — عشان الأسماء تفضل صح */
        val ordinals = listOf("الأولى", "الثانية", "الثالثة", "الرابعة", "الخامسة", "السادسة")
        val seq = listOf("سؤال السرعة", "المعلومات والمعرفة", "ما هذا؟",
            "ضربات الجزاء", "تحت الضغط", "عجلة الحظ").filter { qsOf(it).isNotEmpty() }
        fun labelOf(sec: String): String {
            val i = seq.indexOf(sec)
            return "الفقرة " + (ordinals.getOrNull(i) ?: (i + 1).toString())
        }

        /* ⚡ الفريق اللي كسب سؤال السرعة بيبدأ كل فقرة بالتناوب */
        val startRight = speedStarterRight ?: true
        fun autoRight(i: Int) = if (i % 2 == 0) startRight else !startRight

        /* كل فقرة بتتبني لوحدها، وبعدها بيتحط فاصل الشعار قبل الفقرة اللي بعدها */
        val blocks = ArrayList<Pair<String, List<Slide>>>()

        val speed = qsOf("سؤال السرعة")
        if (speed.isNotEmpty()) {
            blocks.add("سؤال السرعة" to listOf(
                SIntro("bolt", labelOf("سؤال السرعة"), "سؤال السرعة",
                    "أسرع فريق يجاوب — اللي يجاوب الأول هو اللي يبدأ المسابقة. من غير نقاط.", NAVY_T),
                SQ(speed.first(), null, null, timerOf("سؤال السرعة", 10), 0,
                    "سؤال السرعة", true, navy),
                SA(speed.first(), 0, null, null, true, false, gold, starter = true)))
        }

        val know = qsOf("المعلومات والمعرفة")
        if (know.isNotEmpty()) {
            val kp = secPtsOf("المعلومات والمعرفة", 5)
            val kb = ArrayList<Slide>()
            kb.add(SIntro("bulb", labelOf("المعلومات والمعرفة"), "المعلومات والمعرفة",
                "" + know.size + " سؤال • " + kp + " نقاط للإجابة الصح", NAVY_T))
            know.forEachIndexed { i, m ->
                val r = autoRight(i)
                val team = if (r) Store.rightTeam else Store.leftTeam
                kb.add(SQ(m, team, r, 0, kp, "سؤال " + (i + 1) + " من " + know.size, false, navy))
                kb.add(SA(m, kp, team, r, false, false, gold))
            }
            blocks.add("المعلومات والمعرفة" to kb)
        }

        val what = qsOf("ما هذا؟")
        if (what.isNotEmpty()) {
            val wp = secPtsOf("ما هذا؟", 10)
            val wb = ArrayList<Slide>()
            wb.add(SIntro("help", labelOf("ما هذا؟"), "ما هذا؟",
                "لغز أو صورة • " + timerOf("ما هذا؟", 10) + " ثواني • " + wp + " نقاط", NAVY_T))
            what.forEachIndexed { i, m ->
                val r = autoRight(i)
                val team = if (r) Store.rightTeam else Store.leftTeam
                wb.add(SQ(m, team, r, timerOf("ما هذا؟", 10), wp,
                    "سؤال " + (i + 1) + " من " + what.size, false, teal))
                wb.add(SA(m, wp, team, r, false, false, teal))
            }
            blocks.add("ما هذا؟" to wb)
        }

        val pen = qsOf("ضربات الجزاء")
        if (pen.isNotEmpty()) {
            val pp = secPtsOf("ضربات الجزاء", 10)
            val pb = ArrayList<Slide>()
            pb.add(SIntro("ball", labelOf("ضربات الجزاء"), "ضربات الجزاء",
                "أسرع ضغطة على الزرار • " + pen.size + " أسئلة • " + pp + " نقاط", MAROON_T))
            pen.forEachIndexed { i, m ->
                pb.add(SQ(m, null, null, timerOf("ضربات الجزاء", 10), pp,
                    "ركلة " + (i + 1) + " من " + pen.size, true, maroon))
                pb.add(SA(m, pp, null, null, true, true, gold))
            }
            pb.add(SBonus("مكافأة فقرة ضربات الجزاء", MAROON_T))
            pb.add(SScore("بعد ضربات الجزاء"))
            blocks.add("ضربات الجزاء" to pb)
        }

        val press = qsOf("تحت الضغط")
        if (press.isNotEmpty()) {
            val secs = secOf("تحت الضغط")?.timerTotal?.takeIf { it > 0 } ?: 60
            val prp = secPtsOf("تحت الضغط", 5)
            val pb = ArrayList<Slide>()
            pb.add(SIntro("timer", labelOf("تحت الضغط"), "تحت الضغط",
                "سؤال من كل مادة • " + secs + " ثانية للإجابة على الجميع • " + prp + " نقاط", NAVY_T))
            pb.add(SPress(press, secs))
            pb.add(SPressAns(press, prp))
            pb.add(SBonus("مكافأة فقرة تحت الضغط", NAVY_T))
            pb.add(SScore("بعد فقرة تحت الضغط"))
            blocks.add("تحت الضغط" to pb)
        }

        if (qsOf("عجلة الحظ").isNotEmpty()) {
            blocks.add("عجلة الحظ" to listOf(
                SIntro("refresh", labelOf("عجلة الحظ"), "عجلة الحظ",
                    "اختار المجال ورقم السؤال • " + timerOf("عجلة الحظ", 15) + " ثانية • " +
                        secPtsOf("عجلة الحظ", 20) + " نقطة", NAVY_T),
                SWheelPick()))
        }

        /* رصّ الفقرات + فاصل شعار كامل بين كل فقرة واللي بعدها */
        blocks.forEachIndexed { i, (_, block) ->
            slides.addAll(block)
            val next = blocks.getOrNull(i + 1)?.first ?: "النتيجة النهائية"
            slides.add(SLogoBreak(next, speedBreak = i == 0 && speed.isNotEmpty()))
        }

        slides.add(SFinal())
        finalIdx = slides.size - 1
    }

    private fun wheelQs(display: String): List<MatchItem> {
        val real = Store.realSubject(display)
        val all = Store.matchItems(match.id).filter { key(it.section) == key("عجلة الحظ") && it.subject == real }
        return if (display == Store.MENTAL) all.filter { it.domain == Store.MENTAL }
        else all.filter { it.domain != Store.MENTAL }
    }

    private val wheelTimer: Int
        get() = Store.sections.find { key(it.name) == key("عجلة الحظ") }?.timerPerQ?.takeIf { it > 0 } ?: 15

    /* ================= العرض ================= */
    private fun show(i: Int) {
        idx = i
        val s = slides.getOrNull(i) ?: run { finish(); return }
        pageNo.text = (i + 1).toString() + " / " + slides.size
        undoWrap?.visibility = if (lastAward != null && s !is SFinal) View.VISIBLE else View.INVISIBLE
        progFill.post {
            progFill.pivotX = progFill.width.toFloat()
            progFill.animate().scaleX((i + 1f) / slides.size).setDuration(450).start()
        }
        render(s)
        /* ✨ كل شريحة تدخل بهدوء — مش قطع مفاجئ */
        content.alpha = 0f
        content.translationY = dpf(10).toFloat()
        content.animate().alpha(1f).translationY(0f)
            .setDuration(Motion.NORMAL).setInterpolator(DecelerateInterpolator()).start()
    }

    /* 🎵 موسيقى كل فقرة — الأدمن بيختار الستايل لكل فقرة من لوحة الأدمن */
    /**
     * موسيقى مفصولة:
     * - شريحة السؤال / المقدمة / العجلة → ستايل + مستوى «السؤال» (هادئ، التايمر أعلى)
     * - شريحة الإجابة → ستايل + مستوى «الإجابة»
     */
    private fun sceneKeyOf(s: Slide): String = when (s) {
        is SIntro -> "intro"
        is SQ -> Store.sceneKey(s.m.section)
        is SA -> Store.sceneKey(s.m.section)
        is SPress -> Store.sceneKey(s.items.firstOrNull()?.section ?: "")
        is SPressAns -> Store.sceneKey(s.items.firstOrNull()?.section ?: "")
        is SWheelPick, is SWheelNum, is SWheelQA -> "wheel"
        is SBonus -> "bonus"
        is SScore -> "score"
        is SFinal -> "final"
        is SCover -> "intro"
        is SLogoBreak -> "intro"
    }
    private var curScene = ""

    /** موسيقى وقت السؤال: بتبدأ لما التايمر يبدأ (لو الأدمن حدد لها ملف أو ستايل) */
    private fun timeMusic() {
        if (!Store.showMusicOn || curScene.isEmpty()) return
        val sl = Store.sceneSlot(curScene, Store.ROLE_T)
        if (!sl.isSet()) return
        Sfx.fxGain = Store.fxVol
        Sfx.playScene(this, sl.path, sl.style, if (sl.vol >= 0f) sl.vol else Store.qMusicVol, Store.musicDurSec)
    }

    private fun applySectionMusic(s: Slide) {
        if (!Store.showMusicOn) {
            Sfx.pauseMusic()
            return
        }
        val isAnswer = s is SA || s is SPressAns
        Sfx.slotAnswer = isAnswer
        Sfx.fxGain = Store.fxVol
        curScene = sceneKeyOf(s)
        val role = if (isAnswer) Store.ROLE_A else Store.ROLE_Q
        val sl = Store.resolveSlot(curScene, role)
        if (sl != null) {
            val dv = if (isAnswer) Store.aMusicVol else Store.qMusicVol
            val ds = if (isAnswer) Store.aMusicStyle else Store.qMusicStyle
            Sfx.playScene(this, sl.path, if (sl.style >= 0) sl.style else ds,
                if (sl.vol >= 0f) sl.vol else dv, Store.musicDurSec)
            return
        }
        Sfx.clearScene()
        val style = if (isAnswer) Store.aMusicStyle else Store.qMusicStyle
        val vol = if (isAnswer) Store.aMusicVol else Store.qMusicVol
        Sfx.setMusicVolume(vol)
        Sfx.setStyle(this, style)
        Sfx.autoStopSec = Store.musicDurSec
        Sfx.startMusic(this)
    }

    /* ⭐ نقاط الفقرة من إعدادات الأدمن — 0 = الافتراضي */
    private fun secPtsOf(name: String, def: Int): Int {
        val s = Store.sections.find { key(it.name) == key(name) }
        return if (s != null && s.pts > 0) s.pts else def
    }

    private fun renderDynamic(s: Slide) {
        pageNo.text = "عجلة الحظ"
        render(s)
    }

    private fun clearRunning() {
        ring?.stop(); ring = null
        pending.forEach { content.removeCallbacks(it) }; pending.clear()
        confetti?.let { root.removeView(it) }; confetti = null
    }

    private fun later(ms: Long, r: () -> Unit) {
        val run = Runnable { r() }
        pending.add(run); content.postDelayed(run, ms)
    }

    /**
     * 📐 صفحة العرض: جسم قابل للتمرير + أزرار ثابتة تحت.
     * كانت المشكلة إن أي شريحة فيها عناصر كتير كانت بتطلع بره الشاشة في الوضع الأفقي،
     * فزر «التالي» أو «يلا نبدأ» يختفي ويبقى العرض واقف. الحل ده يضمن إن كل زر متاح دائمًا.
     */
    private fun page(body: View, footer: View? = null, footerLp: LinearLayout.LayoutParams? = null) {
        val sc = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            clipToPadding = false
            addView(body, FrameLayout.LayoutParams(M, W))
        }
        content.addView(sc, lp(w = M, h = 0, weight = 1f))
        footer?.let { content.addView(it, footerLp ?: lp(w = M, t = 6)) }
    }

    private fun render(s: Slide) {
        clearRunning()
        content.removeAllViews()
        content.setOnClickListener(null)
        updateScoreBar(false)
        applySectionMusic(s)
        val th = when (s) {
            is SIntro -> s.th
            is SQ -> CREAM_T
            is SA -> if (s.maroonTheme) MAROON_T else NAVY_T
            is SPress -> CREAM_T
            is SWheelQA -> CREAM_T
            is SBonus -> s.th
            is SCover -> NAVY_T
            is SLogoBreak -> NAVY_T
            else -> NAVY_T
        }
        root.background = vgrad(th.top, th.bottom)
        frame.setMode(th.cream)
        floatLogo.alpha = 1f

        when (s) {
            is SIntro -> { Sfx.stinger(); showIntro(s) }
            is SQ -> { Sfx.whoosh(); showQuestion(s) }
            is SA -> showAnswer(s)
            is SPress -> showPress(s)
            is SPressAns -> showPressAns(s)
            is SWheelPick -> showWheelPick()
            is SWheelNum -> showWheelNum(s)
            is SWheelQA -> { Sfx.whoosh(); showWheelQA(s) }
            is SBonus -> showBonus(s)
            is SScore -> showScore(s)
            is SFinal -> showFinal()
            is SCover -> showCover()
            is SLogoBreak -> showLogoBreak(s)
        }
    }

    private fun next() = show(idx + 1)

    /* ↔️ إعادة نفس السؤال للفريق التاني بمؤقت جديد (وبيظبط شريحة الإجابة اللي بعدها) */
    private fun reaskOther(s: SQ) {
        val cur = s.isRight
        if (cur != null) {
            s.isRight = !cur
            s.team = if (s.isRight == true) Store.rightTeam else Store.leftTeam
            val nxt = slides.getOrNull(idx + 1)
            if (nxt is SA && !nxt.starter && nxt.m == s.m) {
                nxt.isRight = s.isRight; nxt.team = s.team
            }
        }
        Sfx.whoosh()
        show(idx)
    }

    /* ⚡ بعد سؤال السرعة: نعيد بناء الشرائح عشان الفريق اللي بدأ ياخد أول سؤال،
       وبعدها ننتقل لفاصل الشعار اللي بين الفقرة الأولى والتانية */
    private fun startAfterSpeed() {
        buildSlides()
        val br = slides.indexOfFirst { it is SLogoBreak }
        show(if (br >= 0) br else 0)
    }

    private var shownR = 0
    private var shownL = 0
    private fun updateScoreBar(anim: Boolean) {
        if (anim) {
            /* ✨ الأرقام بتعدّ لفوق/لتحت بنعومة بدل ما تقفز مرة واحدة */
            scoreR.countTo(shownR, Store.rightScore)
            scoreL.countTo(shownL, Store.leftScore)
            if (Store.rightScore != shownR) scoreR.pop()
            if (Store.leftScore != shownL) scoreL.pop()
        } else {
            scoreR.text = Store.rightScore.toString()
            scoreL.text = Store.leftScore.toString()
        }
        shownR = Store.rightScore; shownL = Store.leftScore
    }

    /* نقاط بتطير فوق الشاشة */
    private fun fly(text: String, isRight: Boolean) {
        val t = tv(text, 30f, true, Color.WHITE).apply {
            background = rounded(if (isRight) rightC else leftC, 99)
            setPadding(dp(22), dp(8), dp(22), dp(8)); elevation = dpf(16) }
        root.addView(t, FrameLayout.LayoutParams(W, W, Gravity.CENTER))
        t.scaleX = 0.4f; t.scaleY = 0.4f
        t.animate().scaleX(1.15f).scaleY(1.15f).translationY(-dpf(120)).alpha(0f)
            .setDuration(1000).setInterpolator(DecelerateInterpolator())
            .withEndAction { root.removeView(t) }.start()
        beep(true)
    }

    /* مين المتقدم دلوقتي: 1 يمين / 2 شمال / 0 تعادل */
    private fun leader(): Int = when {
        Store.rightScore > Store.leftScore -> 1
        Store.leftScore > Store.rightScore -> 2
        else -> 0
    }

    /* ⭐ التسجيل الموحّد: النقطة على الفريق + على السؤال (سجل الماتشات)
       + نقطة طايرة + تاج 👑 لما فريق ياخد الصدارة + وميض دهبي على رقم النقاط */
    private fun score(isRight: Boolean, pts: Int, q: String, sec: String, item: MatchItem? = null) {
        if (pts == 0) {
            MatchLog.logQ(applicationContext, match.id, q, sec, if (isRight) 1 else 2, 0)
            return
        }
        val before = leader()
        Store.addScore(isRight, pts)
        val after = leader()
        MatchLog.logQ(applicationContext, match.id, q, sec, if (isRight) 1 else 2, pts)
        lastAward = LastAward(isRight, pts, q, sec, item)
        undoWrap?.visibility = View.VISIBLE
        val tookLead = after != 0 && after == (if (isRight) 1 else 2) && before != after
        fly((if (tookLead) "+" else "+") + pts, isRight)
        updateScoreBar(true)
        if (pts > 0) screenFlash(0xFF2E8B57.toInt(), peak = 0.28f, hold = 900L, fade = 350L)
        if (tookLead) flash(if (after == 1) scoreR else scoreL)
    }

    /* ↩️ تراجع عن آخر نقطة: بيرجّع النقاط ويمسح سطرها من السجل ويرجع لشريحة الإجابة */
    private fun undoLastAward(item: MatchItem? = null) {
        val u = lastAward ?: run { toast("مفيش نقطة اتسجلت لسه"); return }
        if (item != null && u.item != item) return
        Store.addScore(u.isRight, -u.pts)
        MatchLog.undoQ(applicationContext, match.id, u.q)
        if (u.item != null) awarded.remove(u.item)
        lastAward = null
        undoWrap?.visibility = View.INVISIBLE
        updateScoreBar(true)
        if (resultRecorded) MatchLog.finalScore(applicationContext, match.id,
            Store.rightTeam, Store.leftTeam, Store.rightScore, Store.leftScore)
        Sfx.whoosh()
        toast("↩️ اتراجعت عن آخر نقطة — سجّلها للفريق الصح")
        if (u.item != null) {
            val target = slides.indexOfFirst { it is SA && !it.starter && it.m == u.item }
            if (target >= 0) { show(target); return }
        }
        show(idx)
    }

    /* وميض على رقم النقاط لما فريق ياخد الصدارة */
    private fun flash(sc: TextView) {
        sc.background = rounded(Color.WHITE, 99)
        sc.animate().scaleX(1.28f).scaleY(1.28f).setDuration(130)
            .withEndAction {
                sc.background = rounded(goldL, 99)
                sc.animate().scaleX(1f).scaleY(1f).setDuration(180).start()
            }.start()
    }

    private fun beep(good: Boolean) {
        val prev = Sfx.fxGain
        Sfx.fxGain = if (good) Store.fxVol else Store.timerVol
        if (good) Sfx.coin() else Sfx.tickUrgent()
        Sfx.fxGain = prev
    }


    /* ---------- أدوات تصميم ---------- */
    private fun subjLabel(m: MatchItem) = if (m.domain.isNotBlank()) m.domain else m.subject

    private fun iconCircle(kind: String, sizeDp: Int, fg: Int, bg: Int, ringColor: Int = 0, ringW: Int = 0): View {
        val f = FrameLayout(this)
        f.background = circle(bg, ringW, ringColor)
        val pad = (sizeDp * 0.22f).toInt()
        f.addView(ico(kind, fg, 2f), FrameLayout.LayoutParams(dp(sizeDp) - dp(pad) * 2, dp(sizeDp) - dp(pad) * 2, Gravity.CENTER))
        return f
    }

    /* بادج المادة (يمين) + عداد الأسئلة (شمال) */
    private fun metaRow(label: String, iconKind: String, pillColor: Int, cnt: String, onCream: Boolean): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(pillColor, 99); setPadding(dp(14), dp(5), dp(10), dp(5)); elevation = dpf(3) }
        pill.addView(tv(label, 13.5f, true, if (pillColor == gold) navyDeep else Color.WHITE).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            maxWidth = dp(220) }, lp(w = W, r = 8))
        pill.addView(ico(iconKind, if (pillColor == gold) navyDeep else Color.WHITE, 2.2f), lp(w = dp(18), h = dp(18)))
        row.addView(pill)
        row.addView(Space(this), lp(w = 0, weight = 1f))
        row.addView(tv(cnt, 12.5f, true, if (onCream) 0xE61B3564.toInt() else 0xF2E7C568.toInt()))
        return row
    }

    private fun qSize(text: String, hasOpts: Boolean): Float {
        val n = text.length
        val base = when { n <= 35 -> 30f; n <= 70 -> 26f; n <= 120 -> 22f; else -> 19f }
        val s = base * Store.showTextScale
        return if (hasOpts) s * 0.88f else s
    }

    private fun ansSize(text: String): Float {
        val base = if (text.length > 40) 24f else 32f
        return base * Store.showTextScale.coerceAtMost(1.5f)
    }

    /* ====== خيارات تفاعلية (اضغط على الاختيار مباشرة) ====== */
    private class McState(var who: Boolean?) {
        var done = false
        var otherTried = false
        val tried = HashSet<Int>()
        var repaint: (() -> Unit)? = null
    }

    private val awarded = java.util.IdentityHashMap<MatchItem, Int>()
    private var curGrid: OptGrid? = null

    private inner class OptGrid(val view: View) {
        val cells = ArrayList<LinearLayout>()
        val badges = ArrayList<TextView>()
        val labels = ArrayList<TextView>()
        val orig = ArrayList<Int>()
        var onPick: ((Int) -> Unit)? = null

        /* 1 صح • 2 غلط • 3 باهت */
        fun mark(j: Int, state: Int) {
            val i = orig.indexOf(j); if (i < 0) return
            val c = cells[i]; val b = badges[i]; val l = labels[i]
            when (state) {
                1 -> {
                    c.background = rounded(0xFFDDF3E4.toInt(), 16, 3, okGreen)
                    b.text = "✓"; b.background = circle(okGreen); l.setTextColor(0xFF1D5C3C.toInt())
                    c.animate().scaleX(1.03f).scaleY(1.03f).setDuration(180)
                        .withEndAction { c.animate().scaleX(1f).scaleY(1f).setDuration(160).start() }.start()
                }
                2 -> {
                    c.background = rounded(0xFFFBE1DE.toInt(), 16, 3, 0xFFC0392B.toInt())
                    b.text = "✕"; b.background = circle(0xFFC0392B.toInt()); l.setTextColor(0xFF8E1526.toInt())
                    c.shake()
                }
                3 -> c.alpha = 0.45f
            }
        }
    }

    private fun optionGrid(m: MatchItem): OptGrid {
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val og = OptGrid(grid)
        val list = m.opts.mapIndexed { i, o -> i to o }.filter { it.second.isNotBlank() }
        list.chunked(2).forEachIndexed { ri, pair ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            pair.forEach { (j, o) ->
                val c = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = rounded(0xFFFBF8EE.toInt(), 16, 2, 0x88C9A227.toInt())
                    elevation = dpf(2)
                    setPadding(dp(8), dp(8), dp(12), dp(8)) }
                val badge = tv(LET[j], 15f, true, Color.WHITE).apply {
                    gravity = Gravity.CENTER; background = circle(navy) }
                c.addView(badge, lp(w = dp(32), h = dp(32), r = 10))
                val lb = tv(o, if (o.length > 28) 14.5f else 17f, true, navy)
                c.addView(lb, lp(w = 0, weight = 1f))
                c.setOnClickListener { og.onPick?.invoke(j) }
                c.pressScale()
                og.cells.add(c); og.badges.add(badge); og.labels.add(lb); og.orig.add(j)
                row.addView(c, lp(w = 0, weight = 1f, l = 4, r = 4))
                /* ✨ الاختيارات بتنزل ورا بعضها بدل ما تظهر مرة واحدة — إحساس سينمائي */
                c.entrance(90L + 70L * og.orig.size, 26f)
            }
            if (pair.size == 1) row.addView(Space(this), lp(w = 0, weight = 1f))
            grid.addView(row, lp(w = M, t = if (ri == 0) 0 else 8))
        }
        return og
    }

    private fun questionCard(m: MatchItem, big: Boolean): View {
        curGrid = null
        val sc = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            isFillViewport = true }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.WHITE, 0xFFFDF8EA.toInt())).apply {
                cornerRadius = dpf(26); setStroke(dp(3), gold) }
            elevation = dpf(14)
            setPadding(dp(24), dp(10), dp(24), dp(16)) }

        /* زخرفة: خط — صليب — خط */
        val orn = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        orn.addView(View(this).apply { background = rounded(0x66C9A227, 99) }, lp(w = dp(70), h = dp(2)))
        orn.addView(ico("cross", gold, 2.6f), lp(w = dp(20), h = dp(22), l = 10, r = 10))
        orn.addView(View(this).apply { background = rounded(0x66C9A227, 99) }, lp(w = dp(70), h = dp(2)))
        card.addView(orn, lp(w = M))

        val img = if (m.image.isNotBlank()) File(filesDir, "qimg/" + m.image) else null
        val hasImg = img != null && img.exists()
        val hasOpts = m.type == "mc"
        val qt = tv(m.q, qSize(m.q, hasOpts) * (if (big) 1f else 0.9f), true, navy).apply {
            gravity = Gravity.CENTER; setLineSpacing(0f, 1.15f); setPadding(0, dp(6), 0, dp(8)) }

        if (hasImg) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val bmp = try {
                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeFile(img!!.absolutePath, o)
                var ss = 1
                while (maxOf(o.outWidth, o.outHeight) / ss > 1100) ss *= 2
                android.graphics.BitmapFactory.decodeFile(img.absolutePath,
                    android.graphics.BitmapFactory.Options().apply { inSampleSize = ss })
            } catch (_: Exception) { null }
            val iv = ImageView(this).apply {
                setImageBitmap(bmp); scaleType = ImageView.ScaleType.FIT_CENTER; adjustViewBounds = true
                background = rounded(0xFFF4F0E4.toInt(), 16, 2, 0x88C9A227.toInt()); setPadding(dp(6), dp(6), dp(6), dp(6)) }
            row.addView(qt, lp(w = 0, weight = 1f, l = 8))
            row.addView(iv, lp(w = 0, h = dp(150), weight = 1f, r = 8))
            card.addView(row, lp(w = M))
        } else {
            card.addView(qt, lp(w = M))
        }
        if (hasOpts) {
            val g = optionGrid(m); curGrid = g
            card.addView(g.view, lp(w = M, t = 6))
        } else card.addView(tv("..................................", 18f, true, 0x66C9A227)
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))
        sc.addView(card, FrameLayout.LayoutParams(M, M))
        return sc
    }

    private fun pickChip(name: String): TextView = tv(name, 13.5f, true, Color.WHITE).apply {
        gravity = Gravity.CENTER; setPadding(dp(14), dp(7), dp(14), dp(7)) }

    /* "مين جاوب؟" — يختار الفريق قبل الضغط على الاختيار */
    private fun teamPicker(st: McState, onCream: Boolean): LinearLayout {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(tv("مين جاوب؟", 12f, true, if (onCream) 0xFF8A6D1A.toInt() else goldL), lp(w = W, l = 8))
        val bR = pickChip(Store.rightTeam); val bL = pickChip(Store.leftTeam)
        fun paint() {
            val rOn = st.who == true; val lOn = st.who == false
            bR.background = rounded(if (rOn) rightC else 0x1AC0392B, 99, 2, rightC)
            bR.setTextColor(if (rOn) Color.WHITE else rightC)
            bL.background = rounded(if (lOn) leftC else 0x1A2A62C9, 99, 2, leftC)
            bL.setTextColor(if (lOn) Color.WHITE else leftC)
        }
        paint(); st.repaint = { paint() }
        bR.setOnClickListener { if (!st.done) { st.who = true; paint(); Sfx.coin() } }
        bL.setOnClickListener { if (!st.done) { st.who = false; paint(); Sfx.coin() } }
        bR.pressScale(); bL.pressScale()
        row.addView(bR, lp(w = W, l = 6)); row.addView(bL, lp(w = W, l = 6))
        return row
    }

    private fun smallBurst() {
        confetti?.let { root.removeView(it) }
        val cv = ConfettiView(this); confetti = cv
        root.addView(cv, FrameLayout.LayoutParams(M, M))
        cv.postDelayed({ root.removeView(cv); if (confetti === cv) confetti = null }, 2200)
    }

    private fun ansText(m: MatchItem): String =
        if (m.type == "mc") {
            val li = LET.getOrNull(m.c) ?: ""
            (if (li.isNotEmpty()) li + ")  " else "") + (m.opts.getOrNull(m.c) ?: "")
        } else m.answer

    /* ---------- 🎬 افتتاحية العرض ---------- */
    private fun showCover() {
        content.gravity = Gravity.CENTER
        val hasQ = Store.matchItems(match.id).isNotEmpty()
        /* 🔽 المحتوى كله داخل تمرير — عشان زر البدء يفضل ظاهر على أي شاشة */
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        val halo = FrameLayout(this)
        val glow = View(this).apply { background = circle(0x22C9A227) }
        halo.addView(glow, FrameLayout.LayoutParams(dp(112), dp(112), Gravity.CENTER))
        val dashed = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.TRANSPARENT)
                setStroke(dp(2), gold, dpf(8), dpf(6)) } }
        halo.addView(dashed, FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER))
        dashed.startAnimation(RotateAnimation(0f, 360f, Animation.RELATIVE_TO_SELF, 0.5f,
            Animation.RELATIVE_TO_SELF, 0.5f).apply {
            duration = 16000; repeatCount = Animation.INFINITE; interpolator = LinearInterpolator() })
        val logo = AppLogo.view(this, 72)
        logo.background = rounded(Color.WHITE, 99); logo.clipToOutline = true; logo.elevation = dpf(8)
        halo.addView(logo, FrameLayout.LayoutParams(dp(72), dp(72), Gravity.CENTER))
        col.addView(halo, lp(w = dp(112), h = dp(112)))
        glow.pulse(); logo.pulse()

        val comp = Store.settings.compName
        val season = Store.settings.seasonName
        val subLine = if (season.isNotBlank() && !comp.contains(season))
            "$season  •  العرض المباشر" else "العرض المباشر"
        col.addView(tv(comp, if (comp.length > 26) 13f else 15f, true, goldL)
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 8))
        col.addView(tv(subLine, 10.5f, false, 0xFFF7EFDC.toInt())
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))
        val motto = Store.settings.coverNote.trim()
        if (motto.isNotBlank())
            col.addView(tv(motto, 12f, true, goldL).apply {
                gravity = Gravity.CENTER; maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                background = rounded(0x22C9A227, 99)
                setPadding(dp(14), dp(5), dp(14), dp(5)) }, lp(w = W, t = 4).apply { gravity = Gravity.CENTER_HORIZONTAL })
        col.addView(tv(match.name, if (match.name.length > 20) 24f else 31f, true, Color.WHITE)
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 6))
        val stage = Store.stageById(match.stageId)?.name ?: ""
        if (stage.isNotBlank()) col.addView(tv("🏟 $stage", 12.5f, true, goldL)
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))

        val teams = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        teams.addView(coverTeam(Store.rightTeam, rightC, true), lp(w = 0, weight = 1f))
        val vs = FrameLayout(this)
        vs.addView(View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFFEFD89A.toInt())
                setStroke(dp(2), gold)
            }; elevation = dpf(8)
        }, FrameLayout.LayoutParams(dp(54), dp(54), Gravity.CENTER))
        vs.addView(tv("VS", 16f, true, navyDeep).apply {
            gravity = Gravity.CENTER; typeface = android.graphics.Typeface.create(appFont(), android.graphics.Typeface.BOLD)
        }, FrameLayout.LayoutParams(M, M, Gravity.CENTER))
        vs.addView(tv("✦", 10f, true, 0x99C9A227.toInt()).apply { gravity = Gravity.CENTER_HORIZONTAL or Gravity.TOP },
            FrameLayout.LayoutParams(W, W, Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(4) })
        teams.addView(vs, lp(w = dp(56), h = dp(56), l = 8, r = 8))
        teams.addView(coverTeam(Store.leftTeam, leftC, false), lp(w = 0, weight = 1f))
        col.addView(teams, lp(w = M, t = 12))
        teams.entrance(140L, 26f)

        if (training) col.addView(tv("🧪 وضع التدريب — النتيجة مش هتتسجل في السجل الرسمي",
            11.5f, true, goldL).apply { gravity = Gravity.CENTER }, lp(w = M, t = 8))

        val sc = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(col, FrameLayout.LayoutParams(M, W))
        }
        content.addView(sc, lp(w = M, h = 0, weight = 1f))

        /* ⚠️ لو الماتش مفيهوش أسئلة — نقولها بوضوح ونمنع البدء بدل ما يروح للنتيجة على طول */
        if (!hasQ) {
            content.addView(tv("⚠️ الماتش ده لسه مفيهوش أسئلة — ضيف أسئلة من لوحة الأدمن الأول",
                11.5f, true, 0xFFFFE0B2.toInt()).apply {
                gravity = Gravity.CENTER; background = rounded(0x33B03A2E, 12)
                setPadding(dp(10), dp(6), dp(10), dp(6))
            }, lp(w = M, t = 6))
        }

        /* زر البدء ثابت تحت — مش بيتأثر بطول المحتوى */
        content.addView(btn(if (hasQ) "ابدأ العرض ‹" else "مفيش أسئلة — راجع لوحة الأدمن",
            bg = if (hasQ) gold else 0x55FFFFFF, fg = if (hasQ) navyDeep else 0xFFF7EFDC.toInt(), r = 99) {
            if (!hasQ) {
                toast("الماتش ده لسه مفيهوش أسئلة — ضيف أسئلة من لوحة الأدمن الأول")
                return@btn
            }
            Sfx.stinger(); next()
        }, lp(w = dp(280), t = 8).apply { gravity = Gravity.CENTER_HORIZONTAL })
        content.addView(tv(if (hasQ) "أو دوس في أي مكان على الشاشة للبدء" else "الماتش محتاج سؤال واحد على الأقل",
            9.5f, false, 0x99F7EFDC.toInt())
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 4))

        /* لمسة سريعة: أي ضغطة على الغلاف تبدأ العرض */
        if (hasQ) {
            sc.setOnClickListener { Sfx.stinger(); next() }
            col.setOnClickListener { Sfx.stinger(); next() }
        }
    }

    private fun coverTeam(name: String, color: Int, isRight: Boolean): View {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(color, 0xFF0B1730.toInt())).apply {
                cornerRadius = dpf(20); setStroke(dp(2), 0xAAE7C568.toInt()) }
            elevation = dpf(8); setPadding(dp(10), dp(12), dp(10), dp(12))
        }
        c.addView(tv(name, if (name.length > 16) 14f else 18f, true, Color.WHITE)
            .apply { gravity = Gravity.CENTER; maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END }, lp(w = M))
        c.addView(tv(if (isRight) "الفريق الأيمن" else "الفريق الأيسر", 10f, false, 0xCCFFFFFF.toInt())
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))
        return c
    }

    /* ---------- 🖼 فاصل الشعار بين الفقرات ---------- */
    private fun showLogoBreak(s: SLogoBreak) {
        content.gravity = Gravity.CENTER
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        val halo = FrameLayout(this)
        val glow = View(this).apply { background = circle(0x2AC9A227) }
        halo.addView(glow, FrameLayout.LayoutParams(dp(150), dp(150), Gravity.CENTER))
        val dashed = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.TRANSPARENT)
                setStroke(dp(2), 0x88E7C568.toInt(), dpf(9), dpf(7)) } }
        halo.addView(dashed, FrameLayout.LayoutParams(dp(132), dp(132), Gravity.CENTER))
        dashed.startAnimation(RotateAnimation(0f, 360f, Animation.RELATIVE_TO_SELF, 0.5f,
            Animation.RELATIVE_TO_SELF, 0.5f).apply {
            duration = 22000; repeatCount = Animation.INFINITE; interpolator = LinearInterpolator() })
        val logo = AppLogo.view(this, 92)
        logo.background = rounded(Color.WHITE, 99); logo.clipToOutline = true; logo.elevation = dpf(10)
        halo.addView(logo, FrameLayout.LayoutParams(dp(94), dp(94), Gravity.CENTER))
        col.addView(halo, lp(w = dp(150), h = dp(150)))
        glow.pulse(); logo.pulse()

        col.addView(tv(Store.settings.compName,
            if (Store.settings.compName.length > 26) 13f else 15f, true, goldL)
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 4))
        col.addView(tv("✦  " + Store.settings.seasonName + "  ✦", 11f, false, 0xFFF7EFDC.toInt())
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))
        col.addView(tv(s.nextTitle, 26f, true, Color.WHITE)
            .apply { gravity = Gravity.CENTER; maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END }, lp(w = M, t = 8))

        /* نتيجة سريعة — الأدمن يشوف الوقوف قبل الفقرة الجاية */
        val scoreRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        scoreRow.addView(breakScore(Store.rightTeam, Store.rightScore, rightC), lp(w = 0, weight = 1f, r = 6))
        scoreRow.addView(breakScore(Store.leftTeam, Store.leftScore, leftC), lp(w = 0, weight = 1f, l = 6))
        col.addView(scoreRow, lp(w = M, t = 10))
        scoreRow.entrance(120L, 20f)

        /* الأزرار ثابتة تحت — مش بتتأثر بطول المحتوى */
        val foot = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        foot.addView(btn("التالي ‹", bg = gold, fg = navyDeep, r = 99) {
            Sfx.whoosh(); next()
        }, lp(w = dp(210)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        if (s.speedBreak) {
            foot.addView(chipBtn("⚡ تصحيح مين يبدأ المسابقة", bg = 0x33FFFFFF, fg = Color.WHITE) {
                val cur = speedStarterRight
                val curName = if (cur == true) Store.rightTeam else Store.leftTeam
                choiceDialog("مين يبدأ المسابقة؟",
                    "سؤال السرعة بيحدد مين يبدأ. الاختيار الحالي: $curName",
                    listOf(
                        ChoiceBtn(Store.rightTeam + (if (cur == true) "  ✓" else ""), rightC, Color.WHITE) {
                            speedStarterRight = true; buildSlides()
                            show(slides.indexOfFirst { it is SLogoBreak }.coerceAtLeast(0))
                            toast("⚡ " + Store.rightTeam + " هيبدأ الفقرات")
                        },
                        ChoiceBtn(Store.leftTeam + (if (cur == false) "  ✓" else ""), leftC, Color.WHITE) {
                            speedStarterRight = false; buildSlides()
                            show(slides.indexOfFirst { it is SLogoBreak }.coerceAtLeast(0))
                            toast("⚡ " + Store.leftTeam + " هيبدأ الفقرات")
                        }), "رجوع")
            }, lp(w = W, t = 6).apply { gravity = Gravity.CENTER_HORIZONTAL })
        }
        page(col, foot)
    }

    private fun breakScore(name: String, score: Int, color: Int): View {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(color, 0xFF0B1730.toInt())).apply {
                cornerRadius = dpf(16); setStroke(dp(1), 0x66E7C568.toInt()) }
            setPadding(dp(12), dp(7), dp(8), dp(7))
        }
        c.addView(tv(name, if (name.length > 14) 11.5f else 13f, true, Color.WHITE)
            .apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END },
            lp(w = 0, weight = 1f, r = 8))
        c.addView(tv(score.toString(), 19f, true, goldL).apply {
            gravity = Gravity.CENTER; background = rounded(0x33000000, 99)
            minWidth = dp(38); setPadding(dp(8), dp(2), dp(8), dp(2)) })
        return c
    }

    /* ---------- شريحة الفقرة ---------- */
    private fun showIntro(s: SIntro) {
        content.gravity = Gravity.CENTER
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL }
        col.addView(tv(s.label, 15f, true, goldL))
        col.addView(tv(s.title, if (s.title.length > 16) 30f else 38f, true, Color.WHITE)
            .apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(t = 2))
        col.addView(tv(s.sub, 14f, false, 0xFFF7EFDC.toInt())
            .apply { maxLines = 3; ellipsize = android.text.TextUtils.TruncateAt.END }, lp(t = 8))
        row.addView(col, lp(w = 0, weight = 1f))

        val halo = FrameLayout(this)
        val glow = View(this).apply { background = circle(0x26C9A227) }
        halo.addView(glow, FrameLayout.LayoutParams(dp(176), dp(176), Gravity.CENTER))
        val dashed = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.TRANSPARENT)
                setStroke(dp(2), gold, dpf(9), dpf(7)) } }
        halo.addView(dashed, FrameLayout.LayoutParams(dp(150), dp(150), Gravity.CENTER))
        dashed.startAnimation(RotateAnimation(0f, 360f, Animation.RELATIVE_TO_SELF, 0.5f,
            Animation.RELATIVE_TO_SELF, 0.5f).apply {
            duration = 18000; repeatCount = Animation.INFINITE; interpolator = LinearInterpolator() })
        val core = FrameLayout(this).apply { background = circle(0xFF1B2C50.toInt(), 3, gold); elevation = dpf(8) }
        core.addView(ico(s.icon, goldL, 1.8f), FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER))
        halo.addView(core, FrameLayout.LayoutParams(dp(118), dp(118), Gravity.CENTER))
        row.addView(halo, lp(w = dp(176), h = dp(176), l = 10))
        glow.pulse()

        page(row, btn("ابدأ ‹", bg = gold, fg = navyDeep, r = 99) { next() },
            lp(w = dp(210)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        col.entrance(80L, 30f)
        halo.pop(120L)
    }

    /* ---------- شريحة السؤال (كريمي) ---------- */
    private fun showQuestion(s: SQ) {
        content.gravity = Gravity.TOP
        val isSpeed = key(s.m.section) == key("سؤال السرعة")

        /* الكارت الأول عشان نعرف هل فيه اختيارات (بيحدد لو محتاجين نختار الفريق) */
        val card = questionCard(s.m, true)
        val grid = curGrid
        val isMc = s.m.type == "mc" && grid != null
        val needPick = isMc && s.isRight == null
        val st = McState(s.isRight)

        content.addView(metaRow(subjLabel(s.m), Ico.forSubject(subjLabel(s.m)), s.pill,
            s.cnt + " • " + (if (s.pts > 0) s.pts.toString() + " نقطة" else "بدون نقاط"), true),
            lp(w = M))

        /* 👥 اختيار «مين جاوب؟» بقى فوق الكارت — أوضح وأوسع من ما يكون محشور في شريط التايمر */
        if (needPick) content.addView(teamPicker(st, true), lp(w = M, t = 4))

        content.addView(card, lp(w = M, h = 0, weight = 1f, t = 6))
        card.entrance(80L, 34f)
        /* ✨ لحظة تشويق: وميض ذهبي خفيف + نبضة + الكارت يدخل بحجم أكبر شوية */
        content.post {
            screenFlash(0xFFC9A227.toInt(), peak = 0.10f, hold = 220L, fade = 260L)
            if (s.timer > 0) Sfx.heartbeat()
            card.scaleX = 0.94f; card.scaleY = 0.94f
            card.animate().scaleX(1f).scaleY(1f).setDuration(380)
                .setInterpolator(OvershootInterpolator(1.06f)).start()
        }

        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val rt = RingTimer(this, 58)
        val center = FrameLayout(this)
        val acts = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

        fun say(text: String, color: Int) {
            center.removeAllViews()
            val t = tv(text, 14f, true, Color.WHITE).apply {
                gravity = Gravity.CENTER; background = rounded(color, 99); elevation = dpf(4)
                maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(dp(12), dp(8), dp(12), dp(8)) }
            center.addView(t, FrameLayout.LayoutParams(M, W, Gravity.CENTER))
            t.pop()
        }
        fun reveal(label: String = "كشف الإجابة ‹"): View =
            btn(label, bg = navy, fg = Color.WHITE, r = 99) { show(idx + 1) }
        val reask = chipBtn("🔄 إعادة", bg = 0x221B3564, fg = navy) {
            Sfx.tick()
            val other = s.isRight?.let { if (it) Store.leftTeam else Store.rightTeam }
            val opts = ArrayList<ChoiceBtn>()
            opts.add(ChoiceBtn("نفس الوضع — مؤقت جديد", C.NAVY, Color.WHITE) { show(idx) })
            if (s.isRight != null)
                opts.add(ChoiceBtn("الفريق التاني: " + other, gold, navyDeep) { reaskOther(s) })
            else
                opts.add(ChoiceBtn("اختيار الفريق من جديد", gold, navyDeep) { show(idx) })
            choiceDialog("إعادة السؤال", "المؤقت هيبدأ من الأول — اختار مين يجاوب", opts, "إلغاء")
        }
        fun setActions(vararg v: View) {
            acts.removeAllViews()
            v.forEachIndexed { i, b -> acts.addView(b, lp(w = W, l = if (i == 0) 0 else 8)) }
        }
        fun timeOut() {
            if (st.done) return
            st.done = true
            screenFlash(0xFFB03A2E.toInt(), peak = 0.32f, hold = 1000L, fade = 350L)
            say("انتهى الوقت", maroon)
            setActions(reveal(), reask)
        }

        if (s.timer > 0) {
            ring = rt
            bar.addView(rt, lp(w = dp(58), h = dp(58)))
            rt.pop()
            rt.start(s.timer) { timeOut() }
        } else bar.addView(Space(this), lp(w = dp(58), h = dp(58)))

        /* الوسط: تنبيه الزرار / دور الفريق (اختيار الفريق بقى فوق الكارت) */
        if (!needPick) {
            if (s.bell) {
                val b = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                b.addView(ico("bell", maroon, 2.2f), lp(w = dp(20), h = dp(20), l = 4))
                b.addView(tv("أول من يضغط الزرار يجاوب", 12f, true, maroon)
                    .apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END },
                    lp(w = W, l = 6))
                center.addView(b, FrameLayout.LayoutParams(M, W, Gravity.CENTER)); b.pulse()
            } else if (s.team != null) {
                val r = s.isRight == true
                center.addView(tv("دور " + s.team, 13.5f, true, Color.WHITE).apply {
                    gravity = Gravity.CENTER
                    maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
                    background = rounded(if (r) rightC else leftC, 99); elevation = dpf(4)
                    setPadding(dp(12), dp(7), dp(12), dp(7)) }, FrameLayout.LayoutParams(M, W, Gravity.CENTER))
            }
        }
        bar.addView(center, lp(w = 0, weight = 1f, l = 8, r = 8))
        bar.addView(acts, lp(w = W))
        setActions(reveal(), reask)
        content.addView(bar, lp(w = M, t = 6))

        if (isMc && grid != null) grid.onPick = pick@{ j ->
            if (st.done || st.tried.contains(j)) return@pick
            val side = st.who
            if (side == null) { toast("اختار الفريق اللي جاوب الأول"); return@pick }
            st.done = true; rt.stop()
            val name = if (side) Store.rightTeam else Store.leftTeam
            Sfx.lockIn(); Sfx.drumroll(); say("تم تثبيت الإجابة ...", navy)
            later(1500) {
            if (j == s.m.c) {
                grid.mark(j, 1)
                (0..3).filter { it != j }.forEach { grid.mark(it, 3) }
                if (isSpeed) speedStarterRight = side
                score(side, s.pts, s.m.q, s.m.section, s.m)
                awarded[s.m] = if (side) 1 else 2
                Sfx.correct(); Sfx.applause(); smallBurst()
                screenFlash(0xFF2E8B57.toInt(), peak = 0.34f, hold = 1000L, fade = 350L)
                if (isSpeed)
                    say("⚡ فريق " + name + " جاوب الأول — هيبدأ المسابقة", okGreen)
                else
                    say("✓ فريق " + name + " جاوب صح" + (if (s.pts > 0) "  +" + s.pts else ""), okGreen)
                setActions(reveal("متابعة ‹"))
            } else {
                st.tried.add(j); grid.mark(j, 2); Sfx.wrong()
                screenFlash(0xFFB03A2E.toInt(), peak = 0.32f, hold = 1000L, fade = 350L)
                card.shake()
                say("✕ فريق " + name + " جاوب غلط", 0xFFB03A2E.toInt())
                if (!st.otherTried) {
                    val other = if (side) Store.leftTeam else Store.rightTeam
                    val steal = chipBtn("فريق " + other + " يجاوب", bg = if (side) leftC else rightC, fg = Color.WHITE) {
                        st.otherTried = true; st.who = !side; st.done = false; st.repaint?.invoke()
                        say("دور فريق " + other, if (side) leftC else rightC)
                        if (s.timer > 0) rt.start(s.timer) { timeOut() }
                        setActions(reveal(), reask)
                    }
                    setActions(steal, reveal(), reask)
                } else setActions(reveal(), reask)
            }
            }
        }
    }

    /* ---------- ⚡ سؤال السرعة: مين يبدأ؟ ---------- */
    private fun showSpeedStarter(s: SA) {
        content.gravity = Gravity.CENTER
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        col.addView(iconCircle("bolt", 64, goldL, 0xFF1B2C50.toInt(), gold, 3),
            lp(w = dp(64), h = dp(64)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        col.addView(tv("سؤال السرعة", 25f, true, goldL).apply { gravity = Gravity.CENTER },
            lp(w = M, t = 4))
        col.addView(tv("من غير نقاط — بيحدد مين يبدأ المسابقة", 12f, false, 0xFFF7EFDC.toInt())
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))

        val ans = ansText(s.m)
        col.addView(tv(ans, if (ans.length > 40) 17f else 22f, true, Color.WHITE).apply {
            gravity = Gravity.CENTER; background = rounded(navy, 18, 2, gold)
            maxLines = 3; ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(dp(18), dp(9), dp(18), dp(9)) }, lp(w = M, t = 10))

        val starter = speedStarterRight
        if (starter != null) {
            val nm = if (starter) Store.rightTeam else Store.leftTeam
            col.addView(tv("⚡ فريق $nm جاوب الأول — هيبدأ المسابقة", 15f, true, goldL)
                .apply { gravity = Gravity.CENTER; background = rounded(0x33C9A227, 99)
                    maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
                    setPadding(dp(16), dp(8), dp(16), dp(8)) }, lp(w = M, t = 10))
        } else {
            col.addView(tv("مين جاوب الأول؟ اضغط على الفريق", 13.5f, true, 0xFFF7EFDC.toInt())
                .apply { gravity = Gravity.CENTER }, lp(w = M, t = 10))
        }

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        row.addView(starterBtn(Store.rightTeam, true), lp(w = 0, weight = 1f, r = 6))
        row.addView(starterBtn(Store.leftTeam, false), lp(w = 0, weight = 1f, l = 6))
        col.addView(row, lp(w = M, t = 8))
        row.entrance(160L, 20f)

        /* الأزرار ثابتة تحت — مضمونة الظهور على أي شاشة */
        val foot = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        foot.addView(btn("يلا نبدأ ‹", bg = gold, fg = navyDeep, r = 99) {
            Sfx.stinger(); startAfterSpeed()
        }, lp(w = dp(230)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        foot.addView(chipBtn("مفيش حد جاوب — " + Store.rightTeam + " يبدأ ‹",
            bg = 0x33FFFFFF, fg = Color.WHITE) {
            speedStarterRight = true
            startAfterSpeed()
        }, lp(w = W, t = 6).apply { gravity = Gravity.CENTER_HORIZONTAL })
        page(col, foot)
    }

    private fun starterBtn(name: String, isRight: Boolean): View {
        val on = speedStarterRight == isRight
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(if (isRight) rightC else leftC, 0xFF0B1730.toInt())).apply {
                cornerRadius = dpf(18); setStroke(dp(if (on) 3 else 1),
                    if (on) goldL else 0x66FFFFFF.toInt()) }
            setPadding(dp(12), dp(11), dp(12), dp(11)); elevation = dpf(if (on) 8 else 3)
        }
        c.addView(tv((if (on) "⚡ " else "") + name, if (name.length > 14) 13f else 16f, true,
            if (on) goldL else Color.WHITE).apply { maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END }, lp(w = 0, weight = 1f))
        c.addView(tv(if (on) "يبدأ" else "اختار", 10.5f, true,
            if (on) goldL else 0xCCFFFFFF.toInt()).apply { background = rounded(0x33000000, 99)
            setPadding(dp(8), dp(3), dp(8), dp(3)) }, lp(w = W, l = 8))
        c.setOnClickListener {
            speedStarterRight = isRight; Sfx.coin(); Sfx.stinger()
            show(idx)
        }
        c.pressScale()
        return c
    }

    /* ---------- شريحة الإجابة ---------- */
    private fun showAnswer(s: SA) {
        if (s.starter) { showSpeedStarter(s); return }
        content.gravity = Gravity.CENTER_HORIZONTAL
        val th = if (s.maroonTheme) MAROON_T else NAVY_T
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        col.addView(metaRow(subjLabel(s.m), Ico.forSubject(subjLabel(s.m)), gold, "", false), lp(w = M))

        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val medal = FrameLayout(this)
        val halo = View(this).apply { background = circle(0x33E7C568) }
        medal.addView(halo, FrameLayout.LayoutParams(dp(58), dp(58), Gravity.CENTER))
        halo.pulse()
        val check = FrameLayout(this).apply { background = circle(goldL); elevation = dpf(6) }
        check.addView(ico("check", navyDeep, 3f), FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
        medal.addView(check, FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER))
        check.pop(40L)
        head.addView(medal, lp(w = dp(58), h = dp(58), l = 8))
        head.addView(tv("الإجابة الصحيحة", 24f, true, goldL), lp(w = W))
        col.addView(head, lp(w = M, t = 2))

        col.addView(tv(s.m.q, 12.5f, false, 0xCCF7EFDC.toInt()).apply {
            gravity = Gravity.CENTER; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
        }, lp(w = M, l = 40, r = 40))

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(th.card, 0xFF3A5A8C.toInt())).apply { cornerRadius = dpf(24); setStroke(dp(3), gold) }
            elevation = dpf(12)
            setPadding(dp(22), dp(12), dp(22), dp(12)) }
        if (s.m.type == "mc") {
            box.addView(tv(LET.getOrNull(s.m.c) ?: "", 24f, true, navyDeep).apply {
                gravity = Gravity.CENTER; background = circle(goldL) }, lp(w = dp(46), h = dp(46), l = 14))
        }
        val at = if (s.m.type == "mc") (s.m.opts.getOrNull(s.m.c) ?: "") else s.m.answer
        box.addView(tv(at, ansSize(at), true, Color.WHITE).apply {
            gravity = Gravity.CENTER; maxLines = 3; ellipsize = android.text.TextUtils.TruncateAt.END
        }, lp(w = W))
        col.addView(box, lp(w = M, t = 8))
        box.flipIn(140L)   /* ✨ الإجابة بتتقلب زي ورقة — دخول ثلاثي الأبعاد */

        /* الأزرار ثابتة تحت — الإجابة الطويلة بتسكرول والزر مايتقصش */
        val foot = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val got = awarded[s.m]
        if (got != null) {
            val nm = if (got == 1) Store.rightTeam else Store.leftTeam
            col.addView(tv("✓ فريق " + nm + " أخد النقط", 15f, true, Color.WHITE).apply {
                gravity = Gravity.CENTER; background = rounded(okGreen, 99)
                maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(dp(18), dp(8), dp(18), dp(8)) }, lp(w = M, t = 10))
            val gotRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            gotRow.addView(btn("متابعة ‹", bg = gold, fg = navyDeep, r = 99) { next() },
                lp(w = 0, weight = 1f, r = 5))
            gotRow.addView(chipBtn("↩️ تراجع", bg = 0x33FFFFFF, fg = Color.WHITE) {
                undoLastAward(s.m)
            }, lp(w = W, l = 5))
            foot.addView(gotRow, lp(w = M))
            page(col, foot)
            return
        }

        val awardRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        if (s.both) {
            val lbl = if (s.pts > 0) " +" + s.pts else " جاوب صح"
            awardRow.addView(award("● " + Store.rightTeam + lbl, true, s.pts, item = s.m) { next() }, lp(w = 0, weight = 1f, r = 6))
            awardRow.addView(award("● " + Store.leftTeam + lbl, false, s.pts, item = s.m) { next() }, lp(w = 0, weight = 1f, l = 6))
            foot.addView(awardRow, lp(w = M))
            foot.addView(chipBtn("مفيش حد جاوب — متابعة ‹", bg = 0x33FFFFFF, fg = Color.WHITE) { next() },
                lp(w = M, t = 6).apply { gravity = Gravity.CENTER_HORIZONTAL })
        } else {
            val r = s.isRight ?: true
            awardRow.addView(award("✓  صح +" + s.pts, r, s.pts, item = s.m) { next() }, lp(w = 0, weight = 1f, r = 6))
            awardRow.addView(award("✕  غلط", r, 0, neutral = true) { next() }, lp(w = 0, weight = 1f, l = 6))
            foot.addView(awardRow, lp(w = M))
            /* ↔️ تصحيح سريع: لو الفريق التاني هو اللي جاوب صح — نقطة ليه على طول */
            if (s.pts > 0) {
                val other = if (r) Store.leftTeam else Store.rightTeam
                foot.addView(chipBtn("↔ تصحيح: " + other + " +" + s.pts,
                    bg = 0x33FFFFFF, fg = Color.WHITE) {
                    score(!r, s.pts, s.m.q, s.m.section, s.m)
                    awarded[s.m] = if (!r) 1 else 2
                    next()
                }, lp(w = M, t = 6).apply { gravity = Gravity.CENTER_HORIZONTAL })
            }
            col.addView(tv("دور " + (s.team ?: ""), 12f, true, 0x99FFFFFF.toInt()).apply { gravity = Gravity.CENTER },
                lp(w = M, t = 10))
        }
        page(col, foot)
        awardRow.entrance(260L, 24f)
    }

    /* زرار منح النقاط — بيسجل النقطة على الفريق وعلى السؤال في سجل الماتشات */
    private fun award(label: String, isRight: Boolean, pts: Int, neutral: Boolean = false,
                      item: MatchItem? = null, secLabel: String = "", onDone: () -> Unit): View {
        val b = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = rounded(if (neutral) 0x33FFFFFF else if (isRight) rightC else leftC, 18,
                if (neutral) 1 else 0, 0x66FFFFFF)
            setPadding(dp(12), dp(13), dp(12), dp(13)); elevation = dpf(if (neutral) 0 else 6) }
        b.addView(tv(label, if (label.length > 20) 13f else 15f, true, Color.WHITE).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        b.setOnClickListener {
            if (!neutral) score(isRight, pts, item?.q ?: label, item?.section ?: secLabel, item)
            onDone()
        }
        b.pressScale()
        return b
    }

    /* ---------- 🕐 تحت الضغط: الأسئلة تنزل واحد ورا التاني والعداد ماشي ---------- */
    private fun showPress(s: SPress) {
        content.gravity = Gravity.CENTER
        /* مرحلة الاستعداد: دايرة 60 الكبيرة */
        val big = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val rt = RingTimer(this, 150).apply { idle(s.seconds) }
        big.addView(rt, lp(w = dp(150), h = dp(150)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        big.addView(tv("ثانية", 18f, true, goldL), lp(t = 2))
        big.addView(tv("سؤال من كل مادة • الأسئلة هتنزل تحت بعض بسرعة", 13f, false, 0xFFF7EFDC.toInt())
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 8))
        page(big, btn("ابدأ العدّاد ‹", bg = gold, fg = navyDeep, r = 99) { startPress(s) },
            lp(w = dp(220)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        root.background = vgrad(NAVY_T.top, NAVY_T.bottom); frame.setMode(false)
        rt.pop()
    }

    private fun startPress(s: SPress) {
        content.removeAllViews()
        root.background = vgrad(CREAM_T.top, CREAM_T.bottom); frame.setMode(true)
        content.gravity = Gravity.TOP

        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(0xFF9A6B14.toInt(), 99); setPadding(dp(14), dp(5), dp(10), dp(5)); elevation = dpf(3) }
        pill.addView(tv("تحت الضغط", 14f, true, Color.WHITE), lp(w = W, r = 8))
        pill.addView(ico("timer", Color.WHITE, 2.2f), lp(w = dp(18), h = dp(18)))
        head.addView(pill)
        head.addView(tv("   سؤال واحد من كل مادة", 12f, true, 0xAA1B3564.toInt()))
        head.addView(Space(this), lp(w = 0, weight = 1f))
        val rt = RingTimer(this, 58)
        ring = rt
        head.addView(rt, lp(w = dp(58), h = dp(58)))
        content.addView(head, lp(w = M))

        val sc = ScrollView(this).apply { isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER }
        val colsBox = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val colR = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val colL = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        colsBox.addView(colR, lp(w = 0, weight = 1f, r = 6))
        colsBox.addView(colL, lp(w = 0, weight = 1f, l = 6))
        sc.addView(colsBox, FrameLayout.LayoutParams(M, W))
        content.addView(sc, lp(w = M, h = 0, weight = 1f, t = 4))

        val foot = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        foot.addView(btn("كشف الإجابات ‹", bg = navy, fg = Color.WHITE, r = 99) { show(idx + 1) }, lp(w = dp(220)))
        content.addView(foot, lp(w = M, t = 6))

        /* الأسئلة بتظهر واحد ورا التاني */
        s.items.forEachIndexed { i, m ->
            val tile = pressTile(m, i + 1)
            (if (i % 2 == 0) colR else colL).addView(tile, lp(w = M, b = 7))
            tile.visibility = View.INVISIBLE
            later(350L + i * 650L) {
                tile.visibility = View.VISIBLE
                tile.alpha = 0f; tile.translationY = -dpf(26); tile.scaleX = 0.94f
                tile.animate().alpha(1f).translationY(0f).scaleX(1f).setDuration(380)
                    .setInterpolator(OvershootInterpolator(1.1f)).start()
                Sfx.whoosh()
            }
        }
        rt.start(s.seconds) { show(idx + 1) }
    }

    private fun pressTile(m: MatchItem, n: Int): View {
        val t = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.WHITE, 16, 2, 0x66C9A227); elevation = dpf(4)
            setPadding(dp(10), dp(8), dp(12), dp(8)) }
        t.addView(iconCircle(Ico.forSubject(subjLabel(m)), 40, goldL, navy), lp(w = dp(40), h = dp(40), r = 10))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(subjLabel(m), 10.5f, true, 0xFF8A6D1A.toInt()))
        col.addView(tv(m.q, if (m.q.length > 60) 13f else 15f, true, navy).apply { setLineSpacing(0f, 1.05f) }, lp(t = 1))
        t.addView(col, lp(w = 0, weight = 1f))
        t.addView(tv(n.toString(), 16f, true, 0x55C9A227.toInt()))
        return t
    }

    /* ---------- إجابات تحت الضغط: كل صف بيتنسب لفريق ---------- */
    private fun showPressAns(s: SPressAns) {
        content.gravity = Gravity.TOP
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(tv("إجابات تحت الضغط", 22f, true, goldL))
        head.addView(Space(this), lp(w = 0, weight = 1f))
        head.addView(tv("اضغط على الفريق اللي جاوب صح (+5)", 12f, false, 0xFFF7EFDC.toInt()))
        content.addView(head, lp(w = M))

        val sc = ScrollView(this).apply { isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        sc.addView(list, FrameLayout.LayoutParams(M, W))
        content.addView(sc, lp(w = M, h = 0, weight = 1f, t = 6))

        s.items.forEachIndexed { i, m ->
            var given = 0   // 0 لا أحد، 1 يمين، 2 شمال
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = rounded(0x26FFFFFF, 14, 1, 0x55C9A227); setPadding(dp(10), dp(6), dp(8), dp(6)) }
            row.addView(iconCircle(Ico.forSubject(subjLabel(m)), 34, goldL, 0xFF1B2C50.toInt(), gold, 2), lp(w = dp(34), h = dp(34), r = 10))
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(tv(m.q, 11.5f, false, 0xCCF7EFDC.toInt()).apply { maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END })
            col.addView(tv(ansText(m), 16f, true, Color.WHITE), lp(t = 1))
            row.addView(col, lp(w = 0, weight = 1f))

            val bR = tv(Store.rightTeam, 12f, true, Color.WHITE)
            val bL = tv(Store.leftTeam, 12f, true, Color.WHITE)
            fun paint() {
                bR.background = rounded(if (given == 1) rightC else 0x33FFFFFF, 99, 1, rightC)
                bL.background = rounded(if (given == 2) leftC else 0x33FFFFFF, 99, 1, leftC)
            }
            fun give(w: Int) {
                /* شيل النقطة من الفريق الأول (لو كان ماخدها) وحدّث سجله في السؤال */
                if (given == 1) {
                    Store.addScore(true, -s.pts)
                    MatchLog.logQ(applicationContext, match.id, m.q, "تحت الضغط", 0, 0)
                }
                if (given == 2) {
                    Store.addScore(false, -s.pts)
                    MatchLog.logQ(applicationContext, match.id, m.q, "تحت الضغط", 0, 0)
                }
                given = if (given == w) 0 else w
                if (given != 0) score(given == 1, s.pts, m.q, "تحت الضغط")
                else updateScoreBar(true)
                paint()
            }
            bR.setPadding(dp(14), dp(7), dp(14), dp(7)); bL.setPadding(dp(14), dp(7), dp(14), dp(7))
            bR.setOnClickListener { give(1) }; bL.setOnClickListener { give(2) }
            bR.pressScale(); bL.pressScale(); paint()
            row.addView(bR, lp(w = W, l = 6)); row.addView(bL, lp(w = W, l = 6))
            list.addView(row, lp(w = M, b = 6))
            row.entrance(60L * i, 22f)
        }
        content.addView(btn("متابعة ‹", bg = gold, fg = navyDeep, r = 99) { next() }, lp(w = dp(200), t = 6).apply {
            gravity = Gravity.CENTER_HORIZONTAL })
    }

    /* ---------- 🎡 عجلة الحظ ---------- */
    private fun showWheelPick() {
        content.gravity = Gravity.CENTER_VERTICAL
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        col.addView(tv("عجلة الحظ", 26f, true, goldL).apply { gravity = Gravity.CENTER }, lp(w = M))

        val subs = Store.wheelSubjects()
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val colR = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val colL = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val half = (subs.size + 1) / 2
        subs.forEachIndexed { i, sub -> (if (i < half) colR else colL).addView(wheelSubRow(sub), lp(w = M, b = 6)) }
        row.addView(colR, lp(w = 0, weight = 1f))

        val hub = FrameLayout(this)
        val ringV = View(this).apply { background = circle(0x22C9A227, 3, gold) }
        hub.addView(ringV, FrameLayout.LayoutParams(dp(132), dp(132), Gravity.CENTER))
        val logo = AppLogo.view(this, 96)
        logo.background = rounded(0xFFF7EFDC.toInt(), 99); logo.clipToOutline = true
        hub.addView(logo, FrameLayout.LayoutParams(dp(100), dp(100), Gravity.CENTER))
        ringV.pulse()
        row.addView(hub, lp(w = dp(140), h = dp(140), l = 10, r = 10))
        row.addView(colL, lp(w = 0, weight = 1f))
        col.addView(row, lp(w = M, t = 8))

        val doneN = usedWheel.size
        col.addView(tv("اختار المجال لتبدأ • اتلعب: " + doneN, 12f, false, 0xFFF7EFDC.toInt())
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 4))
        page(col, chipBtn("إنهاء فقرة العجلة ‹", bg = gold, fg = navyDeep) { next() },
            lp(w = W).apply { gravity = Gravity.CENTER_HORIZONTAL })
    }

    private fun wheelSubRow(subject: String): View {
        val total = wheelQs(subject).take(4).size
        val used = (0 until 4).count { usedWheel.contains(subject + "|" + it) }
        val done = total > 0 && used >= total
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(if (done) 0xFFDDE3EE.toInt() else Color.WHITE, 16, 1, 0x66C9A227)
            elevation = dpf(4); setPadding(dp(10), dp(6), dp(12), dp(6)); alpha = if (total == 0) 0.45f else 1f }
        r.addView(iconCircle(Ico.forSubject(subject), 34, goldL, navy), lp(w = dp(34), h = dp(34), r = 10))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(subject, 14f, true, navy))
        col.addView(tv(if (done) "خلصت" else "" + used + " من " + total + " اتلعبوا", 10f, false, 0xFF6E7890.toInt()))
        r.addView(col, lp(w = 0, weight = 1f))
        if (done) r.addView(ico("check", okGreen, 3f), lp(w = dp(18), h = dp(18)))
        if (total > 0 && !done) {
            r.pressScale(); r.setOnClickListener { renderDynamic(SWheelNum(subject)) }
        }
        return r
    }

    private fun showWheelNum(s: SWheelNum) {
        content.gravity = Gravity.CENTER
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        col.addView(iconCircle(Ico.forSubject(s.subject), 80, goldL, 0xFF1B2C50.toInt(), gold, 3),
            lp(w = dp(80), h = dp(80)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        col.addView(tv(s.subject, if (s.subject.length > 14) 26f else 32f, true, Color.WHITE)
            .apply { gravity = Gravity.CENTER; maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END }, lp(w = M, t = 4))
        col.addView(tv("اختار رقم السؤال", 13f, false, 0xFFF7EFDC.toInt()).apply { gravity = Gravity.CENTER },
            lp(w = M, t = 2))

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val qs = wheelQs(s.subject)
        qs.take(4).forEachIndexed { i, _ ->
            val used = usedWheel.contains(s.subject + "|" + i)
            val b = PTextView(this).apply {
                text = if (used) "✓" else (i + 1).toString()
                textSize = 26f; setTextColor(navyDeep); setTypeface(appFont(), Typeface.BOLD); gravity = Gravity.CENTER
                background = rounded(gold, 18); elevation = dpf(6); alpha = if (used) 0.35f else 1f }
            if (!used) {
                b.pressScale()
                b.setOnClickListener { renderDynamic(SWheelQA(qs[i], s.subject, i + 1, qs.size, wheelTimer)) }
            }
            row.addView(b, lp(w = 0, h = dp(64), weight = 1f, l = 6, r = 6))
            b.pop(60L * i)
        }
        col.addView(row, lp(w = M, t = 10))
        page(col, chipBtn("‹ العودة للعجلة", bg = 0x33FFFFFF, fg = Color.WHITE) { renderDynamic(SWheelPick()) },
            lp(w = dp(240)).apply { gravity = Gravity.CENTER_HORIZONTAL })
    }

    private fun showWheelQA(s: SWheelQA) {
        content.gravity = Gravity.TOP
        content.addView(metaRow(s.display, Ico.forSubject(s.display), navy, "سؤال " + s.num + " من " + s.total, true), lp(w = M))
        val card = questionCard(s.m, false)
        val grid = curGrid
        content.addView(card, lp(w = M, h = 0, weight = 1f, t = 6))
        card.entrance(60L, 30f)

        val st = McState(null)
        val isMc = s.m.type == "mc" && grid != null
        var revealed = false
        fun leave() { usedWheel.add(s.display + "|" + (s.num - 1)); renderDynamic(SWheelPick()) }

        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val rt = RingTimer(this, 52)
        val center = FrameLayout(this)
        val acts = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        fun say(text: String, color: Int) {
            center.removeAllViews()
            val t = tv(text, 14.5f, true, Color.WHITE).apply {
                gravity = Gravity.CENTER; background = rounded(color, 99); elevation = dpf(4)
                setPadding(dp(16), dp(8), dp(16), dp(8)) }
            center.addView(t, FrameLayout.LayoutParams(W, W, Gravity.CENTER)); t.pop()
        }
        fun setActions(vararg v: View) {
            acts.removeAllViews()
            v.forEachIndexed { i, b -> acts.addView(b, lp(w = W, l = if (i == 0) 0 else 8)) }
        }
        fun back() = chipBtn("‹ للأرقام", bg = 0x22000000, fg = navy) { renderDynamic(SWheelNum(s.display)) }

        /* كشف الإجابة: للأسئلة المكتوبة بيظهر الصندوق + أزرار النقط */
        fun reveal() {
            if (revealed) return
            revealed = true; st.done = true; rt.stop()
            val wpts = secPtsOf("عجلة الحظ", 20)
            if (isMc && grid != null) {
                grid.mark(s.m.c, 1)
                setActions(btn("متابعة ‹", bg = navy, fg = Color.WHITE, r = 99) { leave() })
                return
            }
            val ansBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(navy, 18, 2, gold); setPadding(dp(14), dp(10), dp(14), dp(10)); elevation = dpf(6) }
            val ans = ansText(s.m)
            ansBox.addView(tv(ans, if (ans.length > 40) 18f else 24f, true, Color.WHITE).apply { gravity = Gravity.CENTER }, lp(w = M))
            content.addView(ansBox, content.childCount - 1, lp(w = M, t = 6)); ansBox.pop()
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(award("● " + Store.rightTeam + " +" + wpts, true, wpts, item = s.m) { leave() }, lp(w = 0, weight = 1f, r = 5))
            row.addView(award("● " + Store.leftTeam + " +" + wpts, false, wpts, item = s.m) { leave() }, lp(w = 0, weight = 1f, l = 5, r = 5))
            row.addView(chipBtn("بدون نقاط", bg = 0x33000000, fg = navy) { leave() })
            content.addView(row, content.childCount - 1, lp(w = M, t = 6)); row.entrance(0L, 16f)
            setActions(back())
        }
        fun timeOut() {
            if (st.done) return
            st.done = true; say("انتهى الوقت", maroon)
            setActions(btn("كشف الإجابة ‹", bg = navy, fg = Color.WHITE, r = 99) { reveal() })
        }

        if (s.timer > 0) {
            ring = rt
            bar.addView(rt, lp(w = dp(52), h = dp(52)))
            rt.start(s.timer) { timeOut() }
        } else bar.addView(Space(this), lp(w = dp(52)))
        bar.addView(Space(this), lp(w = 0, weight = 1f))
        if (isMc) center.addView(teamPicker(st, true), FrameLayout.LayoutParams(W, W, Gravity.CENTER))
        bar.addView(center, lp(w = W))
        bar.addView(Space(this), lp(w = 0, weight = 1f))
        bar.addView(acts, lp(w = W))
        setActions(btn("كشف الإجابة ‹", bg = navy, fg = Color.WHITE, r = 99) { reveal() }, back())
        content.addView(bar, lp(w = M, t = 6))

        if (isMc && grid != null) grid.onPick = pick@{ j ->
            if (st.done || st.tried.contains(j)) return@pick
            val side = st.who
            if (side == null) { toast("اختار الفريق اللي جاوب الأول"); return@pick }
            st.done = true; rt.stop()
            val name = if (side) Store.rightTeam else Store.leftTeam
            val wpts = secPtsOf("عجلة الحظ", 20)
            Sfx.lockIn(); Sfx.drumroll(); say("تم تثبيت الإجابة ...", navy)
            later(1500) {
            if (j == s.m.c) {
                grid.mark(j, 1); (0..3).filter { it != j }.forEach { grid.mark(it, 3) }
                score(side, wpts, s.m.q, "عجلة الحظ — " + s.display)
                Sfx.correct(); Sfx.applause(); smallBurst()
                say("✓ فريق " + name + " جاوب صح  +" + wpts, okGreen)
                setActions(btn("متابعة ‹", bg = navy, fg = Color.WHITE, r = 99) { leave() })
            } else {
                st.tried.add(j); grid.mark(j, 2); Sfx.wrong()
                say("✕ فريق " + name + " جاوب غلط", 0xFFB03A2E.toInt())
                val showBtn = btn("كشف الإجابة ‹", bg = navy, fg = Color.WHITE, r = 99) { reveal() }
                if (!st.otherTried) {
                    val other = if (side) Store.leftTeam else Store.rightTeam
                    val steal = chipBtn("فريق " + other + " يجاوب", bg = if (side) leftC else rightC, fg = Color.WHITE) {
                        st.otherTried = true; st.who = !side; st.done = false; st.repaint?.invoke()
                        say("دور فريق " + other, if (side) leftC else rightC)
                        if (s.timer > 0) rt.start(s.timer) { timeOut() }
                        setActions(btn("كشف الإجابة ‹", bg = navy, fg = Color.WHITE, r = 99) { reveal() })
                    }
                    setActions(steal, showBtn)
                } else setActions(showBtn)
            }
            }
        }
    }

    /* ---------- مكافأة ---------- */
    private fun showBonus(s: SBonus) {
        content.gravity = Gravity.CENTER
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        col.addView(iconCircle("flag", 68, goldL, 0xFF1B2C50.toInt(), gold, 3),
            lp(w = dp(68), h = dp(68)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        col.addView(tv("مكافأة الفقرة", 26f, true, goldL).apply { gravity = Gravity.CENTER }, lp(w = M, t = 4))
        col.addView(tv(s.sub, 13f, false, 0xFFF7EFDC.toInt()).apply { gravity = Gravity.CENTER },
            lp(w = M, t = 2))
        val foot = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        r.addView(award("🔴 " + Store.rightTeam + " +10", true, 10, secLabel = "مكافأة الفقرة") { next() }, lp(w = 0, weight = 1f, r = 6))
        r.addView(award("🔵 " + Store.leftTeam + " +10", false, 10, secLabel = "مكافأة الفقرة") { next() }, lp(w = 0, weight = 1f, l = 6))
        foot.addView(r, lp(w = M))
        foot.addView(chipBtn("تخطي المكافأة ‹", bg = 0x33FFFFFF, fg = Color.WHITE) { next() },
            lp(w = M, t = 6).apply { gravity = Gravity.CENTER_HORIZONTAL })
        page(col, foot)
    }

    /* ---------- لوحة النتيجة ---------- */
    private fun showScore(s: SScore) {
        content.gravity = Gravity.CENTER
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        col.addView(ico("trophy", goldL, 1.8f), lp(w = dp(44), h = dp(44)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        col.addView(tv("لوحة النتيجة", 26f, true, Color.WHITE).apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))
        col.addView(tv(s.sub, 12.5f, false, goldL).apply { gravity = Gravity.CENTER }, lp(w = M))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(teamCard(Store.rightTeam, Store.rightScore, Store.rightScore >= Store.leftScore, rightC), lp(w = 0, weight = 1f, r = 8))
        row.addView(teamCard(Store.leftTeam, Store.leftScore, Store.leftScore >= Store.rightScore, leftC), lp(w = 0, weight = 1f, l = 8))
        col.addView(row, lp(w = M, t = 10))
        page(col, btn("متابعة ‹", bg = gold, fg = navyDeep, r = 99) { next() },
            lp(w = dp(210)).apply { gravity = Gravity.CENTER_HORIZONTAL })
    }

    private fun countUp(tv: TextView, to: Int) {
        ValueAnimator.ofInt(0, to).apply {
            duration = if (to == 0) 1 else 900; interpolator = DecelerateInterpolator()
            addUpdateListener { tv.text = (it.animatedValue as Int).toString() }
        }.start()
    }

    private fun teamCard(name: String, score: Int, lead: Boolean, color: Int): View {
        val winning = lead && score > 0
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(color, 0xFF0B1730.toInt())).apply {
                cornerRadius = dpf(26)
                setStroke(dp(if (winning) 3 else 2), if (winning) goldL else 0x88FFFFFF.toInt()) }
            elevation = dpf(12); setPadding(dp(14), dp(16), dp(14), dp(16)) }
        c.addView(tv((if (winning) "👑 " else "") + name, if (name.length > 16) 17f else 22f, true,
            if (winning) goldL else Color.WHITE)
            .apply { gravity = Gravity.CENTER; maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END }, lp(w = M))
        c.addView(View(this).apply { background = rounded(0x66E7C568, 99) },
            lp(w = dp(70), h = dp(2), t = 6, b = 2).apply { gravity = Gravity.CENTER_HORIZONTAL })
        val num = tv("0", 68f, true, Color.WHITE).apply { gravity = Gravity.CENTER }
        c.addView(num, lp(w = M, t = 2))
        countUp(num, score)
        if (winning) num.glowPulse()
        c.pop()
        return c
    }

    /* ---------- النهاية ---------- */
    private fun showFinal() {
        content.gravity = Gravity.CENTER
        confetti = ConfettiView(this).also { root.addView(it, FrameLayout.LayoutParams(M, M)) }
        Sfx.fanfare(); later(900) { Sfx.applause() }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(2), dp(2), dp(2), dp(2))
        }
        val trophy = ico("trophy", goldL, 1.6f)
        col.addView(trophy, lp(w = dp(52), h = dp(52)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        trophy.pulse()
        col.addView(tv("النتيجة النهائية", 28f, true, Color.WHITE).apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))
        val winner = when {
            Store.rightScore > Store.leftScore -> Store.rightTeam
            Store.leftScore > Store.rightScore -> Store.leftTeam
            else -> ""
        }
        /* حفظ النتيجة في سجل الفرق (نظام الإقصاء) + سجل الماتشات (مين كسب كل سؤال)
           : درجات كل فريق + الفايز يكمل والخسران يتقفل */
        if (!resultRecorded) {
            resultRecorded = true
            if (!training) TeamsStore.recordResult(this, match.id, match.name,
                Store.rightTeam, Store.rightScore, Store.leftTeam, Store.leftScore)
            MatchLog.finalScore(this, match.id,
                Store.rightTeam, Store.leftTeam, Store.rightScore, Store.leftScore)
        }
        if (training) col.addView(tv("🧪 ماتش تدريبي — النتيجة ماتسجلتش في السجل الرسمي", 12f, true, goldL)
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))
        val winLine = if (winner.isNotEmpty()) "مبروك للفريق الفائز" else "تعادل جميل"
        val cheerLine = if (winner.isNotEmpty())
            "شغل رائع من الفريقين — ربنا يبارك في خدمتكم"
        else "روح رياضية تشرّف الفريقين — ربنا يبارك فيكم"
        col.addView(tv(winLine, 16.5f, true, goldL).apply {
            gravity = Gravity.CENTER
            background = rounded(0x22C9A227, 99)
            setPadding(dp(18), dp(5), dp(18), dp(5))
        }, lp(w = M, t = 4))
        col.addView(tv(cheerLine, 12f, false, 0xE6F7EFDC.toInt()).apply {
            gravity = Gravity.CENTER; maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        }, lp(w = M, t = 4))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(teamCard(Store.rightTeam, Store.rightScore, Store.rightScore >= Store.leftScore, rightC), lp(w = 0, weight = 1f, r = 8))
        row.addView(teamCard(Store.leftTeam, Store.leftScore, Store.leftScore >= Store.rightScore, leftC), lp(w = 0, weight = 1f, l = 8))
        col.addView(row, lp(w = M, t = 8))
        if (winner.isNotEmpty()) {
            val w = tv("الفائز: " + winner, if (winner.length > 18) 18f else 22f, true, goldL)
                .apply { gravity = Gravity.CENTER; maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END }
            col.addView(w, lp(w = M, t = 8)); w.pop(500L)
        }
        val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        btnRow.addView(btn("إعادة الماتش", bg = gold, fg = navyDeep, r = 99) {
            Store.resetScore(); shownR = 0; shownL = 0; resultRecorded = false
            speedStarterRight = null
            lastAward = null; undoWrap?.visibility = View.INVISIBLE
            if (!training) MatchLog.reset(this, match.id, match.name, Store.rightTeam, Store.leftTeam)
            buildSlides(); show(0) }, lp(w = dp(180), r = 8))
        btnRow.addView(chipBtn("سجل الماتش", bg = 0x33FFFFFF, fg = Color.WHITE) {
            startActivity(Intent(this, MatchHistoryActivity::class.java)) }, lp(r = 8))
        btnRow.addView(chipBtn("خروج", bg = 0x33FFFFFF, fg = Color.WHITE) {
            choiceDialog("إنهاء العرض", "هل تريد إنهاء العرض والخروج من الماتش؟ لن تُسجَّل النتيجة قبل نهاية الماتش.",
                listOf(ChoiceBtn("إنهاء والخروج", 0xFFB03A2E.toInt(), Color.WHITE) { finish() }), "متابعة العرض")
        })
        page(col, btnRow)
    }

    /* ================= عناصر مرسومة ================= */
    /** عدّاد دائري: قوس ذهبي بيخلص + رقم + نبض وصوت آخر ٣ ثواني */
    private inner class RingTimer(ctx: Context, sizeDp: Int) : View(ctx) {
        private var total = 10
        private var frac = 1f
        private var secs = 10
        private var canceled = false
        private var va: ValueAnimator? = null
        private val disk = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1B2C50.toInt() }
        private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0x33FFFFFF }
        private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = gold }
        private val pulse = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textAlign = Paint.Align.CENTER
            typeface = appFontBold() }

        init { setLayerType(View.LAYER_TYPE_SOFTWARE, null) }

        fun idle(seconds: Int) { total = seconds; secs = seconds; frac = 1f; invalidate() }

        fun start(seconds: Int, onEnd: () -> Unit) {
            va?.cancel(); canceled = false
            total = seconds; secs = seconds; frac = 1f
            timeMusic()
            va = ValueAnimator.ofFloat(1f, 0f).apply {
                duration = seconds * 1000L; interpolator = LinearInterpolator()
                addUpdateListener { a ->
                    frac = a.animatedValue as Float
                    val s = Math.ceil((frac * total).toDouble()).toInt()
                    if (s != secs) {
                        secs = s
                        /* 🔊 تكات آخر ١٠ ثواني — وبالضغط في آخر ٣ ثواني */
                        if (s in 1..10) {
                            if (s <= 3) { beep(false); pulseOnce() }
                            else {
                                val prev = Sfx.fxGain
                                Sfx.fxGain = Store.timerVol
                                Sfx.tick()
                                Sfx.fxGain = prev
                            }
                        }
                    }
                    invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationCancel(a: Animator) { canceled = true }
                    override fun onAnimationEnd(a: Animator) {
                        if (canceled) return
                        secs = 0; invalidate()
                        Sfx.timeUp()
                        onEnd()
                    }
                })
                start()
            }
        }

        fun stop() { canceled = true; va?.cancel() }

        private fun pulseOnce() {
            animate().scaleX(1.14f).scaleY(1.14f).setDuration(110)
                .withEndAction { animate().scaleX(1f).scaleY(1f).setDuration(170).start() }.start()
        }

        override fun onDraw(c: Canvas) {
            val s = minOf(width, height).toFloat()
            val sw = s * 0.1f
            track.strokeWidth = sw; arc.strokeWidth = sw
            val pad = sw / 2f + 1f
            c.drawCircle(width / 2f, height / 2f, s / 2f - 1f, disk)
            val r = RectF((width - s) / 2f + pad, (height - s) / 2f + pad, (width + s) / 2f - pad, (height + s) / 2f - pad)
            c.drawArc(r, 0f, 360f, false, track)
            val urgent = secs in 1..3
            val warn = secs in 1..10
            arc.color = if (urgent) 0xFFE5533D.toInt() else gold
            /* ✨ هالة ناعمة حوالين القوس + نبضة في آخر ١٠ ثواني (حمراء في آخر ٣) */
            arc.setShadowLayer(s * 0.11f, 0f, 0f, (arc.color and 0x00FFFFFF) or 0x88000000.toInt())
            if (warn) {
                pulse.strokeWidth = s * 0.030f
                pulse.color = if (urgent) 0x66FF6B5A else 0x44E7C568
                c.drawCircle(width / 2f, height / 2f, s / 2f + dpf(3) * (1f - frac), pulse)
            }
            c.drawArc(r, -90f, 360f * frac, false, arc)
            txt.textSize = s * 0.44f
            txt.color = if (urgent) 0xFFFFB3A6.toInt() else Color.WHITE
            c.drawText(secs.toString(), width / 2f, height / 2f + txt.textSize * 0.35f, txt)
        }
    }

    /** قصاصات ملونة للنهاية */
    private inner class ConfettiView(ctx: Context) : View(ctx) {
        private val n = 90
        private val x = FloatArray(n); private val y = FloatArray(n)
        private val vy = FloatArray(n); private val vx = FloatArray(n)
        private val rot = FloatArray(n); private val col = IntArray(n)
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rnd = java.util.Random()
        private val palette = intArrayOf(0xFFE7C568.toInt(), 0xFFC9A227.toInt(), 0xFFC0392B.toInt(),
            0xFF2A62C9.toInt(), 0xFF2E8B57.toInt(), 0xFFFFFFFF.toInt())
        private var ready = false

        private fun reset(i: Int, top: Boolean) {
            x[i] = rnd.nextFloat() * width
            y[i] = if (top) -rnd.nextFloat() * height * 0.6f else rnd.nextFloat() * height
            vy[i] = dpf(2) + rnd.nextFloat() * dpf(3)
            vx[i] = (rnd.nextFloat() - 0.5f) * dpf(2)
            rot[i] = rnd.nextFloat() * 360f
            col[i] = palette[rnd.nextInt(palette.size)]
        }

        override fun onDraw(c: Canvas) {
            if (!ready && width > 0) { for (i in 0 until n) reset(i, true); ready = true }
            if (!ready) return
            for (i in 0 until n) {
                x[i] += vx[i]; y[i] += vy[i]; rot[i] += 4f
                if (y[i] > height) reset(i, true)
                p.color = col[i]
                c.save(); c.rotate(rot[i], x[i], y[i])
                c.drawRect(x[i], y[i], x[i] + dpf(7), y[i] + dpf(11), p)
                c.restore()
            }
            postInvalidateOnAnimation()
        }
    }

    private inner class FrameView(ctx: Context) : View(ctx) {
        private var cream = false
        private val goldP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = gold }
        private val thinP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0x66C9A227 }
        private val navyP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0x331B3564 }
        private val deco = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = gold; strokeWidth = 3f }
        private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold }

        fun setMode(creamMode: Boolean) { cream = creamMode; invalidate() }

        /* 💡 إضاءة استوديو: أشعة سبوت لايت بتتحرك ببطء + إطار معتم حوالين الشاشة */
        private var t = 0f
        private val beam = Paint(Paint.ANTI_ALIAS_FLAG)
        private val beamPath = android.graphics.Path()
        private val vig = Paint()
        private val beamCols = intArrayOf(0xFFE7C568.toInt(), 0xFF5FA8FF.toInt(), 0xFFE7C568.toInt(), 0xFFFF7A7A.toInt())

        override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
            vig.shader = android.graphics.RadialGradient(w / 2f, h / 2f, maxOf(w, h) * 0.72f,
                0x00000000, 0x88000000.toInt(), android.graphics.Shader.TileMode.CLAMP)
        }

        private fun drawLights(c: Canvas, w: Float, h: Float) {
            t += 0.014f
            for (i in beamCols.indices) {
                val ox = w * (0.12f + 0.25f * i)
                val tx = ox + Math.sin((t + i * 1.9f).toDouble()).toFloat() * w * 0.14f
                val spread = w * 0.085f
                beamPath.reset()
                beamPath.moveTo(ox - dpf(6), 0f); beamPath.lineTo(ox + dpf(6), 0f)
                beamPath.lineTo(tx + spread, h); beamPath.lineTo(tx - spread, h); beamPath.close()
                val col = beamCols[i] and 0x00FFFFFF
                beam.shader = android.graphics.LinearGradient(ox, 0f, tx, h,
                    col or (0x30 shl 24), col, android.graphics.Shader.TileMode.CLAMP)
                c.drawPath(beamPath, beam)
            }
            c.drawRect(0f, 0f, w, h, vig)
        }

        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            if (!cream && w > 0f) { drawLights(c, w, h); postInvalidateDelayed(40) }
            val m = dp(10).toFloat()
            goldP.strokeWidth = dp(2).toFloat()
            c.drawRoundRect(m, m, w - m, h - m, dp(16).toFloat(), dp(16).toFloat(), goldP)
            val r = 28.toFloat()
            c.drawArc(m - r * 0.2f, m - r * 0.2f, m + r, m + r, 180f, 90f, false, deco)
            c.drawArc(w - m - r, m - r * 0.2f, w - m + r * 0.2f, m + r, 270f, 90f, false, deco)
            c.drawArc(m - r * 0.2f, h - m - r, m + r, h - m + r * 0.2f, 90f, 90f, false, deco)
            c.drawArc(w - m - r, h - m - r, w - m + r * 0.2f, h - m + r * 0.2f, 0f, 90f, false, deco)
            val i2 = m + dp(7).toFloat()
            val line = if (cream) navyP else thinP
            line.strokeWidth = dp(1).toFloat()
            c.drawRoundRect(i2, i2, w - i2, h - i2, dp(11).toFloat(), dp(11).toFloat(), line)
            c.drawCircle(m, m, dp(3).toFloat(), dot); c.drawCircle(w - m, m, dp(3).toFloat(), dot)
            c.drawCircle(m, h - m, dp(3).toFloat(), dot); c.drawCircle(w - m, h - m, dp(3).toFloat(), dot)
            /* اسم المسابقة أسفل الإطار */
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (cream) 0x881B3564.toInt() else 0x88E7C568.toInt(); textSize = dp(9).toFloat()
                textAlign = Paint.Align.CENTER; typeface = appFont() }
            c.drawText(Store.settings.compName, w / 2f, h - m - dp(2).toFloat(), tp)
        }
    }

    override fun onDestroy() {
        MatchLog.paused = false
        clearRunning()
        Sfx.release()
        super.onDestroy()
    }
}
