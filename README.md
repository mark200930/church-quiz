# عباقرة الكنيسة — الموسم الرابع

تطبيق أندرويد لمسابقات الكنيسة (كويز فرق)، مكتوب بالكامل بلغة Kotlin من غير أي ملفات XML للواجهات — كل الشاشات مبنية بالكود.

## البيانات الأساسية

| البند | القيمة |
|---|---|
| اسم المشروع | ChurchQuiz |
| معرّف التطبيق | com.church.quiz |
| الإصدار الحالي | 1.3 (versionCode 4) |
| أقل أندرويد مدعوم | 7.0 (minSdk 24) |
| أندرويد الهدف | targetSdk 36 |
| التقنيات | Kotlin 2.2 — AGP 8.13 — Gradle wrapper مرفق بالمشروع |

## شاشات التطبيق (زي ما هي في AndroidManifest.xml)

**شاشات الخادم (user):**
- `LoginActivity` — شاشة البداية (أول شاشة بتفتح)
- `StagesActivity` — المراحل
- `StageContentActivity` / `SectionEditActivity` — محتوى المرحلة وتحرير الأقسام
- `SubjectActivity` / `QuestionsActivity` / `QuestionEditorActivity` — المواد وبنك الأسئلة وتحرير السؤال
- `MatchesActivity` / `TeamActivity` — الماتشات والفرق
- `GuideActivity` — دليل الاستخدام جوه التطبيق
- `ImportActivity` — استيراد ملفات `.mqs` (بتفتح من واتساب مباشرة)

**شاشات الأدمن (admin):**
- `PinActivity` — كلمة سر الأدمن
- `AdminActivity` — لوحة الأدمن
- `MatchSetupActivity` / `MatchActivity` / `MatchPlayActivity` — تجهيز الماتش، إدارة الماتش، وشاشة العرض الأفقية قدام القاعة (سؤال السرعة الافتتاحي فيها من غير درجات — بيحدد مين يبدأ بس)
- `MatchInspectorActivity` / `MatchHistoryActivity` — مراجعة ماتش وسجل الماتشات
- `TeamsActivity` — إدارة الفرق
- `CompetitionDayActivity` — يوم المسابقة

**المشترك (common):** `Store.kt` و `TeamsStore.kt` (التخزين المحلي)، `SyncPackage.kt` و `Exporter.kt` (تصدير واستيراد `.mqs`)، `Sfx.kt` (المؤثرات الصوتية)، `Pptx.kt` (التعامل مع قالب PowerPoint المرفق `assets/template.pptx`)، و `Ui.kt` / `Icons.kt` / `Logo.kt` / `MatchLog.kt` / `Codecs.kt` / `App.kt`.

## طريقة التشغيل على أي جهاز

1. نزّل Android Studio من developer.android.com/studio
2. File → Open واختار فولدر المشروع (الفولدر اللي فيه `settings.gradle.kts`)
3. استنى Gradle Sync يخلص (أول مرة محتاجة إنترنت)
4. Run على تليفون أو محاكي — أو Build ← Build APK(s) لإخراج ملف APK

ملف `local.properties` مش موجود هنا عمداً — Android Studio بيعمله لوحده على كل جهاز.

## تنبيه مهم: ملف التوقيع

ملف التوقيع `app/quiz-release.keystore` مرفوع مع المشروع عشان أي جهاز يبني APK ينصب فوق النسخ القديمة على التليفونات (كلمة السر في `app/build.gradle.kts`).

- خلي المستودع ده **Private**.
- لو ناوي تخليه Public في يوم: شيل ملف `app/quiz-release.keystore` الأول وغيّر كلمة السر في `app/build.gradle.kts`.
- احتفظ بنسخة من الملف ده في مكان آمن بره جيت هاب — من غيره التحديثات مش هتنصب فوق النسخ القديمة.

## ملاحظة عن البيانات

التطبيق بيحفظ الأسئلة والفرق والنتائج على التليفون نفسه (من غير سيرفر). النقل بين تليفونين بيتم بملفات `.mqs` — التوزيع من شاشة التوزيع جوه التطبيق، والاستيراد بيفتح من واتساب مباشرة.

## تفاصيل أكتر

افتح ملف «اقرأني_ابدأ_من_هنا.txt» اللي في جذر المشروع.
