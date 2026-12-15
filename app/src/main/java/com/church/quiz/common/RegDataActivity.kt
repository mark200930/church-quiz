package com.church.quiz.common

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.FileProvider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 👁 صفحة «بيانات»: نفس بيانات ملف التسجيل، لكن بعرض كبير ومجمّع حسب المرحلة والفريق.
 * بتتفتح من تبويب «الفرق» في لوحة الأدمن.
 */
class RegDataActivity : FxActivity() {

    private lateinit var col: LinearLayout
    private var stage = ""

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        stage = (intent.getStringExtra("stage") ?: "").trim()

        val root = FrameLayout(this).apply {
            background = vgrad(0xFF0F2040.toInt(), 0xFF1D3A6B.toInt())
        }
        val sc = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(30))
        }
        sc.addView(col, FrameLayout.LayoutParams(M, W))
        root.addView(sc, FrameLayout.LayoutParams(M, M))
        setContentView(root)

        paint()
    }

    private fun paint() {
        col.removeAllViews()
        val regs = RegistrationStore.all(this).filter {
            stage.isBlank() || Store.canonicalStageName(it.ageStage) == stage
        }

        /* ═══ الهيدر ═══ */
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        val back = tv("→", 20f, true, C.GOLDL).apply {
            gravity = Gravity.CENTER
            background = rounded(0x22FFFFFF.toInt(), 99, 1, 0x60C9A227.toInt())
            setOnClickListener { finish() }
        }
        head.addView(back, lp(w = dp(44), h = dp(44)))
        val titleBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleBox.addView(tv("بيانات المخدومين", 20f, true, Color.WHITE), lp(w = M))
        titleBox.addView(tv(if (stage.isBlank()) "كل المراحل • " + regs.size + " تسجيل"
        else stage + " • " + regs.size + " تسجيل", 11.5f, false, C.GOLDL), lp(w = M, t = 2))
        head.addView(titleBox, lp(w = 0, weight = 1f, l = 8))
        head.addView(tv("📋", 20f).apply { gravity = Gravity.CENTER }, lp(w = dp(44), h = dp(44)))
        col.addView(head, lp(w = M))

        /* ═══ أدوات ═══ */
        val tools = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tools.addView(chipBtn("📗 إكسيل المرحلة دي", bg = C.GOLD, fg = C.NAVYD) {
            export(stage)
        }, lp(w = 0, weight = 1f, l = 2, r = 2))
        tools.addView(chipBtn("📗 كل البيانات", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) {
            export("")
        }, lp(w = 0, weight = 1f, l = 2, r = 2))
        col.addView(tools, lp(w = M, t = 14))
        val linkRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        linkRow.addView(chipBtn("📋 انسخ اللينك", bg = 0x22FFFFFF.toInt(), fg = Color.WHITE) {
            copyLink()
        }, lp(w = 0, weight = 1f, l = 2, r = 2))
        linkRow.addView(chipBtn("📤 ابعت اللينك", bg = 0x332E8B57.toInt(), fg = Color.WHITE) {
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "سجّل بياناتك ضروري: " + Cloud.regUrl(this@RegDataActivity))
            }
            try { startActivity(Intent.createChooser(i, "ابعت اللينك")) }
            catch (_: Exception) { toast("مش قادر أشارك اللينك") }
        }, lp(w = 0, weight = 1f, l = 2, r = 2))
        col.addView(linkRow, lp(w = M, t = 8))

        col.addView(tv("نفس أعمدة ملف التسجيل: الاسم • التليفون • صلة التليفون • المرحلة • الفريق • الليدر • الحالة • التاريخ.",
            11f, false, 0xCCF7EFDC.toInt()).apply { setLineSpacing(0f, 1.4f) }, lp(w = M, t = 10))

        if (regs.isEmpty()) {
            val empty = card()
            empty.gravity = Gravity.CENTER
            empty.addView(tv("📭", 36f).apply { gravity = Gravity.CENTER }, lp(w = M))
            empty.addView(tv("مفيش تسجيلات في المرحلة دي", 15f, true, C.NAVY).apply {
                gravity = Gravity.CENTER
            }, lp(w = M, t = 8))
            col.addView(empty, lp(w = M, t = 18))
            return
        }

        val grouped = LinkedHashMap<String, MutableList<RegistrationStore.Reg>>()
        regs.sortedWith(compareBy({ Store.canonicalStageName(it.ageStage) }, { it.teamName.trim() }))
            .forEach {
                val k = Store.canonicalStageName(it.ageStage) + "\u0001" + it.teamName.trim()
                grouped.getOrPut(k) { ArrayList() }.add(it)
            }
        grouped.forEach { (key, list) ->
            val parts = key.split("\u0001", limit = 2)
            col.addView(teamCard(parts.getOrNull(0).orEmpty(), parts.getOrNull(1).orEmpty(), list),
                lp(w = M, t = 12))
        }
    }

    private fun teamCard(stageName: String, team: String, list: List<RegistrationStore.Reg>): View {
        val c = card()
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(tv(team.take(1).ifBlank { "ف" }, 20f, true, Color.WHITE).apply {
            gravity = Gravity.CENTER
            background = circle(0xFF2E8B57.toInt())
        }, lp(w = dp(46), h = dp(46), r = 10))
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        info.addView(tv(team.ifBlank { "بدون فريق" }, 17f, true, C.NAVY), lp(w = M))
        info.addView(tv(stageName.ifBlank { "بدون مرحلة" } + " • " + list.size + " مخدوم",
            12f, false, C.GREY), lp(w = M, t = 2))
        top.addView(info, lp(w = 0, weight = 1f, l = 10))
        val done = list.count { it.applied }
        top.addView(tv(done.toString() + "/" + list.size, 12f, true, C.OK).apply {
            background = rounded(0xFFE3F4E9.toInt(), 99); setPadding(dp(8), dp(4), dp(8), dp(4))
        })
        c.addView(top, lp(w = M))

        val leader = list.firstNotNullOfOrNull { it.leaderName.trim().takeIf { n -> n.isNotBlank() } }
        if (leader != null) c.addView(tv("👑 ليدر الفريق: " + leader, 12.5f, true, C.NAVYD),
            lp(w = M, t = 10))

        val fmt = SimpleDateFormat("d/M/yyyy", Locale.US)
        list.forEach { r ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = rounded(0xFFF2F5FB.toInt(), 14, 1, 0xFFE1E6F0.toInt())
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            row.addView(tv(r.name.ifBlank { "بدون اسم" }, 15f, true, C.INK), lp(w = M))
            val l1 = listOf(
                "📞 " + r.phone.ifBlank { "—" },
                "🔗 " + r.relation.ifBlank { "—" }
            ).joinToString("   •   ")
            row.addView(tv(l1, 12.5f, false, C.GREY), lp(w = M, t = 4))
            val l2 = "المرحلة: " + Store.canonicalStageName(r.ageStage) +
                    "   •   الفريق: " + r.teamName.ifBlank { "—" }
            row.addView(tv(l2, 12f, false, C.GREY), lp(w = M, t = 2))
            val status = when { r.applied -> "معتمد"; r.rejected -> "مرفوض"; else -> "بانتظار الاعتماد" }
            val date = if (r.createdAt > 0) fmt.format(Date(r.createdAt)) else "—"
            row.addView(tv(status + "   •   " + date, 11.5f, true,
                if (r.applied) C.OK else C.GOLDD), lp(w = M, t = 4))
            c.addView(row, lp(w = M, t = 8))
        }
        return c
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(0xF7FFFFFF.toInt(), 20, 1, 0x60C9A227.toInt())
        elevation = dpf(6)
        setPadding(dp(14), dp(14), dp(14), dp(14))
    }

    private fun export(which: String) {
        try {
            val f = Exporter.regsXlsx(this, which, RegistrationStore.all(this))
            val uri = FileProvider.getUriForFile(this, "$packageName.fp", f)
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(i, "احفظ أو ابعت الإكسيل"))
        } catch (_: Exception) { toast("مش قادر أصدّر الملف") }
    }

    private fun copyLink() {
        try {
            val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("رابط التسجيل", Cloud.regUrl(this)))
            Sfx.go(); toast("اتنسخ اللينك ✅")
        } catch (_: Exception) { toast("مش قادر أنسخ — انسخ اللينك يدوي") }
    }
}
