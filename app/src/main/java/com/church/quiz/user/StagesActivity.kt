package com.church.quiz.user

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.Animation
import android.view.animation.TranslateAnimation
import android.widget.*
import com.church.quiz.admin.AdminActivity
import com.church.quiz.admin.MatchHistoryActivity
import com.church.quiz.admin.MatchInspectorActivity
import com.church.quiz.common.*

/* ═══════════════════════════════════════════════════════════════════
   🛡 شاشة الأدمن الاحترافية — لوحة قيادة فخمة من أول سطر لآخر سطر
   • هيرو بلوحة إحصائيات حية: المراحل / الماتشات / الخدام بأرقام بتعد
     قدامك (countUp) على بلاطات زجاجية بإطار دهبي
   • أكورديون المراحل: كل مرحلة كارت بأيقونة متدرجة وعدد ماتشاتها
     وسؤالها الجاهز — تدوس عليها تنفتح ماتشاتها تحتها واختر ماتشك
   • شريط الأوامر: مركز الماتش (دهبي نابض) + الإدارة والفرق + السجل
   • فقرات الماتش بحلقات التقدم الدائرية + شارات الزملاء + الاحتفال
   • البوابة الذهبية (رمز الأدمن) بشاشة كاملة وكيبورد وقصاصات نجاح
   • نصوص رسمية مرتبة في كل الشاشة — وقاعدة العروض الأفقية محترمة:
     العنصر الممتد بـweight وكل الأخوات WRAP — مستحيل نص ينضغط لصفر
   ═══════════════════════════════════════════════════════════════════ */
class StagesActivity : FxActivity() {
    private var adminMode = false
    private lateinit var shell: FrameLayout

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        /* 🚪 تأكيد الخروج — الشاشة الرئيسية: تسجيل الخروج أو الخروج من البرنامج أو إلغاء */
        exitConfirmEnabled = true
        exitClosesApp = false
        exitActionLabel = "تسجيل الخروج"
        exitTitle = "تأكيد الخروج"
        exitMessage = "عايز تسيب جلستك؟ اختار تسجيل الخروج، أو اقفل البرنامج كلها."
        /* 👑 مارك مجدي = الأدمن الرئيسي في كل الأحوال —
           لو دخل بحساب فرعي بالغلط أو فضل من جلسة قديمة، بيرجع رئيسي على طول
           وعمره ما هيتحبس في وضع الفرعي من غير زرار اللوحة */
        if (Store.isMainAdmin(Session.name) && Session.adminRole.isNotBlank() && Session.adminRole != "root")
            Session.adminRole = "root"

        /* وضع الأدمن = الجلسة نفسها عندها صلاحية — الإكسترا لوحدها مش كفاية */
        adminMode = intent.getBooleanExtra("admin", false) && Session.adminRole.isNotBlank()

        /* 🚧 المراحل والماتشات للأدمن بس — الخادم له شاشة واحدة فيها كل حاجة */
        if (!Store.isAdminSession()) {
            startActivity(Intent(this, SubjectActivity::class.java))
            finish(); return
        }

        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        Sfx.loadMuted(this)

        shell = FrameLayout(this)
        rootScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF1B3564.toInt(), 0xFF2A4B85.toInt(), 0xFFE9EDF5.toInt()))
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            /* تدبيس تحت أكبر عشان زرار الأدمن الفرعي اللي تحت مايغطيش على آخر مرحلة */
            setPadding(dp(16), dp(24), dp(16), if (adminMode) dp(30) else dp(112)) }

        /* 👑 شريط وضع الأدمن — بيظهر بس لما تدخل بالرمز (رئيسي أو فرعي)
           + لمعة دهبية استقبال أول ما تفتح */
        if (adminMode) {
            val ab = adminBar()
            content.addView(ab, lp(w = M, b = 6))
            ab.postDelayed({ sparkBurst(ab, 24) }, 450)
        }

        /* ✦ الهيرو الاحترافي: لوجو بحلقة دهبية بتلف + ترحيب متوهج
           + لوحة إحصائيات حية (مراحل / ماتشات / خدام) بأرقام بتعد قدامك */
        content.addView(heroCard(), lp(w = M, t = 10, b = 12))

        /* ✦ أكورديون المراحل والماتشات — مربوط باللي الأدمن عاملها بجد */
        content.addView(stagesCard(), lp(w = M, b = 10))
        /* الأدمن الفرعي يكتب على جهازه — فيبعت أسئلته للأدمن الرئيسي */
        if (!Store.isRoot()) content.addView(btn("📤 إرسال أسئلتي إلى الأدمن", bg = C.GOLD, fg = C.NAVYD, r = 16) { SyncPackage.shareQuestions(this) }, lp(b = 10))

        rootScroll.addView(content)
        shell.addView(rootScroll, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        /* 👑 زرار الأدمن الوحيد — تحت خالص على الشمال: رمز الرئيسي = تدخل رئيسي بكل الصلاحيات،
           رمز حسابك الفرعي = تدخل فرعي — والبوابة الذهبية هي اللي بتفصل */
        if (!adminMode) {
            val adminFab = adminBtn()
            val pb = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END)
            pb.bottomMargin = dp(22); pb.marginEnd = dp(20)
            shell.addView(adminFab, pb)
            adminFab.entrance(300L, 60f)
        }

        setContentView(shell)
        content.entrance()
    }

    override fun onResume() {
        super.onResume()
        if (!Store.isRoot()) Cloud.autoServant(this, true)
        if (!ready) return
        /* راجع من الشاشات التانية؟ — الأكورديون والفقرات يتحديثوا لوحدهم */
        buildStages(cardAnim = false, rowAnim = false)
        rebuildDyn()
    }

    /* ═══ الهيرو الاحترافي — لوجو بحلقة دهبية بتلف + ترحيب متوهج
       + شارة المادة + لوحة إحصائيات حية بثلاث بلاطات زجاجية ═══ */
    private fun heroCard(): View {
        val boss = Store.isMainAdmin(Session.name) || Store.isRoot()
        val sub = Session.subject
        val h = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF1B3564.toInt(), 0xFF0F2040.toInt())).apply {
                cornerRadius = dpf(24); setStroke(dp(1), 0x59C9A227.toInt()) }
            elevation = dpf(8)
            setPadding(dp(18), dp(18), dp(18), dp(14)) }

        val hold = FrameLayout(this)
        val dash = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.TRANSPARENT)
                setStroke(dp(2), 0xFFC9A227.toInt(), dpf(7), dpf(5)) } }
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

        val hello = tv("مرحباً أ/ " + Session.name, 18f, true, C.PAPER)
            .apply { gravity = Gravity.CENTER }
        hello.glowPulse()
        hello.setOnLongClickListener { openGate(); true }
        h.addView(hello, lp(t = 10))

        val chipTxt = when {
            sub.isBlank() -> "لم يتم تحديد مادة بعد — اخترها من قائمة المواد"
            boss -> "المادة: $sub — صلاحية الدخول إلى كل المواد"
            else -> "المادة: $sub"
        }
        h.addView(TextView(this).apply {
            text = chipTxt; textSize = 12.5f; setTextColor(C.GOLDL)
            setTypeface(appFont(), Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(0x22FFFFFF.toInt()); cornerRadius = dpf(99)
                setStroke(dp(1), 0x80C9A227.toInt()) }
            setPadding(dp(16), dp(6), dp(16), dp(6)) }, lp(t = 10))

        /* ── لوحة الإحصائيات الحية: 3 بلاطات زجاجية — الأرقام بتعد من صفر ── */
        val tiles = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun tile(icon: String, from: Int, label: String): LinearLayout {
            val t = LinearLayout(this@StagesActivity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(0x1FFFFFFF.toInt()); cornerRadius = dpf(14)
                    setStroke(dp(1), 0x40C9A227.toInt()) }
                setPadding(dp(6), dp(9), dp(6), dp(8)) }
            t.addView(TextView(this@StagesActivity).apply {
                text = icon; textSize = 13f }, lp(w = W))
            val num = tv("0", 19f, true, C.GOLDL)
            t.addView(num, lp(w = W))
            t.addView(tv(label, 9.5f, false, 0xB3FFFFFF.toInt()).apply {
                gravity = Gravity.CENTER }, lp(w = W, t = 1))
            num.countUp(from, 950L)
            return t
        }
        tiles.addView(tile("🏁", Store.stages.size, "مرحلة"),
            lp(w = 0, weight = 1f, l = 3, r = 3))
        tiles.addView(tile("⚔️", Store.matches.size, "ماتش"),
            lp(w = 0, weight = 1f, l = 3, r = 3))
        tiles.addView(tile("🧑‍🤝‍🧑", Store.settings.servants.size, "خادم"),
            lp(w = 0, weight = 1f, l = 3, r = 3))
        h.addView(tiles, lp(w = M, t = 12))
        h.entrance(30L)
        return h
    }

    /* ═══ شريط وضع الأدمن — شريط نحيف أنيق (كبسولة) فوق الشاشة:
           الرئيسي 👑 = اسم الوضع + زرار ذهبي صغير للوحة • الفرعي 🛡 = اسمه واللوحة مقفولة ═══ */
    private fun adminBar(): View {
        /* الرئيسي = root + مارك مجدي في كل الأحوال (حتى لو حصل لخبطة جلسة) */
        val boss = Session.adminRole == "root" || Store.isMainAdmin(Session.name)
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xF21F3560.toInt(), 0xF2162749.toInt())).apply {
                cornerRadius = dpf(99)
                setStroke(dp(1), 0x59C9A227.toInt()) }
            elevation = dpf(4)
            setPadding(dp(16), dp(7), dp(7), dp(7)) }

        val badge = FrameLayout(this)
        badge.addView(View(this).apply {
            background = circle(0x33C9A227, 2, C.GOLD)
        }, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER))
        badge.addView(AppLogo.view(this, 37), FrameLayout.LayoutParams(dp(37), dp(37), Gravity.CENTER))
        badge.addView(TextView(this).apply {
            text = if (boss) "👑" else "🛡"
            textSize = 9f; gravity = Gravity.CENTER; background = circle(C.GOLD)
        }, FrameLayout.LayoutParams(dp(18), dp(18), Gravity.BOTTOM or Gravity.START))
        bar.addView(badge, lp(w = dp(46), h = dp(46), r = 8))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(if (boss) "وضع الأدمن الرئيسي"
            else "وضع الأدمن الفرعي — أ/ " + Session.adminRole, 13f, true, C.GOLDL))
        val permLine = if (boss) "صلاحيات كاملة — لوحة التحكم متاحة"
            else {
                val ps = Store.adminPermLabels()
                if (ps.isEmpty()) "لا توجد صلاحيات إضافية — لوحة التحكم للأدمن الرئيسي فقط"
                else "الصلاحيات: " + ps.joinToString("، ")
            }
        col.addView(tv(permLine, 9.5f, false, 0xA6FFFFFF.toInt()).apply { maxLines = 2 }, lp(t = 1))
        bar.addView(col, lp(w = 0, weight = 1f, l = 2))
        if (boss) {
            /* الرئيسي بس اللي له مفتاح اللوحة — الفرعي عمره ما يشوف الزرار أصلاً */
            bar.addView(btn("لوحة التحكم", bg = C.GOLD, fg = C.NAVYD, r = 99) {
                Sfx.go()
                startActivity(Intent(this, AdminActivity::class.java))
            })
            badge.pulse()
        }
        bar.entrance(0L, -16f)
        return bar
    }

    /* 👑 زرار الأدمن الوحيد — أحمر بإطار دهبي، لكل الناس، بيفتح البوابة الذهبية */
    private fun adminBtn(): View {
        val b = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFFE53935.toInt(), 0xFFB71C1C.toInt())).apply {
                cornerRadius = dpf(99)
                setStroke(dp(2), C.GOLD)
            }
            elevation = dpf(8)
            setPadding(dp(18), dp(10), dp(18), dp(10))
        }
        b.addView(TextView(this).apply { text = "👑"; textSize = 15f }, lp(w = W, r = 6))
        b.addView(tv("أدمن", 14f, true, Color.WHITE))
        b.pressScale()
        b.pulse()
        b.setOnClickListener {
            /* لو دخل بالرمز من قبل كذا في نفس الجلسة — يدخل على طول */
            if (Session.adminRole.isNotBlank()) enterAdmin(Session.adminRole)
            else openGate()
        }
        return b
    }

    /* ═══ البوابة الاحترافية: شاشة كاملة + لوجو متحرك + كيبورد بأصوات + قصاصات نجاح ═══ */
    private var gatePin = ""

    private fun openGate() {
        if (shell.findViewWithTag<View>("gate") != null) return
        gatePin = ""
        val accent = 0xFFC9A227.toInt()
        val accentL = 0xFFE7C568.toInt()

        val gate = FrameLayout(this).apply {
            tag = "gate"
            background = vgrad(0xF20D1628.toInt(), 0xF21D3A6B.toInt())
        }
        val card = LinearLayout(this).apply {
            tag = "gateCard"
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            background = rounded(0xFF152A52.toInt(), 30, 2, accent)
            elevation = dpf(20)
            setPadding(dp(22), dp(20), dp(22), dp(16))
        }

        /* اللوجو داخل حلقة دهبية بتلف */
        val hold = FrameLayout(this)
        val dash = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Color.TRANSPARENT)
                setStroke(dp(2), accent, dpf(7), dpf(5)) } }
        hold.addView(dash, FrameLayout.LayoutParams(dp(68), dp(68), Gravity.CENTER))
        dash.startAnimation(android.view.animation.RotateAnimation(0f, 360f,
            android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f,
            android.view.animation.Animation.RELATIVE_TO_SELF, 0.5f).apply {
            duration = 12000; repeatCount = android.view.animation.Animation.INFINITE
            interpolator = android.view.animation.LinearInterpolator() })
        val lg = AppLogo.view(this, 52)
        lg.background = rounded(Color.WHITE, 99); lg.clipToOutline = true; lg.elevation = dpf(6)
        hold.addView(lg, FrameLayout.LayoutParams(dp(52), dp(52), Gravity.CENTER))
        card.addView(hold, lp(w = M))
        lg.pulse()

        card.addView(tv("بوابة الأدمن",
            18f, true, accentL).apply { gravity = Gravity.CENTER }, lp(w = M, t = 10))
        val gateHint = when {
            Store.isMainAdmin(Session.name) ->
                "أدخل رمزك السري لفتح لوحة التحكم الرئيسية"
            Store.adminByName(Session.name) != null ->
                "أدخل رمزك الخاص الذي زوّدك به الأدمن الرئيسي"
            else -> "الرمز سري — للأدمن الرئيسي أو الحسابات الفرعية المفعّلة فقط"
        }
        card.addView(tv(gateHint,
            12f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = M, t = 3))

        val dots = tv("", 28f, true, accentL).apply {
            tag = "dots"; gravity = Gravity.CENTER; letterSpacing = 0.3f
            background = rounded(0x22FFFFFF.toInt(), 16, 1, 0x50C9A227.toInt())
            setPadding(dp(14), dp(9), dp(14), dp(9)) }
        card.addView(dots, lp(w = M, t = 12))

        val err = tv("الرمز غير صحيح — حاول مرة أخرى", 12f, false, 0xFFFF8A80.toInt())
            .apply { tag = "err"; gravity = Gravity.CENTER; visibility = View.GONE }
        card.addView(err, lp(w = M, t = 6))

        fun keyBtn(label: String, big: Boolean = false, onClick: () -> Unit): TextView =
            TextView(this).apply {
                text = label; textSize = if (big) 14.5f else 21f
                setTextColor(if (big) 0xFF152A52.toInt() else Color.WHITE)
                setTypeface(appFont(), Typeface.BOLD)
                gravity = Gravity.CENTER
                background = if (big) rounded(accent, 18)
                             else rounded(0x22FFFFFF.toInt(), 18, 1, 0x40C9A227.toInt())
                elevation = dpf(4)
                setOnClickListener { onClick() }
                pressScale()
            }

        val pad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), 0, dp(8), 0) }
        arrayOf(arrayOf("1", "2", "3"), arrayOf("4", "5", "6"), arrayOf("7", "8", "9"))
            .forEachIndexed { ri, r ->
                val row = LinearLayout(this).apply { gravity = Gravity.CENTER }
                r.forEach { k ->
                    row.addView(keyBtn(k) { pressKey(k, dots, err) },
                        LinearLayout.LayoutParams(dp(74), dp(52))
                            .apply { setMargins(dp(6), dp(6), dp(6), dp(6)) })
                }
                pad.addView(row, LinearLayout.LayoutParams(M, W))
                row.entrance((200L + ri * 60L), 26f)
            }
        val last = LinearLayout(this).apply { gravity = Gravity.CENTER }
        last.addView(keyBtn("⌫") { backspace(dots, err) },
            LinearLayout.LayoutParams(dp(74), dp(52)).apply { setMargins(dp(6), dp(6), dp(6), dp(6)) })
        last.addView(keyBtn("0") { pressKey("0", dots, err) },
            LinearLayout.LayoutParams(dp(74), dp(52)).apply { setMargins(dp(6), dp(6), dp(6), dp(6)) })
        last.addView(keyBtn("دخول ✓", big = true) { tryGate(gate) },
            LinearLayout.LayoutParams(dp(74), dp(52)).apply { setMargins(dp(6), dp(6), dp(6), dp(6)) })
        pad.addView(last, LinearLayout.LayoutParams(M, W))
        last.entrance(380L, 26f)
        card.addView(pad, lp(w = M, t = 10))

        card.addView(tv("إلغاء", 13f, true, 0xB3FFFFFF.toInt()).apply {
            gravity = Gravity.CENTER; setPadding(dp(10), dp(6), dp(10), dp(2))
            setOnClickListener {
                Sfx.tick()
                gate.animate().alpha(0f).setDuration(180)
                    .withEndAction { shell.removeView(gate) }.start()
            }
            pressScale()
        }, lp(w = M, t = 4))

        /* كارت وسط الشاشة — ولو الشاشة قصيرة بتع scroll */
        val mid = FrameLayout(this)
        mid.addView(card, FrameLayout.LayoutParams(M, W, Gravity.CENTER)
            .apply { setMargins(dp(30), dp(16), dp(30), dp(16)) })
        val sc = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false; isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER }
        sc.addView(mid, FrameLayout.LayoutParams(M, W))
        gate.addView(sc, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        shell.addView(gate, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        gate.alpha = 0f; gate.animate().alpha(1f).setDuration(240).start()
        card.translationY = dpf(80); card.alpha = 0f
        card.scaleX = 0.94f; card.scaleY = 0.94f
        card.animate().translationY(0f).alpha(1f).scaleX(1f).scaleY(1f).setDuration(420).start()
        hold.entrance(140L, -20f)
    }

    private fun pressKey(k: String, dots: TextView, err: TextView) {
        if (gatePin.length >= 10) return
        Sfx.tick()
        err.visibility = View.GONE
        gatePin += k
        dots.text = "•".repeat(gatePin.length)
        dots.pop()
        /* الخزنة: رمز الرئيسي بيفتح لوحده — بس لمارك مجدي بس، والفرعي يدوس دخول ✓ */
        if (gatePin == Store.settings.pin && Store.isMainAdmin(Session.name)) {
            dots.postDelayed({
                shell.findViewWithTag<View>("gate")?.let { tryGate(it) }
            }, 140)
        }
    }

    private fun backspace(dots: TextView, err: TextView) {
        Sfx.tick()
        err.visibility = View.GONE
        if (gatePin.isEmpty()) return
        gatePin = gatePin.dropLast(1)
        dots.text = "•".repeat(gatePin.length)
    }

    private fun tryGate(gate: View) {
        /* الرمز الرئيسي لمارك مجدي بس — ورمز الفرعي لصاحبه بس (البوابة بتفصل) */
        val (ok, res) = Store.gateTry(gatePin, Session.name)

        if (!ok) {
            Sfx.wrong()
            gate.findViewWithTag<View>("gateCard")?.startAnimation(
                TranslateAnimation(-16f, 16f, 0f, 0f).apply {
                    duration = 60; repeatCount = 5; repeatMode = Animation.REVERSE })
            gate.findViewWithTag<TextView>("err")?.apply { text = res; visibility = View.VISIBLE }
            gatePin = ""
            gate.findViewWithTag<TextView>("dots")?.text = ""
            return
        }
        Sfx.go()
        if (gate is FrameLayout) gate.addView(GateBurst(this),
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT))
        gate.postDelayed({
            (gate.parent as? FrameLayout)?.removeView(gate)
            enterAdmin(res)
        }, 780)
    }

    /** قصاصات ملونة عند نجاح الدخول */
    private inner class GateBurst(ctx: android.content.Context) : View(ctx) {
        private val n = 70
        private val x = FloatArray(n); private val y = FloatArray(n)
        private val vx = FloatArray(n); private val vy = FloatArray(n)
        private val col = IntArray(n); private val rot = FloatArray(n)
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val pal = intArrayOf(0xFFE7C568.toInt(), 0xFFC9A227.toInt(), 0xFFE53935.toInt(),
            0xFFFFFFFF.toInt(), 0xFF2A62C9.toInt())
        private var ready = false
        private var life = 1f

        override fun onDraw(c: Canvas) {
            if (!ready && width > 0) {
                val rnd = java.util.Random()
                for (i in 0 until n) {
                    x[i] = width / 2f; y[i] = height * 0.42f
                    val a = rnd.nextDouble() * Math.PI * 2
                    val s = dpf(4) + rnd.nextFloat() * dpf(8)
                    vx[i] = (Math.cos(a) * s).toFloat(); vy[i] = (Math.sin(a) * s).toFloat() - dpf(2)
                    col[i] = pal[rnd.nextInt(pal.size)]; rot[i] = rnd.nextFloat() * 360f
                }
                ready = true
            }
            if (!ready) return
            life -= 0.013f
            if (life <= 0f) return
            for (i in 0 until n) {
                x[i] += vx[i]; y[i] += vy[i]; vy[i] += dpf(1) * 0.22f; vx[i] *= 0.985f; rot[i] += 6f
                p.color = col[i]; p.alpha = (255 * life).toInt().coerceIn(0, 255)
                c.save(); c.rotate(rot[i], x[i], y[i])
                c.drawRect(x[i], y[i], x[i] + dpf(6), y[i] + dpf(10), p)
                c.restore()
            }
            postInvalidateOnAnimation()
        }
    }

    private fun enterAdmin(role: String) {
        Session.adminRole = role
        toast(if (role == "root") "مرحباً بالأدمن الرئيسي" else "مرحباً أ/ $role")
        finish()
        startActivity(Intent(this, StagesActivity::class.java).putExtra("admin", true))
    }

    /* ═══ حالة الشاشة: المرحلة والماتش المختارين + الأكورديون + الفقرات ═══ */
    private var stageId = ""
    private var matchId = ""
    private var subj = ""
    private var ready = false
    private var celebrated = ""
    private var expandedStage = ""      /* المرحلة المفتوحة دلوقتي في الأكورديون */
    private lateinit var stagesHold: LinearLayout
    private lateinit var secsCard: LinearLayout
    private lateinit var rootScroll: ScrollView
    private var subjectBox: ChooserBox? = null
    private lateinit var dynHold: LinearLayout
    private val doneSecs = HashSet<String>()
    private val primedMatches = HashSet<String>()
    private val cheers = listOf(
        "أحسنت — اكتملت هذه الفقرة",
        "عمل ممتاز — فقرة جديدة اكتملت",
        "رائع — خطوة أقرب لجاهزية الماتش",
        "تم بنجاح — الفقرة مكتملة")

    /* 🎨 أيقونات المراحل بتتبدل بالترتيب + تدرج أزرق/دهبي بالتبادل */
    private val stageIcons = listOf("🏟", "⚽", "🏆", "🎯", "🥇", "🎖", "📣", "🧠")

    /* إجمالي الأسئلة المكتوبة في ماتش من كل الخدام — من Store مباشرة */
    private fun matchTotal(m: MatchDef): Int =
        Store.entries.sumOf { e -> e.questions.count { it.matchId == m.id } }

    /* ═══ كارت الأكورديون: المراحل كروت فخمة وماتشات كل مرحلة تحتها
       + أدوات الأدمن (مركز الماتش / الإدارة والفرق / السجل) تحت ═══ */
    private fun stagesCard(): View {
        val boss = Store.isMainAdmin(Session.name) || Store.isRoot()
        subj = Store.subjectOf(Session.name) ?: Session.subject

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.WHITE, 22)
            elevation = dpf(6)
            setPadding(dp(14), dp(16), dp(14), dp(16)) }
        card.addView(tv("🏁 المراحل والماتشات", 14.5f, true, C.NAVY))
        card.addView(tv("اضغط على المرحلة لتفتح ماتشاتها، ثم اختر الماتش لعرض فقراته وإدارتها",
                10.5f, false, C.GREY), lp(t = 2, b = 12))

        /* الأدمن الرئيسي بس — يبدّل بين المواد وفقرة الصور ليه هو 👑 */
        if (boss) {
            val sBox = ChooserBox(this, "📚", "المادة").apply {
                emptyText = "لا توجد مواد — أضفها من لوحة التحكم"
                onSelect = { it ->
                    subj = it.id; Session.subject = subj
                    Sfx.tick()
                    autoPick(); expandedStage = stageId
                    buildStages(cardAnim = true, rowAnim = false); rebuildDyn() } }
            subjectBox = sBox
            card.addView(sBox, lp(b = 10))
        }

        stagesHold = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        card.addView(stagesHold, lp())

        /* ── شريط الأوامر: مركز الماتش (دهبي نابض) + الإدارة والفرق ── */
        val rowBtns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val openBtn = btn("مركز الماتش", bg = C.GOLD, fg = C.NAVYD, r = 16) {
            if (matchId.isBlank()) { Sfx.wrong(); toast("لا يوجد ماتش في هذه المرحلة — أضفه من «الإدارة والفرق»"); return@btn }
            Sfx.go()
            Session.stageId = stageId; Session.matchId = matchId
            Store.rememberMatch(matchId)
            startActivity(Intent(this, MatchInspectorActivity::class.java)
                .putExtra("matchId", matchId).putExtra("admin", adminMode))
        }
        openBtn.pulse()
        /* الزر الرئيسي بعرض كامل — والزرّان الآخران تحته جنب بعض */
        card.addView(openBtn, lp(w = M, t = 16))
        rowBtns.addView(chipBtn("الإدارة والفرق", bg = C.SELBG, fg = C.NAVY) {
            if (stageId.isBlank()) { Sfx.wrong(); toast("لا توجد مراحل — تُنشأ من لوحة التحكم"); return@chipBtn }
            Sfx.go()
            Session.stageId = stageId
            startActivity(Intent(this, MatchesActivity::class.java)
                .putExtra("stageId", stageId).putExtra("admin", adminMode))
        }, lp(w = 0, weight = 1f, l = 4, r = 4))
        rowBtns.addView(chipBtn("سجل الماتشات", bg = C.SELBG, fg = C.NAVY) {
            Sfx.go()
            startActivity(Intent(this, MatchHistoryActivity::class.java))
        }, lp(w = 0, weight = 1f, l = 4, r = 4))
        card.addView(rowBtns, lp(w = M, t = 8))
        card.addView(tv("«مركز الماتش» لمتابعة جاهزية الأسئلة — «الإدارة والفرق» لإضافة الماتشات وتحديد الفرق",
                10.5f, false, C.GREY).apply { gravity = Gravity.CENTER }, lp(w = M, t = 10))

        /* ── كارت الفقرات منفصل — بيتحدّث مع كل ماتش بتختاره ── */
        secsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.WHITE, 22)
            elevation = dpf(6)
            setPadding(dp(14), dp(16), dp(14), dp(16)) }
        dynHold = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        secsCard.addView(dynHold, lp())

        /* الحاويات جاهزة — البناء الفعلي بعد ما الكارت يتضاف للشاشة */
        autoPick()
        expandedStage = stageId
        subjectBox?.setItems(Store.settings.subjects.map { ChooserBox.Item(it, it) }, subj)
        ready = true
        buildStages(cardAnim = true, rowAnim = false)
        rebuildDyn()
        return card
    }

    /* آخر ماتش كنت فيه أو أول ماتش ناقص — والمرحلة بتاعته معاه */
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

    /* كارت فاضي أنيق — لما مفيش مراحل أصلاً */
    private fun emptyCard(t: String, d: String): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = rounded(0xFFFFF6DC.toInt(), 16, 1, C.GOLD)
            setPadding(dp(14), dp(14), dp(14), dp(14)) }
        c.addView(tv(t, 14f, true, C.NAVYD).apply { gravity = Gravity.CENTER })
        c.addView(tv(d, 11.5f, false, C.GREY).apply { gravity = Gravity.CENTER }, lp(t = 4))
        return c
    }

    /* ═══ بناء الأكورديون: كارت لكل مرحلة الأدمن عاملها — بالاسم الحقيقي
       وعدد ماتشاتها والأسئلة الجاهزة فيها. cardAnim = دخول متدرج للكروت،
       rowAnim = دخول متدرج لماتشات المرحلة المفتوحة ═══ */
    private fun buildStages(cardAnim: Boolean, rowAnim: Boolean) {
        stagesHold.removeAllViews()
        if (Store.stages.isEmpty()) {
            stagesHold.addView(emptyCard("🛠 لا توجد مراحل بعد",
                "المراحل والماتشات تُنشأ من «الإدارة والفرق» أو من لوحة التحكم — وستظهر هنا مباشرة"))
            return
        }
        /* لو المرحلة المفتوحة اختفت — افتح أول واحدة موجودة */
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
        val readyQ = ms.sumOf { matchTotal(it) }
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
                busy -> "⚔️ ${matchWord(ms.size)} — الماتش الحالي داخلها • $readyQ سؤال جاهز"
                else -> "⚔️ ${matchWord(ms.size)} — اضغط للفتح • $readyQ سؤال جاهز" },
            10.5f, true, if (ms.isEmpty()) C.GREY else 0xFF8A6D1A.toInt()), lp(t = 1))
        /* ⚖️ القاعدة الذهبية: عمود الاسم بـweight وكل الأخوات عرضها WRAP */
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
                strip.addView(tv("لا توجد ماتشات في «${st.name}» بعد — أضفها من «الإدارة والفرق»",
                        11.5f, false, C.GREY).apply {
                        gravity = Gravity.CENTER
                        setPadding(dp(6), dp(8), dp(6), dp(8)) }, lp())
            } else {
                strip.addView(tv("🎯 ماتشات «${st.name}» — اختر الماتش:",
                        11f, true, C.NAVY).apply {
                        setPadding(dp(4), dp(2), dp(4), dp(2)) }, lp(b = 4))
                ms.forEachIndexed { j, m ->
                    val row = matchRow(m, matchTotal(m), m.id == matchId)
                    strip.addView(row, lp(t = if (j == 0) 0 else 6))
                    if (rowAnim) row.entrance((60L + 40L * j).coerceAtMost(320L), 18f)
                }
            }
            card.addView(strip, lp(t = 10))
        }
        if (cardAnim) card.entrance((40L * i).coerceAtMost(240L), 22f)
        return card
    }

    /* ── صف ماتش واحد جوه المرحلة: الاسم + شارة الأسئلة الجاهزة + ✓ للمختار ── */
    private fun matchRow(m: MatchDef, total: Int, sel: Boolean): LinearLayout {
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
        row.addView(tv(if (total > 0) "$total سؤال جاهز" else "جديد", 10f, true,
                if (total > 0) 0xFF8A6D1A.toInt() else 0xFF1B6FA8.toInt()).apply {
                background = rounded(if (total > 0) 0x1AC9A227.toInt() else 0x141B6FA8.toInt(), 99, 1,
                    if (total > 0) 0x4DC9A227.toInt() else 0x331B6FA8.toInt())
                setPadding(dp(8), dp(3), dp(8), dp(3)) }, lp(w = W, l = 6))
        if (sel) row.addView(tv("✓", 14f, true, C.GOLD), lp(w = W, l = 6))
        row.setOnClickListener {
            Sfx.go()
            matchId = m.id; stageId = m.stageId
            Session.stageId = stageId; Session.matchId = matchId
            Store.rememberMatch(matchId)
            buildStages(cardAnim = false, rowAnim = false)
            rebuildDyn()
            /* انزل بنعومة على الفقرات — المستخدم يشوف الماتش اللي اختاره على طول */
            rootScroll.post { rootScroll.smoothScrollTo(0, (secsCard.top - dp(10)).coerceAtLeast(0)) }
        }
        row.pressScale()
        return row
    }

    /* فقرات المادة: الرئيسي يشوف كل حاجة حتى فقرة الصور — الباقي فقراته بس */
    private fun mySecs(): List<SectionDef> =
        if (Store.isMainAdmin(Session.name) || Store.isRoot())
            Store.sections.filter { it.only.isEmpty() || subj in it.only }
        else Store.servantSections(subj)

    private fun needOf(s: SectionDef): Int =
        if (Store.isMainAdmin(Session.name) || Store.isRoot()) Store.sectionNeed(s, subj)
        else Store.servantNeed(s, subj)

    private fun myCount(sectionId: String) =
        if (matchId.isBlank()) 0 else Store.servantCount(matchId, Session.name, sectionId)

    /* ── الفقرات: كارت العدادات + كروت الفقرات بحلقات التقدم وشارات الزملاء ── */
    private fun rebuildDyn() {
        dynHold.removeAllViews()
        if (matchId.isBlank()) {
            dynHold.addView(tv("لا يوجد ماتش مختار — افتح مرحلة من الأعلى واختر الماتش لعرض فقراته",
                    12.5f, false, C.GREY).apply {
                    gravity = Gravity.CENTER
                    background = rounded(0xFFF6F7FB.toInt(), 14, 1, C.LINE)
                    setPadding(dp(12), dp(12), dp(12), dp(12)) }, lp(t = 4))
            return
        }
        val boss = Store.isMainAdmin(Session.name) || Store.isRoot()
        val list = mySecs()
        val total = Store.servantCountAll(matchId, Session.name)
        val allTotal = Store.servantTotal(Session.name)
        val needSum = list.sumOf { needOf(it) }
        var missing = 0
        list.forEach { s -> missing += maxOf(0, needOf(s) - myCount(s.id)) }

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

        dynHold.addView(tv("فقرات الماتش — اضغط على الفقرة لإضافة أسئلتك", 13.5f, true, C.NAVY), lp(b = 8))
        if (list.isEmpty()) {
            dynHold.addView(tv("لا توجد فقرات مفتوحة لمادة «$subj» في هذا الماتش", 13f, false, C.GREY), lp())
        }
        list.forEachIndexed { i, s ->
            val my = myCount(s.id); val need = needOf(s)
            val writers = writersOf(matchId, s.id, subj, Session.name)
            val secCard = sectionCardView(s, my, need, boss && s.adminOnly, writers,
                peerStatusOf(matchId, s.id, subj, Session.name)) {
                Sfx.go()
                startActivity(Intent(this, QuestionEditorActivity::class.java)
                    .putExtra("matchId", matchId).putExtra("subject", subj)
                    .putExtra("secId", s.id))
            }
            dynHold.addView(secCard, LinearLayout.LayoutParams(M, W).apply { topMargin = dp(7) })
            secCard.entrance((40L * i).coerceAtMost(240L), 22f)
            val key = matchId + ":" + s.id
            if (need > 0 && my >= need) {
                if (doneSecs.add(key) && primedMatches.contains(matchId)) {
                    Sfx.fanfare(); sparkBurst(secCard)
                    toast(cheers[(key.hashCode() and 0x7fffffff) % cheers.size])
                }
            } else doneSecs.remove(key)
        }
        primedMatches.add(matchId)

        dynHold.addView(tv("ملاحظة: لا تُفتح الفقرة في الماتش إلا بعد أن يُكمل الخدام عدد الأسئلة المطلوب فيها.",
                11f, false, C.GREY), lp(t = 12))
    }
}
