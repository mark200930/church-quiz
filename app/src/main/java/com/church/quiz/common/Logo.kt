package com.church.quiz.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import java.io.File

object Logo {
    private fun file(c: Context) = File(c.filesDir, "logo.png")
    fun exists(c: Context) = file(c).exists()

    /* اللوجو المدمج جوه التطبيق (res/drawable/logo_default.png) */
    private fun bundled(c: Context): Bitmap? = try {
        val id = c.resources.getIdentifier("logo_default", "drawable", c.packageName)
        if (id != 0) BitmapFactory.decodeResource(c.resources, id) else null
    } catch (e: Exception) { null }

    fun load(c: Context, maxDp: Int = 120): Bitmap? {
        val f = file(c)
        if (f.exists()) try {
            val target = (maxDp * c.resources.displayMetrics.density).toInt().coerceAtLeast(1)
            val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, b)
            var sample = 1
            while (maxOf(b.outWidth, b.outHeight) / (sample * 2) >= target) sample *= 2
            return BitmapFactory.decodeFile(f.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (_: Exception) { }
        return bundled(c)
    }

    fun saveFromUri(c: Context, uri: Uri): Boolean = try {
        val src: Bitmap? = if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { d, info, _ ->
                val w = info.size.width; val h = info.size.height
                val m = maxOf(w, h)
                if (m > 800) d.setTargetSize(w * 800 / m, h * 800 / m)
            }
        } else {
            val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, b) }
            var sample = 1
            while (maxOf(b.outWidth, b.outHeight) / (sample * 2) >= 800) sample *= 2
            c.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        }
        if (src == null) false else {
            file(c).outputStream().use { src.compress(Bitmap.CompressFormat.PNG, 100, it) }
            true
        }
    } catch (e: Exception) { false }

    fun clear(c: Context) { file(c).delete() }

    fun view(c: Context, sizeDp: Int = 120, fallback: String = "⛪"): View {
        val bmp = load(c, sizeDp)
        return if (bmp != null) ImageView(c).apply {
            setImageBitmap(bmp); adjustViewBounds = true
            maxWidth = c.dp(sizeDp); maxHeight = c.dp(sizeDp)
        } else c.tv(fallback, sizeDp * 0.55f).apply { gravity = Gravity.CENTER }
    }
}