package com.church.quiz.common

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 📜 سجل الماتشات — ذاكرة يوم المسابقة.
 *
 * بيسجل لكل ماتش: مين كسب كل سؤال وبكام نقطة (النقطة بتتسجل على الفريق
 * وعلى السؤال معاً) + النتيجة النهائية، عشان شاشة «سجل الماتشات» ترجّعلك
 * التفاصيل في أي وقت بعد ختام الماتش.
 *
 * بيتخزن في SharedPreferences «mqs_matchlog» — مفتاح واحد «all»
 * مصفوفة JSON الأحدث فوق، كل عنصر ماتش:
 *   {"id","n" (اسم الماتش),"r","l" (الفريقين),"sr","sl" (النتيجة),
 *    "t" (وقت),"done" (خلص؟),"qs":[{"q" (نص السؤال),"s" (الفقرة),
 *    "w" (0 محدش / 1 اليمين / 2 الشمال),"p" (نقاط),"t"}]}
 *
 * فتح الماتش من جديد («إعادة الماتش») بيمسح سجله القديم بعيد عن التكرار،
 * وتسجيل نفس السؤال تاني بيحدّث سطره مش بيبقّيه.
 */
object MatchLog {

    /** سطر سؤال واحد: النص + الفقرة + مين كسب + النقاط */
    class QLog(val q: String, val sec: String, val w: Int, val pts: Int, val t: Long)

    /** ماتش: بياناته + سطر أسئلته بالترتيب (الأحدث فوق) */
    class Meta(val id: String, var name: String, var r: String, var l: String,
               var sr: Int, var sl: Int, var t: Long, var done: Boolean,
               val qs: MutableList<QLog>)

    /** وضع التدريب: لما يبقى true أي تسجيل في السجل بيتجاهل (الماتش التدريبي مش بيتسجل رسمي) */
    @Volatile var paused = false

    private fun p(c: Context) =
        c.applicationContext.getSharedPreferences("mqs_matchlog", Context.MODE_PRIVATE)

    private fun read(c: Context): MutableList<Meta> {
        val out = mutableListOf<Meta>()
        try {
            val arr = JSONArray(p(c).getString("all", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val qs = mutableListOf<QLog>()
                val qa = o.optJSONArray("qs")
                if (qa != null) for (j in 0 until qa.length()) {
                    val e = qa.optJSONObject(j) ?: continue
                    qs.add(QLog(e.optString("q"), e.optString("s"), e.optInt("w"),
                        e.optInt("p"), e.optLong("t")))
                }
                out.add(Meta(o.optString("id"), o.optString("n"), o.optString("r"), o.optString("l"),
                    o.optInt("sr"), o.optInt("sl"), o.optLong("t"), o.optBoolean("done"), qs))
            }
        } catch (_: Exception) { }
        return out
    }

    private fun write(c: Context, list: List<Meta>) {
        try {
            val arr = JSONArray()
            list.take(40).forEach { m ->   /* حد أقصى 40 ماتش — الأقدم يتحذف لوحده */
                val o = JSONObject().put("id", m.id).put("n", m.name)
                    .put("r", m.r).put("l", m.l)
                    .put("sr", m.sr).put("sl", m.sl).put("t", m.t).put("done", m.done)
                val qa = JSONArray()
                m.qs.take(200).forEach { q ->
                    qa.put(JSONObject().put("q", q.q).put("s", q.sec)
                        .put("w", q.w).put("p", q.pts).put("t", q.t)) }
                o.put("qs", qa)
                arr.put(o)
            }
            p(c).edit().putString("all", arr.toString()).apply()
        } catch (_: Exception) { }
    }

    /** بداية ماتش — بيمسح أي سجل قديم لنفس الماتش ويفتح صفحة نظيفة باسم الفريقين */
    fun reset(c: Context, matchId: String, name: String, rTeam: String, lTeam: String) {
        if (paused) return
        val list = read(c).filter { it.id != matchId }.toMutableList()
        list.add(0, Meta(matchId, name, rTeam, lTeam, 0, 0,
            System.currentTimeMillis(), false, mutableListOf()))
        write(c, list)
    }

    /**
     * تسجيل سؤال: مين كسبه وبكام — النقطة بتتسجل على الفريق وعلى السؤال معاً.
     * لو نفس السؤال اتسجل قبل كده (زلة إيد في «تحت الضغط» مثلاً) بيتحدث مكانه.
     */
    fun logQ(c: Context, matchId: String, q: String, sec: String, w: Int, pts: Int) {
        if (paused) return
        val list = read(c)
        val m = list.find { it.id == matchId } ?: return
        val old = m.qs.find { it.q == q }
        if (old != null) m.qs.remove(old)
        m.qs.add(0, QLog(q, sec, w, pts, System.currentTimeMillis()))
        write(c, list)
    }

    /** تراجع عن آخر تسجيل لسؤال — بيمسح سطره من السجل (للتصحيح وقت العرض) */
    fun undoQ(c: Context, matchId: String, q: String) {
        if (paused) return
        val list = read(c)
        val m = list.find { it.id == matchId } ?: return
        val old = m.qs.find { it.q == q } ?: return
        m.qs.remove(old)
        write(c, list)
    }

    /** النتيجة النهائية — بتنادى من شاشة العرض أول ما الماتش يخلص */
    fun finalScore(c: Context, matchId: String, rTeam: String, lTeam: String, sr: Int, sl: Int) {
        if (paused) return
        val list = read(c)
        val m = list.find { it.id == matchId } ?: return
        m.r = rTeam; m.l = lTeam; m.sr = sr; m.sl = sl
        m.t = System.currentTimeMillis(); m.done = true
        write(c, list)
    }

    fun all(c: Context): List<Meta> = read(c)

    fun remove(c: Context, matchId: String) {
        write(c, read(c).filter { it.id != matchId })
    }
}
