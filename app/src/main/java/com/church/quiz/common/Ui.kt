package com.church.quiz.common

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.Animation
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.ScaleAnimation
import android.widget.*
import android.widget.LinearLayout.LayoutParams
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

const val M = ViewGroup.LayoutParams.MATCH_PARENT
const val W = ViewGroup.LayoutParams.WRAP_CONTENT

object C {
    val BG = 0xFFF5F6FA.toInt(); val PAPER = 0xFFFFFFFF.toInt(); val INK = 0xFF1D2536.toInt()
    val NAVY = 0xFF1B3564.toInt(); val NAVYD = 0xFF0F2040.toInt()
    val GOLD = 0xFFC9A227.toInt(); val GOLDL = 0xFFE7C568.toInt(); val GOLDD = 0xFF9A7A16.toInt()
    val RED = 0xFFB03A2E.toInt(); val GREY = 0xFF6E7890.toInt()
    val LINE = 0xFFE4E8F1.toInt(); val CREAM = 0xFFF7EFDC.toInt(); val SELBG = 0xFFEDF1FA.toInt()
    val OK = 0xFF2E8B57.toInt(); val WARN = 0xFF8A6D1A.toInt(); val CARD = 0xFFFFFFFF.toInt()
}

/* ⏱️ إيقاع الحركة الموحّد — نفس الإحساس في كل الشاشات */
object Motion {
    const val FAST = 150L
    const val NORMAL = 280L
    const val SLOW = 440L
    const val PAGE = 520L
}

val LET = listOf("أ", "ب", "ج", "د")

private var fontCache: Typeface? = null
private var fontBoldCache: Typeface? = null
fun Context.appFont(): Typeface {
    fontCache?.let { return it }
    /* أي خط عربي تحطه في res/font باسم من دول بيتلقط لوحده */
    var id = 0
    for (n in listOf("appfont", "cairo", "tajawal", "almarai", "noto_kufi", "cairo_bold")) {
        id = resources.getIdentifier(n, "font", packageName)
        if (id != 0) break
    }
    val f: Typeface? = if (id != 0) try {
        androidx.core.content.res.ResourcesCompat.getFont(this, id)
    } catch (e: Exception) { null } else null
    fontCache = f ?: Typeface.SANS_SERIF
    return fontCache!!
}

/* وزن عريض حقيقي — بيرجع ملف الخط العريض لو موجود، وإلا يعمل bold صناعي */
fun Context.appFontBold(): Typeface {
    fontBoldCache?.let { return it }
    fontBoldCache = try {
        val id = resources.getIdentifier("appfont_bold", "font", packageName)
        if (id != 0) androidx.core.content.res.ResourcesCompat.getFont(this, id)
        else Typeface.create(appFont(), Typeface.BOLD)
    } catch (e: Exception) { Typeface.create(appFont(), Typeface.BOLD) }
    return fontBoldCache!!
}

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()
fun Context.dpf(v: Int) = (v * resources.displayMetrics.density)

fun Context.toast(m: String) = Toast.makeText(this, Plain.strip(m), Toast.LENGTH_SHORT).show()

fun Context.rounded(color: Int, r: Int = 12, stroke: Int = 0, strokeColor: Int = C.INK): GradientDrawable {
    val g = GradientDrawable()
    g.setColor(color)
    g.cornerRadius = dp(r).toFloat()
    if (stroke > 0) g.setStroke(dp(stroke), strokeColor)
    return g
}

fun Context.roundedCorners(color: Int, tl: Int, tr: Int, br: Int, bl: Int): GradientDrawable {
    val g = GradientDrawable()
    g.setColor(color)
    g.cornerRadii = floatArrayOf(
        dp(tl).toFloat(), dp(tl).toFloat(),
        dp(tr).toFloat(), dp(tr).toFloat(),
        dp(br).toFloat(), dp(br).toFloat(),
        dp(bl).toFloat(), dp(bl).toFloat())
    return g
}

fun Context.circle(fill: Int, stroke: Int = 0, strokeColor: Int = C.INK): GradientDrawable {
    val g = GradientDrawable()
    g.shape = GradientDrawable.OVAL
    g.setColor(fill)
    if (stroke > 0) g.setStroke(dp(stroke), strokeColor)
    return g
}

/* تدرج عمودي بدرجتين */
fun Context.vgrad(top: Int, bottom: Int, bbr: Int = 0, bbl: Int = 0): GradientDrawable {
    val g = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bottom))
    g.cornerRadii = floatArrayOf(0f, 0f, 0f, 0f,
        dp(bbr).toFloat(), dp(bbr).toFloat(),
        dp(bbl).toFloat(), dp(bbl).toFloat())
    return g
}

/* تدرج عمودي بثلاث درجات — خلفيات فاخرة */
fun Context.vgrad3(a: Int = 0xFF0F2040.toInt(), b: Int = 0xFF1B3564.toInt(), c: Int = 0xFFE9EDF5.toInt()): GradientDrawable {
    return GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(a, b, c))
}

/* تدرج أفقي أزرق — شرائط المراحل والماتشات والفقرات */
fun Context.hgradBlue(): GradientDrawable {
    val g = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
        intArrayOf(0xFF29ABE2.toInt(), 0xFF1189C4.toInt()))
    g.cornerRadii = floatArrayOf(
        dp(16).toFloat(), dp(16).toFloat(), dp(16).toFloat(), dp(16).toFloat(),
        0f, 0f, 0f, 0f)
    return g
}

/* تدرج أفقي مخصص */
fun Context.hgrad(a: Int, b: Int, rightR: Int = 16, leftR: Int = 0): GradientDrawable {
    val g = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(a, b))
    g.cornerRadii = floatArrayOf(
        dp(rightR).toFloat(), dp(rightR).toFloat(),
        dp(rightR).toFloat(), dp(rightR).toFloat(),
        dp(leftR).toFloat(), dp(leftR).toFloat(),
        dp(leftR).toFloat(), dp(leftR).toFloat())
    return g
}

fun Context.triGold(wPx: Int, hPx: Int): android.graphics.drawable.Drawable {
    val path = android.graphics.Path().apply {
        moveTo(0f, 0f)
        lineTo(wPx.toFloat(), hPx / 2f)
        lineTo(0f, hPx.toFloat())
        close()
    }
    val paint = android.graphics.Paint().apply {
        color = 0xFFC9A227.toInt()
        style = android.graphics.Paint.Style.FILL
        isAntiAlias = true
    }
    return object : android.graphics.drawable.Drawable() {
        override fun draw(c: android.graphics.Canvas) { c.drawPath(path, paint) }
        override fun setAlpha(a: Int) { paint.alpha = a }
        override fun setColorFilter(cf: android.graphics.ColorFilter?) { paint.colorFilter = cf }
        @Deprecated("Deprecated in Java", ReplaceWith("TRANSLUCENT"))
        override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
    }
}

fun View.ripple(bg: GradientDrawable) {
    background = RippleDrawable(ColorStateList.valueOf(0x22000000), bg, null)
}

fun View.pressScale() {
    setOnTouchListener { v, e ->
        when (e.action) {
            MotionEvent.ACTION_DOWN -> {
                v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(70).start()
                v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                v.animate().scaleX(1f).scaleY(1f).setDuration(140)
                    .setInterpolator(OvershootInterpolator()).start()
        }
        false
    }
}

fun View.entrance(delay: Long = 0L, dy: Float = 44f) {
    alpha = 0f; translationY = dy
    animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(440)
        .setInterpolator(DecelerateInterpolator()).start()
}

fun View.pop(delay: Long = 0L) {
    scaleX = 0.5f; scaleY = 0.5f; alpha = 0f
    animate().scaleX(1f).scaleY(1f).alpha(1f).setStartDelay(delay).setDuration(450)
        .setInterpolator(OvershootInterpolator(1.5f)).start()
}

fun View.pulse() {
    startAnimation(ScaleAnimation(1f, 1.035f, 1f, 1.035f,
        Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f).apply {
        duration = 1500; repeatMode = Animation.REVERSE; repeatCount = Animation.INFINITE
    })
}

/* ✨ رجّة عنيفة — إجابة غلط أو خطأ يستاهل تنبيه بالجسم كله */
fun View.shake() {
    val d = resources.displayMetrics.density
    animate().translationX(12f * d).setDuration(55).withEndAction {
        animate().translationX(-12f * d).setDuration(80).withEndAction {
            animate().translationX(8f * d).setDuration(70).withEndAction {
                animate().translationX(-5f * d).setDuration(60).withEndAction {
                    animate().translationX(0f).setDuration(50).start()
                }.start()
            }.start()
        }.start()
    }.start()
}

/* ✨ دخول بالفليب ثلاثي الأبعاد — كشف الإجابة بيبان كأن الورقة بتتقلب */
fun View.flipIn(delay: Long = 0L) {
    rotationY = 90f; alpha = 0f
    animate().rotationY(0f).alpha(1f).setStartDelay(delay).setDuration(520)
        .setInterpolator(DecelerateInterpolator()).start()
}

/* ✨ دخول من الجنب — سلايد ناعم للعناصر اللي بتنزل ورا بعضها */
fun View.slideIn(delay: Long = 0L, fromEnd: Boolean = true, dx: Float = 60f) {
    translationX = if (fromEnd) dx else -dx; alpha = 0f
    animate().translationX(0f).alpha(1f).setStartDelay(delay).setDuration(420)
        .setInterpolator(DecelerateInterpolator()).start()
}

fun Context.tv(text: CharSequence, size: Float = 15f, bold: Boolean = false, color: Int = C.INK) =
    PTextView(this).apply {
        this.text = text; textSize = size; setTextColor(color)
        typeface = if (bold) appFontBold() else appFont()
    }

fun Context.edt(hint: String, lines: Int = 1) = EditText(this).apply {
    this.hint = hint; textSize = 15f; setTextColor(C.INK); setHintTextColor(C.GREY)
    typeface = appFont(); background = rounded(Color.WHITE, 14, 2, C.LINE)
    setPadding(dp(14), dp(12), dp(14), dp(12)); minHeight = dp(48)
    if (lines > 1) {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        gravity = Gravity.TOP or Gravity.START; minLines = lines
    }
}

fun Context.btn(text: String, bg: Int = C.NAVY, fg: Int = C.PAPER, r: Int = 16, onClick: (View) -> Unit) =
    PTextView(this).apply {
        this.text = text; textSize = 15.5f; setTextColor(fg)
        setTypeface(appFontBold(), Typeface.BOLD); gravity = Gravity.CENTER
        /* ✨ الزرار الدهبي بقى بتدرّج معدني فاخر بدل لون مسطّح */
        val drawable = if (bg == C.GOLD)
            GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFFF6DC8B.toInt(), 0xFFD9B23A.toInt(), 0xFFBE971F.toInt())).apply {
                cornerRadius = dpf(r); setStroke(dp(1), 0x66FFF3C4.toInt()) }
        else rounded(bg, r)
        background = RippleDrawable(ColorStateList.valueOf(0x33000000), drawable, null)
        elevation = dpf(6); minHeight = dp(52)
        setPadding(dp(18), dp(13), dp(18), dp(13))
        setOnClickListener { v -> onClick(v) }; pressScale()
    }

fun Context.chipBtn(text: String, bg: Int = C.SELBG, fg: Int = C.NAVY, onClick: (View) -> Unit) =
    PTextView(this).apply {
        this.text = text; textSize = 13f; setTextColor(fg)
        setTypeface(appFontBold(), Typeface.BOLD); gravity = Gravity.CENTER
        ripple(rounded(bg, 12)); minHeight = dp(40)
        setPadding(dp(13), dp(9), dp(13), dp(9))
        setOnClickListener { v -> onClick(v) }; pressScale()
    }

fun Context.card() = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = rounded(Color.WHITE, 22, 1, 0xFFEDF0F7.toInt())
    elevation = dpf(7); setPadding(dp(18), dp(18), dp(18), dp(18))
}

fun Context.backBar(title: String, onBack: () -> Unit): LinearLayout {
    val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    val back = PTextView(this).apply {
        text = "→"; textSize = 19f; setTextColor(C.NAVY); gravity = Gravity.CENTER
        ripple(rounded(Color.WHITE, 99, 2, C.LINE)); setTypeface(appFont(), Typeface.BOLD)
        elevation = dpf(2)
    }
    back.setOnClickListener { onBack() }; back.pressScale()
    bar.addView(back, lp(w = dp(44), h = dp(44)))
    /* ⚖️ وزن بدل MATCH — العنوان ياخد المساحة بعد زرار الرجوع ومستحيل يزحلق السهم */
    bar.addView(tv(title, 19f, true, C.INK), lp(w = 0, weight = 1f, l = 12))
    return bar
}

fun Context.row(vararg vs: View) = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
    vs.forEach { addView(it) }
}

fun Context.lp(w: Int = M, h: Int = W, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0, weight: Float = 0f) =
    LayoutParams(w, h).apply { setMargins(dp(l), dp(t), dp(r), dp(b)); this.weight = weight }

/* أندرويد 15 بيرسم التطبيق تحت شريط الحالة وشريط التنقل — الدالة دي بتزوّد المسافة المطلوبة.
   استخدمها على الـ root بعد setContentView:   root.applySystemBarsPadding() */
fun View.applySystemBarsPadding(onBars: (top: Int, bottom: Int) -> Unit = { _, _ -> }) {
    val l = paddingLeft; val t = paddingTop; val r = paddingRight; val b = paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, wi ->
        val bars = wi.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        v.setPadding(l + bars.left, t + bars.top, r + bars.right, b + bars.bottom)
        onBars(bars.top, bars.bottom)
        wi
    }
    ViewCompat.requestApplyInsets(this)
}

/* ═══════════════════════════════════════════════════════════════════
   👑 لوجو المسابقة الذكي — بيقرا من 3 مصادر بالترتيب:
   1) filesDir/logo.png  ← الصورة المستوردة من لوحة الأدمن
   2) res/drawable/logo  ← الصورة المضافة للمشروع (logo.jpg / logo.png)
   3) الرسمة الافتراضية Logo.view ← لو مفيش صورة خالص
   الاستبدال في الشاشات: AppLogo.view(this, size) بدل Logo.view(this, size)
   وبعد استيراد شعار جديد من اللوحة دوس AppLogo.refresh() عشان يتحدث فوراً
   ═══════════════════════════════════════════════════════════════════ */
object AppLogo {
    private var cache: android.graphics.Bitmap? = null
    private var checked = false

    private fun bitmap(ctx: Context): android.graphics.Bitmap? {
        if (checked) return cache
        checked = true
        try {
            val f = java.io.File(ctx.filesDir, "logo.png")
            if (f.exists()) {
                cache = android.graphics.BitmapFactory.decodeFile(f.absolutePath)
                if (cache != null) return cache
            }
            val rid = ctx.resources.getIdentifier("logo", "drawable", ctx.packageName)
            if (rid != 0) {
                cache = android.graphics.BitmapFactory.decodeResource(ctx.resources, rid)
            }
        } catch (e: Exception) { cache = null }
        return cache
    }

    fun view(ctx: Context, sizeDp: Int): View {
        val bm = bitmap(ctx)
        if (bm != null) {
            val hold = FrameLayout(ctx)
            val iv = ImageView(ctx).apply {
                setImageBitmap(bm)
                scaleType = ImageView.ScaleType.FIT_CENTER
                background = ctx.rounded(Color.WHITE, 99)
                clipToOutline = true
                setPadding(ctx.dp(4), ctx.dp(4), ctx.dp(4), ctx.dp(4))
            }
            hold.addView(iv, FrameLayout.LayoutParams(ctx.dp(sizeDp), ctx.dp(sizeDp)))
            return hold
        }
        return Logo.view(ctx, sizeDp)
    }

    /* بعد استيراد شعار جديد أو الرجوع للافتراضي — نفضّي الكاش عشان يتحمّل الجديد */
    fun refresh() { checked = false; cache = null }
}

/* 🔔 زرار الإشعارات الموحّد — بيظهر عدد الإشعارات غير المقروءة */
fun Activity.notifBell(sizeDp: Int = 44): View {
    val unread = try { NotifStore.unread(this) } catch (_: Exception) { 0 }
    val box = FrameLayout(this).apply {
        background = rounded(0x22FFFFFF.toInt(), 99, 1, 0x60C9A227.toInt())
        setOnClickListener {
            Sfx.tick()
            startActivity(android.content.Intent(this@notifBell, NotificationsActivity::class.java))
        }
        pressScale()
    }
    val inner = (sizeDp * 0.56f).toInt().coerceAtLeast(16)
    box.addView(ico("bell", C.GOLDL, 2f), FrameLayout.LayoutParams(dp(inner), dp(inner), Gravity.CENTER))
    if (unread > 0) box.addView(TextView(this).apply {
        text = if (unread > 9) "9+" else unread.toString()
        textSize = 8.5f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        setTypeface(appFontBold(), Typeface.BOLD)
        background = circle(0xFFB03A2E.toInt())
    }, FrameLayout.LayoutParams(dp(19), dp(19), Gravity.TOP or Gravity.END))
    return box
}

/* ═══════════════════════════════════════════════════════════════════════
   ✨ حزمة الفخامة — انتقالات شاشات ناعمة في كل التطبيق
   كل الشاشات بترث FxActivity بدل Activity والموجة الفاخرة بتنطلق لوحدها:
   • فتح شاشة جديدة → فيد ناعم (الجديدة تظهر + القديمة تختفي بنعومة)
   • رجوع / قفل شاشة → فيد ناعم معكوس
   كله كوتلن صافي — من غير أي XML ولا سطور Manifest جديدة
   ═══════════════════════════════════════════════════════════════════════ */
@Suppress("DEPRECATION")
open class FxActivity : Activity() {

    /** فعّل تأكيد الخروج عند زر الرجوع (للشاشات الجذرية) */
    protected var exitConfirmEnabled = false
    protected var exitTitle = "تأكيد الخروج"
    protected var exitMessage = "هل تريد الخروج من البرنامج؟"
    /** لو true: الشاشة دي آخر محطة (الدخول) — الخيار الوحيد هو إغلاق البرنامج */
    protected var exitClosesApp = true
    /** اسم الإجراء الأول في نافذة الخروج (بينفّذ onExitConfirmed) */
    protected var exitActionLabel = "تسجيل الخروج"
    /** الشاشة بتتحط تلقائياً تحت أشرطة النظام (لازم تتقفل في شاشات ملء الشاشة) */
    protected open val autoInsets = true

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        /* أيقونات شريط الحالة بيضا فوق الخلفية الكحلية */
        try {
            androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = false; isAppearanceLightNavigationBars = false }
        } catch (_: Exception) { }
        installBackConfirm()
    }

    /* أندرويد 15+ بيرسم التطبيق تحت أشرطة النظام — نزوّد المسافة تلقائياً لكل الشاشات */
    override fun setContentView(view: View) {
        super.setContentView(view)
        if (autoInsets) {
            (view as? ScrollView)?.clipToPadding = false
            view.applySystemBarsPadding()
        }
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    /** يُستدعى لما المستخدم يختار الإجراء الأول (تسجيل الخروج / إغلاق اللوحة) */
    protected open fun onExitConfirmed() {
        finish()
    }

    /** تسجيل الخروج الكامل والرجوع لشاشة الدخول */
    protected fun doLogout() {
        Session.name = ""; Session.subject = ""; Session.stageId = ""
        Session.matchId = ""; Session.sectionId = ""; Session.adminRole = ""
        Sfx.whoosh()
        startActivity(android.content.Intent(this, com.church.quiz.user.LoginActivity::class.java)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }

    private fun installBackConfirm() {
        /* أندرويد 13+ (الرجوع التنبؤي): لازم كولباك صريح وإلا onBackPressed مش بيتنادى */
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT) { onBackRequested() }
        }
    }

    /** نقطة الرجوع الموحّدة — أي شاشة تقدر تعمل لها override */
    open fun onBackRequested() {
        if (exitConfirmEnabled) showExitSheet() else finish()
    }

    /** فتح نافذة تأكيد الخروج — لزرار «خروج» اللي جوه الشاشة نفسها */
    protected fun requestExit() {
        if (exitConfirmEnabled) showExitSheet()
        else onBackRequested()
    }

    /** نافذة الخروج: الإجراء الأول / تسجيل الخروج / الخروج من البرنامج / إلغاء */
    private fun showExitSheet() {
        val list = ArrayList<ChoiceBtn>()
        val loggedIn = Session.name.isNotBlank()
        if (!exitClosesApp) {
            if (exitActionLabel == "تسجيل الخروج")
                /* الشاشة الجذرية: أول اختيار هو تسجيل الخروج الكامل والرجوع لشاشة الدخول */
                list.add(ChoiceBtn("تسجيل الخروج", C.GOLD, C.NAVYD) { doLogout() })
            else {
                list.add(ChoiceBtn(exitActionLabel, C.GOLD, C.NAVYD) { onExitConfirmed() })
                if (loggedIn)
                    list.add(ChoiceBtn("تسجيل الخروج", 0x33FFFFFF, Color.WHITE) { doLogout() })
            }
        }
        list.add(ChoiceBtn("الخروج من البرنامج", 0xFFB03A2E.toInt(), Color.WHITE) { finishAffinity() })
        premiumDialog("logout", exitTitle, exitMessage, list, "إلغاء")
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        onBackRequested()
    }
}

/* ✨ توهج دهبي نابض حوالين النص — لمسة فخامة للعناوين والترحيب */
fun TextView.glowPulse(color: Int = 0x80E7C568.toInt(), maxR: Float = 14f) {
    setLayerType(View.LAYER_TYPE_SOFTWARE, null)
    val anim = android.animation.ValueAnimator.ofFloat(3f, maxR).apply {
        duration = 1400
        repeatMode = android.animation.ValueAnimator.REVERSE
        repeatCount = android.animation.ValueAnimator.INFINITE
        addUpdateListener { a -> setShadowLayer(a.animatedValue as Float, 0f, 0f, color) }
    }
    /* 🧹 الأنيميشن اللانهائي لازم يقف لما الشاشة تتشال، وإلا بيفضل شغال ماسك الـActivity */
    addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) { if (!anim.isStarted) anim.start() }
        override fun onViewDetachedFromWindow(v: View) { anim.cancel() }
    })
    anim.start()
}

/* ✨ عدّاد متحرك — الرقم يطير من صفر للقيمة بنعومة (للكروت والإحصائيات) */
fun TextView.countUp(to: Int, dur: Long = 900L) {
    if (to <= 0) { text = "0"; return }
    android.animation.ValueAnimator.ofInt(0, to).apply {
        duration = dur; interpolator = DecelerateInterpolator()
        addUpdateListener { a -> text = (a.animatedValue as Int).toString() }
    }.start()
}

/* ✨ عدّاد بين رقمين — للنتيجة اللي بتتغير في الماتش (زيادة أو خصم) */
fun TextView.countTo(from: Int, to: Int, dur: Long = 520L) {
    if (from == to) { text = to.toString(); return }
    android.animation.ValueAnimator.ofInt(from, to).apply {
        duration = dur; interpolator = DecelerateInterpolator()
        addUpdateListener { a -> text = (a.animatedValue as Int).toString() }
    }.start()
}

/* 🌌 خلفية أورورا ناعمة — هالات دهبية/زرقاء بتتحرك ببطء ورا شاشة الدخول */
class AuroraView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var t = 0f
    private var sh1: android.graphics.Shader? = null
    private var sh2: android.graphics.Shader? = null
    private var sh3: android.graphics.Shader? = null
    private var r1 = 0f; private var r2 = 0f; private var r3 = 0f

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        r1 = w * 0.62f; r2 = w * 0.58f; r3 = w * 0.44f
        fun sh(r: Float, c: Int) = android.graphics.RadialGradient(
            0f, 0f, r, c, c and 0x00FFFFFF, android.graphics.Shader.TileMode.CLAMP)
        sh1 = sh(r1, 0x33E7C568)
        sh2 = sh(r2, 0x222A62C9)
        sh3 = sh(r3, 0x22C9A227)
    }

    private fun blob(c: Canvas, x: Float, y: Float, r: Float, sh: android.graphics.Shader?) {
        if (sh == null) return
        p.shader = sh
        c.save(); c.translate(x, y); c.drawCircle(0f, 0f, r, p); c.restore()
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        t += 0.006f
        val s1 = Math.sin(t.toDouble()).toFloat()
        val s2 = Math.cos((t * 0.8f).toDouble()).toFloat()
        blob(c, w * (0.22f + 0.04f * s1), h * 0.16f, r1, sh1)
        blob(c, w * (0.86f + 0.04f * s2), h * 0.30f, r2, sh2)
        blob(c, w * (0.50f + 0.03f * s1), h * (0.06f + 0.02f * s2), r3, sh3)
        postInvalidateOnAnimation()
    }
}

/* ✨ وميض شاشة لمرة واحدة — إحساس فوري بالإجابة الصح (أخضر) أو الغلط (أحمر) */
fun Activity.screenFlash(color: Int, peak: Float = 0.42f, hold: Long = 950L, fade: Long = 420L) {
    val host = findViewById<ViewGroup>(android.R.id.content) ?: return
    val v = View(this).apply { setBackgroundColor(color); alpha = 0f; isClickable = false; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
    host.addView(v, ViewGroup.LayoutParams(M, M))
    v.animate().alpha(peak).setDuration(90).withEndAction {
        v.postDelayed({
            v.animate().alpha(0f).setDuration(fade).withEndAction {
                try { host.removeView(v) } catch (_: Exception) {}
            }.start()
        }, hold)
    }.start()
}

/* 🫙 حالة فاضية أنيقة — بدل سطر نص عائم */
fun Context.emptyState(icon: String, title: String, sub: String = ""): LinearLayout {
    val col = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        background = rounded(0xFFF8F9FC.toInt(), 20, 1, C.LINE)
        setPadding(dp(18), dp(22), dp(18), dp(22))
    }
    val badge = FrameLayout(this).apply { background = circle(0x1AC9A227.toInt(), 1, 0x55C9A227.toInt()) }
    badge.addView(ico(icon, C.GOLD, 2.2f), FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER))
    col.addView(badge, lp(w = dp(58), h = dp(58)))
    col.addView(tv(title, 14.5f, true, C.NAVY).apply { gravity = Gravity.CENTER }, lp(w = M, t = 10))
    if (sub.isNotBlank())
        col.addView(tv(sub, 12f, false, C.GREY).apply { gravity = Gravity.CENTER }, lp(w = M, t = 4))
    return col
}

/* ✨ انفجار لمعة دهبية لمرة واحدة — احتفال بالإنجاز (خلصت الحصة / الأسئلة كاملة) */
class SparkBurst(context: Context, private val cx: Float, private val cy: Float, count: Int = 34) :
    View(context) {
    private val rise = context.dpf(5)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rnd = java.util.Random()
    private val n = count
    private val ang = FloatArray(n); private val sp = FloatArray(n)
    private val sz = FloatArray(n); private val dl = FloatArray(n)
    private val col = IntArray(n)
    private val palette = intArrayOf(0xFFE7C568.toInt(), 0xFFC9A227.toInt(),
        0xFFFFD966.toInt(), 0xFFFFFFFF.toInt())
    private var t = 0f
    private val loop = object : Runnable {
        override fun run() {
            t += 0.018f; invalidate()
            if (t < 1.1f) postOnAnimation(this)
            else (parent as? ViewGroup)?.removeView(this@SparkBurst)
        }
    }

    init {
        for (i in 0 until n) {
            ang[i] = rnd.nextFloat() * 6.28318f
            sp[i] = context.dpf(5) + rnd.nextFloat() * context.dpf(9)
            sz[i] = context.dpf(2) + rnd.nextFloat() * context.dpf(3)
            dl[i] = rnd.nextFloat() * 0.2f
            col[i] = palette[rnd.nextInt(palette.size)]
        }
        postDelayed(loop, 30L)
    }

    override fun onDraw(c: Canvas) {
        for (i in 0 until n) {
            val k = (t - dl[i]) / 0.9f
            if (k <= 0f) continue
            val kk = k.coerceIn(0f, 1f)
            val d = sp[i] * (1f - (1f - kk) * (1f - kk))
            val x = cx + Math.cos(ang[i].toDouble()).toFloat() * d
            val y = cy + Math.sin(ang[i].toDouble()).toFloat() * d - kk * rise
            p.color = col[i]
            p.alpha = ((1f - kk) * 255).toInt()
            c.drawCircle(x, y, sz[i] * (1f - 0.45f * kk), p)
        }
    }
}

/** ✨ انفجار لمعة دهبية فوق الشاشة — مرّر الفيو اللي عايز اللمعة تطلع من قلبه */
fun Activity.sparkBurst(anchor: View? = null, count: Int = 34) {
    val content = findViewById<ViewGroup>(android.R.id.content) ?: return
    fun fire(c: ViewGroup) {
        if (c.width <= 0) { c.post { sparkBurst(anchor, count) }; return }
        val cOut = IntArray(2); c.getLocationInWindow(cOut)
        var x = c.width / 2f; var y = c.height / 3f
        if (anchor != null) {
            val out = IntArray(2); anchor.getLocationInWindow(out)
            x = out[0] - cOut[0] + anchor.width / 2f
            y = out[1] - cOut[1] + anchor.height / 2f
        }
        c.addView(SparkBurst(this, x, y, count), ViewGroup.LayoutParams(M, M))
    }
    fire(content)
}

/* ═══════════════════════════════════════════════════════════════════════
   ✨ القايمة المنسدلة الفخمة — سهلة وبإيدينا من غير سبينر أندرويد
   • رأس كحلي فخم: أيقونة + اسم القايمة + الاختيار الحالي + سهم بيلف
   • تدوس عليه تفتح صفوف مترتبة بإطار دهبي للاختيار الحالي و✓ جنب الاسم
   • بتنفتح بترتيب متدرج حلو — وبتتقفل لوحدها بعد الاختيار أو لما
     قايمة تانية تفتح (عن طريق onOpened)
   الاستخدام:
     val box = ChooserBox(this, "🏟", "المرحلة")
     box.onSelect = { it -> ... }
     box.onOpened = { other.close() }
     box.setItems(listOf(ChooserBox.Item("id1","الاسم","شارة")), "id1")
   ═══════════════════════════════════════════════════════════════════════ */
class ChooserBox(ctx: Context, icon: String, label: String) : LinearLayout(ctx) {

    data class Item(val id: String, val title: String, val badge: String = "")

    private val headValue = PTextView(ctx)
    private val arrow = PTextView(ctx)
    private val listHold = LinearLayout(ctx)
    private var items: List<Item> = emptyList()
    private var selectedId = ""

    var onSelect: ((Item) -> Unit)? = null
    var onOpened: ((ChooserBox) -> Unit)? = null
    var emptyText = "مفيش حاجة لسه"
    var open = false; private set

    /* ⚙️ ChooserBox عبارة عن View مش Context — فبنلفّ دوال التصميم حوالين
       الـ context بتاع الفيو نفسه، وكل النداءات جوه القايمة تشتغل عادي */
    private fun dp(v: Int) = context.dp(v)
    private fun dpf(v: Int) = context.dpf(v)
    private fun appFont(): Typeface = context.appFont()
    private fun rounded(color: Int, r: Int = 12, stroke: Int = 0, strokeColor: Int = C.INK) =
        context.rounded(color, r, stroke, strokeColor)
    private fun tv(text: CharSequence, size: Float = 15f, bold: Boolean = false, color: Int = C.INK) =
        context.tv(text, size, bold, color)
    private fun lp(w: Int = M, h: Int = W, l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0,
                   weight: Float = 0f) = context.lp(w, h, l, t, r, b, weight)

    init {
        orientation = LinearLayout.VERTICAL
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF1F3C70.toInt(), 0xFF122A52.toInt())).apply {
                cornerRadius = dpf(16); setStroke(dp(1), 0x59C9A227.toInt()) }
            elevation = dpf(3)
            setPadding(dp(12), dp(9), dp(12), dp(9)) }
        head.addView(PTextView(ctx).apply {
            text = icon; textSize = 15f; gravity = Gravity.CENTER
            background = rounded(0x26C9A227.toInt(), 99, 1, 0x59C9A227.toInt()) },
            lp(w = dp(34), h = dp(34), r = 9))
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(label, 9.5f, false, 0xA6FFFFFF.toInt()).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        col.addView(headValue.apply {
            textSize = 14.5f; setTextColor(Color.WHITE)
            setTypeface(appFont(), Typeface.BOLD)
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        }, lp(t = 1))
        /* ⚖️ القاعدة الذهبية في السطر الأفقي: عمود الاسم بـ weight (عرض 0)،
           وكل الأخوات عرضها WRAP — كده الاسم ياخد المساحة الفاضية على طول
           ومستحيل ينضغط لصفر، والسهم ▾ عمره ما يختفي بره الشاشة */
        head.addView(col, lp(w = 0, weight = 1f, l = 3))
        head.addView(arrow.apply {
            text = "▾"; textSize = 17f; setTextColor(0xFFE7C568.toInt())
            setTypeface(appFont(), Typeface.BOLD) }, lp(w = W, l = 8))
        head.setOnClickListener { toggle() }
        head.pressScale()
        /* 📏 ارتفاع ثابت للكارت — مستحيل يتمدد مهما حصل (كان بيتشد في بعض النسخ) */
        addView(head, lp(h = dp(54)))
        listHold.orientation = LinearLayout.VERTICAL
        listHold.setPadding(dp(3), dp(7), dp(3), dp(3))
        listHold.visibility = View.GONE
        addView(listHold, lp())
    }

    fun setItems(list: List<Item>, selId: String, animate: Boolean = false) {
        items = list; selectedId = selId
        headValue.text = list.firstOrNull { it.id == selId }?.title ?: emptyText
        if (open) rebuild(true) else if (animate) rebuild(false)
    }

    fun toggle() {
        if (open) { close(); return }
        open = true
        arrow.animate().rotation(180f).setDuration(220).start()
        listHold.visibility = View.VISIBLE
        rebuild(true)
        onOpened?.invoke(this)
    }

    fun close() {
        if (!open) return
        open = false
        arrow.animate().rotation(0f).setDuration(180).start()
        listHold.visibility = View.GONE
    }

    /* تفتح القايمة لو مقفولة — للترتيب المتسلسل: تختار المرحلة تلاقي الماتشات فاتحة قدامك */
    fun openNow() { if (!open) toggle() }

    private fun rebuild(anim: Boolean) {
        listHold.removeAllViews()
        if (items.isEmpty()) {
            listHold.addView(tv(emptyText, 12.5f, false, C.GREY).apply {
                gravity = Gravity.CENTER
                background = rounded(0xFFF6F7FB.toInt(), 14, 1, C.LINE)
                setPadding(dp(10), dp(10), dp(10), dp(10)) }, lp())
            return
        }
        items.forEachIndexed { i, item ->
            val sel = item.id == selectedId
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = rounded(if (sel) 0x16C9A227.toInt() else Color.WHITE, 14, 1,
                    if (sel) 0x99C9A227.toInt() else C.LINE)
                elevation = dpf(if (sel) 3 else 1)
                setPadding(dp(12), dp(10), dp(12), dp(10)) }
            row.addView(tv(item.title, 13.5f, true, C.INK).apply {
                maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END },
                lp(w = 0, weight = 1f))
            if (item.badge.isNotBlank())
                row.addView(tv(item.badge, 10f, true, 0xFF8A6D1A.toInt()).apply {
                    background = rounded(0x1AC9A227.toInt(), 99, 1, 0x4DC9A227.toInt())
                    setPadding(dp(9), dp(3), dp(9), dp(3)) }, lp(w = W, l = 6, r = 6))
            if (sel) row.addView(tv("✓", 14.5f, true, C.GOLD), lp(w = W, l = 2))
            row.setOnClickListener {
                Sfx.tick()
                close()
                if (item.id != selectedId) {
                    selectedId = item.id
                    headValue.text = item.title
                    rebuild(false)
                    onSelect?.invoke(item)
                } }
            row.pressScale()
            listHold.addView(row, lp(t = if (i == 0) 0 else 6))
            if (anim) row.entrance((26L * i).coerceAtMost(200L), 14f)
        }
    }
}

/* ⭕ حلقة تقدم دائرية — بتتملي بأنيميشن، دهبية وهي ناقصة وخضرا لما تكتمل */
class ProgressRing(ctx: Context) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 5f * d; color = 0xFFE6E9F2.toInt() }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 5f * d; strokeCap = Paint.Cap.ROUND }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; isFakeBoldText = true; textSize = 12.5f * d
        typeface = ctx.appFont() }
    private val box = android.graphics.RectF()
    private var shown = 0f
    private var label = ""

    fun bind(frac: Float, color: Int, text: String) {
        arc.color = color; txt.color = color; label = text
        val to = frac.coerceIn(0f, 1f)
        android.animation.ValueAnimator.ofFloat(0f, to).apply {
            duration = 650; interpolator = DecelerateInterpolator()
            addUpdateListener { shown = it.animatedValue as Float; invalidate() }
        }.start()
    }

    override fun onDraw(c: Canvas) {
        val pad = arc.strokeWidth / 2f + 1f
        box.set(pad, pad, width - pad, height - pad)
        c.drawOval(box, track)
        if (shown > 0f) c.drawArc(box, -90f, 360f * shown, false, arc)
        val y = height / 2f - (txt.descent() + txt.ascent()) / 2f
        c.drawText(label, width / 2f, y, txt)
    }
}

/* ═══════════════════════════════════════════════════════════════════════
   📋 كارت الفقرة المشترك — نسخة الحلقة الدائرية الأنيقة:
   • أيقونة + الاسم + الوصف + نوع الأسئلة الثابت + حلقة تقدم دائرية بالحالة
   • شارة الزملاء فوق الكارت: «أ/ فلان أضاف أسئلة هنا» — للخادم اللي في نفس
     المادة وكتب في الفقرة دي من الماتش ده — والاسم بيفضل محفوظ باسمه
   ═══════════════════════════════════════════════════════════════════════ */
fun Context.sectionCardView(sec: SectionDef, my: Int, need: Int, isBossSec: Boolean,
                            writers: List<String>, peerStatus: String = "", onClick: () -> Unit): LinearLayout {
    val full = need > 0 && my >= need
    val card = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        background = rounded(if (full) 0xFFF0F9F0.toInt() else Color.WHITE, 16, 1,
            if (full) 0xFF2E7D32.toInt() else if (isBossSec) 0x66C9A227.toInt() else C.LINE)
        setPadding(dp(12), dp(11), dp(12), dp(11))
        elevation = dpf(2) }
    card.addView(PTextView(this).apply {
        text = sec.icon; textSize = 16f; gravity = Gravity.CENTER
        background = rounded(C.CREAM, 99) }, lp(w = dp(38), h = dp(38)))
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    if (writers.isNotEmpty()) {
        val names = writers.map { "أ/ " + it }
        val shown = when (names.size) {
            1 -> names[0]
            2 -> names[0] + " و" + names[1]
            else -> names[0] + " و " + (names.size - 1) + " آخرين" }
        val verb = when (names.size) { 1 -> "أضاف"; 2 -> "أضافا"; else -> "أضافوا" }
        val statusTxt = if (peerStatus.isNotBlank()) " — " + peerStatus else ""
        col.addView(tv("$shown $verb أسئلة هنا$statusTxt", 10.5f, true, 0xFF8A6D1A.toInt()).apply {
            background = rounded(0x1AC9A227.toInt(), 99, 1, 0x55C9A227.toInt())
            setPadding(dp(9), dp(3), dp(9), dp(3)) }, lp(b = 4))
    }
    col.addView(tv(sec.name, 15f, true, C.INK))
    if (sec.desc.isNotBlank()) col.addView(tv(sec.desc, 10.5f, false, C.GREY), lp(t = 1))
    val typeColor = if (isBossSec) 0xFF8A6D1A.toInt() else 0xFF1B6FA8.toInt()
    col.addView(tv("نوع الأسئلة: " + Store.qtypeLabel(sec.qtype) +
            if (isBossSec) "  •  فقرة الأدمن" else "",
            10.5f, true, typeColor).apply {
            background = rounded(if (isBossSec) 0x1AC9A227.toInt() else 0x141B6FA8.toInt(), 99)
            setPadding(dp(10), dp(3), dp(10), dp(3)) }, lp(w = W, t = 6))
    card.addView(col, LinearLayout.LayoutParams(0, W, 1f).apply { setMargins(dp(10), 0, dp(8), 0) })
    if (need > 0) {
        val green = 0xFF2E7D32.toInt()
        val side = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        val ring = ProgressRing(this)
        ring.bind(my.toFloat() / need, if (full) green else C.GOLD, "$my/$need")
        side.addView(ring, LinearLayout.LayoutParams(dp(54), dp(54)))
        side.addView(tv(if (full) "مكتملة" else "ناقصة", 10f, true,
            if (full) green else 0xFF8A6D1A.toInt()), lp(t = 3))
        card.addView(side, lp(w = W))
    } else {
        card.addView(PTextView(this).apply {
            text = if (my > 0) "$my سؤال" else "—"
            textSize = 11.5f; setTypeface(appFont(), Typeface.BOLD); gravity = Gravity.CENTER
            setTextColor(C.GREY)
            background = rounded(0x14C9A227.toInt(), 12)
            setPadding(dp(9), dp(6), dp(9), dp(6)) }, lp(w = W))
    }
    card.setOnClickListener { onClick() }
    card.pressScale()
    return card
}

/* اسماء الزملاء اللي كتبوا في فقرة من ماتش — لنفس المادة وبغير اللي ماسأل — محفوظة باسمهم */
fun writersOf(matchId: String, sectionId: String, subject: String, exceptName: String): List<String> =
    Store.entries
        .filter { it.subject == subject }
        .flatMap { e -> e.questions
            .filter { it.matchId == matchId && it.sectionId == sectionId }
            .map { e.name.trim() } }
        .filter { it.isNotEmpty() && it.trim() != exceptName.trim() }
        .distinct()

/** ملخص حالة أسئلة الزملاء في الفقرة — بيظهر على كارت الفقرة نفسه */
fun peerStatusOf(matchId: String, sectionId: String, subject: String, exceptName: String): String {
    val st = Store.entries
        .filter { it.subject == subject && it.name.trim() != exceptName.trim() }
        .flatMap { e -> e.questions
            .filter { it.matchId == matchId && it.sectionId == sectionId }
            .map { it.status } }
    if (st.isEmpty()) return ""
    return when {
        st.any { it == "new" } -> "منتظر الاعتماد"
        st.any { it == "reviewed" } -> "في المراجعة"
        st.any { it == "rejected" } -> "اترفض"
        st.all { it == "approved" } -> "اتقبل"
        else -> ""
    }
}

/* ═══════════════════════════════════════════════════════════════════════
   🔒 سؤال خادم تاني في نفس الفقرة — متبلور بالكامل:
   • بيظهر اسم صاحبه وحالة الاعتماد بس
   • نص السؤال والاختيارات بيتحولوا لخطوط مبلورة — مفيش أي محتوى مقروء
   • الفقرة نفسها تفضل مفتوحة للخادم يكتب حصته عادي
   ═══════════════════════════════════════════════════════════════════════ */

/** حالة السؤال بالعربي + ألوانها — للاستخدام في كروت الزملاء */
fun quizStatusStyle(status: String): Triple<String, Int, Int> = when (status) {
    "approved" -> Triple("اتقبل", 0x142E7D32.toInt(), 0xFF2E7D32.toInt())
    "reviewed" -> Triple("في المراجعة", 0x141B3564.toInt(), C.NAVY)
    "rejected" -> Triple("اترفض", 0x14B03A2E.toInt(), C.RED)
    else -> Triple("منتظر الاعتماد", 0x1AC9A227.toInt(), 0xFF8A6D1A.toInt())
}

/** خطوط مبلورة بتحاكي نص السؤال من غير ما تكشفه — شغالة على كل إصدارات أندرويد */
class BlurLinesView(ctx: Context, seed: Int) : View(ctx) {
    private val rnd = java.util.Random(seed.toLong())
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF9AA6BA.toInt()
        maskFilter = BlurMaskFilter(context.dpf(4), BlurMaskFilter.Blur.NORMAL)
    }

    init { setLayerType(View.LAYER_TYPE_SOFTWARE, null) }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val lineH = context.dpf(11).toFloat()
        val gap = context.dpf(11).toFloat()
        var y = context.dpf(8).toFloat()
        var i = 0
        while (y + lineH <= h - context.dpf(4) && i < 4) {
            val frac = when (i) {
                2 -> 0.46f + rnd.nextFloat() * 0.22f
                3 -> 0.30f + rnd.nextFloat() * 0.20f
                else -> 0.62f + rnd.nextFloat() * 0.32f
            }
            val rw = w * frac
            c.drawRoundRect(w - rw, y, w, y + lineH, lineH / 2f, lineH / 2f, paint)
            y += lineH + gap
            i++
        }
    }
}

/** كارت سؤال زميل: الاسم + الحالة فوق، والمحتوى متبلور تحته */
fun Context.quizBlurredCard(owner: String, status: String, seed: Int = 0): LinearLayout {
    val (statusText, stBg, stFg) = quizStatusStyle(status)
    val card = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(0xFFFFFDF7.toInt(), 16, 1, 0x66C9A227.toInt())
        elevation = dpf(2); setPadding(dp(12), dp(10), dp(12), dp(10))
    }
    val head = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    head.addView(TextView(this).apply {
        text = "👤"; textSize = 15f; gravity = Gravity.CENTER
        background = circle(0x14C9A227, 1, 0x66C9A227.toInt())
    }, lp(w = dp(38), h = dp(38), r = 10))
    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    col.addView(tv("أ/ $owner", 13.5f, true, C.NAVY))
    col.addView(tv("ضاف السؤال هنا • $statusText", 10.5f, true, stFg).apply {
        background = rounded(stBg, 99); setPadding(dp(8), dp(2), dp(8), dp(2)) }, lp(w = W, t = 3))
    head.addView(col, lp(w = 0, weight = 1f, l = 10))
    head.addView(tv("🔒", 14f, true, C.GOLD), lp(w = W))
    card.addView(head, lp(w = M))

    val blurWrap = FrameLayout(this).apply {
        background = rounded(0xFFF3F5FA.toInt(), 12)
    }
    blurWrap.addView(BlurLinesView(this, seed), FrameLayout.LayoutParams(M, M))
    blurWrap.addView(tv("🔒 محتوى السؤال مخفي", 10f, true, 0xFF8A6D1A.toInt()).apply {
        background = rounded(0xF2FFF9E8.toInt(), 99, 1, 0x88C9A227.toInt())
        setPadding(dp(10), dp(3), dp(10), dp(3))
    }, FrameLayout.LayoutParams(W, W, Gravity.CENTER))
    card.addView(blurWrap, lp(w = M, h = dp(84), t = 8))
    return card
}

/* ═══════════════════════════════════════════════════════════════
   أدوات احترافية مشتركة — تأكيد الخروج + حوارات أنيقة
   ═══════════════════════════════════════════════════════════════ */

/** يعرض حوار تأكيد احترافي (أيقونة + عنوان + رسالة + زرين) */
fun Activity.confirmExit(
    title: String = "تأكيد الخروج",
    message: String = "هل تريد الخروج من البرنامج؟",
    positive: String = "الخروج",
    negative: String = "إلغاء",
    onConfirm: () -> Unit
) {
    premiumDialog("logout", title, message,
        listOf(ChoiceBtn(positive, 0xFFB03A2E.toInt(), Color.WHITE) { onConfirm() }), negative)
}

/** الحوار الفخم الموحّد: كارت كحلي بإطار دهبي + أيقونة فيكتور + أزرار بعرض كامل */
fun Activity.premiumDialog(icon: String, title: String, sub: String?,
                           buttons: List<ChoiceBtn>, cancelLabel: String = "إلغاء") {
    val dlg = android.app.Dialog(this)
    dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
    dlg.setCancelable(true)
    val card = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xFF1F3C70.toInt(), 0xFF0F2040.toInt())).apply {
            cornerRadius = dpf(26); setStroke(dp(1), 0x99C9A227.toInt()) }
        setPadding(dp(22), dp(24), dp(22), dp(16))
    }
    val badge = FrameLayout(this).apply { background = circle(0x22C9A227, 1, 0x80C9A227.toInt()) }
    badge.addView(ico(icon, C.GOLDL, 2f), FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER))
    card.addView(badge, lp(w = dp(58), h = dp(58)))
    card.addView(tv(title, 19f, true, Color.WHITE).apply { gravity = Gravity.CENTER }, lp(w = M, t = 12))
    if (!sub.isNullOrBlank())
        card.addView(tv(sub, 13.5f, false, C.CREAM).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.2f) },
            lp(w = M, t = 6))
    buttons.forEachIndexed { i, b ->
        card.addView(btn(b.label, bg = b.color, fg = b.textColor, r = 16) { dlg.dismiss(); b.onClick() },
            lp(w = M, t = if (i == 0) 16 else 8))
    }
    card.addView(chipBtn(cancelLabel, bg = 0x22FFFFFF, fg = Color.WHITE) { dlg.dismiss() },
        lp(w = M, t = 8))
    dlg.setContentView(card)
    dlg.window?.setBackgroundDrawableResource(android.R.color.transparent)
    dlg.window?.setLayout((resources.displayMetrics.widthPixels * 0.88).toInt(),
        ViewGroup.LayoutParams.WRAP_CONTENT)
    dlg.window?.setDimAmount(0.65f)
    dlg.show()
    card.pop()
}

/**
 * يفعّل تأكيد الخروج عند الضغط على زر الرجوع في النظام.
 * يستدعى من onCreate في أي Activity رئيسية.
 */
fun Activity.enableExitConfirm(
    title: String = "تأكيد الخروج",
    message: String = "هل تريد الخروج من البرنامج؟"
) {
    if (android.os.Build.VERSION.SDK_INT >= 33) {
        onBackInvokedDispatcher.registerOnBackInvokedCallback(
            android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT
        ) {
            confirmExit(title, message) { finishAffinity() }
        }
    }
}


/* ═══════════════════════════════════════════════════════════════
   طبقة توافق — عشان أي كود قديم بيستدعي الأسماء دي ميكسرش
   ═══════════════════════════════════════════════════════════════ */


/* ═══════════════════════════════════════════════════════════════
   طبقة توافق — تطابق الاستدعاءات القديمة والجديدة
   ═══════════════════════════════════════════════════════════════ */



/**
 * زر اختيار داخل choiceDialog
 * يدعم كل الأشكال الشائعة:
 *   ChoiceBtn("حفظ") { }
 *   ChoiceBtn("حذف", C.RED) { }
 *   ChoiceBtn("حذف", C.RED, Color.WHITE) { }
 */
data class ChoiceBtn(
    val label: String,
    val color: Int = C.NAVY,
    val textColor: Int = Color.WHITE,
    val onClick: () -> Unit = {}
) {
    constructor(label: String, onClick: () -> Unit) : this(label, C.NAVY, Color.WHITE, onClick)
    constructor(label: String, color: Int, onClick: () -> Unit) : this(label, color, Color.WHITE, onClick)
}

/** حوار اختيارات — الشكل الأساسي */
fun Activity.choiceDialog(
    title: String,
    buttons: List<ChoiceBtn>,
    cancelLabel: String = "إلغاء"
) {
    choiceDialog(title, null, buttons, cancelLabel)
}

/** حوار اختيارات — مع عنوان فرعي (String ثاني) */
fun Activity.choiceDialog(
    title: String,
    sub: String?,
    buttons: List<ChoiceBtn>,
    cancelLabel: String = "إلغاء"
) {
    premiumDialog("alert", title, sub, buttons, cancelLabel)
}

/* ═══════════════════════════════════════════════════════════════════════
   🧼 Plain + PTextView — نص احترافي من غير إيموجي:
   • أي إيموجي وسط نص بيتشال تلقائياً
   • لو النص كله إيموجي (أيقونة) بيترسم مكانه أيقونة فيكتور أنيقة بلون النص
   ═══════════════════════════════════════════════════════════════════════ */
object Plain {
    fun isEmo(cp: Int): Boolean = when (cp) {
        0x2713, 0x2714, 0x2715, 0x2716, 0x2726, 0x2605, 0x2606 -> false
        0xFE0F, 0x200D, 0x20E3, 0x00A9, 0x00AE, 0x2122, 0x21A9, 0x21AA -> true
        in 0x1F000..0x1FAFF -> true
        in 0x2600..0x26FF -> true
        in 0x2700..0x27BF -> true
        in 0x2B00..0x2BFF -> true
        in 0x2300..0x23FF -> true
        else -> false
    }

    fun hasEmo(s: CharSequence): Boolean {
        var i = 0
        while (i < s.length) { val cp = Character.codePointAt(s, i); if (isEmo(cp)) return true; i += Character.charCount(cp) }
        return false
    }

    fun strip(s: String): String {
        if (!hasEmo(s)) return s
        val sb = StringBuilder(); var i = 0
        while (i < s.length) {
            val cp = Character.codePointAt(s, i)
            if (!isEmo(cp)) sb.appendCodePoint(cp)
            i += Character.charCount(cp)
        }
        return sb.toString().replace(Regex("(?<=\\S) {2,}(?=\\S)"), " ").trim(' ', '\u00a0')
    }

    /** النص أيقونة صرفة (إيموجي بس) ؟ */
    fun isGlyphOnly(s: String): Boolean = s.isNotBlank() && hasEmo(s) && strip(s).isBlank()

    fun kind(s: String): String {
        var i = 0
        while (i < s.length) {
            val cp = Character.codePointAt(s, i)
            if (isEmo(cp) && cp != 0xFE0F && cp != 0x200D) return when (cp) {
                0x1F3C6, 0x1F947, 0x1F3C5 -> "trophy"
                0x1F6E1, 0x2694, 0x1F512, 0x1F510, 0x1F511 -> "shield"
                0x1F3AC, 0x1F3AE, 0x25B6, 0x1F4FD -> "play"
                0x1F4CB, 0x1F4DC, 0x1F4ED -> "list"
                0x2753, 0x2754 -> "help"
                0x1F9D1, 0x1F465, 0x1F464, 0x1F64B -> "users"
                0x1F4DD, 0x270F, 0x270D -> "edit"
                0x1F451 -> "crown"
                0x1F5D1, 0x1F9F9 -> "trash"
                0x2705, 0x2611, 0x1F7E2 -> "check"
                0x26A0, 0x1F6A8, 0x1F9E8 -> "alert"
                0x1F4E4, 0x1F4F2, 0x1F4E8, 0x1F4E3 -> "send"
                0x1F4DA, 0x1F4D6 -> "book"
                0x1F9E0 -> "brain"
                0x2795 -> "plus"
                0x1F50D, 0x1F441 -> "eye"
                0x1F5BC, 0x1F3A8 -> "image"
                0x1F3AF, 0x1F4CC, 0x1F3C1, 0x1F535, 0x1F534 -> "flag"
                0x1F3DF, 0x1F3DB -> "landmark"
                0x26BD -> "ball"
                0x274C, 0x1F480 -> "x"
                0x1F525, 0x26A1 -> "bolt"
                0x1F4BE, 0x2B07, 0x1F53D -> "download"
                0x1F500, 0x267B -> "refresh"
                0x23F1, 0x23F3, 0x1F570 -> "timer"
                0x1F4CA, 0x2699 -> "sliders"
                0x1F4C4, 0x1F4D1 -> "pdf"
                0x1F4D7 -> "table"
                0x1F3B5 -> "music"
                0x1F4A1 -> "bulb"
                0x1F5FA -> "globe"
                0x1F3D7, 0x1F4E6 -> "layers"
                0x1F91D -> "hands"
                0x26EA -> "landmark"
                0x232B -> "back"
                0x1F53C -> "next"
                else -> "star"
            }
            i += Character.charCount(cp)
        }
        return "star"
    }
}

class PTextView(ctx: Context) : TextView(ctx) {
    private var glyph: IconView? = null
    private var glyphKind = "star"

    override fun setText(text: CharSequence?, type: TextView.BufferType?) {
        val raw = text?.toString() ?: ""
        if (Plain.hasEmo(raw)) {
            val clean = Plain.strip(raw)
            if (clean.isEmpty()) {
                glyphKind = Plain.kind(raw)
                val g = glyph
                if (g == null) glyph = IconView(context, glyphKind, currentTextColor, 2.2f) else g.set(glyphKind, currentTextColor)
                super.setText("", type)
            } else { glyph = null; super.setText(clean, type) }
        } else { glyph = null; super.setText(text, type) }
        invalidate()
    }

    override fun setTextColor(color: Int) { super.setTextColor(color); glyph?.set(glyphKind, color) }

    private fun gsize() = (textSize * 1.45f).toInt().coerceAtLeast(8)

    override fun onMeasure(w: Int, h: Int) {
        super.onMeasure(w, h)
        if (glyph != null) {
            val s = gsize()
            val mw = if (MeasureSpec.getMode(w) == MeasureSpec.EXACTLY) measuredWidth
                else maxOf(measuredWidth, s + paddingLeft + paddingRight)
            val mh = if (MeasureSpec.getMode(h) == MeasureSpec.EXACTLY) measuredHeight
                else maxOf(measuredHeight, s + paddingTop + paddingBottom)
            setMeasuredDimension(mw, mh)
        }
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val g = glyph ?: return
        val s = minOf(gsize(), width - paddingLeft - paddingRight, height - paddingTop - paddingBottom).coerceAtLeast(1)
        val x = paddingLeft + (width - paddingLeft - paddingRight - s) / 2f
        val y = paddingTop + (height - paddingTop - paddingBottom - s) / 2f
        c.save(); c.translate(x, y)
        g.layout(0, 0, s, s); g.draw(c)
        c.restore()
    }
}
