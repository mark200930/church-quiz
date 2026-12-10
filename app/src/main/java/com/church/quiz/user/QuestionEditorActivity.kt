package com.church.quiz.user

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.church.quiz.common.*

/* ═══════════════════════════════════════════════════════════════════
   ✍️ شاشة كتابة الأسئلة — كل خادم يكتب في مادته هو بس وبنوع فقرته بس
   • نوع السؤال بيجي من الفقرة نفسها مش من الخيار:
   • فقرة اختيار = فورم اختيار بس • فقرة اكمل = فورم اكمل بس •
   • عجلة الحظ = اختر أو اكمل • فقرة الصور (ما هذا؟) مفتوحة — كل خادم يكتب 2 من مادته
   • الحصة مقفولة: مفيش إضافة فوق الحصة المطلوبة — والتعديل والحذف لأسئلته برضه
   • السؤال بيتحفظ باسم الخادم (Entry) وبمادته (cat) وفقرته (sectionId)
   ⚙️ ضيف السطر ده في AndroidManifest.xml جوا <application>:
      <activity android:name="com.church.quiz.user.QuestionEditorActivity" />
   ═══════════════════════════════════════════════════════════════════ */
class QuestionEditorActivity : FxActivity() {

    private val matchId by lazy { intent.getStringExtra("matchId") ?: "" }
    private var subj = ""
    private var secId = ""
    private var secQt = "mc"          /* نوع الفقرة الثابت: mc / fill / mix / img */
    private var qtype = "mc"          /* النوع الحالي للفورم — بيتبع الفقرة */
    private var correctIdx = 0
    private var imgPath = ""
    private var editing: Question? = null
    private var ready = false
    private var celebratedSec = ""
    private var justSaved = false      /* الاحتفال بيحصل بس لما تحفظ سؤال يكمّل الحصة — مش كل ما تفتح فقرة كاملة */

    private lateinit var mtch: com.church.quiz.common.MatchDef
    private lateinit var qEdt: EditText
    private lateinit var choiceHold: LinearLayout
    private lateinit var ansHold: LinearLayout
    private lateinit var ansEdt: EditText
    private lateinit var imgHold: LinearLayout
    private lateinit var imgThumb: ImageView
    private lateinit var imgRemove: TextView
    private lateinit var chipsRow: LinearLayout
    private lateinit var typeRow: LinearLayout
    private lateinit var saveBtn: TextView
    private lateinit var cancelEdit: TextView
    private lateinit var listHold: LinearLayout
    private lateinit var listTitle: TextView
    private lateinit var peersHold: LinearLayout
    private lateinit var peersTitle: TextView
    private lateinit var rootScroll: ScrollView
    private lateinit var quotaLine: TextView
    private lateinit var previewHold: LinearLayout
    /* 👁 أي كتابة في السؤال أو الاختيارات تحدّث المعاينة الحية على طول */
    private val previewWatcher = object : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
        override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
        override fun afterTextChanged(s: android.text.Editable?) { paintPreview() }
    }

    private val optEdts = mutableListOf<EditText>()
    private val checkBtns = mutableListOf<TextView>()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        if (Session.name.isBlank()) { toast("ادخل باسمك الأول من شاشة الدخول"); finish(); return }
        val m = Store.matchById(matchId)
        if (m == null) { toast("الماتش مش موجود"); finish(); return }
        mtch = m
        subj = intent.getStringExtra("subject")?.takeIf { it.isNotBlank() }
            ?: Store.subjectOf(Session.name) ?: ""
        if (subj.isBlank()) { toast("مفيش مادة متحددة"); finish(); return }
        Session.subject = subj
        val list = secs()
        if (list.isEmpty()) { toast("مفيش فقرات مفتوحة لمادة «$subj»"); finish(); return }
        /* لو جايين من الشاشة الواحدة باسم فقرة محدد — نفتح عليها علطول */
        val wantSec = intent.getStringExtra("secId") ?: ""
        secId = if (wantSec.isNotBlank() && list.any { it.id == wantSec }) wantSec else list.first().id

        /* 🔒 نوع الفقرة الثابت — وفقرة الصور للأدمن بس */
        val sec0 = Store.sections.find { it.id == secId }
        secQt = sec0?.qtype ?: "mc"
        if (sec0?.adminOnly == true && !Store.isBossSession()) {
            toast("هذه الفقرة تُكتب من الأدمن الرئيسي فقط"); finish(); return
        }
        qtype = when (secQt) {
            "fill" -> "fill"
            "img" -> "img"
            else -> "mc"   /* mix بيبدأ باختيار — ومن غير صور خالص */
        }

        rootScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER
            background = vgrad3() }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(34)) }

        content.addView(backBar("كتابة الأسئلة") { finish() }, lp(b = 14))

        /* ── الهيدر: المادة + الماتش ── */
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = vgrad(C.NAVY, C.NAVYD, 22, 22)
            elevation = dpf(6); setPadding(dp(18), dp(16), dp(18), dp(16)) }
        head.addView(tv("📚 $subj", 17f, true, C.GOLDL))
        head.addView(tv("🏟 ${mtch.name} — ${Store.stageById(mtch.stageId)?.name ?: ""}",
            13f, false, Color.WHITE), lp(t = 3))
        head.addView(tv("تُحفظ الأسئلة باسمك وتُراجَع من الأدمن قبل ظهورها في العرض",
            11.5f, false, 0xB3FFFFFF.toInt()), lp(t = 3))
        content.addView(head, lp(b = 14))

        /* ── شريط الفقرات بعداد أسئلته ── */
        content.addView(tv("الفقرات", 13f, true, C.NAVY), lp(b = 6))
        val chipsScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER }
        chipsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        chipsScroll.addView(chipsRow)
        content.addView(chipsScroll, lp(b = 12))

        /* ── شريط نوع السؤال ── */
        val typeScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false; overScrollMode = View.OVER_SCROLL_NEVER }
        typeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        typeScroll.addView(typeRow)
        content.addView(typeScroll, lp(b = 12))

        /* ── شريط الحصة ── */
        quotaLine = TextView(this).apply {
            textSize = 12f; setTypeface(appFont(), Typeface.BOLD)
            setPadding(dp(12), dp(9), dp(12), dp(9)); gravity = Gravity.CENTER
        }
        content.addView(quotaLine, lp(b = 10))

        /* ── كارت الفورم ── */
        val form = card()
        qEdt = edt("نص السؤال", lines = 2)
        form.addView(qEdt, lp(b = 10))
        choiceHold = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        form.addView(choiceHold)
        ansHold = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        form.addView(ansHold)
        imgHold = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        form.addView(imgHold)
        previewHold = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        form.addView(previewHold, lp(t = 12))
        qEdt.addTextChangedListener(previewWatcher)
        val saveRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        saveBtn = btn("حفظ السؤال", bg = C.GOLD, fg = C.NAVYD, r = 16) { save() }
        saveRow.addView(saveBtn, LinearLayout.LayoutParams(0, W, 1f))
        cancelEdit = chipBtn("إلغاء التعديل", bg = C.SELBG, fg = C.RED) {
            editing = null; clearForm(); rebuildForm(); rebuildList(); Sfx.tick() }
        saveRow.addView(cancelEdit, lp(w = W, l = 8))
        form.addView(saveRow, lp(t = 14))
        content.addView(form, lp(b = 16))

        /* ── قايمة أسئلته ── */
        val listCard = card()
        listTitle = tv("", 14.5f, true, C.NAVY)
        listCard.addView(listTitle, lp(b = 4))
        listHold = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listCard.addView(listHold)
        content.addView(listCard, lp(b = 10))

        /* ── 🔒 أسئلة الزملاء: القسم يفضل مفتوح والمحتوى مخفي ── */
        if (!Store.isBossSession()) {
            val peersCard = card()
            peersTitle = tv("", 14.5f, true, C.NAVY)
            peersCard.addView(peersTitle, lp(b = 3))
            peersCard.addView(tv("القسم مفتوح لك عادي — أسئلة زملائك بتظهر مخفية، وتشوف صاحبها وحالة اعتمادها بس.",
                11f, false, C.GREY), lp(b = 2))
            peersHold = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            peersCard.addView(peersHold)
            content.addView(peersCard, lp(b = 10))
        }

        rootScroll.addView(content)
        setContentView(rootScroll)
        rootScroll.applySystemBarsPadding()
        head.entrance(40L); form.entrance(120L)
        ready = true
        rebuildChips(); rebuildTypes(); rebuildForm(); rebuildList(); rebuildPeers()
    }

    override fun onResume() { super.onResume(); if (ready) { rebuildChips(); rebuildList(); rebuildPeers() } }

    /* الفقرات المسموحة: الخادم = فقرات مادته من غير فقرات الأدمن — الأدمن = كل فقرات المادة */
    private fun secs() = if (Store.isBossSession())
        Store.sections.filter { it.only.isEmpty() || subj in it.only }
    else Store.servantSections(subj)
    private fun myCount(sectionId: String) = Store.servantCount(matchId, Session.name, sectionId)
    private fun myNeed(sec: SectionDef) =
        if (Store.isBossSession()) Store.sectionNeed(sec, subj)
        else Store.servantNeed(sec, subj)

    /* ── شريط الفقرات ── */
    private fun rebuildChips() {
        chipsRow.removeAllViews()
        secs().forEach { s ->
            val my = myCount(s.id); val per = s.perSubject
            val label = "${s.icon} ${s.name}" + if (per > 0) "  ($my/$per)" else "  ($my)"
            val sel = s.id == secId
            chipsRow.addView(chipBtn(label,
                bg = if (sel) C.NAVY else C.SELBG, fg = if (sel) Color.WHITE else C.NAVY) {
                if (secId != s.id) {
                    secId = s.id; celebratedSec = ""; Sfx.tick()
                    /* النوع بيجي من الفقرة نفسها — ضربات الجزاء تفتح «اكمل» على طول،
                       وما هذا تفتح «صورة» — والفورم والحصة يتظبطوا مع كل تبديل */
                    editing = null
                    secQt = s.qtype
                    qtype = when (secQt) { "fill" -> "fill"; "img" -> "img"; else -> "mc" }
                    clearForm()
                    rebuildChips(); rebuildTypes(); rebuildForm(); rebuildList(); rebuildPeers()
                }
            }, lp(r = 6))
        }
    }

    /* ── شريط نوع السؤال — النوع بيجي من الفقرة مش من الخيار ── */
    private fun rebuildTypes() {
        typeRow.removeAllViews()
        if (secQt == "mix") {
            /* عجلة الحظ بس: اختر أو اكمل — الصور مقفولة هنا خالص */
            val tabs = listOf("mc" to "🔘 اختيار", "fill" to "✏️ أكمل")
            tabs.forEach { (k, lbl) ->
                val sel = qtype == k
                typeRow.addView(chipBtn(lbl,
                    bg = if (sel) C.NAVYD else C.SELBG, fg = if (sel) C.GOLDL else C.NAVY) {
                    if (qtype != k) { qtype = k; correctIdx = 0; Sfx.tick(); rebuildTypes(); rebuildForm() }
                }, lp(r = 6))
            }
            typeRow.addView(chipBtn("🚫 الصور مقفولة هنا",
                bg = 0x14B03A2E.toInt(), fg = C.RED) { }.apply { isEnabled = false }, lp(r = 6))
        } else {
            /* نوع واحد ثابت للفقرة — مش بيتغير ولا فيه اختيار */
            typeRow.addView(TextView(this).apply {
                text = "نوع أسئلة هذه الفقرة: " + Store.qtypeLabel(secQt) + " (ثابت)"
                textSize = 12f; setTextColor(C.NAVYD)
                setTypeface(appFont(), Typeface.BOLD)
                background = rounded(0x14C9A227.toInt(), 12, 1, 0x66C9A227.toInt())
                setPadding(dp(12), dp(9), dp(12), dp(9))
            }, lp(r = 6))
        }
    }

    /* ── بناء الفورم حسب النوع ── */
    private fun rebuildForm() {
        choiceHold.removeAllViews(); ansHold.removeAllViews(); imgHold.removeAllViews()
        optEdts.clear(); checkBtns.clear()

        if (qtype == "mc") {
            for (i in 0 until 4) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                val chk = TextView(this).apply {
                    text = "✓"; textSize = 14f; gravity = Gravity.CENTER
                    setTypeface(appFont(), Typeface.BOLD) }
                chk.setOnClickListener {
                    correctIdx = i; paintChecks(); Sfx.tick()
                    chk.animate().scaleX(1.3f).scaleY(1.3f).setDuration(120).withEndAction {
                        chk.animate().scaleX(1f).scaleY(1f).setDuration(120).start() }.start()
                }
                row.addView(chk, lp(w = dp(32), h = dp(32)))
                val ed = edt("الاختيار ${LET[i]}")
                row.addView(ed, LinearLayout.LayoutParams(0, W, 1f).apply { setMargins(dp(8), 0, 0, 0) })
                ed.addTextChangedListener(previewWatcher)
                optEdts.add(ed); checkBtns.add(chk)
                choiceHold.addView(row, LinearLayout.LayoutParams(M, W).apply { topMargin = dp(6) })
            }
            paintChecks()
        }
        if (qtype == "fill" || qtype == "img") {
            ansEdt = edt(if (qtype == "img") "الإجابة الصحيحة (ما هذا؟)"
                         else "الإجابة الصحيحة — ضع … في السؤال مكان الفراغ")
            ansEdt.addTextChangedListener(previewWatcher)
            ansHold.addView(ansEdt, LinearLayout.LayoutParams(M, W).apply { topMargin = dp(4) })
        }
        if (qtype == "img") {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(chipBtn("🖼 اختيار صورة من الجهاز") { pickImage() })
            imgRemove = chipBtn("إزالة الصورة", bg = C.SELBG, fg = C.RED) {
                imgPath = ""; paintImg(); Sfx.tick() }
            imgRemove.visibility = View.GONE
            row.addView(imgRemove, lp(l = 6))
            imgHold.addView(row, LinearLayout.LayoutParams(M, W).apply { topMargin = dp(4) })
            imgThumb = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true; visibility = View.GONE }
            imgHold.addView(imgThumb, LinearLayout.LayoutParams(M, dp(120)).apply {
                topMargin = dp(8) })
            paintImg()
        }
        saveBtn.text = if (editing != null) "حفظ التعديل" else "حفظ السؤال"
        cancelEdit.visibility = if (editing != null) View.VISIBLE else View.GONE
        paintQuota(); paintPreview()
    }

    /* شريط الحصة: كتبت كام من المطلوب — ولو خلصت بتقفل الإضافة */
    private fun paintQuota() {
        if (!::quotaLine.isInitialized) return
        val sec = Store.sections.find { it.id == secId } ?: return
        val my = myCount(secId); val need = myNeed(sec)
        if (need <= 0) {
            quotaLine.visibility = View.GONE; return
        }
        quotaLine.visibility = View.VISIBLE
        if (my >= need) {
            quotaLine.text = "اكتملت حصتك في هذه الفقرة ($my/$need) — يمكنك تعديل أسئلتك من القائمة بالأسفل"
            quotaLine.setTextColor(0xFF2E7D32.toInt())
            quotaLine.background = rounded(0xFFE8F5E9.toInt(), 12, 1, 0xFF2E7D32.toInt())
            if (celebratedSec != secId) {
                celebratedSec = secId
                if (justSaved) { Sfx.fanfare(); sparkBurst(quotaLine) }
            }
        } else {
            val dots = if (need <= 12) "   " + "●".repeat(my) + "○".repeat(need - my) else ""
            quotaLine.text = "السؤال " + (my + 1) + " من $need — المتبقي " + (need - my) + dots
            quotaLine.setTextColor(0xFF8A6D1A.toInt())
            quotaLine.background = rounded(0xFFFFF6DC.toInt(), 12, 1, C.GOLD)
        }
    }

    private fun paintChecks() {
        for (i in 0 until checkBtns.size) {
            val on = i == correctIdx
            checkBtns[i].background = rounded(if (on) C.GOLD else C.SELBG, 99, 2, if (on) C.GOLD else C.LINE)
            checkBtns[i].setTextColor(if (on) Color.WHITE else C.GREY)
            checkBtns[i].textSize = if (on) 18f else 14f
        }
        paintPreview()
    }

    /* 👁 معاينة حية: شكل السؤال بالظبط زي ما هيتعرض — والإجابة الصح عليها ✓ دهبية */
    private fun paintPreview() {
        if (!::previewHold.isInitialized || !::qEdt.isInitialized) return
        previewHold.removeAllViews()
        val q = qEdt.text.toString().trim()
        val anyOpt = optEdts.any { it.text.toString().isNotBlank() }
        val ans = if ((qtype == "fill" || qtype == "img") && ::ansEdt.isInitialized) ansEdt.text.toString().trim() else ""
        if (q.isEmpty() && !anyOpt && ans.isEmpty()) { previewHold.visibility = View.GONE; return }
        previewHold.visibility = View.VISIBLE
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xFFFFF9E8.toInt(), 16, 1, 0x66C9A227.toInt())
            setPadding(dp(12), dp(10), dp(12), dp(10)) }
        box.addView(tv("معاينة حية — هكذا سيظهر في العرض", 10.5f, true, 0xFF8A6D1A.toInt()))
        box.addView(tv(if (q.isEmpty()) "…" else q, 14f, true, C.NAVYD), lp(t = 4))
        if (qtype == "fill" || qtype == "img") {
            if (ans.isNotEmpty()) box.addView(tv("✓ $ans", 13f, true, 0xFF2E7D32.toInt()), lp(t = 6))
        } else {
            optEdts.forEachIndexed { i, e ->
                val t = e.text.toString().trim()
                if (t.isNotEmpty()) {
                    val ok = i == correctIdx
                    box.addView(tv((if (ok) "✓ " else "") + LET[i] + ") " + t, 12.5f, ok,
                        if (ok) 0xFF8A6D1A.toInt() else C.INK).apply {
                        if (ok) background = rounded(0x33C9A227.toInt(), 10)
                        setPadding(dp(8), dp(3), dp(8), dp(3)) }, lp(t = 4))
                }
            }
        }
        previewHold.addView(box)
    }

    private fun paintImg() {
        if (!::imgThumb.isInitialized) return
        if (imgPath.isEmpty()) { imgThumb.visibility = View.GONE; imgRemove.visibility = View.GONE; return }
        imgRemove.visibility = View.VISIBLE; imgThumb.visibility = View.VISIBLE
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val path = imgFile(imgPath).absolutePath
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1; var w = bounds.outWidth
            while (w > 700) { sample *= 2; w /= 2 }
            val o = BitmapFactory.Options().apply { inSampleSize = sample }
            val bm: Bitmap? = BitmapFactory.decodeFile(path, o)
            imgThumb.setImageBitmap(bm)
        } catch (_: Exception) { }
    }

    /* اسم الصورة جوه qimg — ومسار كامل قديم بيتقرا زي ما هو */
    private fun imgFile(name: String): java.io.File =
        if (name.startsWith("/")) java.io.File(name) else java.io.File(java.io.File(filesDir, "qimg"), name)

    /* زاوية دوران الصورة من بيانات الكاميرا */
    private fun exifDegrees(f: java.io.File): Int = try {
        when (android.media.ExifInterface(f.absolutePath).getAttributeInt(
            android.media.ExifInterface.TAG_ORIENTATION,
            android.media.ExifInterface.ORIENTATION_NORMAL)) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    } catch (_: Exception) { 0 }

    private fun pickImage() {
        try {
            val i = Intent(Intent.ACTION_GET_CONTENT)
            i.type = "image/*"
            startActivityForResult(Intent.createChooser(i, "اختار صورة السؤال"), 77)
        } catch (_: Exception) { toast("مفيش تطبيق صور على الجهاز") }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 77 || resultCode != RESULT_OK) return
        try {
            val uri: Uri = data?.data ?: return
            val inp = contentResolver.openInputStream(uri) ?: return
            /* 🖼 الصورة بتتحفظ جوه فولدر qimg — واسم الملف بس هو اللي بيتخزن في السؤال */
            val dir = java.io.File(filesDir, "qimg"); dir.mkdirs()
            val name = "qimg_${System.currentTimeMillis()}.jpg"
            val f = java.io.File(dir, name)
            inp.use { ins -> f.outputStream().use { o -> ins.copyTo(o) } }
            /* تصغير الصور الكبيرة (أقصى بُعد 1600) + تعديل اتجاه الصورة حسب بيانات الكاميرا (EXIF)
               عشان صور الموبايل ما تظهرش مقلوبة على العرض والتصدير */
            try {
                val deg = exifDegrees(f)
                val bo = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.absolutePath, bo)
                var sm = 1
                while (maxOf(bo.outWidth, bo.outHeight) / sm > 1600) sm *= 2
                if (sm > 1 || deg != 0) {
                    val bm = BitmapFactory.decodeFile(f.absolutePath,
                        BitmapFactory.Options().apply { inSampleSize = sm })
                    if (bm != null) {
                        val out = if (deg != 0) {
                            val m = android.graphics.Matrix().apply { postRotate(deg.toFloat()) }
                            Bitmap.createBitmap(bm, 0, 0, bm.width, bm.height, m, true)
                        } else bm
                        f.outputStream().use { o -> out.compress(Bitmap.CompressFormat.JPEG, 88, o) }
                        if (out !== bm) out.recycle()
                        bm.recycle()
                    }
                }
            } catch (_: Throwable) { }
            imgPath = name
            paintImg(); Sfx.go()
        } catch (_: Exception) { toast("مقدرتش أفتح الصورة — جرب صورة تانية") }
    }

    /* ── الحفظ: بناء السؤال وتحطيمه في Entry الخادم — بحصن الحصة ── */
    private fun save() {
        val sec = Store.sections.find { it.id == secId } ?: return
        val qt = if (qtype == "fill" || qtype == "img") "fill" else "mc"
        val text = qEdt.text.toString().trim()
        if (text.isEmpty()) { Sfx.wrong(); toast("أدخل نص السؤال أولاً"); return }
        var answer = ""
        var opts: MutableList<String> = mutableListOf("", "", "", "")
        if (qt == "fill") {
            answer = ansEdt.text.toString().trim()
            if (answer.isEmpty()) { Sfx.wrong(); toast("أدخل الإجابة الصحيحة"); return }
        } else {
            opts = optEdts.map { it.text.toString().trim() }.toMutableList()
            if (opts.count { it.isNotEmpty() } < 2) { Sfx.wrong(); toast("أدخل اختيارين على الأقل"); return }
            if (correctIdx < 0 || correctIdx >= 4 || opts[correctIdx].isEmpty()) {
                Sfx.wrong(); toast("حدد الإجابة الصحيحة بعلامة ✓"); return }
        }
        if (qtype == "img" && imgPath.isEmpty()) { Sfx.wrong(); toast("اختر صورة للسؤال"); return }

        /* 🎯 حصن الحصة: مفيش سؤال جديد فوق المطلوب في الفقرة —
           عايز تغير حاجة؟ عدّل أو امسح من أسئلتك اللي تحت */
        if (editing == null) {
            val my = myCount(secId); val need = myNeed(sec)
            if (need > 0 && my >= need) {
                Sfx.wrong()
                toast("اكتملت حصتك في هذه الفقرة ($my/$need) — يمكنك تعديل أسئلتك من الأسفل")
                return
            }
        }

        val entry = Store.entryFor(Session.name, subj)
            ?: Entry(uid(), Session.name, subj).also { Store.entries.add(it) }
        val backToReview: Boolean
        if (editing != null) {
            val q = editing!!
            backToReview = q.status != "new"
            q.sectionId = sec.id; q.section = sec.name; q.type = qt; q.q = text
            q.opts = opts; q.c = if (qt == "fill") -1 else correctIdx
            q.answer = answer
            q.image = if (qtype == "img") imgPath else q.image   /* الصورة مش بتتمسح بالغلط */
            if (backToReview) q.status = "new"
            toast(if (backToReview) "تسلم إيدك 🌿 — تم التعديل وعاد السؤال للمراجعة" else "تسلم إيدك 🌿 — تم التعديل")
        } else {
            val q = Question(subj, mtch.stageId, matchId, sec.id, sec.name, qt, text,
                opts, if (qt == "fill") -1 else correctIdx, answer,
                status = "new", image = if (qtype == "img") imgPath else "", qid = uid())
            entry.questions.add(q)
            toast("تسلم إيدك 🌿 — تم حفظ السؤال وسيدخل المراجعة")
        }
        Store.save()
        Sfx.correct()
        editing = null
        justSaved = true
        clearForm(); rebuildForm(); rebuildChips(); rebuildList(); rebuildPeers()
        justSaved = false
    }

    private fun clearForm() {
        qEdt.setText(""); correctIdx = 0; imgPath = ""
    }

    /* ── تعديل سؤال موجود — النوع بيفضل نوع الفقرة ── */
    private fun loadForEdit(q: Question) {
        editing = q
        qtype = when {
            secQt == "img" -> "img"
            q.type == "fill" && (secQt == "fill" || secQt == "mix") -> "fill"
            else -> if (secQt == "fill") "fill" else "mc"
        }
        if (secs().any { it.id == q.sectionId }) secId = q.sectionId
        correctIdx = if (q.c in 0..3) q.c else 0
        imgPath = q.image
        rebuildChips(); rebuildTypes(); rebuildForm()
        qEdt.setText(q.q)
        if (qtype == "mc") {
            for (i in 0 until optEdts.size) optEdts[i].setText(q.opts.getOrNull(i) ?: "")
            paintChecks()
        }
        if ((qtype == "fill" || qtype == "img") && ::ansEdt.isInitialized)
            ansEdt.setText(if (q.answer.isNotBlank()) q.answer else (q.opts.getOrNull(q.c) ?: ""))
        saveBtn.text = "حفظ التعديل"
        cancelEdit.visibility = View.VISIBLE
        rootScroll.smoothScrollTo(0, 0)
        Sfx.go()
        toast("وضع التعديل — اضغط «حفظ التعديل» عند الانتهاء")
    }

    /* ── حذف بتأكيد ── */
    private fun confirmDelete(q: Question) {
        val d = Dialog(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.WHITE, 22); setPadding(dp(20), dp(20), dp(20), dp(18)) }
        box.addView(tv("حذف السؤال؟", 15.5f, true, C.NAVY))
        box.addView(tv(q.q, 13f, false, C.GREY), lp(t = 6, b = 14))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(btn("حذف", bg = C.RED, r = 12) {
            val en = Store.entries.firstOrNull { e -> e.questions.any { it === q } }
            en?.questions?.indexOfFirst { it === q }?.takeIf { it >= 0 }?.let { en.questions.removeAt(it) }
            Store.save(); Sfx.wrong(); toast("تم الحذف")
            if (editing === q) { editing = null; clearForm(); rebuildForm() }
            rebuildChips(); rebuildList(); rebuildPeers(); paintQuota(); celebratedSec = ""; d.dismiss()
        }, LinearLayout.LayoutParams(0, W, 1f).apply { setMargins(0, 0, dp(5), 0) })
        row.addView(btn("إلغاء", bg = C.SELBG, fg = C.NAVY, r = 12) { d.dismiss() },
            LinearLayout.LayoutParams(0, W, 1f).apply { setMargins(dp(5), 0, 0, 0) })
        box.addView(row)
        d.setContentView(box)
        d.window?.setBackgroundDrawableResource(android.R.color.transparent)
        d.show()
    }

    /* ── قايمة أسئلته في الفقرة دي ── */
    private fun rebuildList() {
        listHold.removeAllViews()
        val sec = Store.sections.find { it.id == secId }
        val qs = Store.entries.filter { it.name.trim() == Session.name.trim() }
            .flatMap { it.questions }
            .filter { it.matchId == matchId && it.sectionId == secId && it.cat == subj }
            .sortedBy { it.status != "new" }
        listTitle.text = "📝 أسئلتك في «${sec?.name ?: ""}» (${qs.size})"
        if (qs.isEmpty()) {
            listHold.addView(tv("لسه مفيش أسئلة هنا — اكتب أول سؤال من الفوق ✍️", 13f, false, C.GREY))
            return
        }
        qs.forEach { q ->
            val c = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; background = rounded(C.BG, 14)
                setPadding(dp(12), dp(11), dp(12), dp(11)) }
            c.addView(tv(q.q, 14f, true, C.INK))
            val badges = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            badges.addView(badge(
                if (q.image.isNotBlank()) "🖼 بالصورة" else if (q.type == "fill") "✏️ أكمل" else "🔘 اختيار",
                0x14C9A227.toInt(), C.NAVYD))
            val (stTxt, stBg, stFg) = when (q.status) {
                "approved" -> Triple("✅ معتمدة", 0x142E7D32.toInt(), 0xFF2E7D32.toInt())
                "reviewed" -> Triple("👀 في المراجعة", 0x141B3564.toInt(), C.NAVY)
                "rejected" -> Triple("❌ مرفوضة", 0x14B03A2E.toInt(), C.RED)
                else -> Triple("🆕 جديد", 0x146E7890.toInt(), C.GREY)
            }
            badges.addView(badge(stTxt, stBg, stFg), lp(l = 6))
            c.addView(badges, LinearLayout.LayoutParams(M, W).apply { setMargins(0, dp(6), 0, 0) })
            if (q.status == "rejected" && q.note.isNotBlank()) {
                c.addView(tv("💬 ملاحظة المراجع: ${q.note}", 12f, false, C.RED),
                    LinearLayout.LayoutParams(M, W).apply { setMargins(0, dp(5), 0, 0) })
            }
            val btns = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            btns.addView(chipBtn("✏️ تعديل") { loadForEdit(q) })
            btns.addView(chipBtn("🗑 حذف", bg = C.SELBG, fg = C.RED) { confirmDelete(q) }, lp(l = 6))
            c.addView(btns, LinearLayout.LayoutParams(M, W).apply { setMargins(0, dp(9), 0, 0) })
            listHold.addView(c, LinearLayout.LayoutParams(M, W).apply { topMargin = dp(8) })
        }
    }

    /* ── 🔒 أسئلة الزملاء في نفس الفقرة — تظهر متبلورة بالكامل ── */
    private fun rebuildPeers() {
        if (!::peersHold.isInitialized) return
        peersHold.removeAllViews()
        val sec = Store.sections.find { it.id == secId }
        val peers = Store.entries
            .filter { it.subject == subj && it.name.trim() != Session.name.trim() }
            .flatMap { e ->
                e.questions
                    .filter { it.matchId == matchId && it.sectionId == secId && it.cat == subj }
                    .sortedBy { it.status != "new" }
                    .map { e.name.trim() to it }
            }
        peersTitle.text = "🔒 أسئلة زملائك في «${sec?.name ?: ""}» (${peers.size})"
        if (peers.isEmpty()) {
            peersHold.addView(tv("مفيش أسئلة من زملاء تانيين في الفقرة دي لسه — القسم مفتوح لك عادي ✍️",
                12.5f, false, C.GREY))
            return
        }
        peers.forEachIndexed { i, (name, q) ->
            val card = quizBlurredCard(name, q.status, (name + "|" + q.qid + "|" + i).hashCode())
            peersHold.addView(card, LinearLayout.LayoutParams(M, W).apply { topMargin = dp(8) })
            card.entrance((60L * i).coerceAtMost(240L), 18f)
        }
    }

    private fun badge(text: String, bg: Int, fg: Int): TextView =
        TextView(this).apply {
            this.text = text; textSize = 11.5f; setTextColor(fg)
            setTypeface(appFont(), Typeface.BOLD)
            background = rounded(bg, 99)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
}
