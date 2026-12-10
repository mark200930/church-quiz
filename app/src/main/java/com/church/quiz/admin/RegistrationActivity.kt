package com.church.quiz.admin

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.core.content.FileProvider
import com.church.quiz.common.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 📝 شاشة تسجيل الفرق:
 *   • تشغيل سيرفر محلي على الواي فاي/الهوت سبوت + QR Code للينك
 *   • متابعة التسجيلات الجديدة وتطبيقها على الفرق
 *   • استيراد CSV من جوجل فورم (للمشاركين عن بُعد) وتصدير نسخة احتياطية
 */
class RegistrationActivity : FxActivity() {

    private val REQ_CSV = 5182
    private lateinit var col: LinearLayout
    private lateinit var sc: ScrollView

    /** بيتنادى من Cloud لما توصل تسجيلات جديدة */
    fun refresh() { if (!isFinishing) paint() }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (!Store.isAdminSession() || !Store.can("regs")) {
            toast("الصلاحية غير متاحة — اطلبها من الأدمن الرئيسي"); finish(); return
        }
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val root = FrameLayout(this).apply {
            background = vgrad(0xFF0F2040.toInt(), 0xFF1D3A6B.toInt())
        }
        sc = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(28))
        }
        val maxW = dp(680)
        val dm = resources.displayMetrics.widthPixels
        sc.addView(col, FrameLayout.LayoutParams(if (dm > maxW) maxW else M, W, Gravity.CENTER_HORIZONTAL))
        root.addView(sc, FrameLayout.LayoutParams(M, M))
        setContentView(root)
        paint()
    }

    override fun onResume() {
        super.onResume()
        if (!::col.isInitialized) return
        paint()
        if (Cloud.regKey(this).isNotBlank()) Cloud.pullRegistrations(this, false) { n, _ ->
            if (n > 0 && !isFinishing) { toast("وصل " + n + " تسجيل جديد 📝"); paint() }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_CSV && resultCode == Activity.RESULT_OK) {
            val uri: Uri = data?.data ?: return
            val text = try {
                contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            } catch (_: Exception) { null }
            if (text.isNullOrBlank()) {
                toast("مش قادر أقرأ الملف — جرّب تختار ملف CSV تاني"); Sfx.wrong(); return
            }
            val (rows, added) = try { RegistrationStore.importCsv(this, text) }
            catch (_: Exception) { 0 to 0 }
            if (rows == 0) { toast("الملف مفيهوش صفوف صالحة"); Sfx.wrong(); paint(); return }
            val applied = RegistrationStore.applyAllNew(this)
            Sfx.go()
            toast("تم استيراد " + added + " تسجيل جديد • اتضاف " + applied + " للفرق")
            paint()
        }
    }

    /* ═══════════════ الواجهة ═══════════════ */

    private fun paint() {
        col.removeAllViews()

        /* الهيدر */
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        val back = tv("‹", 22f, true, Color.WHITE).apply {
            gravity = Gravity.CENTER
            background = rounded(0x22FFFFFF.toInt(), 99, 1, 0x40FFFFFF.toInt())
            setOnClickListener { finish() }
        }
        back.pressScale()
        head.addView(back, lp(w = dp(42), h = dp(42)))
        val ht = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        ht.addView(tv("تسجيل الفرق", 20f, true, Color.WHITE))
        ht.addView(tv("أونلاين من أي داتا أو واي فاي + QR Code", 11f, false, 0xCCF7EFDC.toInt()), lp(t = 2))
        head.addView(ht, lp(w = 0, weight = 1f))
        head.addView(tv("📝", 22f).apply { gravity = Gravity.CENTER },
            lp(w = dp(42), h = dp(42)))
        col.addView(head, lp(w = M))
        head.entrance(0L, -18f)

        /* ☁️ التسجيل أونلاين — الأساسي */
        val onl = glassCard()
        onl.addView(tv("☁️ تسجيل أونلاين", 16f, true, Color.WHITE), lp(w = M))
        onl.addView(tv("المشارك يفتح اللينك من أي داتا أو واي فاي، والتسجيل يوصلك هنا تلقائياً وبيتضاف للفريق.",
            11.5f, false, 0xCCF7EFDC.toInt()).apply { setLineSpacing(0f, 1.35f) }, lp(w = M, t = 4))
        val webUrl = Cloud.regUrl(this)
        if (!Cloud.enabled) {
            onl.addView(tv("⚠️ المزامنة السحابية مش متفعّلة في التطبيق", 11.5f, false, 0xFFF3C1BC.toInt()), lp(w = M, t = 10))
        } else if (webUrl.isBlank()) {
            onl.addView(tv("لسه مفيش رابط صفحة التسجيل — ارفع ملف register.html على استضافة مجانية (الخطوات في ملف الدليل) وحط الرابط من الزر اللي تحت.",
                11.5f, false, C.CREAM).apply { setLineSpacing(0f, 1.35f) }, lp(w = M, t = 10))
        } else {
            onl.addView(tv(webUrl, 14f, true, Color.WHITE).apply {
                textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.CENTER
                setTextIsSelectable(true)
                background = rounded(0x33000000, 12, 1, 0x40C9A227.toInt())
                setPadding(dp(10), dp(10), dp(10), dp(10))
            }, lp(w = M, t = 12))
            val qb = QrUtils.bitmap(webUrl, 760)
            if (qb != null) {
                val hold = FrameLayout(this).apply {
                    background = rounded(Color.WHITE, 18); elevation = dpf(6)
                    setPadding(dp(12), dp(12), dp(12), dp(12))
                }
                hold.addView(ImageView(this).apply {
                    setImageBitmap(qb); scaleType = ImageView.ScaleType.FIT_CENTER
                }, FrameLayout.LayoutParams(dp(228), dp(228), Gravity.CENTER))
                onl.addView(hold, lp(w = dp(252), h = dp(252), t = 12).apply { gravity = Gravity.CENTER_HORIZONTAL })
            }
            val orow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            orow.addView(chipBtn("📋 نسخ اللينك", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) { copy(webUrl) },
                lp(w = 0, weight = 1f, l = 4))
            orow.addView(chipBtn("📤 مشاركة", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) { shareLink(webUrl, true) },
                lp(w = 0, weight = 1f, l = 4))
            onl.addView(orow, lp(w = M, t = 12))
        }
        val keyOk = Cloud.regKey(this).isNotBlank()
        onl.addView(tv(if (keyOk) "🔑 المفتاح السري: متسجّل ✅" else "🔑 المفتاح السري: لسه ما اتكتبش",
            11.5f, true, if (keyOk) 0xFFBFE8CE.toInt() else C.GOLDL), lp(w = M, t = 12))
        val crow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        crow.addView(chipBtn("🔗 رابط الصفحة", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) {
            askText("رابط صفحة التسجيل", "https://…", Cloud.regUrl(this)) { v ->
                val u = v.trim()
                if (u.isNotEmpty() && !u.startsWith("http")) toast("الرابط لازم يبدأ بـ https://")
                else { Cloud.setRegUrl(this, u); paint() }
            }
        }, lp(w = 0, weight = 1f, l = 4))
        crow.addView(chipBtn("🔑 المفتاح السري", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) {
            askText("مفتاح الأدمن السري", "نفس المفتاح اللي كتبته في SQL", "") { v ->
                Cloud.setRegKey(this, v); paint()
            }
        }, lp(w = 0, weight = 1f, l = 4))
        onl.addView(crow, lp(w = M, t = 10))
        onl.addView(btn("🔄 سحب التسجيلات الآن", bg = C.GOLD, fg = C.NAVYD) {
            Cloud.pullRegistrations(this, true) { n, err ->
                if (err.isNotBlank()) { toast(err); Sfx.wrong() }
                else { Sfx.go(); toast(if (n > 0) "وصل " + n + " تسجيل جديد ✅" else "مفيش تسجيلات جديدة") }
                paint()
            }
        }, lp(w = M, t = 10))
        col.addView(onl, lp(w = M, t = 14))
        onl.entrance(30L, 24f)

        /* حالة السيرفر المحلي — احتياطي */
        val srvCard = glassCard()
        srvCard.addView(tv("📶 سيرفر محلي (احتياطي)", 13f, true, C.GOLDL), lp(w = M, b = 8))
        val runRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        runRow.addView(View(this).apply {
            background = circle(if (RegistrationServer.running) 0xFF2E8B57.toInt() else 0xFF6E7890.toInt())
        }, lp(w = dp(11), h = dp(11)))
        runRow.addView(tv(if (RegistrationServer.running) "السيرفر شغال" else "السيرفر متوقف",
            14.5f, true, Color.WHITE), lp(w = 0, weight = 1f, l = 8))
        runRow.addView(tv(if (RegistrationServer.running)
            RegistrationServer.port.toString() + " • " + RegistrationServer.hits + " زيارة" else "—",
            11f, false, 0xCCF7EFDC.toInt()))
        srvCard.addView(runRow, lp(w = M))

        if (RegistrationServer.running) {
            val url = RegistrationServer.primaryUrl()
            srvCard.addView(tv("اللينك:", 11.5f, true, C.GOLDL), lp(t = 14))
            srvCard.addView(tv(url, 15f, true, Color.WHITE).apply {
                textDirection = View.TEXT_DIRECTION_LTR; gravity = Gravity.CENTER
                setTextIsSelectable(true)
                background = rounded(0x33000000, 12, 1, 0x40C9A227.toInt())
                setPadding(dp(10), dp(10), dp(10), dp(10))
            }, lp(w = M, t = 6))

            val qrHold = FrameLayout(this).apply {
                background = rounded(Color.WHITE, 18); elevation = dpf(6)
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }
            val bmp = QrUtils.bitmap(url, 760)
            if (bmp != null) {
                qrHold.addView(ImageView(this).apply {
                    setImageBitmap(bmp); scaleType = ImageView.ScaleType.FIT_CENTER
                }, FrameLayout.LayoutParams(dp(228), dp(228), Gravity.CENTER))
                srvCard.addView(qrHold, lp(w = dp(252), h = dp(252), t = 12).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                })
                srvCard.addView(tv("صوّر الكود من أي موبايل على نفس الشبكة", 10.5f, false, 0xCCF7EFDC.toInt())
                    .apply { gravity = Gravity.CENTER }, lp(w = M, t = 6))
            } else {
                srvCard.addView(tv("مش قادر أرسم الـ QR — استخدم اللينك اللي فوق", 11f, false, 0xFFF3C1BC.toInt())
                    .apply { gravity = Gravity.CENTER }, lp(w = M, t = 10))
            }

            val addrs = RegistrationServer.addresses()
            if (addrs.size > 1) {
                srvCard.addView(tv("عناوين تانية للجهاز: " + addrs.drop(1).joinToString(" • "),
                    10f, false, 0x99F7EFDC.toInt()), lp(w = M, t = 6))
            }
            if (addrs.isEmpty()) {
                srvCard.addView(tv("⚠️ مفيش شبكة — وصّل الجهاز بواي فاي أو فعّل الهوت سبوت الأول",
                    11f, false, 0xFFF3C1BC.toInt()), lp(w = M, t = 6))
            }

            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(chipBtn("📋 نسخ اللينك", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) {
                copy(url)
            }, lp(w = 0, weight = 1f, l = 4))
            row.addView(chipBtn("📤 مشاركة", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) {
                shareLink(url)
            }, lp(w = 0, weight = 1f, l = 4))
            srvCard.addView(row, lp(w = M, t = 12))

            srvCard.addView(btn("⏹ إيقاف السيرفر", bg = 0xFF8A2E2E.toInt(), fg = Color.WHITE) {
                RegistrationServer.stop(); Sfx.whoosh(); paint()
            }, lp(w = M, t = 12))
        } else {
            srvCard.addView(tv("شغّل السيرفر وبعدين اعرض الـ QR على المشاركين — كلهم لازم يكونوا على نفس شبكة الواي فاي أو الهوت سبوت.",
                12f, false, C.CREAM).apply { setLineSpacing(0f, 1.35f) }, lp(w = M, t = 10))
            srvCard.addView(btn("▶️ تشغيل السيرفر", bg = C.GOLD, fg = C.NAVYD) {
                val ok = RegistrationServer.start(this)
                if (!ok) {
                    toast("مش قادر أشغّل السيرفر: " + RegistrationServer.lastError); Sfx.wrong()
                } else {
                    Sfx.go()
                    toast("السيرفر شغال على " + RegistrationServer.port)
                }
                paint()
            }, lp(w = M, t = 12))
        }
        col.addView(srvCard, lp(w = M, t = 14))
        srvCard.entrance(60L, 24f)

        /* التسجيلات */
        val regs = RegistrationStore.all(this)
        val newCount = regs.count { !it.applied }
        val rc = glassCard()
        val rh = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        rh.addView(tv("التسجيلات", 16f, true, Color.WHITE), lp(w = 0, weight = 1f))
        rh.addView(pill(regs.size.toString() + " تسجيل", 0x22FFFFFF, Color.WHITE, 11f))
        if (newCount > 0)
            rh.addView(pill(newCount.toString() + " جديد", 0x332E8B57, 0xFFBFE8CE.toInt(), 11f), lp(w = W, r = 6))
        rc.addView(rh, lp(w = M))

        if (regs.isEmpty()) {
            rc.addView(tv("لسه مفيش تسجيلات — أول ما حد يسجل من اللينك هيظهر هنا تلقائياً.",
                12f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = M, t = 12, b = 4))
        } else {
            /* 🏷 التصنيف حسب المرحلة — زي مراحل البرنامج */
            val order = Store.stages.map { it.name }
            val groups = regs.groupBy { r ->
                Store.stageById(RegistrationStore.stageIdFor(this, r.ageStage))?.name
                    ?: r.ageStage.ifBlank { "بدون مرحلة" }
            }
            val keys = groups.keys.sortedBy { k -> order.indexOf(k).let { if (it < 0) 999 else it } }
            var shown = 0
            for (k in keys) {
                val list = groups[k] ?: continue
                if (shown >= 80) break
                rc.addView(tv("🏷 " + k + " (" + list.size + ")", 13.5f, true, C.GOLDL), lp(w = M, t = 14))
                for (r in list) {
                    if (shown >= 80) break
                    rc.addView(regRow(r), lp(w = M, t = 8)); shown++
                }
            }
            if (regs.size > 80)
                rc.addView(tv("وباقي " + (regs.size - 80) + " تسجيل — استخدم تصدير CSV للكل",
                    10.5f, false, 0x99F7EFDC.toInt()).apply { gravity = Gravity.CENTER }, lp(w = M, t = 8))
        }

        val br1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        br1.addView(chipBtn("📥 استيراد CSV", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) {
            pickCsv()
        }, lp(w = 0, weight = 1f, l = 4))
        br1.addView(chipBtn("📤 تصدير CSV", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) {
            exportCsv()
        }, lp(w = 0, weight = 1f, l = 4))
        rc.addView(br1, lp(w = M, t = 14))

        if (newCount > 0) {
            rc.addView(btn("✅ إضافة الـ " + newCount + " تسجيل للفرق", bg = C.GOLD, fg = C.NAVYD) {
                val n = RegistrationStore.applyAllNew(this)
                Sfx.go(); toast("اتضاف " + n + " للفرق"); paint()
            }, lp(w = M, t = 10))
        }

        rc.addView(tv("• أونلاين: اللينك/QR الأساسي يشتغل من أي داتا أو واي فاي.\n• السيرفر المحلي احتياطي لو النت وقع (نفس الواي فاي بس).\n• كل تسجيل بيتضاف كعضو في فريقه، والفريق الجديد بيتعمل تلقائياً.",
            10.5f, false, 0xCCF7EFDC.toInt()).apply { setLineSpacing(0f, 1.5f) }, lp(w = M, t = 12))
        col.addView(rc, lp(w = M, t = 14))
        rc.entrance(120L, 24f)

        col.addView(tv("الأونلاين بيستخدم Supabase • السيرفر المحلي شغال على الشبكة المحلية فقط",
            10f, false, 0x99F7EFDC.toInt()).apply { gravity = Gravity.CENTER }, lp(w = M, t = 16, b = 4))
    }

    private fun regRow(r: RegistrationStore.Reg): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0x14FFFFFF, 16, 1, 0x26FFFFFF)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        if (r.photo.isNotBlank()) try {
            val bytes = android.util.Base64.decode(r.photo.substringAfter(','), android.util.Base64.DEFAULT)
            val bm = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bm != null) top.addView(ImageView(this).apply {
                setImageBitmap(bm); scaleType = ImageView.ScaleType.CENTER_CROP
                background = circle(0x22FFFFFF); clipToOutline = true
            }, lp(w = dp(42), h = dp(42), r = 8))
        } catch (_: Exception) { }
        top.addView(tv(r.name.ifBlank { "بدون اسم" }, 14f, true, Color.WHITE), lp(w = 0, weight = 1f))
        val stText = if (r.applied) "مضاف" else "جديد"
        val stBg = if (r.applied) 0x332E8B57 else 0x33C9A227
        val stFg = if (r.applied) 0xFFBFE8CE.toInt() else C.GOLDL
        top.addView(tv(stText, 10f, true, stFg).apply {
            background = rounded(stBg, 99); setPadding(dp(9), dp(3), dp(9), dp(3))
        })
        val del = tv("✕", 12f, true, 0xFFF3C1BC.toInt()).apply {
            gravity = Gravity.CENTER
            background = circle(0x22B03A2E, 1, 0x66B03A2E)
            setOnClickListener {
                RegistrationStore.remove(this@RegistrationActivity, r.id)
                Sfx.whoosh(); paint()
            }
        }
        top.addView(del, lp(w = dp(28), h = dp(28), l = 8))
        box.addView(top, lp(w = M))

        val l1 = listOfNotNull(
            r.phone.takeIf { it.isNotBlank() },
            r.relation.takeIf { it.isNotBlank() }
        ).joinToString(" • ")
        if (l1.isNotBlank())
            box.addView(tv(l1, 11.5f, false, C.CREAM).apply {
                if (r.phone.isNotBlank()) textDirection = View.TEXT_DIRECTION_RTL
            }, lp(w = M, t = 3))

        val l2 = listOfNotNull(
            ("الفريق: " + r.teamName).takeIf { r.teamName.isNotBlank() },
            r.ageStage.takeIf { it.isNotBlank() },
            ("ليدر: " + r.leaderName).takeIf { r.leaderName.isNotBlank() }
        ).joinToString(" • ")
        if (l2.isNotBlank())
            box.addView(tv(l2, 11f, false, 0xCCF7EFDC.toInt()), lp(w = M, t = 3))
        return box
    }

    private fun glassCard() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(0x1FFFFFFF, 22, 1, 0x40C9A227.toInt())
        elevation = dpf(5)
        setPadding(dp(16), dp(16), dp(16), dp(16))
    }

    private fun pill(text: String, bg: Int, fg: Int, size: Float) = tv(text, size, true, fg).apply {
        background = rounded(bg, 99)
        setPadding(dp(10), dp(4), dp(10), dp(4))
    }

    /* ═══════════════ أدوات ═══════════════ */

    private fun copy(url: String) {
        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("رابط تسجيل الفرق", url))
            Sfx.go(); toast("اتنسخ اللينك ✅")
        } catch (_: Exception) { toast("مش قادر أنسخ — حدد اللينك وانسخه يدوي") }
    }

    private fun askText(title: String, hint: String, initial: String, onOk: (String) -> Unit) {
        val inp = EditText(this).apply {
            setHint(hint); setText(initial)
            textDirection = View.TEXT_DIRECTION_LTR
            setSingleLine(true)
        }
        AlertDialog.Builder(this).setTitle(title).setView(inp)
            .setPositiveButton("حفظ") { _, _ -> onOk(inp.text.toString()) }
            .setNegativeButton("إلغاء", null).show()
    }

    private fun shareLink(url: String, online: Boolean = false) {
        try {
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT,
                    "سجّل فريقك في مسابقة الكنيسة من اللينك ده:\n" + url +
                        (if (online) "\n\nيشتغل من أي داتا أو واي فاي." else "\n\nلازم تكون على نفس شبكة الواي فاي/الهوت سبوت."))
            }
            startActivity(Intent.createChooser(i, "مشاركة لينك التسجيل"))
        } catch (_: Exception) { toast("مش قادر أشارك اللينك") }
    }

    private fun pickCsv() {
        try {
            val i = Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "*/*"
                addCategory(Intent.CATEGORY_OPENABLE)
            }
            startActivityForResult(Intent.createChooser(i, "اختار ملف CSV من جوجل فورم"), REQ_CSV)
        } catch (_: Exception) { toast("مش قادر أفتح ملفات الجهاز") }
    }

    private fun exportCsv() {
        try {
            val dir = File(cacheDir, "exports").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val f = File(dir, "registrations_" + stamp + ".csv")
            f.writeText(RegistrationStore.exportCsv(this), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(this, packageName + ".fp", f)
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "نسخة تسجيلات الفرق — " + stamp)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(i, "مشاركة ملف التسجيلات"))
        } catch (_: Exception) { toast("مش قادر أصدّر الملف") }
    }
}
