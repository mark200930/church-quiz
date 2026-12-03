package com.church.quiz.common

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

object Codecs {
    fun encode(e: Entry): String {
        val o = JSONObject().put("n", e.name).put("s", e.subject)
            .put("t", JSONArray(e.team)).put("qs", JSONArray(e.questions.map { it.toJson() }))
        return "MQS3|" + Base64.encodeToString(o.toString().toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    fun decode(raw: String): Entry? = try {
        val r = raw.trim()
        val o = when {
            r.startsWith("MQS3|") || r.startsWith("MQS2|") || r.startsWith("MQS1|") ->
                JSONObject(String(Base64.decode(r.substring(5), Base64.DEFAULT), Charsets.UTF_8))
            else -> JSONObject(r)
        }
        val n = o.optString("n").trim(); val s = o.optString("s")
        val qs = mutableListOf<Question>()
        val qa = o.optJSONArray("qs")
        if (qa != null) for (i in 0 until qa.length()) {
            val q = Question.fromJson(qa.getJSONObject(i))
            val ok = if (q.type == "fill") q.q.isNotBlank() && q.answer.isNotBlank()
            else q.q.isNotBlank() && q.opts.all { it.isNotBlank() } && q.c in 0..3
            if (ok) qs.add(q)
        }
        if (n.isEmpty() || s.isEmpty() || qs.isEmpty()) null
        else Entry(uid(), n, s, jarr(o.optJSONArray("t")), qs)
    } catch (ex: Exception) { null }
}