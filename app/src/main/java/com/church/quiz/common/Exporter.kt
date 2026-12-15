package com.church.quiz.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * تصدير الماتش:
 *  - pdf  : صفحة لكل سؤال، السؤال والإجابة في نفس الصفحة بتصميم المسابقة
 *  - xlsx : شيت إكسيل مرتب بالفقرات، فيه نوع السؤال والخادم الكاتب ومين اللي اعتمده
 * (البوربوينت في Pptx.kt)
 */
object Exporter {

    /* سطر واحد = سؤال واحد بكل بياناته */
    class Row(val section: String, val subject: String, val servant: String, val q: Question)

    private fun typeLabel(q: Question) = if (q.type == "mc") "اختر" else "أكمل"

    private fun answerOf(q: Question): String =
        if (q.type == "mc") {
            val i = q.c
            (LET.getOrNull(i) ?: "") + ") " + (q.opts.getOrNull(i) ?: "")
        } else q.answer

    private fun statusLabel(s: String) = when (s) {
        "approved" -> "معتمد"
        "reviewed" -> "تمت المراجعة"
        "rejected" -> "مرفوض"
        else -> "جديد"
    }

    /** كل أسئلة الماتش مرتبة: الفقرة ثم المادة. approvedOnly=true للعرض/الـ PDF */
    fun rows(matchId: String, approvedOnly: Boolean): List<Row> {
        val out = ArrayList<Triple<Int, Int, Row>>()
        val subjects = Store.settings.subjects
        Store.entries.forEach { e ->
            e.questions.filter { it.matchId == matchId }.forEach { q ->
                val ok = if (approvedOnly) q.status == "approved" else q.status != "rejected"
                if (ok) {
                    val si = Store.sections.indexOfFirst { it.id == q.sectionId }
                    val sj = subjects.indexOf(e.subject)
                    out.add(Triple(if (si < 0) 99 else si, if (sj < 0) 99 else sj,
                        Row(q.section, e.subject, e.name, q)))
                }
            }
        }
        return out.sortedWith(compareBy({ it.first }, { it.second })).map { it.third }
    }

    private fun safeName(s: String) = s.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()

    /* ══════════════════════ Excel ══════════════════════ */
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;")
        .replace(">", "&gt;").replace("\"", "&quot;")
        .replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), "")

    private fun colName(i: Int): String {
        var n = i; val sb = StringBuilder()
        while (n >= 0) { sb.insert(0, ('A' + n % 26)); n = n / 26 - 1 }
        return sb.toString()
    }

    private fun cell(col: Int, row: Int, text: String, style: Int) =
        "<c r=\"" + colName(col) + row + "\" s=\"" + style + "\" t=\"inlineStr\"><is><t xml:space=\"preserve\">" +
                esc(text) + "</t></is></c>"

    private fun numCell(col: Int, row: Int, n: Int, style: Int) =
        "<c r=\"" + colName(col) + row + "\" s=\"" + style + "\"><v>" + n + "</v></c>"

    private fun sheetXml(widths: List<Double>, header: List<String>, rows: List<List<String>>,
                         bands: List<Int>, numericCols: Set<Int>): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        sb.append("<sheetViews><sheetView rightToLeft=\"1\" workbookViewId=\"0\">")
        sb.append("<pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/>")
        sb.append("</sheetView></sheetViews>")
        sb.append("<sheetFormatPr defaultRowHeight=\"20\"/>")
        sb.append("<cols>")
        widths.forEachIndexed { i, w ->
            sb.append("<col min=\"" + (i + 1) + "\" max=\"" + (i + 1) + "\" width=\"" + w + "\" customWidth=\"1\"/>")
        }
        sb.append("</cols><sheetData>")
        sb.append("<row r=\"1\" ht=\"28\" customHeight=\"1\">")
        header.forEachIndexed { i, h -> sb.append(cell(i, 1, h, 1)) }
        sb.append("</row>")
        rows.forEachIndexed { ri, r ->
            val rn = ri + 2
            val st = if (bands[ri] % 2 == 0) 2 else 3
            sb.append("<row r=\"" + rn + "\">")
            r.forEachIndexed { ci, v ->
                if (ci in numericCols && v.toIntOrNull() != null) sb.append(numCell(ci, rn, v.toInt(), st))
                else sb.append(cell(ci, rn, v, st))
            }
            sb.append("</row>")
        }
        sb.append("</sheetData>")
        sb.append("<autoFilter ref=\"A1:" + colName(header.size - 1) + (rows.size + 1) + "\"/>")
        sb.append("<pageSetup orientation=\"landscape\" fitToWidth=\"1\" fitToHeight=\"0\"/>")
        sb.append("</worksheet>")
        return sb.toString()
    }

    private const val STYLES = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
            "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
            "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/></font></fonts>" +
            "<fills count=\"4\"><fill><patternFill patternType=\"none\"/></fill>" +
            "<fill><patternFill patternType=\"gray125\"/></fill>" +
            "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF1B3564\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
            "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFF7EFDC\"/><bgColor indexed=\"64\"/></patternFill></fill></fills>" +
            "<borders count=\"2\"><border><left/><right/><top/><bottom/><diagonal/></border>" +
            "<border><left style=\"thin\"><color rgb=\"FFD9DEE8\"/></left><right style=\"thin\"><color rgb=\"FFD9DEE8\"/></right>" +
            "<top style=\"thin\"><color rgb=\"FFD9DEE8\"/></top><bottom style=\"thin\"><color rgb=\"FFD9DEE8\"/></bottom><diagonal/></border></borders>" +
            "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
            "<cellXfs count=\"4\">" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
            "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"1\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\">" +
            "<alignment horizontal=\"center\" vertical=\"center\" wrapText=\"1\" readingOrder=\"2\"/></xf>" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"1\" xfId=\"0\" applyBorder=\"1\" applyAlignment=\"1\">" +
            "<alignment horizontal=\"right\" vertical=\"top\" wrapText=\"1\" readingOrder=\"2\"/></xf>" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"3\" borderId=\"1\" xfId=\"0\" applyFill=\"1\" applyBorder=\"1\" applyAlignment=\"1\">" +
            "<alignment horizontal=\"right\" vertical=\"top\" wrapText=\"1\" readingOrder=\"2\"/></xf>" +
            "</cellXfs><cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>"

    fun xlsx(ctx: Context, matchName: String, matchId: String): File {
        val data = rows(matchId, false)
        val header = listOf("م", "الفقرة", "المادة", "نوع السؤال", "السؤال",
            "أ", "ب", "ج", "د", "الإجابة", "الخادم الكاتب", "اعتمده", "الحالة")
        val bandOf = ArrayList<Int>()
        val body = ArrayList<List<String>>()
        var band = -1; var lastSec = ""
        data.forEachIndexed { i, r ->
            if (r.section != lastSec) { band++; lastSec = r.section }
            bandOf.add(band)
            val q = r.q
            val opts = if (q.type == "mc") q.opts.take(4) else listOf("", "", "", "")
            body.add(listOf((i + 1).toString(), r.section, r.subject, typeLabel(q), q.q,
                opts.getOrElse(0) { "" }, opts.getOrElse(1) { "" }, opts.getOrElse(2) { "" }, opts.getOrElse(3) { "" },
                answerOf(q), r.servant,
                if (q.status == "approved") q.reviewedBy.ifBlank { "—" } else "—",
                statusLabel(q.status)))
        }
        val s1 = sheetXml(listOf(5.0, 20.0, 18.0, 12.0, 55.0, 18.0, 18.0, 18.0, 18.0, 24.0, 18.0, 16.0, 14.0),
            header, body, bandOf, setOf(0))

        /* شيت ملخص: عدد الأسئلة لكل فقرة × مادة */
        val subjects = Store.settings.subjects
        val sumHeader = listOf("الفقرة") + subjects + listOf("الإجمالي")
        val sumRows = ArrayList<List<String>>()
        val sumBands = ArrayList<Int>()
        Store.sections.forEachIndexed { si, sec ->
            val counts = subjects.map { s -> data.count { it.section == sec.name && it.subject == s } }
            val others = data.count { it.section == sec.name && it.subject !in subjects }
            sumRows.add(listOf(sec.name) + counts.map { it.toString() } + listOf((counts.sum() + others).toString()))
            sumBands.add(si)
        }
        val s2 = sheetXml(listOf(22.0) + subjects.map { 14.0 } + listOf(12.0),
            sumHeader, sumRows, sumBands, (1..subjects.size + 1).toSet())

        val wb = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
                "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
                "<sheets>" +
                "<sheet name=\"الأسئلة\" sheetId=\"1\" r:id=\"rId1\"/>" +
                "<sheet name=\"ملخص\" sheetId=\"2\" r:id=\"rId2\"/></sheets></workbook>"
        val wbRels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
                "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet2.xml\"/>" +
                "<Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
                "</Relationships>"
        val rels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
                "</Relationships>"
        val types = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
                "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
                "<Override PartName=\"/xl/worksheets/sheet2.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
                "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
                "</Types>"

        val f = File(ctx.cacheDir, "exports").also { it.mkdirs() }.let { File(it, safeName(matchName) + ".xlsx") }
        ZipOutputStream(FileOutputStream(f)).use { z ->
            fun put(name: String, s: String) {
                z.putNextEntry(ZipEntry(name)); z.write(s.toByteArray(Charsets.UTF_8)); z.closeEntry()
            }
            put("[Content_Types].xml", types)
            put("_rels/.rels", rels)
            put("xl/workbook.xml", wb)
            put("xl/_rels/workbook.xml.rels", wbRels)
            put("xl/styles.xml", STYLES)
            put("xl/worksheets/sheet1.xml", s1)
            put("xl/worksheets/sheet2.xml", s2)
        }
        return f
    }

    /** إكسيل تسجيلات المخدومين: شيت للمخدومين + شيت ملخص بالفرق. stage فاضي = كل المراحل */
    fun regsXlsx(ctx: Context, stage: String, all: List<RegistrationStore.Reg>): File {
        val fmtDate = java.text.SimpleDateFormat("d/M/yyyy", java.util.Locale.US)
        fun stageOf(r: RegistrationStore.Reg) = Store.canonicalStageName(r.ageStage)
        val list = (if (stage.isBlank()) all else all.filter { stageOf(it) == stage })
            .sortedWith(compareBy({ stageOf(it) }, { it.teamName.trim() }, { it.createdAt }))

        val h1 = listOf("م", "المرحلة", "الفريق", "الليدر", "الاسم", "التليفون",
            "صلة التليفون", "الحالة", "تاريخ التسجيل")
        val b1 = ArrayList<List<String>>(); val band1 = ArrayList<Int>()
        var band = -1; var lastKey = ""
        list.forEachIndexed { i, r ->
            val k = stageOf(r) + "|" + r.teamName.trim()
            if (k != lastKey) { band++; lastKey = k }
            band1.add(band)
            b1.add(listOf((i + 1).toString(), stageOf(r), r.teamName.trim(), r.leaderName.trim(),
                r.name.trim(), r.phone.trim(), r.relation.trim(),
                when { r.applied -> "معتمد"; r.rejected -> "مرفوض"; else -> "بانتظار الاعتماد" },
                if (r.createdAt > 0) fmtDate.format(java.util.Date(r.createdAt)) else ""))
        }
        val s1 = sheetXml(listOf(5.0, 19.0, 20.0, 16.0, 20.0, 16.0, 16.0, 17.0, 16.0),
            h1, b1, band1, setOf(0))

        val grouped = LinkedHashMap<String, MutableList<RegistrationStore.Reg>>()
        list.forEach { grouped.getOrPut(stageOf(it) + "|" + it.teamName.trim()) { ArrayList() }.add(it) }
        val h2 = listOf("م", "المرحلة", "الفريق", "الليدر", "عدد المخدومين", "معتمد", "بانتظار", "مرفوض")
        val b2 = ArrayList<List<String>>(); val band2 = ArrayList<Int>()
        grouped.values.forEachIndexed { i, rs ->
            band2.add(i)
            b2.add(listOf((i + 1).toString(), stageOf(rs.first()), rs.first().teamName.trim(),
                rs.firstOrNull { it.leaderName.isNotBlank() }?.leaderName?.trim().orEmpty(),
                rs.size.toString(), rs.count { it.applied }.toString(),
                rs.count { !it.applied && !it.rejected }.toString(), rs.count { it.rejected }.toString()))
        }
        val s2 = sheetXml(listOf(5.0, 19.0, 20.0, 16.0, 15.0, 10.0, 12.0, 10.0),
            h2, b2, band2, setOf(0, 4, 5, 6, 7))

        val wb = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
                "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
                "<sheets><sheet name=\"المخدومين\" sheetId=\"1\" r:id=\"rId1\"/>" +
                "<sheet name=\"الفرق\" sheetId=\"2\" r:id=\"rId2\"/></sheets></workbook>"
        val wbRels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
                "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet2.xml\"/>" +
                "<Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
                "</Relationships>"
        val rels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
                "</Relationships>"
        val types = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
                "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
                "<Override PartName=\"/xl/worksheets/sheet2.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
                "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
                "</Types>"

        val name = if (stage.isBlank()) "كل_التسجيلات" else "تسجيلات_" + stage
        val f = File(ctx.cacheDir, "exports").also { it.mkdirs() }.let { File(it, safeName(name) + ".xlsx") }
        ZipOutputStream(FileOutputStream(f)).use { z ->
            fun put(n: String, s: String) {
                z.putNextEntry(ZipEntry(n)); z.write(s.toByteArray(Charsets.UTF_8)); z.closeEntry()
            }
            put("[Content_Types].xml", types)
            put("_rels/.rels", rels)
            put("xl/workbook.xml", wb)
            put("xl/_rels/workbook.xml.rels", wbRels)
            put("xl/styles.xml", STYLES)
            put("xl/worksheets/sheet1.xml", s1)
            put("xl/worksheets/sheet2.xml", s2)
        }
        return f
    }

    /* ══════════════════════ PDF ══════════════════════ */
    private const val PW = 842      // A4 أفقي بالنقاط
    private const val PH = 595
    private val NAVY = 0xFF1B3564.toInt()
    private val NAVYD = 0xFF0F2040.toInt()
    private val GOLD = 0xFFC9A227.toInt()
    private val GOLDL = 0xFFE7C568.toInt()
    private val CREAM = 0xFFF7EFDC.toInt()
    private val GREEN = 0xFF2E8B57.toInt()
    private val GREENBG = 0xFFE3F3E8.toInt()
    private val INK = 0xFF1D2536.toInt()

    private fun layout(text: String, paint: TextPaint, w: Int, align: Layout.Alignment): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, w)
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.ANYRTL_LTR)
            .setLineSpacing(0f, 1.15f)
            .build()

    /* بيصغّر الخط لحد ما النص يدخل في الارتفاع المتاح */
    private fun fitted(text: String, face: Typeface, color: Int, w: Int, maxH: Int,
                       maxSize: Float, minSize: Float, align: Layout.Alignment): StaticLayout {
        var size = maxSize
        while (true) {
            val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = face; textSize = size; this.color = color }
            val l = layout(text, p, w, align)
            if (l.height <= maxH || size <= minSize) return l
            size -= 1f
        }
    }

    private fun drawLayout(c: Canvas, l: StaticLayout, x: Float, y: Float) {
        c.save(); c.translate(x, y); l.draw(c); c.restore()
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
    private fun stroke(color: Int, w: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; style = Paint.Style.STROKE; strokeWidth = w }

    private fun pill(c: Canvas, face: Typeface, text: String, rightX: Float, y: Float,
                     bg: Int, fg: Int, size: Float): Float {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(face, Typeface.BOLD); textSize = size; color = fg }
        val tw = tp.measureText(text)
        val padX = 14f; val h = size + 14f
        val rect = RectF(rightX - tw - padX * 2, y, rightX, y + h)
        c.drawRoundRect(rect, h / 2, h / 2, fill(bg))
        val l = layout(text, tp, Math.ceil(tw.toDouble()).toInt() + 4, Layout.Alignment.ALIGN_CENTER)
        drawLayout(c, l, rect.left + padX - 2, y + (h - l.height) / 2f)
        return rect.left
    }

    private fun loadImage(ctx: Context, name: String): Bitmap? {
        if (name.isBlank()) return null
        val f = File(ctx.filesDir, "qimg/" + name)
        if (!f.exists()) return null
        return try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, o)
            var s = 1
            while (maxOf(o.outWidth, o.outHeight) / s > 1200) s *= 2
            BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = s })
        } catch (_: Exception) { null }
    }

    private fun drawCheck(c: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val p = stroke(color, r * 0.28f).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        val path = Path().apply {
            moveTo(cx - r * 0.55f, cy + r * 0.02f)
            lineTo(cx - r * 0.12f, cy + r * 0.45f)
            lineTo(cx + r * 0.6f, cy - r * 0.42f)
        }
        c.drawPath(path, p)
    }

    private fun page(doc: PdfDocument, ctx: Context, face: Typeface, comp: String, matchName: String,
                     r: Row, no: Int, total: Int) {
        val pg = doc.startPage(PdfDocument.PageInfo.Builder(PW, PH, no).create())
        val c = pg.canvas
        val bold = Typeface.create(face, Typeface.BOLD)
        val q = r.q

        /* الخلفية والشريط العلوي */
        c.drawRect(0f, 0f, PW.toFloat(), PH.toFloat(), fill(CREAM))
        c.drawRect(0f, 0f, PW.toFloat(), 74f, fill(NAVY))
        c.drawRect(0f, 74f, PW.toFloat(), 79f, fill(GOLD))
        val title = fitted(comp, bold, Color.WHITE, 520, 34, 22f, 14f, Layout.Alignment.ALIGN_NORMAL)
        drawLayout(c, title, PW - 36f - 520f, 14f)
        val sub = fitted(matchName, face, GOLDL, 520, 22, 13f, 9f, Layout.Alignment.ALIGN_NORMAL)
        drawLayout(c, sub, PW - 36f - 520f, 46f)

        /* بادجات الفقرة والمادة */
        val secP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = bold; textSize = 13f }
        val w1 = secP.measureText(r.section) + 28f
        val w2 = secP.measureText(r.subject) + 28f
        pill(c, face, r.section, 36f + w1, 24f, GOLD, NAVYD, 13f)
        pill(c, face, r.subject, 36f + w1 + 10f + w2, 24f, 0x33FFFFFF, Color.WHITE, 13f)

        /* بطاقة السؤال */
        val cardL = 36f; val cardR = PW - 36f
        val top = 100f
        val optsCount = if (q.type == "mc") 4 else 0
        val optH = 46f; val gap = 10f
        val optsBlock = if (optsCount > 0) (optH * 2 + gap) else 0f
        val ansBlock = if (q.type == "mc") 0f else 74f
        val footerY = PH - 34f
        val cardB = footerY - 14f - optsBlock - ansBlock - (if (optsCount > 0 || ansBlock > 0) 14f else 0f)
        val card = RectF(cardL, top, cardR, cardB)
        c.drawRoundRect(RectF(card.left + 3, card.top + 4, card.right + 3, card.bottom + 5), 22f, 22f, fill(0x22000000))
        c.drawRoundRect(card, 22f, 22f, fill(Color.WHITE))
        c.drawRoundRect(card, 22f, 22f, stroke(GOLD, 2.5f))

        val innerW = (card.width() - 56f).toInt()
        val img = loadImage(ctx, q.image)
        var textTop = card.top + 20f
        var availH = (card.height() - 40f)
        if (img != null) {
            val maxIh = minOf(availH * 0.55f, 170f)
            val sc = minOf(innerW / img.width.toFloat(), maxIh / img.height.toFloat())
            val iw = img.width * sc; val ih = img.height * sc
            val dst = RectF(card.centerX() - iw / 2, textTop, card.centerX() + iw / 2, textTop + ih)
            c.drawBitmap(img, null, dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            textTop += ih + 10f; availH -= ih + 10f
        }
        val ql = fitted(q.q, bold, NAVY, innerW, availH.toInt(), 30f, 14f, Layout.Alignment.ALIGN_CENTER)
        drawLayout(c, ql, card.left + 28f, textTop + maxOf(0f, (availH - ql.height) / 2f))

        /* الاختيارات: شبكة 2×2، الصح بالأخضر */
        var y = card.bottom + 14f
        if (q.type == "mc") {
            val colW = (cardR - cardL - gap) / 2f
            for (j in 0 until 4) {
                val col = j % 2; val rowI = j / 2
                val right = cardR - col * (colW + gap)
                val rect = RectF(right - colW, y + rowI * (optH + gap), right, y + rowI * (optH + gap) + optH)
                val ok = j == q.c
                c.drawRoundRect(rect, 14f, 14f, fill(if (ok) GREENBG else Color.WHITE))
                c.drawRoundRect(rect, 14f, 14f, stroke(if (ok) GREEN else 0xFFD9DEE8.toInt(), if (ok) 2.5f else 1.2f))
                val cx = rect.right - 26f; val cy = rect.centerY()
                c.drawCircle(cx, cy, 15f, fill(if (ok) GREEN else NAVY))
                if (ok) drawCheck(c, cx, cy, 15f, Color.WHITE)
                else {
                    val lp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = bold; textSize = 15f; color = Color.WHITE; textAlign = Paint.Align.CENTER }
                    c.drawText(LET[j], cx, cy + 5.5f, lp)
                }
                val tl = fitted(q.opts.getOrElse(j) { "" }, if (ok) bold else face, if (ok) GREEN else INK,
                    (rect.width() - 64f).toInt(), (optH - 8f).toInt(), 16f, 9f, Layout.Alignment.ALIGN_NORMAL)
                drawLayout(c, tl, rect.left + 14f, rect.centerY() - tl.height / 2f)
            }
        } else {
            val rect = RectF(cardL + 90f, y, cardR - 90f, y + 62f)
            c.drawRoundRect(rect, 16f, 16f, fill(GREENBG))
            c.drawRoundRect(rect, 16f, 16f, stroke(GREEN, 2.5f))
            val cx = rect.right - 34f; val cy = rect.centerY()
            c.drawCircle(cx, cy, 18f, fill(GREEN)); drawCheck(c, cx, cy, 18f, Color.WHITE)
            val lbl = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = 11f; color = GREEN }
            drawLayout(c, layout("الإجابة", lbl, 200, Layout.Alignment.ALIGN_NORMAL), rect.right - 64f - 200f, rect.top + 8f)
            val al = fitted(q.answer, bold, GREEN, (rect.width() - 100f).toInt(), 34, 22f, 11f, Layout.Alignment.ALIGN_NORMAL)
            drawLayout(c, al, rect.left + 20f, rect.top + 24f + maxOf(0f, (34f - al.height) / 2f))
        }

        /* الفوتر: الخادم والاعتماد ورقم الصفحة */
        c.drawLine(36f, footerY - 4f, PW - 36f, footerY - 4f, stroke(GOLD, 1f))
        val fp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = 10.5f; color = 0xFF6E7890.toInt() }
        val who = "الخادم: " + r.servant + (if (q.status == "approved" && q.reviewedBy.isNotBlank()) "   •   اعتمده: " + q.reviewedBy else "")
        drawLayout(c, layout(who, fp, 560, Layout.Alignment.ALIGN_NORMAL), PW - 36f - 560f, footerY + 2f)
        val pn = TextPaint(fp).apply { textAlign = Paint.Align.LEFT }
        c.drawText("" + no + " / " + total, 36f, footerY + 14f, pn)

        doc.finishPage(pg)
    }

    fun pdf(ctx: Context, comp: String, matchName: String, matchId: String): File {
        val data = rows(matchId, true)
        if (data.isEmpty()) throw IllegalStateException("empty")
        val face = ctx.appFont()
        val doc = PdfDocument()
        try {
            data.forEachIndexed { i, r -> page(doc, ctx, face, comp, matchName, r, i + 1, data.size) }
            val f = File(ctx.cacheDir, "exports").also { it.mkdirs() }.let { File(it, safeName(matchName) + ".pdf") }
            FileOutputStream(f).use { doc.writeTo(it) }
            return f
        } finally { doc.close() }
    }
}