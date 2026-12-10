package com.church.quiz.user

import android.app.Activity
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.*
import android.widget.*
import com.church.quiz.common.*

class LoginActivity : FxActivity() {

    override fun onResume() {
        super.onResume()
        /* ☁️ أسماء الخدام الجديدة وتحديثات الأدمن تنزل أوتوماتيك قبل الدخول */
        Cloud.pullConfig(this) { changed, _ -> if (changed && !isFinishing) recreate() }
        Cloud.checkUpdate(this)
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        /* 🚪 تأكيد قبل الخروج — زرار الرجوع مبيخرجش على طول */
        exitConfirmEnabled = true
        exitTitle = "تأكيد الخروج"
        exitMessage = "هل تريد الخروج من البرنامج؟"
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        /* الكيبورد ميغطيش حقل الرمز */
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        Sfx.loadMuted(this)
        /* 🔔 إذن الإشعارات (أندرويد 13+) */
        try {
            if (android.os.Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 771)
            }
        } catch (_: Exception) { }

        val stage = FrameLayout(this).apply {
            background = vgrad3(0xFF081326.toInt(), 0xFF17305C.toInt(), 0xFFF5F6FA.toInt())
        }
        stage.addView(AuroraView(this), FrameLayout.LayoutParams(M, M))
        val root = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            clipToPadding = false
        }
        stage.addView(root, FrameLayout.LayoutParams(M, M))
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(22), dp(14), dp(24)) }

        /* ============ منطقة اللوجو ============ */
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }

        val halo = FrameLayout(this)
        val glow1 = View(this).apply { background = rounded(0x0FC9A227.toInt(), 125) }
        val glow2 = View(this).apply { background = rounded(0x17C9A227.toInt(), 106, 1, 0x40C9A227.toInt()) }
        val glow3 = View(this).apply { background = rounded(0x22FFFFFF.toInt(), 89, 2, 0x66C9A227.toInt()) }
        halo.addView(glow1, FrameLayout.LayoutParams(dp(196), dp(196), Gravity.CENTER))
        halo.addView(glow2, FrameLayout.LayoutParams(dp(166), dp(166), Gravity.CENTER))
        halo.addView(glow3, FrameLayout.LayoutParams(dp(140), dp(140), Gravity.CENTER))

        val logo = AppLogo.view(this, 116)
        logo.background = rounded(0xFFFFFFFF.toInt(), 99)
        logo.clipToOutline = true
        logo.elevation = dpf(6)
        halo.addView(logo, FrameLayout.LayoutParams(dp(116), dp(116), Gravity.CENTER))

        val shine = View(this).apply { background = rounded(0, 95, 3, 0x50E7C568.toInt()) }
        halo.addView(shine, FrameLayout.LayoutParams(dp(148), dp(148), Gravity.CENTER))

        hero.addView(halo, lp(w = W))

        haloAnim(glow1, 2000L, 1.12f, 0L)
        haloAnim(glow2, 2000L, 1.10f, 300L)
        haloAnim(glow3, 2000L, 1.07f, 600L)
        shine.startAnimation(RotateAnimation(0f, 360f,
            Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f).apply {
            duration = 6000; repeatCount = Animation.INFINITE
            interpolator = LinearInterpolator() })

        val comp = Store.settings.compName
        val season = Store.settings.seasonName
        val t1 = TextView(this).apply {
            text = comp
            textSize = if (comp.length > 18) 21f else 27f
            setTextColor(C.GOLDL)
            setTypeface(appFont(), android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER; letterSpacing = 0.03f
            maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
        }
        hero.addView(t1, lp(w = W, t = 14))

        val midRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        midRow.addView(View(this).apply { background = rounded(0x60C9A227.toInt(), 99) },
            lp(w = dp(46), h = dp(2)))
        midRow.addView(TextView(this).apply {
            text = "✦"; textSize = 12f; setTextColor(C.GOLDL)
            setPadding(dp(8), 0, dp(8), 0) })
        midRow.addView(View(this).apply { background = rounded(0x60C9A227.toInt(), 99) },
            lp(w = dp(46), h = dp(2)))
        hero.addView(midRow, lp(w = W, t = 10))

        val t2 = TextView(this).apply {
            text = season
            textSize = 15f; setTextColor(C.CREAM)
            setTypeface(appFont(), android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(0x22FFFFFF.toInt()); cornerRadius = dpf(99)
                setStroke(dp(1), 0x80C9A227.toInt())
            }
            setPadding(dp(26), dp(7), dp(26), dp(7)); letterSpacing = 0.08f
        }
        hero.addView(t2, lp(t = 10))
        if (comp.contains(season) || season.isBlank()) t2.visibility = View.GONE
        content.addView(hero, lp())

        /* ⚠️ لو ملف البيانات اتبوّظ — تنبيه واضح بدل ما التطبيق يشتغل فاضي وبصمت */
        if (Store.loadFailed) {
            content.addView(tv("تعذّر قراءة بيانات التطبيق. تم حفظ نسخة أصلية من الملف — تواصل مع المسؤول قبل إضافة أي بيانات.",
                12f, true, 0xFF7A1D1D.toInt()).apply {
                gravity = Gravity.CENTER
                background = rounded(0xFFFDECEA.toInt(), 14, 1, 0x66C62828.toInt())
                setPadding(dp(14), dp(10), dp(14), dp(10)) }, lp(t = 14))
        }

        /* ============ الكارت الزجاجي ============ */
        val cardBg = GradientDrawable().apply {
            setColor(0xF7FFFFFF.toInt()); cornerRadius = dpf(28)
            setStroke(dp(1), 0x99C9A227.toInt()) }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            elevation = dpf(18)
            setPadding(dp(20), dp(20), dp(20), dp(22)) }

        /* ✨ خط دهبي رفيع أعلى الكارت — لمسة فخامة */
        card.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0x00C9A227, 0xFFE7C568.toInt(), 0x00C9A227)).apply { cornerRadius = dpf(99) }
        }, lp(w = M, h = dp(3), b = 16))

        fun label(txt: String): View {
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            r.addView(View(this).apply { background = rounded(C.GOLD, 99) },
                lp(w = dp(4), h = dp(15), l = 2, r = 8))
            r.addView(tv(txt, 13.5f, true, C.NAVY))
            return r
        }
        fun divider() = View(this).apply { background = rounded(0x30FFFFFF.toInt(), 99) }

        fun makeSpin(items: List<String>): Spinner {
            val ad = object : ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_dropdown_item, items) {
                override fun getView(pos: Int, cv: View?, p: ViewGroup): View {
                    val v = super.getView(pos, cv, p) as TextView
                    v.typeface = appFont(); v.textSize = 15f
                    v.setTextColor(if (pos == 0) C.GREY else C.INK)
                    return v
                }
                override fun getDropDownView(pos: Int, cv: View?, p: ViewGroup): View {
                    val v = super.getDropDownView(pos, cv, p) as TextView
                    v.typeface = appFont(); v.textSize = 14.5f
                    v.setPadding(dp(16), dp(13), dp(16), dp(13))
                    v.setTextColor(if (pos == 0) C.GREY else C.INK)
                    v.setBackgroundColor(if (pos == 0) 0xFFF1F3F8.toInt() else C.PAPER)
                    return v
                }
            }
            return Spinner(this).apply { adapter = ad }
        }

        val prefs = getSharedPreferences("login", MODE_PRIVATE)

        /* ---- اسم الخادم ---- */
        val nameLabel = label("اسم الخادم")
        card.addView(nameLabel, lp(b = 8))
        val nameItems = mutableListOf("اختر اسمك")
        nameItems.addAll(Store.settings.servants)
        val nameSpin = makeSpin(nameItems)
        val nameWrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(C.PAPER, 14, 2, C.LINE)
            setPadding(dp(8), dp(4), dp(8), dp(4)) }
        nameWrap.addView(nameSpin, lp())
        card.addView(nameWrap, lp())

        card.addView(divider(), lp(t = 16, b = 16))

        /* ---- المادة: بتتحدد لوحدها من اسم الخادم — والأدمن الرئيسي بس بيوصل ليها ---- */
        val subLabel = label("المادة")
        val subItems = mutableListOf("اختر المادة")
        subItems.addAll(Store.settings.subjects)
        val subSpin = makeSpin(subItems)
        val subWrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(C.PAPER, 14, 2, C.LINE)
            setPadding(dp(8), dp(4), dp(8), dp(4)) }
        subWrap.addView(subSpin, lp())
        card.addView(subLabel, lp(t = 16, b = 8))
        card.addView(subWrap, lp())

        /* شارة المادة المربوطة — بتظهر للخادم العادي بدل القايمة */
        val bindBadge = TextView(this).apply {
            textSize = 14f; setTextColor(C.NAVYD)
            setTypeface(appFont(), android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(0x1AC9A227.toInt()); cornerRadius = dpf(14)
                setStroke(dp(1), 0x66C9A227.toInt())
            }
            setPadding(dp(14), dp(9), dp(14), dp(9))
        }
        card.addView(bindBadge, lp(t = 16))

        /* ---- رمز الأدمن — بيظهر بس لأسماء الأدمنة (مارك الرئيسي + الفرعي) ---- */
        val pinLabel = label("رمز الدخول")
        val pinIn = edt("أدخل الرمز").apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
            gravity = Gravity.CENTER
        }
        card.addView(pinLabel, lp(t = 16, b = 8))
        card.addView(pinIn, lp())

        val helper = tv("يفتح كل خادم مادته فقط — ويظهر اسم كاتب السؤال على كل سؤال",
            11.5f, false, C.GREY).apply { gravity = Gravity.CENTER }

        /* 🔐 حماية الرمز: 5 محاولات غلط = إيقاف 30 ثانية */
        fun wrongPin(msg: String) {
            Sfx.wrong()
            val f = Store.pinFailed()
            if (f >= 5) toast("محاولات كثيرة — الدخول موقوف مؤقتاً، حاول بعد قليل")
            else toast(msg + " (المحاولة " + f + " من 5)")
            pinIn.setText("")
        }

        /* 🔐 أول تشغيل: مفيش رمز افتراضي معروف — الأدمن الرئيسي يحدد رمزه بنفسه */
        fun setupMainPin(onDone: (String) -> Unit) {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(18), dp(6), dp(18), dp(0))
            }
            val p1 = edt("الرمز الجديد — 4 أرقام على الأقل").apply {
                inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                    android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
                gravity = Gravity.CENTER
            }
            val p2 = edt("أعد كتابة الرمز").apply {
                inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                    android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
                gravity = Gravity.CENTER
            }
            box.addView(p1, lp(w = M))
            box.addView(p2, lp(w = M, t = 10))
            val dlg = android.app.AlertDialog.Builder(this)
                .setTitle("🔐 إعداد رمز الأدمن الرئيسي")
                .setMessage("مفيش رمز افتراضي. حدد رمزاً جديداً (4 أرقام على الأقل) واحفظه في مكان آمن — من غيره مش هتقدر تفتح لوحة الأدمن.")
                .setView(box)
                .setCancelable(false)
                .setPositiveButton("حفظ الرمز", null)
                .setNegativeButton("إلغاء", null)
                .create()
            dlg.setOnShowListener {
                dlg.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    val a = p1.text.toString().trim()
                    val b2 = p2.text.toString().trim()
                    when {
                        a.length < 4 -> toast("الرمز 4 أرقام على الأقل")
                        a == "1234" || a == "2468" -> toast("الرمز ده ضعيف ومعروف — اختر غيره")
                        a != b2 -> toast("الرمزان غير متطابقين")
                        Store.admins.any { it.pin == a } -> toast("الرمز مستخدم لدى أدمن فرعي — اختر غيره")
                        else -> {
                            Store.settings.pin = a
                            Store.save()
                            dlg.dismiss()
                            toast("تم حفظ الرمز ✅ — احفظه في مكان آمن")
                            onDone(a)
                        }
                    }
                }
            }
            dlg.show()
        }

        /* ---- زرار الدخول ---- */
        val goBtn = btn("دخول", bg = C.GOLD, fg = C.NAVYD, r = 16) {
            Session.adminRole = ""   /* الخادم العادي عمره ما يبدأ بصلاحيات */
            val namePos = nameSpin.selectedItemPosition
            if (namePos <= 0) { toast("اختر اسمك من القائمة"); Sfx.wrong(); return@btn }
            val n = nameItems[namePos]
            val waitMs = Store.pinLockLeftMs()
            if (waitMs > 0 && (Store.isMainAdmin(n) || Store.adminByName(n) != null)) {
                toast("الدخول موقوف مؤقتاً — حاول بعد " + (waitMs / 1000 + 1) + " ثانية"); Sfx.wrong(); return@btn }
            val main = Store.isMainAdmin(n)
            val bound = Store.subjectOf(n)
            val subject: String
            if (main) {
                /* مارك مجدي — الأدمن الرئيسي: بيدخل أي مادة براحته
                   والرمز الرئيسي هو رمزه هو بس — مفيش حد تاني يقدر يفتح اللوحة */
                val subPos = subSpin.selectedItemPosition
                if (subPos <= 0) { toast("اختر المادة أولاً"); return@btn }
                subject = subItems[subPos]
                if (Store.settings.pin.isBlank()) {
                    setupMainPin { pinIn.setText(it) }
                    return@btn
                }
                val p = pinIn.text.toString().trim()
                if (p.isEmpty() || p != Store.settings.pin) { wrongPin("الرمز غير صحيح"); return@btn }
                Store.pinSucceeded()
                Session.adminRole = "root"
            } else if (bound == null) {
                toast("هذا الاسم غير مرتبط بمادة — تواصل مع الأدمن الرئيسي"); Sfx.wrong(); return@btn
            } else {
                subject = bound
                val acc = Store.adminByName(n)
                if (acc != null) {
                    /* أدمن فرعي — بيدخل برمزه هو اللي الأدمن الرئيسي فتحهوله */
                    if (acc.pin.isBlank()) {
                        toast("الأدمن الرئيسي لسه محددش رمزك — اطلب منه يعيّن رمز من شاشة الأدمن الفرعي")
                        return@btn
                    }
                    val ap = pinIn.text.toString().trim()
                    if (ap.isEmpty() || ap != acc.pin) { wrongPin("الرمز غير صحيح"); return@btn }
                    Store.pinSucceeded()
                    Session.adminRole = acc.name
                }
            }
            Session.name = n; Session.subject = subject; Session.stageId = ""
            Sfx.go()

            /* 🔔 هوية الجهاز — عشان الإشعارات الموجّهة والتنبيهات في الخلفية */
            try {
                NotifStore.setIdentity(this, n, Session.adminRole.isNotBlank())
                Cloud.pullAdminNotifs(this) { }
            } catch (_: Exception) { }

            /* افتكر آخر دخول — المادة بقت بتتحدد من الاسم لوحدها */
            prefs.edit().putString("lastName", n).apply()

            if (Session.adminRole.isNotBlank()) {
                /* الأدمن — شاشة المراحل والماتشات واللوحة زي ما هي */
                startActivity(Intent(this, StagesActivity::class.java)
                    .putExtra("admin", true))
            } else {
                /* ✨ الشاشة الواحدة للخادم: أهلاً بك يا أستاذ فلان —
                   مادته وفقراته وعدد أسئلته كلها في شاشة واحدة من غير لف */
                startActivity(Intent(this, SubjectActivity::class.java))
            }
        }
        pinIn.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        pinIn.setOnEditorActionListener { _, action, _ ->
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) { goBtn.performClick(); true } else false }
        card.addView(goBtn, lp(t = 20))
        card.addView(helper, lp(w = W, t = 12))

        content.addView(card, lp(t = 22))
        /* ☁️ حالة المزامنة — شكل صغير وواضح تحت الكارت */
        content.addView(tv(
            if (Cloud.enabled) "☁️ المزامنة مفعّلة — أي تعديل بيوصل تلقائي"
            else "📴 وضع الملفات — المزامنة السحابية غير مفعّلة",
            11f, false, if (Cloud.enabled) 0xB32E7D32.toInt() else 0xB38A6D3B.toInt()
        ).apply { gravity = Gravity.CENTER }, lp(w = M, t = 10))
        /* 📥 الخادم يستورد ملف المسابقة اللي بعته الأدمن (مراحل وماتشات وفقرات) */
        content.addView(chipBtn("📥 استيراد ملف المسابقة من الأدمن", bg = 0x1AFFFFFF.toInt(), fg = C.GOLDL) {
            startActivity(Intent(this, ImportActivity::class.java).putExtra("pick", true)) }, lp(w = M, t = 14))
        content.addView(tv("إعداد خدام الكنيسة", 11f, false, C.GREY)
            .apply { gravity = Gravity.CENTER }, lp(w = W, t = 20))
        content.addView(tv("الإصدار 1.7  •  تسجيل المخدومين والاعتماد والإشعارات", 10f, false, 0x991B3564.toInt())
            .apply { gravity = Gravity.CENTER }, lp(w = W, t = 6))

        root.addView(content)
        setContentView(stage)

        /* ============ استرجاع آخر دخول + تحديث الشاشة حسب الاسم المختار ============ */
        fun refreshFor(name: String) {
            val main = Store.isMainAdmin(name)
            val bound = Store.subjectOf(name)
            val isAdm = main || Store.adminByName(name) != null
            if (main || bound == null) {
                subLabel.visibility = View.VISIBLE; subWrap.visibility = View.VISIBLE
                bindBadge.visibility = View.GONE
            } else {
                subLabel.visibility = View.GONE; subWrap.visibility = View.GONE
                bindBadge.visibility = View.VISIBLE
                bindBadge.text = "المادة: " + bound
            }
            pinLabel.visibility = if (isAdm) View.VISIBLE else View.GONE
            pinIn.visibility = if (isAdm) View.VISIBLE else View.GONE
            pinIn.hint = if (main) "رمز الأدمن الرئيسي" else "رمزك الخاص"
        }

        val lastName = prefs.getString("lastName", "") ?: ""
        val li = nameItems.indexOf(lastName)
        if (li > 0) nameSpin.setSelection(li)

        nameSpin.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                refreshFor(if (pos > 0) nameItems[pos] else "")
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        refreshFor(if (li > 0) lastName else "")

        /* ============ أنيميشن الدخول ============ */
        logo.scaleX = 0.3f; logo.scaleY = 0.3f; logo.alpha = 0f
        logo.animate().scaleX(1f).scaleY(1f).alpha(1f).setStartDelay(150).setDuration(700)
            .setInterpolator(OvershootInterpolator(1.4f)).start()
        halo.alpha = 0f
        halo.animate().alpha(1f).setDuration(900).start()
        t1.entrance(650L, 40f)
        midRow.entrance(800L, 30f)
        t2.pop(950L)
        card.entrance(1100L, 70f)
        t1.glowPulse()
    }

    /* نبض متتابع للهالات */
    private fun haloAnim(v: View, dur: Long, scale: Float, delay: Long) {
        val a = AnimationSet(true)
        a.addAnimation(ScaleAnimation(1f, scale, 1f, scale,
            Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f).apply {
            this.duration = dur; repeatMode = Animation.REVERSE; repeatCount = Animation.INFINITE
            startOffset = delay })
        a.addAnimation(AlphaAnimation(0.7f, 1f).apply {
            this.duration = dur; repeatMode = Animation.REVERSE; repeatCount = Animation.INFINITE
            startOffset = delay })
        v.startAnimation(a)
    }
}
