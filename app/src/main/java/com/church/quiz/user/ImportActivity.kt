package com.church.quiz.user

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import com.church.quiz.common.*

/** 📥 استيراد ملفات .mqs — من واتساب (فتح الملف) أو من زر «استيراد» داخل التطبيق */
class ImportActivity : FxActivity() {
    private val REQ_PICK = 4417
    private var pickMode = false
    private var authorized = false
    private val log = StringBuilder()
    private val configs = ArrayList<String>()
    private val questions = ArrayList<String>()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        setContentView(FrameLayout(this).apply { setBackgroundColor(C.NAVYD) })
        pickMode = intent.getBooleanExtra("pick", false)
        if (pickMode) {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
            try { startActivityForResult(i, REQ_PICK) } catch (_: Exception) { toast("لا يوجد مدير ملفات"); finish() }
        } else handle(incoming(intent))
    }

    @Suppress("DEPRECATION")
    private fun incoming(i: Intent): List<Uri> {
        val out = ArrayList<Uri>()
        i.data?.let { out.add(it) }
        if (i.action == Intent.ACTION_SEND) (i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))?.let { out.add(it) }
        return out
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_PICK) return
        if (resultCode != RESULT_OK || data == null) { finish(); return }
        val uris = ArrayList<Uri>()
        val clip = data.clipData
        if (clip != null) for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
        else data.data?.let { uris.add(it) }
        handle(uris)
    }

    private fun handle(uris: List<Uri>) {
        for (u in uris) {
            val txt = SyncPackage.read(this, u) ?: continue
            when (SyncPackage.kindOf(txt)) {
                "config" -> configs.add(txt)
                "questions" -> questions.add(txt)
            }
        }
        if (configs.isEmpty() && questions.isEmpty()) { report("الملف غير صالح أو ليس من تطبيق المسابقة"); return }
        if (configs.isNotEmpty()) confirmConfig() else runQuestions()
    }

    private fun confirmConfig() {
        AlertDialog.Builder(this).setTitle("تحديث ملف المسابقة")
            .setMessage(
                (if (Store.entries.any { e -> e.questions.any { it.status == "approved" } })
                    "تحذير: يوجد على هذا الجهاز أسئلة معتمدة. الاستيراد سيستبدل هيكل المسابقة (المراحل والماتشات والفقرات).\n\n"
                else "") +
                "سيتم تحديث المراحل والماتشات والفقرات والمواد وقائمة الخدام على هذا الجهاز، وتبقى أسئلتك المكتوبة كما هي.")
            .setPositiveButton("تحديث") { _, _ ->
                configs.forEach { log.append(SyncPackage.applyConfig(this, it).message).append("\n") }
                if (questions.isNotEmpty()) runQuestions() else report(null)
            }
            .setNegativeButton("إلغاء") { _, _ -> if (questions.isNotEmpty()) runQuestions() else finishDone() }
            .setCancelable(false).show()
    }

    private fun runQuestions() {
        if (!authorized && !(Session.adminRole.isNotBlank() && (Store.isRoot() || Store.can("import")))) { askPin(); return }
        questions.forEach { log.append(SyncPackage.applyQuestions(this, it).message).append("\n") }
        report(null)
    }

    private fun askPin() {
        val et = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            hint = "رمز الأدمن"; gravity = Gravity.CENTER; setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        AlertDialog.Builder(this).setTitle("تأكيد الهوية")
            .setMessage("استيراد أسئلة الخدام متاح للأدمن فقط. أدخل رمز الأدمن للمتابعة.")
            .setView(et)
            .setPositiveButton("تأكيد") { _, _ ->
                val left = Store.pinLockLeftMs()
                if (left > 0) {
                    toast("الدخول موقوف مؤقتاً — حاول بعد " + (left / 1000 + 1) + " ثانية"); finishDone()
                    return@setPositiveButton
                }
                val p = et.text.toString().trim()
                if (p.isNotEmpty() && (p == Store.settings.pin ||
                            Store.admins.any { it.pin.isNotEmpty() && it.pin == p && it.canImport })) {
                    Store.pinSucceeded()
                    authorized = true; runQuestions()
                } else { Store.pinFailed(); toast("الرمز غير صحيح"); finishDone() }
            }
            .setNegativeButton("إلغاء") { _, _ -> finishDone() }
            .setCancelable(false).show()
    }

    private fun report(msg: String?) {
        val text = (msg ?: log.toString()).trim()
        AlertDialog.Builder(this).setTitle("نتيجة الاستيراد").setMessage(text)
            .setPositiveButton("حسناً") { _, _ -> finishDone() }
            .setCancelable(false).show()
    }

    private fun finishDone() {
        if (!pickMode && Session.name.isBlank() && Session.adminRole.isBlank())
            startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}
