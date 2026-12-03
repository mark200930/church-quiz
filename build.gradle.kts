// ملف المشروع الرئيسي — بيحمل إضافات البناء المعرّفة في gradle/libs.versions.toml
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
}
