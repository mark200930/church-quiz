package com.church.quiz.common

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 🔔 مركز الإشعارات:
 *   • تسجيلات المخدومين الجديدة (للأدمن)
 *   • أسئلة وصلت من الخدام (للأدمن)
 *   • رسائل من الأدمن لكل الخدام أو لخادم واحد
 * الأدمن من هنا يقدر يبعت إشعار للكل أو لخادم بعينه.
 */
class NotificationsActivity : FxActivity() {

    private lateinit var col: LinearLayout
    private lateinit var sc: ScrollView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        Sfx.loadMuted(this)

        val root = FrameLayout(this)
        root.background = vgrad(0xFF0F2040.toInt(), 0xFF1D3A6B.toInt())

        sc = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
        }
        col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(30))
        }
        sc.addView(col, FrameLayout.LayoutParams(M, W))
        root.addView(sc, FrameLayout.LayoutParams(M, M))
        setContentView(root)

        /* فتح من إشعار النظام مع تحديد نوع الفتح */
        handleRoute(intent?.getStringExtra("route"))
        paint()
        Cloud.pullAdminNotifs(this) { n -> if (n > 0 && !isFinishing) paint() }
        // تأكيد تسجيل FCM عند فتح مركز الإشعارات (للأدمن الرئيسي/الفرعي)
        FcmToken.register(this)
    }

    private fun handleRoute(route: String?) {
        if (route.isNullOrBlank()) return
        try {
            if (Store.isAdminSession()) {
                when (route) {
                    /* إشعار تسجيل جديد يفتح تبويب «الفرق» مباشرة */
                    "regs", "teams" -> startActivity(
                        Intent(this, com.church.quiz.admin.AdminActivity::class.java)
                            .putExtra("tab", "teams")
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    "home" -> startActivity(Intent(this, com.church.quiz.admin.AdminActivity::class.java))
                }
            }
        } catch (_: Exception) { }
    }

    private fun paint() {
        col.removeAllViews()
        val unread = NotifStore.unread(this)
        val admin = Store.isAdminSession()

        /* ═══ الهيدر ═══ */
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        val back = tv("→", 20f, true, C.GOLDL).apply {
            gravity = Gravity.CENTER
            background = rounded(0x22FFFFFF.toInt(), 99, 1, 0x60C9A227.toInt())
            setOnClickListener { finish() }
        }
        back.pressScale()
        head.addView(back, lp(w = dp(44), h = dp(44)))
        val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        mid.addView(tv("الإشعارات", 20f, true, Color.WHITE).apply { gravity = Gravity.CENTER }, lp(w = M))
        mid.addView(tv(if (unread > 0) "$unread إشعار جديد" else "كل الإشعارات مقروءة", 11.5f, false, C.GOLDL)
            .apply { gravity = Gravity.CENTER }, lp(w = M, t = 2))
        head.addView(mid, lp(w = 0, weight = 1f))
        val badge = FrameLayout(this).apply {
            background = circle(0x26C9A227)
            addView(ico("bell", C.GOLDL, 2f), FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
            if (unread > 0) addView(TextView(this@NotificationsActivity).apply {
                text = if (unread > 9) "9+" else unread.toString()
                textSize = 9f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
                setTypeface(appFontBold(), Typeface.BOLD)
                background = circle(0xFFB03A2E.toInt())
            }, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.TOP or Gravity.END))
        }
        head.addView(badge, lp(w = dp(44), h = dp(44)))
        col.addView(head, lp(w = M))
        head.entrance(0L, -20f)

        /* ═══ أدوات ═══ */
        if (admin) {
            col.addView(btn("✉️ إرسال إشعار للخدام", bg = C.GOLD, fg = C.NAVYD) { sendSheet() },
                lp(w = M, t = 14))
        }
        if (unread > 0) {
            col.addView(chipBtn("✔️ تحديد الكل كمقروء", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) {
                NotifStore.markAllRead(this); Sfx.tick(); paint()
            }, lp(w = M, t = 10))
        }

        /* ═══ القائمة ═══ */
        val list = NotifStore.all(this)
        if (list.isEmpty()) {
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(0x1FFFFFFF, 22, 1, 0x40C9A227.toInt())
                setPadding(dp(18), dp(36), dp(18), dp(36))
            }
            empty.addView(tv("🔔", 42f).apply { gravity = Gravity.CENTER }, lp(w = W))
            empty.addView(tv("مفيش إشعارات لحد الآن", 16f, true, Color.WHITE).apply { gravity = Gravity.CENTER },
                lp(w = W, t = 10))
            empty.addView(tv(if (admin) "أول ما يسجل مخدوم أو يبعت خادم أسئلته هتلاقي التنبيه هنا."
                              else "رسائل الأدمن وتنبيهات المسابقة هتظهر هنا.",
                    12f, false, C.CREAM).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.4f) },
                lp(w = W, t = 6))
            col.addView(empty, lp(w = M, t = 18))
        } else {
            list.forEachIndexed { i, n ->
                col.addView(notifCard(n), lp(w = M, t = if (i == 0) 16 else 9))
            }
        }

        col.addView(tv("• التطبيق بيحدّث الإشعارات كل ما تفتحه أو كل ١٥ ثانية وهو مفتوح.\n• لو التطبيق مقفول تماماً، التنبيه بيظهر كل ١٥ دقيقة تقريباً (إشعار فوري وهو مقفول محتاج FCM).",
            10.5f, false, 0x99F7EFDC.toInt()).apply { setLineSpacing(0f, 1.4f) },
            lp(w = M, t = 20))
    }

    private fun notifCard(n: NotifStore.N): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(if (n.read) 0x14FFFFFF else 0x24C9A227, 18, 1,
                if (n.read) 0x22FFFFFF else 0x80C9A227.toInt())
            setPadding(dp(12), dp(11), dp(12), dp(11))
            setOnClickListener {
                NotifStore.markRead(this@NotificationsActivity, n.id)
                handleRoute(n.route)
                paint()
            }
        }
        val icon = when (n.kind) {
            "reg" -> "📝"; "q" -> "✍️"; "admin" -> "📣"; "team" -> "🏆"; else -> "🔔"
        }
        card.addView(TextView(this).apply {
            text = icon; textSize = 19f; gravity = Gravity.CENTER
            background = circle(0x22C9A227)
        }, lp(w = dp(44), h = dp(44)))
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(tv(n.title, 14f, true, Color.WHITE), lp(w = M))
        if (n.body.isNotBlank())
            box.addView(tv(n.body, 12f, false, C.CREAM).apply { setLineSpacing(0f, 1.35f) }, lp(w = M, t = 3))
        box.addView(tv(ago(n.at), 10f, false, 0x99F7EFDC.toInt()), lp(w = M, t = 4))
        card.addView(box, lp(w = 0, weight = 1f, l = 10))
        if (!n.read) card.addView(View(this).apply {
            background = circle(C.GOLD)
        }, lp(w = dp(9), h = dp(9), l = 4))
        card.entrance(20L + 30L, 18f)
        return card
    }

    private fun ago(ts: Long): String {
        if (ts <= 0) return ""
        val diff = System.currentTimeMillis() - ts
        return when {
            diff < 60_000L -> "الآن"
            diff < 3_600_000L -> (diff / 60_000L).toString() + " دقيقة"
            diff < 86_400_000L -> (diff / 3_600_000L).toString() + " ساعة"
            diff < 7 * 86_400_000L -> (diff / 86_400_000L).toString() + " يوم"
            else -> SimpleDateFormat("d/M/yyyy", Locale.US).format(Date(ts))
        }
    }

    /* ═══════════ إرسال إشعار من الأدمن ═══════════ */
    private fun sendSheet() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(4))
        }
        val title = EditText(this).apply {
            hint = "عنوان الإشعار (مثال: تذكير بموعد المسابقة)"
            textSize = 15f; setTextColor(Color.BLACK); setHintTextColor(0xFF7A7F8C.toInt())
            inputType = InputType.TYPE_CLASS_TEXT
        }
        val body = EditText(this).apply {
            hint = "نص الرسالة اللي هيوصل للخدام"
            textSize = 15f; setTextColor(Color.BLACK); setHintTextColor(0xFF7A7F8C.toInt())
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 4; gravity = Gravity.TOP or Gravity.START
        }
        val targets = ArrayList<String>()
        targets.add("كل الخدام")
        targets.addAll(Store.settings.servants.filter { it.isNotBlank() }.distinct())
        val spin = Spinner(this).apply {
            adapter = ArrayAdapter(this@NotificationsActivity,
                android.R.layout.simple_spinner_dropdown_item, targets)
        }
        box.addView(title, lp(w = M, t = 8))
        box.addView(body, lp(w = M, t = 10))
        box.addView(tv("المستلم", 12.5f, true, Color.DKGRAY), lp(w = M, t = 12))
        box.addView(spin, lp(w = M, t = 4))

        AlertDialog.Builder(this)
            .setTitle("📣 إرسال إشعار")
            .setView(box)
            .setPositiveButton("إرسال") { _, _ ->
                val to = if (spin.selectedItemPosition <= 0) "" else targets[spin.selectedItemPosition]
                val t = title.text.toString().trim()
                val b = body.text.toString().trim()
                if (t.isBlank() || b.isBlank()) { toast("اكتب العنوان والرسالة"); return@setPositiveButton }
                Cloud.sendAdminNotif(this, t, b, to) { ok, m ->
                    if (ok) {
                        Sfx.go()
                        toast(if (to.isBlank()) "الإشعار اتبعت لكل الخدام ✅" else "الإشعار اتبعت لـ $to ✅")
                        paint()
                    } else {
                        Sfx.wrong(); toast(m.ifBlank { "تعذّر إرسال الإشعار" })
                    }
                }
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }
}
