package com.church.quiz.common

import android.content.Context
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object Pptx {
    private const val A = "http://schemas.openxmlformats.org/drawingml/2006/main"
    private const val R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val P = "http://schemas.openxmlformats.org/presentationml/2006/main"
    private const val SW = 12192000; private const val SH = 6858000

    private val NAVY = "1B3564"; private val GOLD = "C9A227"; private val GOLDL = "E7C568"
    private val CREAM = "FAF3E3"; private val CARD = "FFFFFF"; private val INK = "27324A"

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;")
        .replace(">", "&gt;").replace("\"", "&quot;")
    private fun inch(v: Double) = (v * 914400).toInt()

    private fun txt(id: Int, x: Double, y: Double, w: Double, h: Double, text: String, size: Int,
                    bold: Boolean, color: String, align: String = "r"): String {
        return "<p:sp><p:nvSpPr><p:cNvPr id=\"$id\" name=\"t$id\"/><p:cNvSpPr txBox=\"1\"/><p:nvPr/></p:nvSpPr>" +
                "<p:spPr><a:xfrm><a:off x=\"${inch(x)}\" y=\"${inch(y)}\"/><a:ext cx=\"${inch(w)}\" cy=\"${inch(h)}\"/></a:xfrm>" +
                "<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom><a:noFill/></p:spPr>" +
                "<p:txBody><a:bodyPr wrap=\"square\" rtlCol=\"1\" anchor=\"ctr\"/><a:lstStyle/>" +
                "<a:p><a:pPr algn=\"$align\" rtl=\"1\"/><a:r><a:rPr lang=\"ar-EG\" sz=\"${size * 100}\"" +
                (if (bold) " b=\"1\"" else "") + " dirty=\"0\">" +
                "<a:solidFill><a:srgbClr val=\"$color\"/></a:solidFill>" +
                "<a:latin typeface=\"Arial\"/><a:cs typeface=\"Arial\"/></a:rPr>" +
                "<a:t>${esc(text)}</a:t></a:r></a:p></p:txBody></p:sp>"
    }

    private fun rect(id: Int, x: Double, y: Double, w: Double, h: Double, color: String) =
        "<p:sp><p:nvSpPr><p:cNvPr id=\"$id\" name=\"r$id\"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>" +
                "<p:spPr><a:xfrm><a:off x=\"${inch(x)}\" y=\"${inch(y)}\"/><a:ext cx=\"${inch(w)}\" cy=\"${inch(h)}\"/></a:xfrm>" +
                "<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom><a:solidFill><a:srgbClr val=\"$color\"/></a:solidFill>" +
                "<a:ln><a:noFill/></a:ln></p:spPr><p:txBody><a:bodyPr/><a:lstStyle/><a:p/></p:txBody></p:sp>"

    private fun rrect(id: Int, x: Double, y: Double, w: Double, h: Double, fill: String,
                      line: String? = null, lw: Int = 12700) =
        "<p:sp><p:nvSpPr><p:cNvPr id=\"$id\" name=\"rr$id\"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>" +
                "<p:spPr><a:xfrm><a:off x=\"${inch(x)}\" y=\"${inch(y)}\"/><a:ext cx=\"${inch(w)}\" cy=\"${inch(h)}\"/></a:xfrm>" +
                "<a:prstGeom prst=\"roundRect\"><a:avLst><a:gd name=\"adj\" fmla=\"val 18000\"/></a:avLst></a:prstGeom>" +
                "<a:solidFill><a:srgbClr val=\"$fill\"/></a:solidFill>" +
                (if (line != null) "<a:ln w=\"$lw\"><a:solidFill><a:srgbClr val=\"$line\"/></a:solidFill></a:ln>"
                else "<a:ln><a:noFill/></a:ln>") +
                "</p:spPr><p:txBody><a:bodyPr/><a:lstStyle/><a:p/></p:txBody></p:sp>"

    private fun oval(id: Int, x: Double, y: Double, d: Double, fill: String, line: String? = null) =
        "<p:sp><p:nvSpPr><p:cNvPr id=\"$id\" name=\"o$id\"/><p:cNvSpPr/><p:nvPr/></p:nvSpPr>" +
                "<p:spPr><a:xfrm><a:off x=\"${inch(x)}\" y=\"${inch(y)}\"/><a:ext cx=\"${inch(d)}\" cy=\"${inch(d)}\"/></a:xfrm>" +
                "<a:prstGeom prst=\"ellipse\"><a:avLst/></a:prstGeom>" +
                "<a:solidFill><a:srgbClr val=\"$fill\"/></a:solidFill>" +
                (if (line != null) "<a:ln w=\"12700\"><a:solidFill><a:srgbClr val=\"$line\"/></a:solidFill></a:ln>"
                else "<a:ln><a:noFill/></a:ln>") +
                "</p:spPr><p:txBody><a:bodyPr/><a:lstStyle/><a:p/></p:txBody></p:sp>"

    private fun pic(id: Int, x: Double, y: Double, w: Double, h: Double, rid: String) =
        "<p:pic><p:nvPicPr><p:cNvPr id=\"$id\" name=\"logo$id\"/>" +
                "<p:cNvPicPr><a:picLocks noChangeAspect=\"1\"/></p:cNvPicPr><p:nvPr/></p:nvPicPr>" +
                "<p:blipFill><a:blip r:embed=\"$rid\"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>" +
                "<p:spPr><a:xfrm><a:off x=\"${inch(x)}\" y=\"${inch(y)}\"/><a:ext cx=\"${inch(w)}\" cy=\"${inch(h)}\"/></a:xfrm>" +
                "<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr></p:pic>"

    private fun slide(content: String) =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<p:sld xmlns:a=\"$A\" xmlns:r=\"$R\" xmlns:p=\"$P\"><p:cSld><p:spTree>" +
                "<p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>" +
                "<p:grpSpPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"0\" cy=\"0\"/>" +
                "<a:chOff x=\"0\" y=\"0\"/><a:chExt cx=\"0\" cy=\"0\"/></a:xfrm></p:grpSpPr>" +
                content + "</p:spTree></p:cSld></p:sld>"

    /* ═══════════ أنيمشن من جوه البوربوينت ═══════════
       كل عنصر بيدخل بـ Fade ورا التاني (زي أنيمشن البوربوينت الجاهز)، الخلفية ثابتة،
       ولو فيه نص إجابة (ansNeedle) بيتكشف بالضغطة عشان الساسبينس يوم المسابقة */
    private fun animateSlide(xml: String, ansNeedle: String = ""): String {
        return try {
            if (!xml.contains("</p:sld>")) return xml
            val marks = Regex("<p:cNvPr id=\"(\\d+)\"").findAll(xml)
                .map { it.range.first to it.groupValues[1].toInt() }.filter { it.second != 1 }.toList()
            if (marks.isEmpty()) return xml
            val xfRe = Regex("<a:off x=\"(-?\\d+)\" y=\"(-?\\d+)\"\\s*/>\\s*<a:ext cx=\"(\\d+)\" cy=\"(\\d+)\"")
            val full = SW.toLong() * SH.toLong()
            val statics = HashSet<Int>()
            marks.forEach { mk ->
                val m = xfRe.find(xml.substring(mk.first, minOf(xml.length, mk.first + 2000)))
                if (m != null && m.groupValues[3].toLong() * m.groupValues[4].toLong() * 100L >= full * 85L)
                    statics.add(mk.second)
            }
            var clickId = 0
            if (ansNeedle.isNotEmpty()) {
                val p = xml.indexOf(ansNeedle)
                if (p >= 0) clickId = marks.lastOrNull { it.first < p }?.second ?: 0
            }
            val auto = ArrayList<Int>()
            marks.forEach { if (it.second != 1 && !statics.contains(it.second) && it.second != clickId) auto.add(it.second) }
            if (auto.isEmpty() && clickId == 0) return xml
            var id = 5
            fun effect(spid: Int, delay: Int, dur: Int, node: String): String {
                val a = id++; val st = id++; val an = id++
                return "<p:par><p:cTn id=\"$a\" presetID=\"10\" presetClass=\"entr\" presetSubtype=\"0\" fill=\"hold\" grpId=\"0\" nodeType=\"$node\">" +
                    "<p:stCondLst><p:cond delay=\"$delay\"/></p:stCondLst><p:childTnLst>" +
                    "<p:set><p:cBhvr><p:cTn id=\"$st\" dur=\"1\" fill=\"hold\"><p:stCondLst><p:cond delay=\"0\"/></p:stCondLst></p:cTn>" +
                    "<p:tgtEl><p:spTgt spid=\"$spid\"/></p:tgtEl><p:attrNameLst><p:attrName>style.visibility</p:attrName></p:attrNameLst></p:cBhvr>" +
                    "<p:to><p:strVal val=\"visible\"/></p:to></p:set>" +
                    "<p:animEffect transition=\"in\" filter=\"fade\"><p:cBhvr><p:cTn id=\"$an\" dur=\"$dur\"/>" +
                    "<p:tgtEl><p:spTgt spid=\"$spid\"/></p:tgtEl></p:cBhvr></p:animEffect>" +
                    "</p:childTnLst></p:cTn></p:par>"
            }
            fun grp(body: String, outer: Int, inner: Int, autoStart: Boolean): String =
                "<p:par><p:cTn id=\"$outer\" fill=\"hold\"><p:stCondLst><p:cond delay=\"indefinite\"/>" +
                    (if (autoStart) "<p:cond evt=\"onBegin\" delay=\"0\"><p:tn val=\"2\"/></p:cond>" else "") +
                    "</p:stCondLst><p:childTnLst><p:par><p:cTn id=\"$inner\" fill=\"hold\">" +
                    "<p:stCondLst><p:cond delay=\"0\"/></p:stCondLst><p:childTnLst>" + body +
                    "</p:childTnLst></p:cTn></p:par></p:childTnLst></p:cTn></p:par>"
            val stagger = when { auto.size <= 6 -> 170; auto.size <= 12 -> 110; else -> 65 }
            val autoFx = StringBuilder()
            auto.forEachIndexed { i, spid -> autoFx.append(effect(spid, 120 + i * stagger, 380, "afterEffect")) }
            val clickFx = if (clickId > 0) effect(clickId, 0, 520, "clickEffect") else ""
            val groups = StringBuilder()
            if (auto.isNotEmpty()) groups.append(grp(autoFx.toString(), id++, id++, true))
            if (clickFx.isNotEmpty()) groups.append(grp(clickFx, id++, id++, false))
            val bld = StringBuilder()
            (auto + if (clickId > 0) listOf(clickId) else emptyList()).forEach { bld.append("<p:bldP spid=\"$it\" grpId=\"0\"/>") }
            val timing = "<p:timing><p:tnLst><p:par><p:cTn id=\"1\" dur=\"indefinite\" restart=\"never\" nodeType=\"tmRoot\">" +
                "<p:childTnLst><p:seq concurrent=\"1\" nextAc=\"seek\"><p:cTn id=\"2\" dur=\"indefinite\" nodeType=\"mainSeq\">" +
                "<p:childTnLst>" + groups.toString() + "</p:childTnLst></p:cTn>" +
                "<p:prevCondLst><p:cond evt=\"onPrev\" delay=\"0\"><p:tgtEl><p:sldTgt/></p:tgtEl></p:cond></p:prevCondLst>" +
                "<p:nextCondLst><p:cond evt=\"onNext\" delay=\"0\"><p:tgtEl><p:sldTgt/></p:tgtEl></p:cond></p:nextCondLst>" +
                "</p:seq></p:childTnLst></p:cTn></p:par></p:tnLst>" +
                "<p:bldLst>" + bld.toString() + "</p:bldLst></p:timing>"
            var out = xml
            Regex("<p:timing>.*</p:timing>", RegexOption.DOT_MATCHES_ALL).find(out)?.let { out = out.replace(it.value, "") }
            out.replace("</p:sld>", timing + "</p:sld>")
        } catch (_: Exception) { xml }
    }

    private val MASTER = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<p:sldMaster xmlns:a=\"$A\" xmlns:r=\"$R\" xmlns:p=\"$P\"><p:cSld>" +
            "<p:bg><p:bgPr><a:solidFill><a:srgbClr val=\"FFFFFF\"/></a:solidFill><a:effectLst/></p:bgPr></p:bg>" +
            "<p:spTree><p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr><p:grpSpPr/></p:spTree>" +
            "</p:cSld><p:clrMap bg1=\"lt1\" tx1=\"dk1\" bg2=\"lt2\" tx2=\"dk2\" accent1=\"accent1\" accent2=\"accent2\" " +
            "accent3=\"accent3\" accent4=\"accent4\" accent5=\"accent5\" accent6=\"accent6\" hlink=\"hlink\" folHlink=\"folHlink\"/>" +
            "<p:sldLayoutIdLst><p:sldLayoutId id=\"2147483649\" r:id=\"rId1\"/></p:sldLayoutIdLst></p:sldMaster>"

    private val LAYOUT = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<p:sldLayout xmlns:a=\"$A\" xmlns:r=\"$R\" xmlns:p=\"$P\" type=\"blank\" preserve=\"1\">" +
            "<p:cSld name=\"Blank\"><p:spTree><p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>" +
            "<p:grpSpPr/></p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sldLayout>"

    private val THEME = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<a:theme xmlns:a=\"$A\" name=\"T\"><a:themeElements><a:clrScheme name=\"C\">" +
            "<a:dk1><a:srgbClr val=\"000000\"/></a:dk1><a:lt1><a:srgbClr val=\"FFFFFF\"/></a:lt1>" +
            "<a:dk2><a:srgbClr val=\"1B3564\"/></a:dk2><a:lt2><a:srgbClr val=\"FAF3E3\"/></a:lt2>" +
            "<a:accent1><a:srgbClr val=\"1B3564\"/></a:accent1><a:accent2><a:srgbClr val=\"C9A227\"/></a:accent2>" +
            "<a:accent3><a:srgbClr val=\"B03A2E\"/></a:accent3><a:accent4><a:srgbClr val=\"234582\"/></a:accent4>" +
            "<a:accent5><a:srgbClr val=\"70AD47\"/></a:accent5><a:accent6><a:srgbClr val=\"A5A5A5\"/></a:accent6>" +
            "<a:hlink><a:srgbClr val=\"0563C1\"/></a:hlink><a:folHlink><a:srgbClr val=\"954F72\"/></a:folHlink></a:clrScheme>" +
            "<a:fontScheme name=\"F\"><a:majorFont><a:latin typeface=\"Arial\"/><a:ea typeface=\"\"/><a:cs typeface=\"\"/></a:majorFont>" +
            "<a:minorFont><a:latin typeface=\"Arial\"/><a:ea typeface=\"\"/><a:cs typeface=\"\"/></a:minorFont></a:fontScheme>" +
            "<a:fmtScheme name=\"S\"><a:fillStyleLst><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
            "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:fillStyleLst>" +
            "<a:lnStyleLst><a:ln w=\"6350\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:ln>" +
            "<a:ln w=\"12700\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:ln>" +
            "<a:ln w=\"19050\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:ln></a:lnStyleLst>" +
            "<a:effectStyleLst><a:effectStyle><a:effectLst/></a:effectStyle><a:effectStyle><a:effectLst/></a:effectStyle>" +
            "<a:effectStyle><a:effectLst/></a:effectStyle></a:effectStyleLst>" +
            "<a:bgFillStyleLst><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
            "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill></a:bgFillStyleLst>" +
            "</a:fmtScheme></a:themeElements></a:theme>"

    /* ================= التصميم الجديد (قالب جاهز في assets/template.pptx) ================= */
    private val K7 = listOf("كتاب مقدس", "اجبية", "عقيدة", "تاريخ كنيسة", "تراث قبطي", "معلومات عامة", "معلومات رياضية")
    private val PEN = listOf("كتاب مقدس", "اجبية", "تراث قبطي", "عقيدة", "تاريخ كنيسة", "معلومات رياضية", "معلومات عامة")
    /* ترتيب مجالات العجلة في القالب = المواد: بستان الرهبان=تاريخ كنيسة • طقس=تراث قبطي • رياضة=معلومات رياضية */
    private val WHEEL = listOf("كتاب مقدس", "اجبية", "تاريخ كنيسة", "تراث قبطي", "قدرات ذهنية", "عقيدة", "معلومات رياضية", "معلومات عامة")

    private fun norm(s: String) = s.replace("؟", "").replace("?", "").replace(" ", "")

    /* أكبر حجم خط (pt) يناسب الصندوق */
    private fun fit(text: String, opts: List<String>, w: Double, h: Double, maxSz: Int, minSz: Int): Int {
        var s = maxSz
        while (s >= minSz) {
            val osz = maxOf((s * 0.62).toInt(), 16)
            val ql = maxOf(1, Math.ceil(text.length * 0.5 * s / (w * 72)).toInt())
            var ol = 0
            opts.forEach { ol += maxOf(1, Math.ceil(it.length * 0.5 * osz / (w * 72)).toInt()) }
            if (1.25 * (ql * s + ol * osz) <= h * 72 * 0.92) return s
            s -= 2
        }
        return minSz
    }

    private fun optLines(opts: List<String>): List<String> {
        val lab = ArrayList<String>()
        opts.forEachIndexed { i, o -> if (o.isNotBlank()) lab.add(LET.getOrElse(i) { "" } + "- " + o) }
        return if (lab.isNotEmpty() && lab.all { it.length <= 26 })
            lab.chunked(2).map { it.joinToString("        ") } else lab
    }

    private fun ansOf(m: MatchItem): String =
        if (m.type == "fill") m.answer
        else (LET.getOrNull(m.c)?.let { it + "- " } ?: "") + (m.opts.getOrNull(m.c) ?: "")

    /* يستبدل فقرة فيها النص ph بعدة فقرات (السؤال ثم الاختيارات) بنفس تنسيق القالب */
    private fun setParas(xml: String, ph: String, occ: Int, lines: List<Pair<String, Int>>): String {
        val pat = Regex("<a:p>(?:(?!</a:p>).)*?<a:t>" + Regex.escape(ph) + "</a:t>.*?</a:p>",
            RegexOption.DOT_MATCHES_ALL)
        val m = pat.findAll(xml).toList().getOrNull(occ) ?: return xml
        val szRe = Regex("sz=\"\\d+\"")
        val out = StringBuilder()
        lines.forEach { (t, sz) ->
            out.append(m.value.replace(szRe, "sz=\"" + (sz * 100) + "\"")
                .replace("<a:t>" + ph + "</a:t>", "<a:t>" + esc(t) + "</a:t>"))
        }
        return xml.substring(0, m.range.first) + out + xml.substring(m.range.last + 1)
    }

    private fun fillQ(xml: String, ph: String, occ: Int, m: MatchItem, w: Double, h: Double,
                      maxSz: Int, minSz: Int, withOpts: Boolean = true): String {
        val q = m.q.replace("\n", " ")
        val hasBoxes = xml.contains("ضع الاختيار")
        /* اختر: الاختيارات تحت السؤال — أكمل: سطر نقط فاضي تحت السؤال */
        val opts = if (hasBoxes) emptyList()
        else if (m.type == "mc" && withOpts) optLines(m.opts)
        else if (m.type == "fill" && withOpts) listOf("٫٫٫٫٫٫٫٫٫٫٫٫٫٫٫٫٫٫٫٫٫٫٫٫٫٫".replace('٫', '.'))
        else emptyList()
        val sz = fit(q, opts, w, h, maxSz, minSz)
        val osz = maxOf((sz * 0.62).toInt(), 16)
        val lines = ArrayList<Pair<String, Int>>()
        lines.add(q to sz)
        opts.forEach { lines.add(it to osz) }
        val out = setParas(xml, ph, occ, lines)
        return if (hasBoxes) fillOptBoxes(out, m) else out
    }

    /* القالب فيه 4 خانات "ضع الاختيار": بنرتبها من اليمين لليسار (أ ب ج د) ونملاها */
    private fun fillOptBoxes(xml: String, m: MatchItem): String {
        val ph = "<a:t>ضع الاختيار</a:t>"
        val re = Regex("<p:sp>.*?</p:sp>", RegexOption.DOT_MATCHES_ALL)
        val offRe = Regex("<a:off x=\"(-?\\d+)\" y=\"(-?\\d+)\"")
        val hits = re.findAll(xml).filter { it.value.contains(ph) }.toList()
        if (hits.isEmpty()) return xml
        val order = hits.sortedWith(compareBy<MatchResult>(
            { (offRe.find(it.value)?.groupValues?.get(2)?.toLongOrNull() ?: 0L) / 300000L },
            { -(offRe.find(it.value)?.groupValues?.get(1)?.toLongOrNull() ?: 0L) }))
        val sb = StringBuilder(); var last = 0
        hits.forEach { h ->
            val idx = order.indexOf(h)
            val t = if (m.type == "mc") (m.opts.getOrNull(idx) ?: "") else ""
            val sz = if (t.length <= 16) 2000 else if (t.length <= 28) 1600 else 1300
            val nb = h.value.replace(ph, "<a:t>" + esc(t) + "</a:t>").replace(Regex("sz=\"\\d+\""), "sz=\"" + sz + "\"")
            sb.append(xml, last, h.range.first).append(nb); last = h.range.last + 1
        }
        sb.append(xml, last, xml.length)
        return sb.toString()
    }

    private fun fillA(xml: String, m: MatchItem, w: Double, h: Double, maxSz: Int): String {
        val t = ansOf(m).replace("\n", " ")
        return setParas(xml, "ضع الإجابة هنا", 0, listOf(t to fit(t, emptyList(), w, h, maxSz, 24)))
    }

    private fun fromTemplate(ctx: Context, matchName: String, items: List<MatchItem>): File {
        val by = LinkedHashMap<String, LinkedHashMap<String, MutableList<MatchItem>>>()
        items.forEach { by.getOrPut(norm(it.section)) { LinkedHashMap() }.getOrPut(if (it.domain.isNotBlank()) it.domain else it.subject) { ArrayList() }.add(it) }
        fun sec(n: String): Map<String, List<MatchItem>> = by[norm(n)] ?: emptyMap()
        fun all(n: String): List<MatchItem> = sec(n).values.flatten()

        /* قراءة القالب (اللي المستخدم اختاره من الموبايل أولاً، وإلا من assets) */
        val userTpl = File(ctx.filesDir, "template.pptx")
        fun openTpl() = if (userTpl.exists()) java.io.FileInputStream(userTpl) else ctx.assets.open("template.pptx")
        val sl = HashMap<Int, String>()
        ZipInputStream(openTpl()).use { z ->
            var en = z.nextEntry
            while (en != null) {
                val mm = Regex("ppt/slides/slide(\\d+)\\.xml").matchEntire(en.name)
                if (mm != null) sl[mm.groupValues[1].toInt()] = String(z.readBytes(), Charsets.UTF_8)
                en = z.nextEntry
            }
        }
        val singles = ArrayList<Int>(); val presses = ArrayList<Int>()
        val wheels = ArrayList<Int>(); val answers = ArrayList<Int>()
        sl.keys.sorted().forEach { n ->
            val x = sl[n]!!
            val q = Regex("<a:t>ضع السؤال").findAll(x).count()
            val a = x.contains("<a:t>ضع الإجابة هنا</a:t>")
            if (q >= 3) presses.add(n) else if (q == 1 && a) wheels.add(n)
            else if (q == 1) singles.add(n) else if (a) answers.add(n)
        }
        val okSingles = singles.size == 24
        fun qn(i: Int, old: Int) = if (okSingles) singles[i] else old
        fun an(n: Int) = if (okSingles) (answers.firstOrNull { it > n } ?: (n + 1)) else n + 1

        val edits = HashMap<Int, (String) -> String>()
        val picFiles = HashMap<Int, File>()
        val ansMap = HashMap<Int, String>()   /* شريحة الإجابة → نص الإجابة (تتكشف بالضغطة) */
        val CROSS_H = 3.4   // الصليب فوق الصندوق ياخد مساحة

        /* سؤال السرعة: شريحة 3 و4 */
        all("سؤال السرعة").firstOrNull()?.let { m ->
            val n = qn(0, 3)
            edits[n] = { x -> fillQ(x, "ضع السؤال هنا", 0, m, 9.5, CROSS_H, 54, 24) }
            ansMap[an(n)] = ansOf(m)
            edits[an(n)] = { x -> fillA(x, m, 9.1, 2.8, 63) }
        }
        /* المعلومات والمعرفة: 7 مواد × 2 — من شريحة 7 */
        val know = sec("المعلومات والمعرفة")
        K7.forEachIndexed { si, s ->
            (know[s] ?: emptyList()).take(2).forEachIndexed { j, m ->
                val n = qn(1 + si * 2 + j, 7 + (si * 2 + j) * 2)
                edits[n] = { x -> fillQ(x, "ضع السؤال هنا", 0, m, 9.5, CROSS_H, 54, 24) }
                ansMap[an(n)] = ansOf(m)
                edits[an(n)] = { x -> fillA(x, m, 9.1, 2.8, 63) }
            }
        }
        /* ما هذا؟: شريحة 37-40 مع صورة */
        all("ما هذا").take(2).forEachIndexed { j, m ->
            val n = qn(15 + j, 37 + j * 2)
            edits[n] = { x -> fillQ(x, "ضع السؤال أو اللغز هنا", 0, m, 4.4, 1.9, 38, 18) }
            ansMap[an(n)] = ansOf(m)
            edits[an(n)] = { x -> fillA(x, m, 9.1, 2.8, 63) }
            if (m.image.isNotBlank()) {
                val f = File(ctx.filesDir, "qimg/" + m.image)
                if (f.exists()) picFiles[n] = f
            }
        }
        /* ضربات الجزاء: من شريحة 43 */
        val pen = sec("ضربات الجزاء")
        PEN.forEachIndexed { si, s ->
            pen[s]?.firstOrNull()?.let { m ->
                val n = qn(17 + si, 43 + si * 2)
                edits[n] = { x -> fillQ(x, "ضع السؤال هنا", 0, m, 9.5, CROSS_H, 54, 24) }
                ansMap[an(n)] = ansOf(m)
                edits[an(n)] = { x -> fillA(x, m, 9.1, 2.8, 63) }
            }
        }
        /* تحت الضغط: شريحة 59 فيها 7 صفوف */
        val pres = sec("تحت الضغط")
        if (pres.isNotEmpty()) edits[presses.firstOrNull() ?: 59] = { x0 ->
            var x = x0; var skipped = 0
            K7.forEach { s ->
                val m = pres[s]?.firstOrNull()
                if (m != null) { x = fillQ(x, "ضع السؤال هنا", skipped, m, 3.9, 0.42, 15, 9, false) }
                else { skipped++ }
            }
            x
        }
        /* عجلة الحظ: 8 مجالات × 4 — من شريحة 72 */
        val wheel = sec("عجلة الحظ")
        WHEEL.forEachIndexed { di, s ->
            (wheel[s] ?: emptyList()).take(4).forEachIndexed { j, m ->
                val sn = if (wheels.size == 32) wheels[di * 4 + j] else 72 + di * 4 + j
                ansMap[sn] = ansOf(m)
                edits[sn] = { x ->
                    fillA(fillQ(x, "ضع السؤال هنا", 0, m, 9.5, 2.45, 49, 20), m, 10.5, 1.35, 44)
                }
            }
        }

        /* تجهيز الصور (JPEG مصغّر) */
        val picData = HashMap<Int, Triple<ByteArray, Int, Int>>()
        picFiles.forEach { (n, f) ->
            try {
                val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.absolutePath, b)
                var sample = 1
                while (maxOf(b.outWidth, b.outHeight) / sample > 1600) sample *= 2
                val bmp = BitmapFactory.decodeFile(f.absolutePath,
                    BitmapFactory.Options().apply { inSampleSize = sample })
                if (bmp != null) {
                    val bo = java.io.ByteArrayOutputStream()
                    bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, bo)
                    picData[n] = Triple(bo.toByteArray(), bmp.width, bmp.height)
                }
            } catch (_: Exception) { }
        }

        val dir = File(ctx.cacheDir, "exports"); dir.mkdirs()
        val f = File(dir, matchName.replace(Regex("[\\\\/:*?\"<>|]"), "_") + ".pptx")
        val slideRe = Regex("ppt/slides/slide(\\d+)\\.xml")
        val relRe = Regex("ppt/slides/_rels/slide(\\d+)\\.xml\\.rels")
        ZipInputStream(openTpl()).use { zin ->
            ZipOutputStream(FileOutputStream(f)).use { zout ->
                var e = zin.nextEntry
                while (e != null) {
                    val name = e.name
                    var data = zin.readBytes()
                    val sm = slideRe.matchEntire(name)
                    val rm = relRe.matchEntire(name)
                    if (sm != null) {
                        val n = sm.groupValues[1].toInt()
                        var x = String(data, Charsets.UTF_8)
                        edits[n]?.let { x = it(x) }
                        /* أنيمشن الدخول + كشف الإجابة بالضغطة */
                        x = animateSlide(x, ansMap[n]?.let { "<a:t>" + esc(it.replace("\n", " ")) + "</a:t>" } ?: "")
                        picData[n]?.let { (_, pw, ph) ->
                            val bx = 0.9; val by0 = 1.5; val bw = 6.2; val bh = 4.3
                            val sc = minOf(bw / pw, bh / ph)
                            val w = pw * sc; val h = ph * sc
                            val pic = "<p:pic><p:nvPicPr><p:cNvPr id=\"900\" name=\"qimg\"/>" +
                                    "<p:cNvPicPr><a:picLocks noChangeAspect=\"1\"/></p:cNvPicPr><p:nvPr/></p:nvPicPr>" +
                                    "<p:blipFill><a:blip r:embed=\"rIdQ1\"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>" +
                                    "<p:spPr><a:xfrm><a:off x=\"${inch(bx + (bw - w) / 2)}\" y=\"${inch(by0 + (bh - h) / 2)}\"/>" +
                                    "<a:ext cx=\"${inch(w)}\" cy=\"${inch(h)}\"/></a:xfrm>" +
                                    "<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr></p:pic>"
                            val pm = Regex("<p:pic>(?:(?!</p:pic>).)*?name=\"Image 1\"(?:(?!</p:pic>).)*?</p:pic>",
                                RegexOption.DOT_MATCHES_ALL).find(x)
                            if (pm != null) x = x.substring(0, pm.range.first) + pic + x.substring(pm.range.last + 1)
                            x = x.replace("<a:t>ضع الصورة هنا</a:t>", "<a:t></a:t>")
                        }
                        data = x.toByteArray(Charsets.UTF_8)
                    } else if (rm != null && picData.containsKey(rm.groupValues[1].toInt())) {
                        val n = rm.groupValues[1].toInt()
                        data = String(data, Charsets.UTF_8).replace("</Relationships>",
                            "<Relationship Id=\"rIdQ1\" Type=\"$R/image\" Target=\"../media/qimg$n.jpeg\"/></Relationships>")
                            .toByteArray(Charsets.UTF_8)
                    }
                    zout.putNextEntry(ZipEntry(name)); zout.write(data); zout.closeEntry()
                    e = zin.nextEntry
                }
                picData.forEach { (n, d) ->
                    zout.putNextEntry(ZipEntry("ppt/media/qimg$n.jpeg")); zout.write(d.first); zout.closeEntry()
                }
            }
        }
        return f
    }

    /* الدالة اللي بينادي عليها باقي التطبيق: بتجرّب القالب الأول، ولو مش موجود بترجع للشكل البسيط */
    @Volatile var usedTemplate = false
    @Volatile var lastError = ""

    fun export(ctx: Context, title: String, matchName: String,
               match: List<MatchItem>, teams: Map<String, String>): File {
        return try {
            val f = fromTemplate(ctx, matchName, match)
            usedTemplate = true; lastError = ""
            f
        } catch (e: Exception) {
            usedTemplate = false; lastError = e.message ?: e.javaClass.simpleName
            exportPlain(ctx, title, matchName, match, teams)
        }
    }

    /* هل فيه قالب متاح (مختار من الموبايل أو جوه التطبيق)؟ */
    fun hasTemplate(ctx: Context): Boolean =
        File(ctx.filesDir, "template.pptx").exists() ||
                try { ctx.assets.open("template.pptx").close(); true } catch (_: Exception) { false }

    /* نسخ قالب اختاره المستخدم من الموبايل */
    fun installTemplate(ctx: Context, uri: android.net.Uri): Boolean = try {
        val tmp = File(ctx.filesDir, "template.tmp")
        ctx.contentResolver.openInputStream(uri)!!.use { i -> FileOutputStream(tmp).use { o -> i.copyTo(o) } }
        var ok = false
        ZipInputStream(java.io.FileInputStream(tmp)).use { z ->
            var e = z.nextEntry
            while (e != null) { if (e.name == "ppt/presentation.xml") ok = true; e = z.nextEntry }
        }
        if (ok) { tmp.copyTo(File(ctx.filesDir, "template.pptx"), true) }
        tmp.delete(); ok
    } catch (_: Exception) { false }

    private fun exportPlain(ctx: Context, title: String, matchName: String,
                            match: List<MatchItem>, teams: Map<String, String>): File {
        val logoFile = File(ctx.filesDir, "logo.png")
        var logoBytes: ByteArray? = null
        var ar = 1.0
        if (logoFile.exists()) try {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(logoFile.absolutePath, o)
            if (o.outWidth > 0 && o.outHeight > 0) ar = o.outWidth.toDouble() / o.outHeight.toDouble()
            logoBytes = logoFile.readBytes()
        } catch (_: Exception) { }
        if (logoBytes == null) try {
            val id = ctx.resources.getIdentifier("logo_default", "drawable", ctx.packageName)
            if (id != 0) {
                val bmp = BitmapFactory.decodeResource(ctx.resources, id)
                val out = java.io.ByteArrayOutputStream()
                bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                logoBytes = out.toByteArray()
                ar = bmp.width.toDouble() / bmp.height.toDouble()
            }
        } catch (_: Exception) { }
        val hasLogo = logoBytes != null

        val slides = ArrayList<Pair<String, Boolean>>()
        val slideAns = HashMap<Int, String>()   /* رقم الشريحة → نص الإجابة (تتكشف بالضغطة) */
        fun add(body: String, logo: Boolean = false) { slides.add(body to logo) }

        val W = 13.334; val H = 7.5
        var idc = 10

        fun frame(): String {
            val t = 0.05
            return rect(idc++, 0.25, 0.25, W - 0.5, t, GOLD) +
                    rect(idc++, 0.25, H - 0.25 - t, W - 0.5, t, GOLD) +
                    rect(idc++, 0.25, 0.25, t, H - 0.5, GOLD) +
                    rect(idc++, W - 0.25 - t, 0.25, t, H - 0.5, GOLD)
        }

        /* الغلاف */
        run {
            var b = rect(idc++, 0.0, 0.0, W, H, NAVY) + frame()
            var ly = if (hasLogo) 0.8 else 2.1
            if (hasLogo) {
                val lw = 2.45; val lh = lw / ar
                b += pic(idc++, (W - lw) / 2, ly, lw, lh, "rId100")
                ly += lh + 0.28
            }
            b += txt(idc++, 0.9, ly, W - 1.8, 1.0, matchName, 36, true, GOLDL, "ctr")
            b += rect(idc++, (W - 1.7) / 2, ly + 1.12, 1.7, 0.05, GOLD)
            b += txt(idc++, 0.9, ly + 1.3, W - 1.8, 0.55, title, 20, false, CREAM, "ctr")
            b += txt(idc++, 0.9, ly + 1.95, W - 1.8, 0.5, "مسابقة من ${match.size} سؤال", 14, false, GOLDL, "ctr")
            add(b, hasLogo)
        }

        /* الفرق */
        if (teams.isNotEmpty()) {
            fun head(): String = rect(idc++, 0.0, 0.0, W, 1.05, NAVY) +
                    rect(idc++, 0.0, 1.05, W, 0.05, GOLD) +
                    txt(idc++, 0.5, 0.1, W - 1.0, 0.85, "فرق الخدام — $matchName", 26, true, GOLDL, "ctr")
            var page = head(); var y = 1.45
            teams.forEach { (sub, names) ->
                if (y > H - 1.7) { add(page); page = head(); y = 1.45 }
                page += rrect(idc++, 0.8, y, W - 1.6, 1.1, CARD, NAVY, 9525)
                page += rect(idc++, W - 1.05, y + 0.18, 0.09, 0.74, GOLD)
                page += txt(idc++, 1.1, y + 0.07, W - 2.3, 0.45, sub, 17, true, NAVY)
                page += txt(idc++, 1.1, y + 0.55, W - 2.3, 0.45, names, 14, false, INK)
                y += 1.3
            }
            add(page)
        }

        /* الأسئلة والإجابات */
        match.forEachIndexed { i, m ->
            val typeLabel = if (m.type == "fill") "أكمل" else "اختر"
            var q = rect(idc++, 0.0, 0.0, W, H, CREAM) +
                    rect(idc++, 0.0, 0.0, W, 0.95, NAVY) +
                    rect(idc++, 0.0, 0.95, W, 0.045, GOLD) +
                    txt(idc++, 2.6, 0.06, W - 3.0, 0.82, "${m.subject}  •  ${m.section}  —  ${m.name}", 14, true, GOLDL) +
                    txt(idc++, 0.4, 0.06, 2.2, 0.82, "${i + 1} / ${match.size}", 13, false, CREAM, "l") +
                    oval(idc++, W - 1.9, 1.32, 1.0, GOLD, NAVY) +
                    txt(idc++, W - 1.9, 1.32, 1.0, 1.0, "${i + 1}", 30, true, "FFFFFF", "ctr") +
                    txt(idc++, 0.9, 1.32, W - 3.15, 1.6, m.q, 24, true, NAVY) +
                    rrect(idc++, 0.9, H - 1.15, 2.4, 0.55, NAVY) +
                    txt(idc++, 0.9, H - 1.15, 2.4, 0.55, "نوع السؤال: $typeLabel", 13, true, GOLDL, "ctr")
            if (m.type == "mc") {
                var oy = 3.2
                m.opts.forEachIndexed { j, o ->
                    q += rrect(idc++, 1.5, oy, W - 3.0, 0.64, CARD, NAVY, 9525)
                    q += txt(idc++, 1.85, oy + 0.05, W - 3.7, 0.54, "${LET[j]}) $o", 16, false, INK)
                    oy += 0.84
                }
            } else {
                q += rrect(idc++, 1.5, 3.4, W - 3.0, 0.9, CARD, NAVY, 9525)
                q += txt(idc++, 1.85, 3.5, W - 3.7, 0.7, "اكمل الفراغ بالإجابة المناسبة…", 16, false, INK)
            }
            q += rect(idc++, 0.0, H - 0.52, W, 0.52, NAVY) +
                    txt(idc++, 0.4, H - 0.5, W - 0.8, 0.48, "$title — $matchName", 12, false, GOLDL, "ctr")
            add(q)

            val ansText = if (m.type == "fill") m.answer else "${LET[m.c]}) ${m.opts[m.c]}"
            slideAns[slides.size] = ansText
            val a = rect(idc++, 0.0, 0.0, W, H, NAVY) + frame() +
                    txt(idc++, 0.9, 1.45, W - 1.8, 0.7, "الإجابة الصحيحة", 22, false, CREAM, "ctr") +
                    rect(idc++, (W - 1.5) / 2, 2.3, 1.5, 0.05, GOLD) +
                    txt(idc++, 0.9, 2.6, W - 1.8, 1.8, ansText, 32, true, GOLDL, "ctr") +
                    txt(idc++, 0.9, H - 1.15, W - 1.8, 0.5, "سؤال ${i + 1}  —  ${m.subject}  •  ${m.section}", 14, false, GOLDL, "ctr")
            add(a)
        }

        /* الختام */
        run {
            var b = rect(idc++, 0.0, 0.0, W, H, NAVY) + frame()
            var ey = 1.0
            if (hasLogo) {
                val lw = 2.1; val lh = lw / ar
                b += pic(idc++, (W - lw) / 2, ey, lw, lh, "rId100")
                ey += lh + 0.3
            }
            b += txt(idc++, 0.9, ey, W - 1.8, 1.0, "ألف مبروك", 42, true, GOLDL, "ctr")
            b += txt(idc++, 0.9, ey + 1.15, W - 1.8, 0.6, "شكراً لمشاركتكم — ربنا يبارك تعبكم", 18, false, CREAM, "ctr")
            add(b, hasLogo)
        }

        val dir = File(ctx.cacheDir, "exports"); dir.mkdirs()
        val f = File(dir, "$matchName.pptx")
        ZipOutputStream(FileOutputStream(f)).use { z ->
            fun put(name: String, s: String) {
                z.putNextEntry(ZipEntry(name)); z.write(s.toByteArray(Charsets.UTF_8)); z.closeEntry()
            }
            fun putB(name: String, b: ByteArray) {
                z.putNextEntry(ZipEntry(name)); z.write(b); z.closeEntry()
            }
            val ct = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                    "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                    "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                    "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                    (if (hasLogo) "<Default Extension=\"png\" ContentType=\"image/png\"/>" else "") +
                    "<Override PartName=\"/ppt/presentation.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml\"/>" +
                    "<Override PartName=\"/ppt/slideMasters/slideMaster1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml\"/>" +
                    "<Override PartName=\"/ppt/slideLayouts/slideLayout1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml\"/>" +
                    "<Override PartName=\"/ppt/theme/theme1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.theme+xml\"/>")
            slides.indices.forEach { i ->
                ct.append("<Override PartName=\"/ppt/slides/slide${i + 1}.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.presentationml.slide+xml\"/>") }
            ct.append("</Types>")
            put("[Content_Types].xml", ct.toString())
            put("_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                    "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                    "<Relationship Id=\"rId1\" Type=\"$R/officeDocument\" Target=\"ppt/presentation.xml\"/></Relationships>")
            put("ppt/presentation.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                    "<p:presentation xmlns:a=\"$A\" xmlns:r=\"$R\" xmlns:p=\"$P\">" +
                    "<p:sldMasterIdLst><p:sldMasterId id=\"2147483648\" r:id=\"rId1\"/></p:sldMasterIdLst>" +
                    "<p:sldIdLst>" + slides.indices.joinToString("") { i -> "<p:sldId id=\"${256 + i}\" r:id=\"rId${i + 2}\"/>" } +
                    "</p:sldIdLst><p:sldSz cx=\"$SW\" cy=\"$SH\"/><p:notesSz cx=\"6858000\" cy=\"9144000\"/></p:presentation>")
            val rel = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                    "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                    "<Relationship Id=\"rId1\" Type=\"$R/slideMaster\" Target=\"slideMasters/slideMaster1.xml\"/>")
            slides.indices.forEach { i ->
                rel.append("<Relationship Id=\"rId${i + 2}\" Type=\"$R/slide\" Target=\"slides/slide${i + 1}.xml\"/>") }
            rel.append("<Relationship Id=\"rId${slides.size + 2}\" Type=\"$R/theme\" Target=\"theme/theme1.xml\"/></Relationships>")
            put("ppt/_rels/presentation.xml.rels", rel.toString())
            put("ppt/slideMasters/slideMaster1.xml", MASTER)
            put("ppt/slideMasters/_rels/slideMaster1.xml.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                    "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                    "<Relationship Id=\"rId1\" Type=\"$R/slideLayout\" Target=\"../slideLayouts/slideLayout1.xml\"/>" +
                    "<Relationship Id=\"rId2\" Type=\"$R/theme\" Target=\"../theme/theme1.xml\"/></Relationships>")
            put("ppt/slideLayouts/slideLayout1.xml", LAYOUT)
            put("ppt/slideLayouts/_rels/slideLayout1.xml.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                    "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                    "<Relationship Id=\"rId1\" Type=\"$R/slideMaster\" Target=\"../slideMasters/slideMaster1.xml\"/></Relationships>")
            put("ppt/theme/theme1.xml", THEME)
            if (hasLogo) putB("ppt/media/image1.png", logoBytes!!)
            slides.forEachIndexed { i, s ->
                val sr = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                        "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                        "<Relationship Id=\"rId1\" Type=\"$R/slideLayout\" Target=\"../slideLayouts/slideLayout1.xml\"/>")
                if (s.second) sr.append("<Relationship Id=\"rId100\" Type=\"$R/image\" Target=\"../media/image1.png\"/>")
                sr.append("</Relationships>")
                put("ppt/slides/slide${i + 1}.xml",
                    animateSlide(s.first, slideAns[i]?.let { "<a:t>" + esc(it) + "</a:t>" } ?: ""))
                put("ppt/slides/_rels/slide${i + 1}.xml.rels", sr.toString())
            }
        }
        return f
    }
}