package com.church.quiz.user

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import com.church.quiz.common.*

class TeamActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(C.BG)
            setPadding(dp(16), dp(14), dp(16), dp(20)) }
        root.addView(backBar("فريق المادة") { finish() }, lp(b = 14))

        val card = card()
        card.addView(tv("مين اللي هيشارك معاك؟", 18f, true, C.NAVY))
        card.addView(tv("اكتب اسم كل خادم هيساعدك في مادة \"${Session.subject}\" — اسم في كل سطر",
            13f, false, C.GREY), lp(t = 4, b = 12))
        val teamIn = edt("مثال:\nمينا صابور\nكريم جورج", lines = 6)
        teamIn.setText(Session.team.joinToString("\n"))
        card.addView(teamIn, lp())
        card.addView(btn("التالي", r = 14) {
            val names = teamIn.text.toString().split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            if (names.isEmpty()) { toast("اكتب اسم واحد على الأقل"); return@btn }
            Session.team.clear(); Session.team.addAll(names)
            startActivity(Intent(this, GuideActivity::class.java))
        }, lp(t = 14))
        root.addView(card, lp())
        card.entrance(120L)
        setContentView(root)
    }
}