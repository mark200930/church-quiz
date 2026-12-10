package com.church.quiz.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import io.nayuki.qrcodegen.QrCode
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder

/**
 * 🌐 سيرفر تسجيل محلي — بيشتغل جوه التطبيق على نفس شبكة الواي فاي أو الهوت سبوت.
 * المشارك بيفتح اللينك (أو بيصوّر QR) ويلاقي فورم عربي بسيط، وأول ما يبعت:
 *   • التسجيل بيتحفظ في [RegistrationStore]
 *   • الفريق بيتضاف تلقائياً في [TeamsStore]
 *
 * ملاحظة: السيرفر شغال على الشبكة المحلية فقط — مش محتاج إنترنت.
 */
object RegistrationServer {
    const val DEFAULT_PORT = 8080

    @Volatile private var server: ServerSocket? = null
    @Volatile private var worker: Thread? = null

    @Volatile var running: Boolean = false
        private set

    @Volatile var port: Int = DEFAULT_PORT
        private set

    @Volatile var hits: Int = 0
        private set

    @Volatile var lastError: String = ""
        private set

    /** عناوين الجهاز على الشبكة المحلية (IPv4) */
    fun addresses(): List<String> {
        val out = ArrayList<String>()
        try {
            val nis = NetworkInterface.getNetworkInterfaces() ?: return out
            while (nis.hasMoreElements()) {
                val ni = nis.nextElement()
                try {
                    if (!ni.isUp || ni.isLoopback) continue
                    val as_ = ni.inetAddresses
                    while (as_.hasMoreElements()) {
                        val a = as_.nextElement()
                        if (a is Inet4Address && !a.isLoopbackAddress) {
                            val h = a.hostAddress ?: continue
                            if (h.isNotBlank() && !out.contains(h)) out.add(h)
                        }
                    }
                } catch (_: Exception) { }
            }
        } catch (_: Exception) { }
        return out
    }

    fun primaryUrl(): String {
        val ip = addresses().firstOrNull() ?: "127.0.0.1"
        return "http://" + ip + ":" + port + "/"
    }

    fun start(ctx: Context, preferred: Int = DEFAULT_PORT): Boolean {
        stop()
        val app = ctx.applicationContext
        var bound: ServerSocket? = null
        var err: Exception? = null
        for (p in preferred..(preferred + 15)) {
            try { bound = ServerSocket(p); break } catch (e: Exception) { err = e }
        }
        val srv = bound
        if (srv == null) {
            lastError = err?.message ?: "مش قادر أفتح البورت"
            running = false
            return false
        }
        server = srv
        port = srv.localPort
        hits = 0
        lastError = ""
        running = true
        worker = Thread {
            while (running) {
                var s: Socket? = null
                try { s = srv.accept() } catch (e: Exception) {
                    if (running) lastError = e.message ?: ""
                }
                val sock = s ?: continue
                Thread {
                    try { handle(app, sock) } catch (_: Exception) { }
                    finally { try { sock.close() } catch (_: Exception) { } }
                }.apply { isDaemon = true }.start()
            }
        }.apply { isDaemon = true; name = "mqs-registration"; start() }
        return true
    }

    fun stop() {
        running = false
        try { server?.close() } catch (_: Exception) { }
        server = null
        worker = null
    }

    /* ─────────────── HTTP ─────────────── */

    private fun handle(ctx: Context, sock: Socket) {
        sock.soTimeout = 20000
        val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
        val requestLine = reader.readLine() ?: return
        val parts = requestLine.split(" ")
        if (parts.size < 2) return
        val method = parts[0].uppercase()
        val path = parts[1].substringBefore('?')
        var len = 0
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isBlank()) break
            if (line.startsWith("Content-Length:", true))
                len = line.substringAfter(':').trim().toIntOrNull() ?: 0
        }
        var body = ""
        if (method == "POST" && len > 0) {
            val buf = CharArray(len)
            var off = 0
            while (off < len) {
                val n = try { reader.read(buf, off, len - off) } catch (_: Exception) { -1 }
                if (n <= 0) break
                off += n
            }
            body = String(buf, 0, off)
        }
        val pair: Pair<String, String> = try {
            when {
                method == "GET" && (path == "/" || path == "/index.html" || path == "/register") ->
                    "200 OK" to formPage(ctx)
                method == "GET" && path == "/health" ->
                    "200 OK" to ("""{"ok":true,"hits":""" + hits + "}")
                method == "POST" && (path == "/submit" || path == "/register") -> {
                    hits++
                    "200 OK" to submit(ctx, body)
                }
                else -> "404 Not Found" to resultPage(
                    "الصفحة مش موجودة",
                    "<p>اللينك اللي فتحته مش صحيح. ارجع للصفحة الرئيسية وجرب تاني.</p>",
                    false)
            }
        } catch (e: Exception) {
            "500 Internal Server Error" to resultPage(
                "حصلت مشكلة", "<p>" + esc(e.message ?: "خطأ غير متوقع") + "</p>", false)
        }
        val bytes = pair.second.toByteArray(Charsets.UTF_8)
        val head = "HTTP/1.1 " + pair.first + "\r\n" +
            "Content-Type: text/html; charset=utf-8\r\n" +
            "Content-Length: " + bytes.size + "\r\n" +
            "Cache-Control: no-store\r\nConnection: close\r\n\r\n"
        val out = sock.getOutputStream()
        out.write(head.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    private fun form(ctx: Context) = try { formPage(ctx) } catch (_: Exception) { formPage(null) }

    private fun submit(ctx: Context, body: String): String {
        val f = HashMap<String, String>()
        body.split("&").forEach { kv ->
            if (kv.isBlank()) return@forEach
            val k = kv.substringBefore('=')
            val v = kv.substringAfter('=', "")
            f[dec(k)] = dec(v)
        }
        val name = f["name"].orEmpty().trim()
        val phone = f["phone"].orEmpty().trim()
        val relation = f["relation"].orEmpty().trim()
        val age = f["age"].orEmpty().trim()
        val team = f["team"].orEmpty().trim()
        val leader = f["leader"].orEmpty().trim()

        if (name.length < 3)
            return resultPage("الاسم ناقص", "<p>اكتب الاسم ثلاثي (٣ حروف على الأقل).</p>", false)
        if (phone.count { it.isDigit() } < 8)
            return resultPage("رقم التليفون غلط",
                "<p>رقم التليفون لازم يكون ٨ أرقام على الأقل.</p>", false)
        if (team.isBlank())
            return resultPage("اسم الفريق ناقص", "<p>اكتب اسم الفريق اللي هتلعب فيه.</p>", false)

        val r = RegistrationStore.add(ctx, name, phone, relation, age, team, leader, "link")
            ?: return resultPage("التسجيل مش كامل",
                "<p>في بيانات ناقصة — ارجع وكمّلها وجرب تاني.</p>", false)

        /* التسجيل بيتحوّل تلقائياً لفريق + عضو */
        val applied = try { RegistrationStore.apply(ctx, r) } catch (_: Exception) { false }

        val teamLine = if (applied) "فريق <b>" + esc(r.teamName) + "</b> اتسجل ✅"
        else "فريق <b>" + esc(r.teamName) + "</b> اتسجل"
        return resultPage("تم التسجيل بنجاح",
            "<p>شكراً يا <b>" + esc(r.name) + "</b>!</p>" +
                "<p>" + teamLine + "</p>" +
                "<p class=\"muted\">لو حبيت تسجل حد تاني من نفس التليفون اضغط «تسجيل تاني».</p>", true)
    }

    private fun dec(s: String): String = try {
        URLDecoder.decode(s, "UTF-8")
    } catch (_: Exception) { s }

    private fun formPage(ctx: Context?): String {
        val comp = try { Store.settings.compName.trim() } catch (_: Exception) { "" }
        val title = if (comp.isBlank()) "تسجيل فرق المسابقة" else comp + " — تسجيل الفرق"
        val teamNames = try {
            TeamsStore.all(ctx!!).map { it.name }.distinct().take(60)
        } catch (_: Exception) { emptyList<String>() }
        val dl = StringBuilder()
        if (teamNames.isNotEmpty()) {
            dl.append("<datalist id=\"teams\">")
            teamNames.forEach { dl.append("<option value=\"").append(esc(it)).append("\"></option>") }
            dl.append("</datalist>")
        }
        val stageOpts = listOf("ابتدائي", "إعدادي", "ثانوي", "جامعة وخريجين")
            .joinToString("") { "<option value=\"" + esc(it) + "\">" + esc(it) + "</option>" }
        val relOpts = listOf("خاص بي", "الأب", "الأم", "أحد الأقارب")
            .joinToString("") { "<option value=\"" + esc(it) + "\">" + esc(it) + "</option>" }

        return page(title,
            "<div class=\"hero\">" +
                "<div class=\"badge\">✝</div>" +
                "<h1>" + esc(title) + "</h1>" +
                "<p class=\"muted\">سجّل بياناتك عشان فريقك يشارك في المسابقة</p>" +
                "</div>" +
                "<form method=\"POST\" action=\"/submit\" accept-charset=\"UTF-8\">" +
                "<label>الاسم الثلاثي *</label>" +
                "<input name=\"name\" required minlength=\"3\" maxlength=\"60\" placeholder=\"مثال: مينا سمير فايز\">" +

                "<label>رقم التليفون للتواصل *</label>" +
                "<input name=\"phone\" required type=\"tel\" inputmode=\"numeric\" maxlength=\"20\" placeholder=\"01xxxxxxxxx\">" +

                "<label>صلة رقم التليفون</label>" +
                "<select name=\"relation\">" + relOpts + "</select>" +

                "<label>المرحلة العمرية</label>" +
                "<select name=\"age\">" + stageOpts + "</select>" +

                "<label>اسم الفريق *</label>" +
                "<input name=\"team\" required maxlength=\"60\" list=\"teams\" autocomplete=\"off\" placeholder=\"اكتب اسم الفريق أو اختار من القائمة\">" +
                dl +

                "<label>ليدر الفريق (المسؤول)</label>" +
                "<input name=\"leader\" maxlength=\"60\" placeholder=\"اسم الليدر\">" +

                "<button type=\"submit\">✅ تسجيل</button>" +
                "<p class=\"muted small\">البيانات بتوصل للأدمن على طول — متقلقش، مفيش حاجة بتتنشر على الإنترنت.</p>" +
                "</form>")
    }

    private fun resultPage(title: String, body: String, ok: Boolean): String {
        val color = if (ok) "#2E8B57" else "#B03A2E"
        val icon = if (ok) "✅" else "⚠️"
        return page(title,
            "<div class=\"hero\">" +
                "<div class=\"badge\" style=\"border-color:" + color + "\">" + icon + "</div>" +
                "<h1>" + esc(title) + "</h1>" +
                "<div class=\"msg\">" + body + "</div>" +
                "<a class=\"btn\" href=\"/\">" + (if (ok) "تسجيل تاني" else "رجوع للفورم") + "</a>" +
                "</div>")
    }

    private fun page(title: String, body: String) = """<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1">
<meta name="theme-color" content="#0F2040">
<title>""" + esc(title) + """</title>
<style>
*{box-sizing:border-box}
body{margin:0;padding:22px 14px 40px;background:linear-gradient(180deg,#0F2040,#1B3564 55%,#0F2040);min-height:100vh;font-family:"Segoe UI",Tahoma,Arial,sans-serif;color:#F7EFDC}
.wrap{max-width:520px;margin:0 auto}
.hero{text-align:center;margin:8px 0 20px}
.badge{width:64px;height:64px;line-height:60px;margin:0 auto 12px;border:2px solid #C9A227;border-radius:50%;font-size:30px;color:#E7C568;background:rgba(201,162,39,.12)}
h1{font-size:22px;margin:0 0 6px;color:#fff}
.muted{color:#C8D2E8;font-size:14px;line-height:1.6;margin:4px 0}
.small{font-size:12px;margin-top:14px}
form{background:rgba(255,255,255,.06);border:1px solid rgba(201,162,39,.45);border-radius:22px;padding:18px 16px;box-shadow:0 14px 40px rgba(0,0,0,.25)}
label{display:block;font-size:13px;font-weight:700;color:#E7C568;margin:14px 0 6px}
label:first-child{margin-top:0}
input,select{width:100%;padding:13px 14px;border-radius:13px;border:1px solid rgba(255,255,255,.25);background:rgba(255,255,255,.10);color:#fff;font-size:16px;font-family:inherit;outline:none}
input::placeholder{color:rgba(255,255,255,.45)}
input:focus,select:focus{border-color:#E7C568;background:rgba(255,255,255,.16)}
select option{color:#1D2536;background:#fff}
button,.btn{display:block;width:100%;margin-top:22px;padding:15px;border:0;border-radius:16px;background:linear-gradient(180deg,#F6DC8B,#D9B23A 55%,#BE971F);color:#0F2040;font-size:18px;font-weight:800;font-family:inherit;text-decoration:none;text-align:center;cursor:pointer;box-shadow:0 8px 22px rgba(201,162,39,.35)}
button:active,.btn:active{transform:scale(.98)}
.msg{background:rgba(255,255,255,.07);border:1px solid rgba(255,255,255,.18);border-radius:16px;padding:14px;font-size:15px;line-height:1.8}
.msg b{color:#E7C568}
</style>
</head>
<body><div class="wrap">""" + body + """</div></body></html>"""

    private fun esc(s: String): String = s
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&#39;")
}

/** 🖼️ مولّد QR أوفلاين (مكتبة Nayuki جوّه المشروع — بدون إنترنت) */
object QrUtils {
    fun bitmap(text: String, targetPx: Int = 720, dark: Int = Color.BLACK, light: Int = Color.WHITE): Bitmap? {
        return try {
            val qr = QrCode.encodeText(text, QrCode.Ecc.MEDIUM)
            val n = qr.size
            val quiet = 4
            val total = n + quiet * 2
            val scale = (targetPx / total).coerceAtLeast(1)
            val dim = total * scale
            val px = IntArray(dim * dim) { light }
            for (y in 0 until n) {
                for (x in 0 until n) {
                    if (!qr.getModule(x, y)) continue
                    val bx = (x + quiet) * scale
                    val by = (y + quiet) * scale
                    for (dy in 0 until scale) {
                        val row = (by + dy) * dim
                        for (dx in 0 until scale) px[row + bx + dx] = dark
                    }
                }
            }
            Bitmap.createBitmap(px, dim, dim, Bitmap.Config.ARGB_8888)
        } catch (_: Exception) { null }
    }
}
