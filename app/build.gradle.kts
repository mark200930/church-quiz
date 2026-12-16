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
/* إعدادات FCM: قيم عامة (مش أسرار) بس بنخليها ملف محلي زي باقي الإعدادات.
   لو الملف فاضي أو مش موجود: التطبيق بيشتغل بالسحب العادي من غير إشعار فوري. */
val firebasePropsFile = rootProject.file("firebase.properties")
val firebaseProps = Properties().apply {
    if (firebasePropsFile.exists()) FileInputStream(firebasePropsFile).use { load(it) }
}
fun propEsc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.church.quiz"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.church.quiz"
        minSdk = 24
        targetSdk = 36
        versionCode = 14
        versionName = "2.3"

        buildConfigField("String", "REG_KEY",
            "\"" + propEsc(regKeyProps.getProperty("reg.key", "")) + "\"")
        buildConfigField("String", "FCM_APP_ID",
            "\"" + propEsc(firebaseProps.getProperty("fcm.appId", "")) + "\"")
        buildConfigField("String", "FCM_API_KEY",
            "\"" + propEsc(firebaseProps.getProperty("fcm.apiKey", "")) + "\"")
        buildConfigField("String", "FCM_SENDER_ID",
            "\"" + propEsc(firebaseProps.getProperty("fcm.senderId", "")) + "\"")
        buildConfigField("String", "FCM_PROJECT_ID",
            "\"" + propEsc(firebaseProps.getProperty("fcm.projectId", "")) + "\"")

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
    /* FCM — إشعار فوري للأدمن حتى والتطبيق مقفول. بيتفعّل لما firebase.properties يتعبّا */
    implementation(platform("com.google.firebase:firebase-bom:" + libs.versions.firebaseBom.get()))
    implementation("com.google.firebase:firebase-messaging")
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
