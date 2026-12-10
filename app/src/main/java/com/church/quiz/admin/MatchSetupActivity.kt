package com.church.quiz.admin

import android.animation.ValueAnimator
import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.church.quiz.common.*

/**
 * شاشة بداية العرض: اسم الفريقين (يمين / شمال) ثم عدّاد دائري كبير وبعده ينطلق العرض.
 * مصممة للبروجيكتور (أفقي).
 */
class MatchSetupActivity : FxActivity() {
    override val autoInsets = false

    private val gold = 0xFFC9A227.toInt()
    private val goldL = 0xFFE7C568.toInt()
    private val navyDeep = 0xFF0F2040.toInt()
    private val rightC = 0xFFC0392B.toInt()
    private val leftC = 0xFF2A62C9.toInt()

    private lateinit var match: MatchDef
    private lateinit var root: FrameLayout
    private var training = false
    private lateinit var formBox: FrameLayout
    private lateinit var cdBox: FrameLayout
    private lateinit var rightIn: EditText
    private lateinit var leftIn: EditText
    private lateinit var ring: CountRing
    private lateinit var cdRName: TextView
    private lateinit var cdLName: TextView
    private lateinit var cdLabel: TextView
    private var started = false
    private var anim: ValueAnimator? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        match = Store.matchById(intent.getStringExtra("matchId") ?: Session.matchId)
            ?: run { toast("افتح ماتش من صفحته الأول"); finish(); return }
        Session.matchId = match.id
        Sfx.loadMuted(this)

        root = FrameLayout(this)
        root.background = vgrad(0xFF0A1628.toInt(), 0xFF1D3A6B.toInt())
        root.addView(Particles(this), FrameLayout.LayoutParams(M, M))

        buildForm()
        buildCountdown()
        setContentView(root)
        immersive()
    }

    /* ═══════════════ الفورم ═══════════════ */
    private fun buildForm() {
        formBox = FrameLayout(this)
        val sc = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false; isFillViewport = true; overScrollMode = View.OVER_SCROLL_NEVER }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(30), dp(14), dp(30), dp(14)) }

        /* رأس: رجوع + لوجو + عنوان */
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val back = PTextView(this).apply {
            text = "→"; textSize = 20f; setTextColor(goldL); gravity = Gravity.CENTER
            background = rounded(0x22FFFFFF.toInt(), 99, 1, 0x60C9A227.toInt())
            setTypeface(appFont(), Typeface.BOLD) }
        back.setOnClickListener { finish() }; back.pressScale()
        head.addView(back, lp(w = dp(44), h = dp(44)))
        val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        mid.addView(tv("مسابقة عباقرة الكنيسة", 24f, true, goldL).apply { gravity = Gravity.CENTER }, lp(w = M))
        mid.addView(tv(Store.settings.seasonName + "  •  " + match.name +
            (Store.stages.firstOrNull { it.id == match.stageId }?.name?.let { "  •  مرحلة: " + it } ?: ""),
            12.5f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))
        head.addView(mid, lp(w = 0, weight = 1f))
        val logo = AppLogo.view(this, 52)
        logo.background = rounded(Color.WHITE, 99); logo.clipToOutline = true; logo.elevation = dpf(8)
        val lw = FrameLayout(this)
        val dash = View(this).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL; setColor(Color.TRANSPARENT)
                setStroke(dp(2), gold, dpf(7), dpf(5)) } }
        lw.addView(dash, FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER))
        dash.startAnimation(android.view.animation.RotateAnimation(0f, 360f,
            android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f, android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f).apply {
            duration = 14000; repeatCount = android.view.animation.Animation.INFINITE; interpolator = LinearInterpolator() })
        lw.addView(logo, FrameLayout.LayoutParams(dp(52), dp(52), Gravity.CENTER))
        head.addView(lw, lp(w = dp(64), h = dp(64)))
        col.addView(head, lp(w = M))
        head.entrance(0L, -24f)
        logo.pulse()

        col.addView(tv("اكتب اسم كل فريق وابدأ", 13.5f, false, 0xFFF7EFDC.toInt()).apply { gravity = Gravity.CENTER },
            lp(w = M, t = 10))

        /* الفريقين */
        val teams = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val prefs = getSharedPreferences("mqs_teams", Context.MODE_PRIVATE)
        /* الفرق المحفوظة على الماتش (من شاشة الماتشات — ⚔️ اختيار الفرق) بتتعبي لوحدها */
        val savedR = if (match.teamR.isNotBlank()) match.teamR else prefs.getString("r", "") ?: ""
        val savedL = if (match.teamL.isNotBlank()) match.teamL else prefs.getString("l", "") ?: ""
        val rCard = teamCard(rightC, "الفريق الأيمن", savedR, true)
        val lCard = teamCard(leftC, "الفريق الأيسر", savedL, false)
        rightIn = rCard.second; leftIn = lCard.second
        /* RTL: أول عنصر على اليمين */
        teams.addView(rCard.first, lp(w = 0, weight = 1f))
        val vs = PTextView(this).apply {
            text = "VS"; textSize = 20f; setTextColor(navyDeep); gravity = Gravity.CENTER
            setTypeface(appFont(), Typeface.BOLD)
            background = circle(goldL, 3, gold); elevation = dpf(10) }
        teams.addView(vs, lp(w = dp(58), h = dp(58), l = 6, r = 6))
        teams.addView(lCard.first, lp(w = 0, weight = 1f))
        col.addView(teams, lp(w = M, t = 14))
        rCard.first.entrance(120L, 30f); lCard.first.entrance(220L, 30f); vs.pop(320L)
        vs.pulse()

        val go = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = rounded(gold, 99); elevation = dpf(10)
            setPadding(dp(26), dp(12), dp(26), dp(12)) }
        go.addView(ico("play", navyDeep, 2.4f, true), lp(w = dp(20), h = dp(20), l = 8))
        go.addView(tv("ابدأ العرض", 18f, true, navyDeep), lp(w = W))
        go.setOnClickListener { startCountdown() }; go.pressScale()
        col.addView(go, lp(w = W, t = 16).apply { gravity = Gravity.CENTER_HORIZONTAL })
        go.entrance(420L, 30f)

        /* وضع التدريب — بروفة من غير تسجيل النتيجة في سجل الفرق والماتشات */
        val trainChip = tv("وضع التدريب: مقفول", 12.5f, true, goldL).apply {
            gravity = Gravity.CENTER
            background = rounded(0x14FFFFFF.toInt(), 99, 1, 0x40C9A227.toInt())
            setPadding(dp(16), dp(7), dp(16), dp(7)) }
        trainChip.setOnClickListener {
            training = !training
            trainChip.text = if (training) "وضع التدريب: شغّال — النتيجة لن تُسجَّل" else "وضع التدريب: مقفول"
            trainChip.setTextColor(if (training) Color.WHITE else goldL)
            trainChip.background = rounded(if (training) 0x55C9A227 else 0x14FFFFFF, 99, 1, 0x40C9A227.toInt())
            Sfx.go()
        }
        trainChip.pressScale()
        col.addView(trainChip, lp(w = W, t = 10).apply { gravity = Gravity.CENTER_HORIZONTAL })

        sc.addView(col, FrameLayout.LayoutParams(M, W))
        formBox.addView(sc, FrameLayout.LayoutParams(M, M))
        root.addView(formBox, FrameLayout.LayoutParams(M, M))
    }

    private fun teamCard(color: Int, title: String, saved: String, isRight: Boolean): Pair<LinearLayout, EditText> {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = rounded(0x22FFFFFF.toInt(), 22, 2, color); elevation = dpf(10)
            setPadding(dp(16), dp(14), dp(16), dp(16)) }
        val badge = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(color, 99); setPadding(dp(14), dp(5), dp(12), dp(5)) }
        badge.addView(ico("users", Color.WHITE, 2.2f), lp(w = dp(18), h = dp(18), l = 8))
        badge.addView(tv(title, 13.5f, true, Color.WHITE), lp(w = W))
        card.addView(badge, lp(w = W))
        val input = EditText(this).apply {
            hint = "اسم الفريق"; setText(saved)
            typeface = appFont(); textSize = 20f
            setTextColor(Color.WHITE); setHintTextColor(0x66FFFFFF.toInt())
            gravity = Gravity.CENTER; maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            background = rounded(0x22FFFFFF.toInt(), 14, 1, 0x40FFFFFF.toInt())
            setPadding(dp(12), dp(12), dp(12), dp(12)) }
        card.addView(input, lp(w = M, t = 12))
        /* ▼ قايمة الفرق المحفوظة — بتتفتح من هنا وبتتملي الخانة */
        val drop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = rounded(0x14FFFFFF.toInt(), 99, 1, 0x40C9A227.toInt())
            setPadding(dp(12), dp(6), dp(12), dp(6)) }
        drop.addView(tv("اختر من الفرق المحفوظة", 11.5f, true, goldL))
        drop.addView(PTextView(this).apply { text = "  ▼"; textSize = 9.5f; setTextColor(goldL) })
        drop.setOnClickListener { showTeamPicker(input) }
        drop.pressScale()
        card.addView(drop, lp(w = M, t = 8))
        return card to input
    }

    /* ═══ قايمة الفرق المحفوظة + القايمة المنسدلة ═══ */
    private fun savedTeams(): MutableList<String> {
        val s = getSharedPreferences("mqs_teams", Context.MODE_PRIVATE).getString("names", "") ?: ""
        return s.split("\n").filter { it.isNotBlank() }.toMutableList()
    }

    private fun rememberTeam(n: String) {
        val p = getSharedPreferences("mqs_teams", Context.MODE_PRIVATE)
        val list = savedTeams().filter { it != n }.toMutableList()
        list.add(0, n) /* الأحدث فوق */
        if (list.size > 24) list.subList(24, list.size).clear()
        p.edit().putString("names", list.joinToString("\n")).apply()
    }

    /* القايمة المنسدلة: كل اسم بيتحط مرة بيتسجل هنا، وفي كل ماتش بتختار من القايمة */
    private fun showTeamPicker(input: EditText) {
        /* تقسيمة المراحل: بنعرض فرق مرحلة الماتش ده بس — المستمرة 🔥 فوق */
        val stageName = Store.stages.firstOrNull { it.id == match.stageId }?.name ?: ""
        val teams = TeamsStore.byStage(this, match.stageId)
            .sortedWith(compareByDescending<TeamsStore.Team> { it.alive }.thenByDescending { it.pts })
        if (teams.isEmpty()) {
            toast(if (stageName.isEmpty())
                "لسه مفيش فرق محفوظة — ضيفهم من لوحة الأدمن ← الفرق، أو اكتب الاسم وهيتحفظ لوحده"
                else "مفيش فرق في مرحلة «" + stageName + "» — ضيفهم من لوحة الأدمن ← الفرق")
            return }
        val d = Dialog(this)
        d.setCanceledOnTouchOutside(true)

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xFF152A52.toInt(), 24, 2, gold)
            elevation = dpf(16)
            setPadding(dp(16), dp(16), dp(16), dp(14)) }

        box.addView(tv("اختر الفريق", 16.5f, true, goldL).apply { gravity = Gravity.CENTER }, lp(w = M))
        box.addView(tv(if (stageName.isEmpty()) "كل الفرق المحفوظة — أحدثهم فوق"
            else "فرق مرحلة «" + stageName + "» بس — المستمرة 🔥 فوق", 11f, false, C.CREAM)
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))

        val sc = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        teams.forEachIndexed { i, t ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = rounded(0x22FFFFFF.toInt(), 14, 1, 0x30C9A227.toInt())
                setPadding(dp(10), dp(8), dp(10), dp(8)) }
            row.addView(PTextView(this).apply {
                text = "🏆"; textSize = 14f; gravity = Gravity.CENTER
                background = circle(0x30C9A227.toInt(), 1, 0x60C9A227.toInt())
            }, lp(w = dp(34), h = dp(34), r = 10))
            row.addView(tv(t.name, 15.5f, true, Color.WHITE), lp(w = 0, weight = 1f))
            /* حالة الفريق في نظام الإقصاء: 🔥 مستمر / 💀 خسران */
            val alive = t.alive
            row.addView(PTextView(this).apply {
                text = if (alive) "مستمر" else "خسران"
                textSize = 10f; setTypeface(appFont(), Typeface.BOLD); setTextColor(Color.WHITE)
                background = rounded(if (alive) 0xFF2E8B57.toInt() else 0xFFB03A2E.toInt(), 99)
                setPadding(dp(8), dp(2), dp(8), dp(3))
            }, lp(w = W, l = 8))
            row.addView(PTextView(this).apply {
                text = "🗑"; textSize = 13.5f; setPadding(dp(8), dp(4), dp(2), dp(4))
                setOnClickListener {
                    /* مسح كامل: من القايمة ومن سجل الفرق (درجاته وتاريخه) */
                    TeamsStore.remove(this@MatchSetupActivity, t.name)
                    d.dismiss(); toast("الفريق اتشال من القايمة ومن سجل الفرق")
                } })
            row.setOnClickListener {
                if (!t.alive)
                    toast("«" + t.name + "» خسر قبل كده — اتأكد إنه مكمل في المسابقة")
                input.setText(t.name); Sfx.tick(); d.dismiss()
            }
            row.pressScale()
            col.addView(row, lp(w = M, t = if (i == 0) 12 else 7))
            row.entrance((60L * i).coerceAtMost(360L), 22f)
        }
        sc.addView(col, FrameLayout.LayoutParams(M, W))
        box.addView(sc, LinearLayout.LayoutParams(M, 0, 1f).apply { topMargin = dp(4) })

        d.setContentView(box)
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.window?.setLayout((resources.displayMetrics.widthPixels * 0.58f).toInt(),
            (resources.displayMetrics.heightPixels * 0.68f).toInt())
        d.show()
    }

    /* ═══════════════ العدّاد ═══════════════ */
    private fun buildCountdown() {
        cdBox = FrameLayout(this)
        cdBox.visibility = View.GONE

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(dp(30), dp(14), dp(30), dp(14)) }
        cdRName = tv("", 24f, true, Color.WHITE).apply {
            gravity = Gravity.CENTER; background = rounded(rightC, 22); elevation = dpf(10)
            setPadding(dp(14), dp(18), dp(14), dp(18)) }
        cdLName = tv("", 24f, true, Color.WHITE).apply {
            gravity = Gravity.CENTER; background = rounded(leftC, 22); elevation = dpf(10)
            setPadding(dp(14), dp(18), dp(14), dp(18)) }
        row.addView(cdRName, lp(w = 0, weight = 1f))

        val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        cdLabel = tv("استعدوا", 20f, true, goldL).apply { gravity = Gravity.CENTER }
        mid.addView(cdLabel, lp(w = M, b = 6))
        ring = CountRing(this)
        mid.addView(ring, lp(w = dp(210), h = dp(210)))
        mid.addView(tv("أسرع فريق يجاوب سؤال السرعة يبدأ", 12.5f, false, C.CREAM).apply { gravity = Gravity.CENTER },
            lp(w = M, t = 6))
        row.addView(mid, lp(w = dp(300), l = 10, r = 10))
        row.addView(cdLName, lp(w = 0, weight = 1f))

        cdBox.addView(row, FrameLayout.LayoutParams(M, M))
        root.addView(cdBox, FrameLayout.LayoutParams(M, M))
    }

    @Suppress("DEPRECATION")
    private fun immersive() {
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); if (hasFocus) immersive() }
    override fun onResume() { super.onResume(); Sfx.startMusic(this) }
    override fun onPause() { Sfx.pauseMusic(); super.onPause() }

    private fun startCountdown() {
        if (started) return
        val r = rightIn.text.toString().trim()
        val l = leftIn.text.toString().trim()
        if (r.isEmpty() || l.isEmpty()) { toast("اكتب اسمي الفريقين"); return }
        if (r == l) { toast("الاسمين لازم يكونوا مختلفين"); return }
        started = true
        getSharedPreferences("mqs_teams", Context.MODE_PRIVATE).edit().putString("r", r).putString("l", l).apply()
        rememberTeam(r); rememberTeam(l) /* الأسماء بتتسجل في قايمة الفرق للاختيار بعدين */
        Store.rightTeam = r; Store.leftTeam = l; Store.resetScore()
        (getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)
            ?.hideSoftInputFromWindow(rightIn.windowToken, 0)

        cdRName.text = r; cdLName.text = l
        formBox.animate().alpha(0f).setDuration(250).withEndAction {
            formBox.visibility = View.GONE
            cdBox.visibility = View.VISIBLE
            cdRName.entrance(0L, 40f); cdLName.entrance(120L, 40f)
            tick(5)
        }.start()
    }

    private fun tick(n: Int) {
        if (isFinishing) return
        if (n == 0) { go(); return }
        ring.setNumber(n.toString(), if (n <= 3) 0xFFFFB3A6.toInt() else Color.WHITE)
        ring.setDanger(n <= 3)
        ring.pop()
        Sfx.tick()
        anim?.cancel()
        anim = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 1000; interpolator = LinearInterpolator()
            addUpdateListener { ring.setFrac(it.animatedValue as Float) }
            start()
        }
        ring.postDelayed({ tick(n - 1) }, 1000)
    }

    private fun go() {
        ring.setFrac(1f); ring.setDanger(false)
        ring.setNumber("يلا!", goldL, 0.34f)
        ring.pop()
        cdLabel.text = "ابدأ"
        Sfx.go()
        root.addView(Burst(this), FrameLayout.LayoutParams(M, M))
        ring.postDelayed({
            if (isFinishing) return@postDelayed
            startActivity(Intent(this, MatchPlayActivity::class.java).putExtra("matchId", match.id)
                .putExtra("training", training))
            finish()
        }, 1100)
    }

    /* ═══════════════ عناصر مرسومة ═══════════════ */
    private inner class CountRing(ctx: Context) : View(ctx) {
        private var frac = 1f
        private var text = ""
        private var textColor = Color.WHITE
        private var scaleT = 0.46f
        private var danger = false
        private val disk = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF152A52.toInt() }
        private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22C9A227 }
        private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0x33FFFFFF }
        private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER; typeface = Typeface.create(appFont(), Typeface.BOLD) }

        fun setFrac(f: Float) { frac = f; invalidate() }
        fun setNumber(t: String, c: Int, scale: Float = 0.46f) { text = t; textColor = c; scaleT = scale; invalidate() }
        fun setDanger(d: Boolean) { danger = d; invalidate() }
        fun pop() {
            scaleX = 0.7f; scaleY = 0.7f
            animate().scaleX(1f).scaleY(1f).setDuration(420).setInterpolator(OvershootInterpolator(2f)).start()
        }

        override fun onDraw(c: Canvas) {
            val s = minOf(width, height).toFloat()
            val cx = width / 2f; val cy = height / 2f
            val sw = s * 0.07f
            c.drawCircle(cx, cy, s / 2f, glow)
            c.drawCircle(cx, cy, s / 2f - s * 0.04f, disk)
            track.strokeWidth = sw; arc.strokeWidth = sw
            arc.color = if (danger) 0xFFE5533D.toInt() else gold
            val pad = s * 0.04f + sw / 2f + 2f
            val r = RectF(cx - s / 2f + pad, cy - s / 2f + pad, cx + s / 2f - pad, cy + s / 2f - pad)
            c.drawArc(r, 0f, 360f, false, track)
            c.drawArc(r, -90f, 360f * frac, false, arc)
            tp.textSize = s * scaleT; tp.color = textColor
            c.drawText(text, cx, cy + tp.textSize * 0.35f, tp)
        }
    }

    /** نقاط ذهبية بتطلع ببطء في الخلفية */
    private inner class Particles(ctx: Context) : View(ctx) {
        private val n = 34
        private val x = FloatArray(n); private val y = FloatArray(n)
        private val sp = FloatArray(n); private val rd = FloatArray(n); private val al = IntArray(n)
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rnd = java.util.Random()
        private var ready = false

        private fun init(i: Int, anywhere: Boolean) {
            x[i] = rnd.nextFloat() * width
            y[i] = if (anywhere) rnd.nextFloat() * height else height + rnd.nextFloat() * 40f
            sp[i] = dpf(1) * (0.25f + rnd.nextFloat() * 0.6f)
            rd[i] = dpf(1) * (1.5f + rnd.nextFloat() * 3f)
            al[i] = 40 + rnd.nextInt(90)
        }

        override fun onDraw(c: Canvas) {
            if (!ready && width > 0) { for (i in 0 until n) init(i, true); ready = true }
            if (!ready) return
            for (i in 0 until n) {
                y[i] -= sp[i]
                if (y[i] < -10f) init(i, false)
                p.color = Color.argb(al[i], 231, 197, 104)
                c.drawCircle(x[i], y[i], rd[i], p)
            }
            postInvalidateOnAnimation()
        }
    }

    /** انفجار قصاصات عند "يلا!" */
    private inner class Burst(ctx: Context) : View(ctx) {
        private val n = 80
        private val x = FloatArray(n); private val y = FloatArray(n)
        private val vx = FloatArray(n); private val vy = FloatArray(n)
        private val col = IntArray(n); private val rot = FloatArray(n)
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val pal = intArrayOf(0xFFE7C568.toInt(), 0xFFC9A227.toInt(), 0xFFC0392B.toInt(),
            0xFF2A62C9.toInt(), 0xFFFFFFFF.toInt(), 0xFF2E8B57.toInt())
        private var ready = false
        private var life = 1f

        override fun onDraw(c: Canvas) {
            if (!ready && width > 0) {
                val rnd = java.util.Random()
                for (i in 0 until n) {
                    x[i] = width / 2f; y[i] = height / 2f
                    val a = rnd.nextDouble() * Math.PI * 2
                    val s = dpf(4) + rnd.nextFloat() * dpf(9)
                    vx[i] = (Math.cos(a) * s).toFloat(); vy[i] = (Math.sin(a) * s).toFloat() - dpf(3)
                    col[i] = pal[rnd.nextInt(pal.size)]; rot[i] = rnd.nextFloat() * 360f
                }
                ready = true
            }
            if (!ready) return
            life -= 0.014f
            if (life <= 0f) return
            for (i in 0 until n) {
                x[i] += vx[i]; y[i] += vy[i]; vy[i] += dpf(1) * 0.25f; vx[i] *= 0.985f; rot[i] += 7f
                p.color = col[i]; p.alpha = (255 * life).toInt().coerceIn(0, 255)
                c.save(); c.rotate(rot[i], x[i], y[i])
                c.drawRect(x[i], y[i], x[i] + dpf(7), y[i] + dpf(11), p)
                c.restore()
            }
            postInvalidateOnAnimation()
        }
    }

    override fun onDestroy() {
        anim?.cancel()
        super.onDestroy()
    }
}
