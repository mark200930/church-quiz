package com.church.quiz.common

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * موسيقى حماسية + مؤثرات صوتية بتتولّد بالكود (من غير ملفات صوت).
 * الاستخدام:  Sfx.startMusic(ctx) / Sfx.pauseMusic() / Sfx.correct() / Sfx.wrong() / Sfx.tick() ...
 */
object Sfx {
    private const val SR = 22050
    private var music: AudioTrack? = null
    private var building = false
    private val fx = HashMap<String, AudioTrack>()
    var muted = false
        private set
    private var wantMusic = false
    /** مستوى الموسيقى الخلفية الحالي 0..1 */
    private var musicVol = 0.55f
    /** مضاعف مؤثرات صوتية من إعدادات الأدمن */
    var fxGain = 1.0f

    /* ─── 🎵 مكتبة الموسيقى المستوردة من جهاز الأدمن ───
       • الأدمن بيحمّل أغاني/أناشيد من ملفات التليفون وتبقى محفوظة عنده داخل التطبيق
       • لكل شريحة (سؤال / إجابة) ممكن يختار ملف من المكتبة — أو سيبها على الستايل المولّد */
    data class Song(val name: String, val path: String)
    private val lib = mutableListOf<Song>()
    /** مسار ملف موسيقى السؤال المخصص — فاضي = موسيقى التطبيق المولّدة */
    private var qCustomPath = ""
    /** مسار ملف موسيقى الإجابة المخصص */
    private var aCustomPath = ""
    private var song: MediaPlayer? = null
    private var usingCustom = false
    @Volatile private var songLoading = false
    /** الشريحة الحالية: true = موسيقى الإجابة / false = موسيقى السؤال — بتتحدد من شاشة العرض */
    @Volatile var slotAnswer = false
    /** مدة تشغيل الموسيقى بالثواني — 0 = مستمرة لحد ما الشريحة تتغير */
    var autoStopSec = 0
    private val handler = Handler(Looper.getMainLooper())
    private val autoStop = Runnable {
        try { music?.pause() } catch (_: Exception) { }
        try { song?.pause() } catch (_: Exception) { }
    }

    /* ─── ستايلات الموسيقى ─── */
    val STYLE_NAMES = listOf("الحماسية (الأصل)", "هادية", "سريعة", "ملحمية", "تشويق")
    private var wantStyle = 0
    fun styleIndex(): Int = wantStyle

    fun setMusicVolume(vol: Float) {
        musicVol = vol.coerceIn(0f, 1f)
        try { music?.setVolume(musicVol) } catch (_: Exception) { }
        try { song?.setVolume(musicVol, musicVol) } catch (_: Exception) { }
    }

    private fun prefs(c: Context) =
        c.applicationContext.getSharedPreferences("mqs_sfx", Context.MODE_PRIVATE)

    /* ─── المكتبة: استيراد • اختيار لكل شريحة • حذف ─── */

    /** المسار المخصص للشريحة الحالية (سؤال أو إجابة) */
    fun activeCustomPath(): String = overridePath ?: (if (slotAnswer) aCustomPath else qCustomPath)

    /* ─── موسيقى مخصصة لكل فقرة (سؤال/إجابة/وقت/عام) — بتتحدد من شاشة العرض ─── */
    private var overridePath: String? = null
    private var songPath = ""

    /** تشغيل موسيقى فقرة: ملف (لو path مش فاضي) أو ستايل مولّد، بمستوى صوت محدد */
    fun playScene(ctx: Context, path: String, style: Int, vol: Float, stopAfterSec: Int) {
        val p = if (path.isNotEmpty() && java.io.File(path).exists()) path else ""
        overridePath = p
        setMusicVolume(vol)
        if (p.isEmpty()) setStyle(ctx, style.coerceIn(0, STYLE_NAMES.size - 1))
        autoStopSec = stopAfterSec
        startMusic(ctx)
    }

    /** رجوع للسلوك القديم (سؤال/إجابة عام) */
    fun clearScene() { overridePath = null }

    /** تجربة ملف أو ستايل من شاشة الإعدادات */
    fun preview(ctx: Context, path: String, style: Int, vol: Float) = playScene(ctx, path, style, vol, 0)

    /** هل فيه ملف مخصص شغال على الشريحة الحالية؟ */
    fun hasCustom(): Boolean = activeCustomPath().isNotEmpty() && java.io.File(activeCustomPath()).exists()

    /** اسم الملف المخصص الشغال على شريحة معينة — فاضي = مفيش */
    fun activeName(slotAnswer: Boolean): String {
        val p = if (slotAnswer) aCustomPath else qCustomPath
        return if (p.isEmpty()) "" else java.io.File(p).name
    }

    /** أغاني المكتبة — اللي الأدمن حمّلها من تليفونه */
    fun library(): List<Song> = lib.toList()

    /** اسم الملف الأصلي من مدير الملفات — لو مش متاح بنسميه اسم جميل افتراضي */
    private fun uriName(ctx: Context, uri: android.net.Uri): String {
        var nm = ""
        try {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (i >= 0 && c.moveToFirst()) nm = c.getString(i) ?: ""
            }
        } catch (_: Exception) { }
        if (nm.isBlank()) nm = "موسيقى " + SimpleDateFormat("HHmmss", Locale.US).format(Date())
        return nm
    }

    /** 📥 تحميل ملف موسيقى من التليفون للمكتبة — بيتنسخ جوه ملفات التطبيق فيفضل عندي حتى بعد إعادة التشغيل */
    fun importCustom(ctx: Context, uri: android.net.Uri): Song? {
        return try {
            val dir = java.io.File(ctx.filesDir, "music"); dir.mkdirs()
            val nm = uriName(ctx, uri)
            val ext = if (nm.contains(".")) nm.substringAfterLast(".", "mp3") else "mp3"
            val f = java.io.File(dir, "song_" + System.currentTimeMillis() + "." + ext)
            val inp = ctx.contentResolver.openInputStream(uri) ?: return null
            inp.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
            if (f.length() < 1024L) { f.delete(); return null }
            var name = nm.substringBeforeLast(".")
            var k = 2
            while (lib.any { it.name == name }) { name = nm.substringBeforeLast(".") + " (" + k + ")"; k++ }
            val s = Song(name, f.absolutePath)
            lib.add(0, s)
            saveLib(ctx)
            s
        } catch (_: Exception) { null }
    }

    /** 🎯 اختيار ملف من المكتبة لشريحة معينة — true سؤال / false إجابة */
    fun activateCustom(ctx: Context, path: String, forAnswer: Boolean) {
        if (forAnswer) aCustomPath = path else qCustomPath = path
        prefs(ctx).edit().putString("qCustom", qCustomPath).putString("aCustom", aCustomPath).apply()
        /* نوقف الصوت الحالي عشان الملف الجديد يشتغل من الأول */
        usingCustom = false
        try { song?.stop(); song?.release() } catch (_: Exception) { }
        song = null
        try { music?.pause() } catch (_: Exception) { }
    }

    /** ↩️ رجوع الشريحة لموسيقى التطبيق المولّدة */
    fun clearSlotCustom(ctx: Context, forAnswer: Boolean) {
        if (forAnswer) aCustomPath = "" else qCustomPath = ""
        prefs(ctx).edit().putString("qCustom", qCustomPath).putString("aCustom", aCustomPath).apply()
        usingCustom = false
        try { song?.stop(); song?.release() } catch (_: Exception) { }
        song = null
    }

    /** 🗑 حذف ملف من المكتبة — لو كان مختاراً لشريحة بيرجع لموسيقى التطبيق */
    fun removeCustom(ctx: Context, path: String) {
        val s = lib.firstOrNull { it.path == path } ?: return
        lib.remove(s)
        saveLib(ctx)
        if (qCustomPath == path || aCustomPath == path) {
            if (qCustomPath == path) qCustomPath = ""
            if (aCustomPath == path) aCustomPath = ""
            prefs(ctx).edit().putString("qCustom", qCustomPath).putString("aCustom", aCustomPath).apply()
            usingCustom = false
            try { song?.stop(); song?.release() } catch (_: Exception) { }
            song = null
        }
        try { java.io.File(path).delete() } catch (_: Exception) { }
    }

    private fun saveLib(ctx: Context) {
        try {
            val arr = org.json.JSONArray()
            lib.forEach { arr.put(org.json.JSONObject().put("n", it.name).put("p", it.path)) }
            prefs(ctx).edit().putString("customLib", arr.toString()).apply()
        } catch (_: Exception) { }
    }

    /* تغيير ستايل الموسيقى — لو شغالة بتعيد بناءها بالستايل الجديد فوراً */
    fun setStyle(ctx: Context, style: Int) {
        val s = style.coerceIn(0, STYLE_NAMES.size - 1)
        if (s == wantStyle) return
        wantStyle = s
        val wasPlaying = wantMusic
        try { music?.stop(); music?.release() } catch (_: Exception) { }
        music = null
        building = false
        if (wasPlaying) startMusic(ctx)
    }

    fun loadMuted(ctx: Context) {
        val p = prefs(ctx)
        muted = p.getBoolean("muted", false)
        qCustomPath = p.getString("qCustom", "") ?: ""
        aCustomPath = p.getString("aCustom", "") ?: ""
        lib.clear()
        try {
            val arr = org.json.JSONArray(p.getString("customLib", "") ?: "")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val path = o.optString("p", "")
                if (path.isNotEmpty() && java.io.File(path).exists())
                    lib.add(Song(o.optString("n", "موسيقى"), path))
            }
        } catch (_: Exception) { }
        /* 🧳 ترقية النسخة القديمة: ملف واحد مخصص كان بيشتغل على السؤال والإجابة مع بعض */
        val old = p.getString("customSong", "") ?: ""
        if (old.isNotEmpty() && java.io.File(old).exists()) {
            qCustomPath = old; aCustomPath = old
            if (lib.none { it.path == old })
                lib.add(Song(java.io.File(old).name.substringBeforeLast("."), old))
            saveLib(ctx)
            p.edit().putString("qCustom", old).putString("aCustom", old).apply()
        }
    }

    fun setMuted(ctx: Context, m: Boolean) {
        muted = m
        prefs(ctx).edit().putBoolean("muted", m).apply()
        if (m) {
            try { music?.pause() } catch (_: Exception) { }
            try { song?.pause() } catch (_: Exception) { }
        } else if (wantMusic) {
            /* نشغّل الموجود شغّال بس — مش الاتنين مع بعض */
            if (usingCustom) try { song?.start() } catch (_: Exception) { }
            else try { music?.play() } catch (_: Exception) { }
        }
    }

    /* ───────────── الموسيقى ───────────── */
    /** جدولة إيقاف الموسيقى بعد المدة المحددة — لو المدة صفر يفضل شغال */
    private fun scheduleStop() {
        if (autoStopSec > 0) handler.postDelayed(autoStop, autoStopSec * 1000L)
    }

    fun startMusic(ctx: Context) {
        wantMusic = true
        loadMuted(ctx)
        handler.removeCallbacks(autoStop)
        /* 📁 ملف مخصص من مكتبة الأدمن للشريحة دي؟ نشغّله على MediaPlayer بدل الموسيقى المولّدة */
        val cp = activeCustomPath()
        if (cp.isNotEmpty() && java.io.File(cp).exists()) {
            usingCustom = true
            try { music?.pause() } catch (_: Exception) { }
            if (song != null && songPath != cp) {
                try { song?.stop(); song?.release() } catch (_: Exception) { }
                song = null
            }
            val s = song
            if (s != null) { if (!muted) try { s.start() } catch (_: Exception) { }; scheduleStop(); return }
            if (songLoading) { scheduleStop(); return }
            songLoading = true
            Thread {
                try {
                    val mp = MediaPlayer()
                    mp.setAudioAttributes(AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    mp.setDataSource(cp)
                    mp.isLooping = true
                    mp.setVolume(musicVol, musicVol)
                    mp.prepare()
                    if (!wantMusic || activeCustomPath() != cp) { mp.release() }
                    else { song = mp; songPath = cp; if (wantMusic && !muted) mp.start() }
                } catch (_: Exception) { }
                finally { songLoading = false }
            }.start()
            scheduleStop()
            return
        }
        usingCustom = false
        try { song?.pause() } catch (_: Exception) { }
        val m = music
        if (m != null) { if (!muted) try { m.play() } catch (_: Exception) { }; scheduleStop(); return }
        if (building) return
        building = true
        Thread {
            try {
                val pcm = buildMusic(wantStyle)
                val t = track(pcm, loop = true, vol = musicVol)
                music = t
                if (wantMusic && !muted) t.play()
            } catch (_: Exception) { }
            building = false
        }.start()
        scheduleStop()
    }

    fun pauseMusic() {
        wantMusic = false
        handler.removeCallbacks(autoStop)
        try { music?.pause() } catch (_: Exception) { }
        try { song?.pause() } catch (_: Exception) { }
    }

    fun release() {
        wantMusic = false
        handler.removeCallbacks(autoStop)
        try { music?.stop(); music?.release() } catch (_: Exception) { }
        music = null
        try { song?.release() } catch (_: Exception) { }
        song = null
        fx.values.forEach { try { it.release() } catch (_: Exception) { } }
        fx.clear()
    }

    private fun track(pcm: ShortArray, loop: Boolean, vol: Float): AudioTrack {
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SR).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2).build()
        t.write(pcm, 0, pcm.size)
        t.setVolume(vol)
        if (loop) t.setLoopPoints(0, pcm.size, -1)
        return t
    }

    private fun play(name: String, vol: Float = 0.9f, gen: () -> ShortArray) {
        if (muted) return
        try {
            val v = (vol * fxGain).coerceIn(0f, 1f)
            // مفتاح منفصل لكل مستوى عشان التايمر يبقى أعلى من الباقي
            val key = name + "_" + (v * 100).toInt()
            val t = fx.getOrPut(key) { track(gen(), false, v) }
            t.stop(); t.reloadStaticData(); t.setVolume(v); t.play()
        } catch (_: Exception) { }
    }

    /* ───────────── مؤثرات ───────────── */
    fun tick() = play("tick", 0.65f) { tone(1350.0, 0.055, 0.55, saw = false) }
    fun tickUrgent() = play("tickU", 0.85f) { tone(1600.0, 0.07, 0.7, saw = true) }
    fun correct() = play("ok", 1.0f) { seq(listOf(523.25, 659.25, 783.99, 1046.5, 1318.5), 0.10, 0.62) }
    fun wrong() = play("bad", 1.0f) { buzz() }
    fun coin() = play("coin", 0.75f) { seq(listOf(987.77, 1318.5, 1567.98), 0.07, 0.5) }
    fun whoosh() = play("whoosh", 0.55f) { sweep(280.0, 1600.0, 0.32, 0.4) }
    fun timeUp() = play("up", 0.95f) { seq(listOf(392.0, 330.0, 262.0, 196.0), 0.18, 0.55, saw = true) }
    fun go() = play("go", 0.95f) { seq(listOf(523.25, 659.25, 783.99, 1046.5, 1318.5, 1567.98), 0.085, 0.6) }
    fun reveal() = play("rev", 0.9f) { seq(listOf(392.0, 523.25, 659.25), 0.12, 0.55, saw = true) }
    /* ─── مؤثرات شو تلفزيوني ─── */
    fun drumroll() = play("drum", 0.85f) { drumRoll(1.6) }
    fun lockIn() = play("lock", 0.95f) { seq(listOf(196.0, 196.0, 293.66), 0.11, 0.7, saw = true) }
    fun applause() = play("app", 0.8f) { applauseNoise(2.2) }
    fun heartbeat() = play("hb", 0.9f) { heartBeat() }
    fun stinger() = play("sting", 1.0f) { seq(listOf(261.63, 329.63, 392.0, 523.25, 392.0, 523.25, 659.25, 783.99), 0.09, 0.65) }
    fun suspense() = play("sus", 0.7f) { sweep(180.0, 900.0, 0.55, 0.45) }
    fun fanfare() = play("fan", 1.0f) {
        seq(listOf(523.25, 523.25, 523.25, 659.25, 783.99, 659.25, 783.99, 1046.5, 1318.5), 0.14, 0.58, saw = true)
    }

    private fun tone(f: Double, dur: Double, gain: Double, saw: Boolean): ShortArray {
        val n = (SR * dur).toInt(); val o = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / SR
            val env = Math.exp(-t * 14.0)
            val w = if (saw) 2.0 * ((f * t) % 1.0) - 1.0 else Math.sin(2 * Math.PI * f * t)
            o[i] = (w * env * gain * 32000).toInt().toShort()
        }
        return o
    }

    private fun seq(freqs: List<Double>, step: Double, gain: Double, saw: Boolean = false): ShortArray {
        val tail = 0.35
        val total = (SR * (step * freqs.size + tail)).toInt()
        val o = ShortArray(total)
        freqs.forEachIndexed { k, f ->
            val s0 = (SR * step * k).toInt()
            val n = (SR * (step + tail)).toInt()
            for (i in 0 until n) {
                if (s0 + i >= total) break
                val t = i.toDouble() / SR
                val env = Math.min(1.0, t * 400) * Math.exp(-t * 7.0)
                val w = if (saw) (0.5 * (2.0 * ((f * t) % 1.0) - 1.0) + 0.5 * Math.sin(2 * Math.PI * f * t))
                        else Math.sin(2 * Math.PI * f * t) + 0.3 * Math.sin(4 * Math.PI * f * t)
                val v = o[s0 + i] + (w * env * gain * 22000).toInt()
                o[s0 + i] = v.coerceIn(-32000, 32000).toShort()
            }
        }
        return o
    }

    private fun drumRoll(dur: Double): ShortArray {
        val n = (SR * dur).toInt(); val o = ShortArray(n)
        val rnd = java.util.Random(5)
        var t0 = 0.0
        while (t0 < dur - 0.05) {
            val gap = 0.085 - 0.06 * (t0 / dur)
            val s0 = (t0 * SR).toInt()
            val len = (0.07 * SR).toInt()
            val amp = 0.25 + 0.6 * (t0 / dur)
            for (i in 0 until len) {
                if (s0 + i >= n) break
                val t = i.toDouble() / SR
                val v = (rnd.nextDouble() * 2 - 1) * Math.exp(-t * 45.0) * amp +
                    Math.sin(2 * Math.PI * 180.0 * t) * Math.exp(-t * 30.0) * amp * 0.5
                o[s0 + i] = (o[s0 + i] + v * 24000).toInt().coerceIn(-32000, 32000).toShort()
            }
            t0 += gap
        }
        return o
    }

    private fun applauseNoise(dur: Double): ShortArray {
        val n = (SR * dur).toInt(); val o = ShortArray(n)
        val rnd = java.util.Random(9)
        var lp = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SR
            val env = Math.min(1.0, t * 6) * Math.min(1.0, (dur - t) / 0.6)
            val burst = 0.55 + 0.45 * Math.abs(Math.sin(t * 37.0) * Math.sin(t * 11.0))
            lp += 0.45 * ((rnd.nextDouble() * 2 - 1) - lp)
            o[i] = (lp * env * burst * 0.8 * 30000).toInt().coerceIn(-32000, 32000).toShort()
        }
        return o
    }

    private fun heartBeat(): ShortArray {
        val n = (SR * 0.9).toInt(); val o = ShortArray(n)
        for (k in 0..1) {
            val s0 = ((if (k == 0) 0.0 else 0.28) * SR).toInt()
            for (i in 0 until (0.2 * SR).toInt()) {
                if (s0 + i >= n) break
                val t = i.toDouble() / SR
                val v = Math.sin(2 * Math.PI * (70.0 - 20.0 * t) * t) * Math.exp(-t * 16.0) * (if (k == 0) 1.0 else 0.75)
                o[s0 + i] = (v * 30000).toInt().toShort()
            }
        }
        return o
    }

    private fun buzz(): ShortArray {
        val n = (SR * 0.55).toInt(); val o = ShortArray(n)
        var ph = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / SR
            val f = 170.0 - 80.0 * t
            ph += f / SR
            val sq = if ((ph % 1.0) < 0.5) 1.0 else -1.0
            val env = if (t < 0.45) 1.0 else (0.55 - t) / 0.1
            o[i] = (sq * env * 0.38 * 32000).toInt().toShort()
        }
        return o
    }

    private fun sweep(f0: Double, f1: Double, dur: Double, gain: Double): ShortArray {
        val n = (SR * dur).toInt(); val o = ShortArray(n)
        var ph = 0.0
        for (i in 0 until n) {
            val k = i.toDouble() / n
            ph += (f0 + (f1 - f0) * k) / SR
            val env = Math.sin(Math.PI * k)
            o[i] = (Math.sin(2 * Math.PI * ph) * env * gain * 32000).toInt().toShort()
        }
        return o
    }

    /* ───────────── الموسيقى الحماسية: ٨ ميزان — 5 ستايلات بيغيرها الأدمن ───────────── */
    private fun buildMusic(style: Int): ShortArray {
        val C = 261.63; val D = 293.66; val E = 329.63; val F = 349.23
        val G = 392.0; val A = 440.0; val B = 493.88
        /* إعدادات كل ستايل: السرعة + التآلفات + الباص + وزن الموجة المسننة + تصفيق + كثافة الهاي-هات */
        val bpm: Double
        val chords: List<DoubleArray>
        val roots: DoubleArray
        val sawAmt: Double
        val clap: Boolean
        val hatEvery8: Int
        val seed: Long
        when (style) {
            1 -> { /* 🌙 هادية */
                bpm = 84.0
                chords = listOf(doubleArrayOf(A, C * 2, E * 2), doubleArrayOf(F, A, C * 2),
                    doubleArrayOf(C, E, G), doubleArrayOf(G, B, D * 2))
                roots = doubleArrayOf(A / 2, F / 2, C / 2, G / 2)
                sawAmt = 0.0; clap = false; hatEvery8 = 4; seed = 11 }
            2 -> { /* ⚡ سريعة */
                bpm = 148.0
                chords = listOf(doubleArrayOf(A, C * 2, E * 2), doubleArrayOf(G, B, D * 2),
                    doubleArrayOf(F, A, C * 2), doubleArrayOf(E, G, B))
                roots = doubleArrayOf(A / 2, G / 2, F / 2, E / 2)
                sawAmt = 0.8; clap = true; hatEvery8 = 1; seed = 21 }
            3 -> { /* 🏆 ملحمية */
                bpm = 100.0
                chords = listOf(doubleArrayOf(C, G, C * 2), doubleArrayOf(F, C * 2, F * 2),
                    doubleArrayOf(A, E * 2, A * 2), doubleArrayOf(G, D, G))
                roots = doubleArrayOf(C / 2, F / 2, A / 2, G / 2)
                sawAmt = 0.35; clap = true; hatEvery8 = 2; seed = 33 }
            4 -> { /* 🎭 تشويق */
                bpm = 110.0
                chords = listOf(doubleArrayOf(A, E * 2, A * 2), doubleArrayOf(F, C * 2, F * 2),
                    doubleArrayOf(D, A, D * 2), doubleArrayOf(E, B, E * 2))
                roots = doubleArrayOf(A / 2, F / 2, D / 2, E / 2)
                sawAmt = 0.65; clap = false; hatEvery8 = 2; seed = 44 }
            else -> { /* 🔥 الحماسية — الأصل */
                bpm = 124.0
                chords = listOf(
                    doubleArrayOf(C, E, G), doubleArrayOf(G, B, D * 2), doubleArrayOf(A, C * 2, E * 2),
                    doubleArrayOf(F, A, C * 2), doubleArrayOf(C, E, G), doubleArrayOf(G, B, D * 2),
                    doubleArrayOf(F, A, C * 2), doubleArrayOf(G, B, D * 2))
                roots = doubleArrayOf(C / 2, G / 2, A / 2, F / 2, C / 2, G / 2, F / 2, G / 2)
                sawAmt = 0.55; clap = true; hatEvery8 = 2; seed = 7 }
        }
        val beat = 60.0 / bpm
        val bars = 8
        val total = (SR * beat * 4 * bars).toInt()
        val mix = FloatArray(total)
        fun add(start: Double, dur: Double, fn: (Double) -> Double) {
            val s0 = (start * SR).toInt()
            val n = (dur * SR).toInt()
            for (i in 0 until n) {
                val idx = s0 + i
                if (idx >= total) break
                mix[idx] += fn(i.toDouble() / SR).toFloat()
            }
        }
        fun saw(f: Double, t: Double) = 2.0 * ((f * t) % 1.0) - 1.0
        fun sine(f: Double, t: Double) = Math.sin(2 * Math.PI * f * t)
        val rnd = java.util.Random(seed)

        for (bar in 0 until bars) {
            val ch = chords[bar % chords.size]
            val rt = roots[bar % roots.size]
            val bt = bar * 4 * beat
            /* أربيجيو ثُمنيات */
            for (e in 0 until 8) {
                val st = bt + e * beat / 2
                val pat = intArrayOf(0, 1, 2, 1, 0, 1, 2, 1)
                val f = ch[pat[e]] * (if (e == 6 || e == 7) 2.0 else 1.0)
                add(st, 0.24) { t ->
                    val env = Math.min(1.0, t * 300) * Math.exp(-t * 9.0)
                    (sawAmt * saw(f, t) + (1.0 - sawAmt) * sine(f, t)) * env * 0.17 }
            }
            /* باص */
            for (b in 0 until 4) {
                val st = bt + b * beat
                add(st, 0.42) { t -> (sine(rt, t) + 0.35 * sine(rt * 2, t)) * Math.exp(-t * 4.0) * 0.30 }
            }
            /* كيك */
            for (b in 0 until 4) {
                add(bt + b * beat, 0.16) { t ->
                    val f = 130.0 * Math.exp(-t * 18.0) + 42.0
                    sine(f, t) * Math.exp(-t * 14.0) * 0.55 }
            }
            /* هاي-هات حسب كثافة الستايل */
            for (b in 0 until 4) {
                val st = bt + b * beat + beat / 2
                for (e in 0 until 8) {
                    if ((e + 1) % hatEvery8 != 0) continue
                    add(st + e * beat / 2, 0.05) { t ->
                        (rnd.nextDouble() * 2 - 1) * Math.exp(-t * 70.0) * 0.10 }
                }
            }
            /* تصفيق على ٢ و ٤ — في الستايلات اللي بيها */
            if (clap) {
                for (b in intArrayOf(1, 3)) {
                    add(bt + b * beat, 0.12) { t ->
                        (rnd.nextDouble() * 2 - 1) * Math.exp(-t * 28.0) * 0.17 }
                }
            }
            /* وتر خلفية ناعم */
            for (nIdx in 0 until 3) {
                val f = ch[nIdx] / 2
                add(bt, 4 * beat) { t ->
                    val env = Math.min(1.0, t * 6) * (if (t > 4 * beat - 0.25) Math.max(0.0, (4 * beat - t) / 0.25) else 1.0)
                    sine(f, t) * env * 0.05 }
            }
        }
        val out = ShortArray(total)
        for (i in 0 until total) out[i] = (mix[i].coerceIn(-1f, 1f) * 30000).toInt().toShort()
        /* قصّ آخر ٢٠ مللي عشان اللف من غير طقطقة */
        val fade = (SR * 0.02).toInt()
        for (i in 0 until fade) {
            val g = i.toFloat() / fade
            out[total - 1 - i] = (out[total - 1 - i] * g).toInt().toShort()
        }
        return out
    }
}
