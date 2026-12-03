package com.church.quiz.admin

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.church.quiz.common.*

/**
 * شاشة دخول الأدمن — احترافية ونظيفة.
 * - الرمز الرئيسي يفتح للأدمن الرئيسي فقط (مارك).
 * - رمز الأدمن الفرعي يفتح لصاحبه فقط.
 */
class PinActivity : FxActivity() {

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = vgrad3()
            setPadding(dp(20), dp(16), dp(20), dp(24))
        }

        root.addView(backBar("دخول الأدمن") { finish() }, lp(b = 24))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = rounded(C.PAPER, 22)
            elevation = dpf(8)
            setPadding(dp(24), dp(28), dp(24), dp(28))
        }

        val badge = PTextView(this).apply {
            text = "A"
            textSize = 28f
            setTextColor(C.GOLDL)
            setTypeface(appFont(), android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            background = rounded(C.NAVY, 26)
            minHeight = dp(72)
            minWidth = dp(72)
        }
        card.addView(badge, lp(t = 4))

        card.addView(tv("كود الأدمن", 20f, true, C.NAVY).apply {
            gravity = Gravity.CENTER
        }, lp(t = 16))

        card.addView(tv(
            "الرمز الرئيسي مخصص للأدمن الرئيسي فقط.\nكل أدمن فرعي يدخل برمزه الخاص.",
            13f, false, C.GREY
        ).apply {
            gravity = Gravity.CENTER
        }, lp(t = 8, b = 20))

        val pin = EditText(this).apply {
            hint = "••••"
            textSize = 22f
            gravity = Gravity.CENTER
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            typeface = appFont()
            setTextColor(C.INK)
            setHintTextColor(C.LINE)
            background = rounded(C.PAPER, 16, 2, C.LINE)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            letterSpacing = 0.3f
        }
        card.addView(pin, lp(w = M))

        card.addView(btn("دخول", r = 16) {
            val p = pin.text.toString().trim()
            val me = Session.name.trim()

            if (p.isEmpty()) {
                toast("اكتب الرمز أولاً")
                return@btn
            }

            val role0 = Store.adminByPin(p)
            val allowed: String? = when {
                role0 == null -> null
                role0 == "root" -> if (Store.isMainAdmin(me)) "root" else null
                role0.trim() == me -> role0
                else -> null
            }

            when {
                allowed != null -> {
                    Session.adminRole = allowed
                    toast(if (allowed == "root") "مرحباً بالأدمن الرئيسي" else "مرحباً $allowed")
                    startActivity(Intent(this, AdminActivity::class.java))
                    finish()
                }
                role0 == "root" -> {
                    toast("هذا الرمز مخصص للأدمن الرئيسي فقط")
                    pin.setText("")
                }
                role0 != null -> {
                    toast("هذا الرمز مسجل باسم $role0 — كل شخص يدخل برمزه")
                    pin.setText("")
                }
                else -> {
                    toast("الرمز غير صحيح — حاول مرة أخرى")
                    pin.setText("")
                }
            }
        }, lp(t = 20))

        root.addView(card, lp(l = 4, r = 4))
        card.entrance(100L)
        setContentView(root)
    }
}
