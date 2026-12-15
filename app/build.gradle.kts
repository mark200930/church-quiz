import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

/* 🔐 التوقيع الاختياري: لو keystore.properties موجود هيتبني release موقّع.
   الملف نفسه مش بيتحفظ في Git — شوف keystore.properties.example */
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) FileInputStream(keystorePropsFile).use { load(it) }
}
/* مفتاح استلام التسجيلات: ملف محلي مشمت في Git، عشان المستخدم ما يكتبهوش في التطبيق */
val regKeyFile = rootProject.file("reg_key.properties")
val regKeyProps = Properties().apply {
    if (regKeyFile.exists()) FileInputStream(regKeyFile).use { load(it) }
}
fun propEsc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.church.quiz"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.church.quiz"
        minSdk = 24
        targetSdk = 36
        versionCode = 12
        versionName = "2.1"

        buildConfigField("String", "REG_KEY",
            "\"" + propEsc(regKeyProps.getProperty("reg.key", "")) + "\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        buildConfig = true
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile", "app/quiz-release.keystore"))
                storePassword = keystoreProps.getProperty("storePassword", "")
                keyAlias = keystoreProps.getProperty("keyAlias", "quiz")
                keyPassword = keystoreProps.getProperty("keyPassword", "")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (keystorePropsFile.exists()) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
