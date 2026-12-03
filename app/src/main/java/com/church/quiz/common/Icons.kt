package com.church.quiz.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import androidx.core.graphics.PathParser

/**
 * أيقونات مرسومة بالكود (Vector) — بدل الإيموجي: شكل موحّد وواضح على أي موبايل.
 * الاستخدام:  parent.addView(ico("home", 24, Color.WHITE), lp(w = dp(24), h = dp(24)))
 */
object Ico {
    private val D: Map<String, List<String>> = mapOf(
        "home" to listOf("M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M9 22V12h6v10"),
        "users" to listOf("M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2",
            "M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z", "M23 21v-2a4 4 0 0 0-3-3.87", "M16 3.13a4 4 0 0 1 0 7.75"),
        "crown" to listOf("M2 4l3 12h14l3-12-6 7-4-7-4 7-6-7z", "M5 20h14"),
        "trophy" to listOf("M6 9H4.5a2.5 2.5 0 0 1 0-5H6", "M18 9h1.5a2.5 2.5 0 0 0 0-5H18", "M4 22h16",
            "M10 14.66V17c0 .55-.47.98-1.04 1.21C7.85 18.75 7 20.24 7 22",
            "M14 14.66V17c0 .55.47.98 1.04 1.21C16.15 18.75 17 20.24 17 22", "M18 2H6v7a6 6 0 0 0 12 0V2z"),
        "list" to listOf("M8 6h13", "M8 12h13", "M8 18h13", "M3 6h.01", "M3 12h.01", "M3 18h.01"),
        "sliders" to listOf("M4 21v-7", "M4 10V3", "M12 21v-9", "M12 8V3", "M20 21v-5", "M20 12V3",
            "M1 14h6", "M9 8h6", "M17 16h6"),
        "layers" to listOf("M12 2L2 7l10 5 10-5-10-5z", "M2 17l10 5 10-5", "M2 12l10 5 10-5"),
        "check" to listOf("M20 6L9 17l-5-5"),
        "eye" to listOf("M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7z", "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z"),
        "x" to listOf("M18 6L6 18", "M6 6l12 12"),
        "edit" to listOf("M12 20h9", "M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4z"),
        "trash" to listOf("M3 6h18", "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"),
        "download" to listOf("M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "M7 10l5 5 5-5", "M12 15V3"),
        "bolt" to listOf("M13 2L3 14h9l-1 8 10-12h-9l1-8z"),
        "bulb" to listOf("M15 14c.2-1 .7-1.7 1.5-2.5 1-.9 1.5-2.2 1.5-3.5A6 6 0 0 0 6 8c0 1 .2 2.2 1.5 3.5.7.7 1.3 1.5 1.5 2.5",
            "M9 18h6", "M10 22h4"),
        "help" to listOf("M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z", "M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3", "M12 17h.01"),
        "timer" to listOf("M10 2h4", "M12 14l3-3", "M12 22a8 8 0 1 0 0-16 8 8 0 0 0 0 16z"),
        "refresh" to listOf("M23 4v6h-6", "M1 20v-6h6", "M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15"),
        "book" to listOf("M2 3h6a4 4 0 0 1 4 4v14a3 3 0 0 0-3-3H2z", "M22 3h-6a4 4 0 0 0-4 4v14a3 3 0 0 1 3-3h7z"),
        "globe" to listOf("M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z", "M2 12h20",
            "M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z"),
        "bell" to listOf("M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9", "M13.73 21a2 2 0 0 1-3.46 0"),
        "shield" to listOf("M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"),
        "play" to listOf("M5 3l14 9-14 9V3z"),
        "back" to listOf("M9 18l6-6-6-6"),
        "next" to listOf("M15 18l-6-6 6-6"),
        "plus" to listOf("M12 5v14", "M5 12h14"),
        "cross" to listOf("M12 2v20", "M6 8h12"),
        "landmark" to listOf("M3 22h18", "M6 18v-7", "M10 18v-7", "M14 18v-7", "M18 18v-7", "M12 2l8 5H4l8-5z"),
        "ball" to listOf("M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20z", "M12 7l4 3-1.5 5h-5L8 10l4-3z",
            "M12 7V2", "M16 10l5-2", "M14.5 15l3 4", "M9.5 15l-3 4", "M8 10L3 8"),
        "brain" to listOf("M9.5 2A2.5 2.5 0 0 1 12 4.5v15a2.5 2.5 0 0 1-4.96.44 2.5 2.5 0 0 1-2.96-3.08 3 3 0 0 1-.34-5.58 2.5 2.5 0 0 1 1.32-4.24 2.5 2.5 0 0 1 1.98-3A2.5 2.5 0 0 1 9.5 2z",
            "M14.5 2A2.5 2.5 0 0 0 12 4.5v15a2.5 2.5 0 0 0 4.96.44 2.5 2.5 0 0 0 2.96-3.08 3 3 0 0 0 .34-5.58 2.5 2.5 0 0 0-1.32-4.24 2.5 2.5 0 0 0-1.98-3A2.5 2.5 0 0 0 14.5 2z"),
        "leaf" to listOf("M11 20A7 7 0 0 1 9.8 6.1C15.5 5 17 4.48 19 2c1 2 2 4.18 2 8 0 5.5-4.78 10-10 10z",
            "M2 21c0-3 1.85-5.36 5.08-6C9.5 14.52 12 13 13 12"),
        "star" to listOf("M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z"),
        "pdf" to listOf("M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z", "M14 2v6h6", "M16 13H8", "M16 17H8", "M10 9H8"),
        "slides" to listOf("M2 3h20", "M21 3v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V3", "M7 21l5-5 5 5"),
        "table" to listOf("M3 3h18v18H3z", "M3 9h18", "M3 15h18", "M9 3v18", "M15 3v18"),
        "image" to listOf("M3 3h18v18H3z", "M8.5 10a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3z", "M21 15l-5-5L5 21"),
        "send" to listOf("M22 2L11 13", "M22 2l-7 20-4-9-9-4 20-7z"),
        "alert" to listOf("M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z",
            "M12 9v4", "M12 17h.01"),
        "bible" to listOf("M4 19.5A2.5 2.5 0 0 1 6.5 17H20", "M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z",
            "M13 6.5v7", "M10 9.5h6"),
        "hands" to listOf("M7 22v-8l-3-3 3-3 3 3", "M17 22v-8l3-3-3-3-3 3", "M12 3v8"),
        "flag" to listOf("M4 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z", "M4 22v-7"),
        "music" to listOf("M9 18V5l12-2v13", "M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0z", "M21 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z"),
        "mute" to listOf("M11 5L6 9H2v6h4l5 4V5z", "M23 9l-6 6", "M17 9l6 6"),
        "logout" to listOf("M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4", "M16 17l5-5-5-5", "M21 12H9")
    )

    /* أيقونة المادة */
    fun forSubject(s: String): String = when {
        s.contains("قدرات") -> "brain"
        s.contains("الكتاب") || s.contains("مقدس") -> "bible"
        s.contains("اجبي") || s.contains("أجبي") -> "book"
        s.contains("عقيدة") -> "cross"
        s.contains("تاريخ") || s.contains("رهبان") -> "leaf"
        s.contains("تراث") -> "landmark"
        s.contains("رياض") -> "ball"
        s.contains("عامة") -> "globe"
        else -> "star"
    }

    private val cache = HashMap<String, List<Path>>()
    fun paths(kind: String): List<Path> = cache.getOrPut(kind) {
        (D[kind] ?: D["star"]!!).map { PathParser.createPathFromPathData(it) }
    }
}

class IconView(ctx: Context, private var kind: String, private var color: Int,
               private var strokeW: Float = 2f, private var filled: Boolean = false) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }

    fun set(kind: String, color: Int) { this.kind = kind; this.color = color; invalidate() }

    override fun onDraw(c: Canvas) {
        val s = minOf(width, height).toFloat()
        if (s <= 0f) return
        val k = s / 24f
        c.save()
        c.translate((width - s) / 2f, (height - s) / 2f)
        c.scale(k, k)
        p.color = color
        p.strokeWidth = strokeW
        Ico.paths(kind).forEach { path ->
            if (filled) { p.style = Paint.Style.FILL_AND_STROKE } else { p.style = Paint.Style.STROKE }
            c.drawPath(path, p)
        }
        c.restore()
    }
}

fun Context.ico(kind: String, color: Int = Color.WHITE, stroke: Float = 2f, filled: Boolean = false): IconView =
    IconView(this, kind, color, stroke, filled)
