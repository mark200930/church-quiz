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
import android.widget.TextView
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
    private var warnedNoKey = false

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
        FcmToken.register(this)
        paint()
        if (Cloud.regKey(this).isBlank()) {
            /* مفيش مفتاح = مفيش سحب خالص — لازم ننبه بدل ما التسجيلات تفضل مستخبية */
            if (!warnedNoKey) { warnedNoKey = true; toast("اكتب «المفتاح السري» الأول عشان التسجيلات تنزل هنا 🔑") }
            return
        }
        Cloud.pullRegistrations(this, false) { n, err ->
            if (isFinishing) return@pullRegistrations
            if (err.isNotBlank()) { toast(err); Sfx.wrong() }
            else if (n > 0) { toast("وصل " + n + " تسجيل جديد 📝"); paint() }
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
            Sfx.go()
            toast("تم استيراد " + added + " تسجيل جديد — راجعهم واعتمد الفرق")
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
        ht.addView(tv("تسجيل المخدومين", 20f, true, Color.WHITE))
        ht.addView(tv("أونلاين من أي داتا أو واي فاي + QR Code", 11f, false, 0xCCF7EFDC.toInt()), lp(t = 2))
        head.addView(ht, lp(w = 0, weight = 1f))
        head.addView(tv("📝", 22f).apply { gravity = Gravity.CENTER },
            lp(w = dp(42), h = dp(42)))
        col.addView(head, lp(w = M))
        head.entrance(0L, -18f)

        /* ☁️ التسجيل أونلاين — الأساسي */
        val onl = glassCard()
        onl.addView(tv("☁️ تسجيل أونلاين للمخدومين", 16f, true, Color.WHITE), lp(w = M))
        onl.addView(tv("المخدوم يفتح اللينك من أي داتا أو واي فاي ويسجّل بياناته. التسجيل يوصلك هنا، والفرق ما بتظهرش في البرنامج غير بعد اعتمادك.",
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
            askText("مفتاح الأدمن السري", "نفس المفتاح اللي كتبته في SQL", Cloud.regKey(this)) { v ->
                Cloud.setRegKey(this, v); paint()
                if (v.isNotBlank()) Cloud.pullRegistrations(this, true) { n, err ->
                    if (isFinishing) return@pullRegistrations
                    if (err.isNotBlank()) { toast(err); Sfx.wrong() }
                    else { Sfx.go(); toast(if (n > 0) "تم — نزل $n تسجيل جديد ✅" else "المفتاح اتسجّل — مفيش تسجيلات جديدة") }
                    paint()
                }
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

        /* التسجيلات — كارت لكل فريق، والاعتماد قبل الظهور في البرنامج */
        val regs = RegistrationStore.all(this)
        val groups = RegistrationStore.teamGroups(this)
        val pendingCount = regs.count { !it.applied && !it.rejected }
        val approvedCount = regs.count { it.applied }
        val rc = glassCard()
        val rh = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        rh.addView(tv("الفرق المسجلة", 16f, true, Color.WHITE), lp(w = 0, weight = 1f))
        rh.addView(pill(groups.size.toString() + " فريق", 0x22FFFFFF, Color.WHITE, 11f))
        if (pendingCount > 0)
            rh.addView(pill(pendingCount.toString() + " بانتظار الاعتماد", 0x33C9A227, C.GOLDL, 11f),
                lp(w = W, r = 6))
        rc.addView(rh, lp(w = M))
        if (approvedCount > 0)
            rc.addView(tv("✅ " + approvedCount + " مخدوم معتمد — فرقهم ظاهرة في البرنامج",
                11f, false, 0xFFBFE8CE.toInt()), lp(w = M, t = 6))

        if (groups.isEmpty()) {
            rc.addView(tv("لسه مفيش تسجيلات — أول ما مخدوم يسجل من اللينك هتلاقي كارت فريقه هنا.",
                12f, false, C.CREAM).apply { gravity = Gravity.CENTER }, lp(w = M, t = 12, b = 4))
        } else {
            groups.forEach { g -> rc.addView(teamCard(g), lp(w = M, t = 10)) }
        }

        val br1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        br1.addView(chipBtn("📥 استيراد CSV", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) {
            pickCsv()
        }, lp(w = 0, weight = 1f, l = 4))
        br1.addView(chipBtn("📤 تصدير CSV", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) {
            exportCsv()
        }, lp(w = 0, weight = 1f, l = 4))
        rc.addView(br1, lp(w = M, t = 14))

        if (pendingCount > 0) {
            rc.addView(btn("✅ اعتماد كل الفرق الجديدة", bg = C.GOLD, fg = C.NAVYD) {
                val n = RegistrationStore.applyAllNew(this)
                Sfx.go(); toast("اتعتمد " + n + " مخدوم — الفرق ظهرت في البرنامج"); paint()
            }, lp(w = M, t = 10))
        }

        rc.addView(tv("• التسجيل ده للمخدومين فقط — الخادم هو اللي بيضيف الأسئلة.\n• الفريق ما يظهرش في البرنامج غير بعد اعتمادك من الكارت.\n• زر «تفاصيل» بيعرض كل مخدومين الفريق وصورتهم وبياناتهم.",
            10.5f, false, 0xCCF7EFDC.toInt()).apply { setLineSpacing(0f, 1.5f) }, lp(w = M, t = 12))
        col.addView(rc, lp(w = M, t = 14))
        rc.entrance(120L, 24f)

        col.addView(tv("الأونلاين بيستخدم Supabase • السيرفر المحلي شغال على الشبكة المحلية فقط",
            10f, false, 0x99F7EFDC.toInt()).apply { gravity = Gravity.CENTER }, lp(w = M, t = 16, b = 4))
    }

    /* ═══════════════ كارت الفريق ═══════════════ */
    private fun teamCard(g: RegistrationStore.TeamGroup): View {
        val pending = g.pending
        val accent = when {
            g.approved -> 0x662E8B57
            g.rejectedAll -> 0x66B03A2E
            else -> 0x40C9A227
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0x18FFFFFF, 18, 1, accent)
            setPadding(dp(12), dp(11), dp(12), dp(11))
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(TextView(this).apply {
            text = g.team.trim().take(1).ifBlank { "ف" }
            textSize = 17f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setTypeface(appFontBold(), android.graphics.Typeface.BOLD)
            background = circle(if (g.approved) 0xFF2E8B57.toInt() else 0xFF2A62C9.toInt())
        }, lp(w = dp(42), h = dp(42), r = 10))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(g.team, 15f, true, Color.WHITE))
        col.addView(tv(
            (g.stage.ifBlank { "بدون مرحلة" }) + " • " + g.regs.size + " مخدوم" +
                (if (pending > 0) " • " + pending + " بانتظار" else ""),
            11f, false, C.CREAM), lp(t = 2))
        top.addView(col, lp(w = 0, weight = 1f, l = 10))
        val (stText, stBg, stFg) = when {
            g.approved -> Triple("معتمد", 0x332E8B57, 0xFFBFE8CE.toInt())
            g.rejectedAll -> Triple("مرفوض", 0x33B03A2E, 0xFFF3C1BC.toInt())
            else -> Triple("بانتظار الاعتماد", 0x33C9A227, C.GOLDL)
        }
        top.addView(tv(stText, 9.5f, true, stFg).apply {
            background = rounded(stBg, 99); setPadding(dp(8), dp(3), dp(8), dp(3))
        })
        card.addView(top, lp(w = M))

        val leader = g.regs.firstNotNullOfOrNull { it.leaderName.trim().takeIf { n -> n.isNotBlank() } }
        if (leader != null)
            card.addView(tv("👑 ليدر الفريق: " + leader, 11f, false, 0xCCF7EFDC.toInt()), lp(w = M, t = 6))

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(chipBtn("👁 تفاصيل", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) {
            teamDetails(g)
        }, lp(w = 0, weight = 1f, l = 3, r = 3))
        if (pending > 0)
            actions.addView(chipBtn("✅ اعتماد الفريق", bg = C.GOLD, fg = C.NAVYD) {
                val n = RegistrationStore.approveTeam(this, g.team, g.stage)
                if (n > 0) {
                    Sfx.go()
                    toast("اتعتمد فريق " + g.team + " (" + n + " مخدوم) ✅")
                    NotifStore.add(this, "فريق اتاعتمد", g.team + " • " + g.stage.ifBlank { "بدون مرحلة" },
                        "team", "home")
                } else { toast("مفيش تسجيلات جديدة للاعتماد"); Sfx.wrong() }
                paint()
            }, lp(w = 0, weight = 1f, l = 3, r = 3))
        card.addView(actions, lp(w = M, t = 9))
        return card
    }

    /* ═══════════════ تفاصيل الفريق ═══════════════ */
    private fun teamDetails(g: RegistrationStore.TeamGroup) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(6))
        }
        g.regs.forEach { box.addView(memberRow(it), lp(w = M, b = 8)) }
        val sv = ScrollView(this).apply { addView(box) }
        val builder = AlertDialog.Builder(this)
            .setTitle(g.team + " • " + g.stage.ifBlank { "بدون مرحلة" })
            .setView(sv)
            .setNegativeButton("إغلاق", null)
        if (g.pending > 0) builder.setPositiveButton("✅ اعتماد الفريق") { _, _ ->
            val n = RegistrationStore.approveTeam(this, g.team, g.stage)
            Sfx.go(); toast("اتعتمد " + n + " مخدوم — الفريق ظهر في البرنامج ✅"); paint()
        }
        if (!g.approved && !g.rejectedAll) builder.setNeutralButton("✕ رفض") { _, _ ->
            RegistrationStore.rejectTeam(this, g.team, g.stage)
            Sfx.whoosh(); toast("تم رفض الفريق — مش هيظهر في البرنامج"); paint()
        }
        builder.show()
    }

    private fun memberRow(r: RegistrationStore.Reg): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(0xFFF2F5FB.toInt(), 14, 1, 0xFFE1E6F0.toInt())
            setPadding(dp(10), dp(9), dp(10), dp(9))
        }
        var imgShown = false
        if (r.photo.isNotBlank()) try {
            val bytes = android.util.Base64.decode(r.photo.substringAfter(','), android.util.Base64.DEFAULT)
            val bm = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bm != null) {
                val iv = ImageView(this).apply {
                    setImageBitmap(bm); scaleType = ImageView.ScaleType.CENTER_CROP
                    background = rounded(0xFFDDE4F0.toInt(), 99); clipToOutline = true
                }
                row.addView(iv, lp(w = dp(44), h = dp(44), r = 10))
                imgShown = true
            }
        } catch (_: Exception) { }
        if (!imgShown) row.addView(TextView(this).apply {
            text = r.name.trim().take(1).ifBlank { "م" }
            textSize = 16f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setTypeface(appFontBold(), android.graphics.Typeface.BOLD)
            background = circle(0xFF2A62C9.toInt())
        }, lp(w = dp(44), h = dp(44), r = 10))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(tv(r.name.ifBlank { "بدون اسم" }, 13.5f, true, C.INK))
        val line = listOfNotNull(
            ("📞 " + r.phone).takeIf { r.phone.isNotBlank() },
            r.relation.takeIf { it.isNotBlank() }
        ).joinToString(" • ")
        if (line.isNotBlank()) col.addView(tv(line, 11f, false, C.GREY), lp(t = 2))
        if (r.leaderName.isNotBlank())
            col.addView(tv("ليدر: " + r.leaderName, 10.5f, false, C.GREY), lp(t = 1))
        row.addView(col, lp(w = 0, weight = 1f, l = 10))
        val (txt, bg, fg) = when {
            r.applied -> Triple("معتمد", 0xFFE3F4E9.toInt(), C.OK)
            r.rejected -> Triple("مرفوض", 0xFFFBE7E5.toInt(), C.RED)
            else -> Triple("جديد", 0xFFFDF4D8.toInt(), C.GOLDD)
        }
        row.addView(tv(txt, 9.5f, true, fg).apply {
            background = rounded(bg, 99); setPadding(dp(8), dp(3), dp(8), dp(3))
        })
        val del = tv("✕", 11f, true, C.RED).apply {
            gravity = Gravity.CENTER
            background = circle(0xFFFBE7E5.toInt())
            setOnClickListener {
                RegistrationStore.remove(this@RegistrationActivity, r.id)
                Sfx.whoosh(); toast("اتشال التسجيل"); paint()
            }
        }
        row.addView(del, lp(w = dp(26), h = dp(26), l = 6))
        return row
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
