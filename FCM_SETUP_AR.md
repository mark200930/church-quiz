# تفعيل الإشعار الفوري (FCM) — خطوة بخطوة

الهدف: لما أي شخص يسجّل من لينك الفورم، يوصلك إشعار فوراً على الموبايل (حتى والتطبيق مقفول) — ليك كأدمن رئيسي ولأي أدمن فرعي مديه صلاحية **التسجيلات**.

> ملاحظة مهمة: أنا ما أقدرش أدخل حساب Firebase/Supabase بتاعك. اللي تحت ده كل الملفات/الأسماء الجاهزة. إنت تعمل الخطوات مرة واحدة بس.

## 1) ملفات الكود الجاهزة في المشروع
- `app/src/main/java/com/church/quiz/common/FcmToken.kt` — تهيئة Firebase وتسجيل توكن الجهاز.
- `app/src/main/java/com/church/quiz/common/FcmService.kt` — استقبال الإشعار وعرضه وفتح تبويب الفرق.
- `app/src/main/java/com/church/quiz/common/Cloud.kt` — فيه `registerFcm()` بيرفع التوكن لـ Supabase.
- `app/src/main/java/com/church/quiz/common/App.kt` — بيشغّل `FcmToken.init()`.
- `app/src/main/java/com/church/quiz/admin/AdminActivity.kt` — بيسجّل التوكن عند فتح لوحة الأدمن.
- `app/src/main/AndroidManifest.xml` — فيه خدمة FCM.
- `app/build.gradle.kts` + `gradle/libs.versions.toml` — dependency Firebase Messaging.
- `firebase.properties.example` — مثال الإعدادات.
- `firebase.properties` — **الملف اللي إنت تملاه محلياً (موجود ومُستبعد من Git)**.
- `supabase_registration.sql` — فيه SQL جاهز لجدول/دالة توكنات FCM (آخر الملف).
- `supabase_push_fcm_edge_function.ts` — كود Edge Function جاهز للنسخ.

## 2) Firebase Console (مرة واحدة)
1. ادخل https://console.firebase.google.com
2. اضغط **Add project / إنشاء مشروع** (أي اسم، مثلاً `church-quiz`).
3. جوه المشروع: **Project settings (⚙️) > General**.
4. تحت **Your apps** اضغط أيقونة Android **Add app**.
5. اكتب البيانات دي بالظبط:
   - **Android package name:** `com.church.quiz`
   - App nickname: `ChurchQuiz` (اختياري)
   - SHA-1: سيبه فاضي (مش مطلوب لـ FCM هنا)
6. اضغط Register app.
7. مش محتاج تنزّل `google-services.json` (الكود بيستخدم `firebase.properties` محلياً).
8. من نفس الصفحة (Project settings > General > Your apps > تطبيق Android) هتلاقي قيم. املاها في الملف المحلي:

ملف: `C:\Users\HP\Documents\Default Project\ChurchQuiz\firebase.properties`

```properties
fcm.appId=1:XXXXXXXXXXXX:android:XXXXXXXXXXXX
fcm.apiKey=AIza...
fcm.senderId=XXXXXXXXXXXX
fcm.projectId=your-project-id
```

**مطابقة الأسماء:**
- `fcm.appId` = App ID / `mobilesdk_app_id`
- `fcm.apiKey` = Web API Key / `current_key`
- `fcm.senderId` = Sender ID / Project number
- `fcm.projectId` = Project ID

> الملف ده مستبعد من Git (موجود في `.gitignore`) — ما ترفعوش.

## 3) Supabase (عشان الأجهزة تسجّل توكنها)
شغّل SQL ده في Supabase SQL Editor (هو موجود كمان آخر `supabase_registration.sql`):

```sql
create table if not exists mqs_fcm_tokens (
  token text primary key,
  name text not null default '',
  role text not null default '',
  updated_at bigint not null default 0
);
alter table mqs_fcm_tokens enable row level security;
drop policy if exists "mqs_fcm_read" on mqs_fcm_tokens;
create policy "mqs_fcm_read" on mqs_fcm_tokens for select to anon using (true);

create or replace function mqs_fcm_token(p_key text, p_token text, p_name text default '', p_role text default '', p_updated bigint default 0)
returns void language plpgsql security definer set search_path = public as $$
begin
  if p_key is distinct from (select v from mqs_secret where k = 'admin_key') then
    raise exception 'bad key' using errcode = '28000';
  end if;
  insert into mqs_fcm_tokens(token, name, role, updated_at)
  values (p_token, coalesce(p_name,''), coalesce(p_role,''), coalesce(p_updated,0))
  on conflict (token) do update set name=excluded.name, role=excluded.role, updated_at=excluded.updated_at;
end $$;
revoke all on function mqs_fcm_token(text, text, text, text, bigint) from public;
grant execute on function mqs_fcm_token(text, text, text, text, bigint) to anon;
```

## 4) إرسال الإشعار وقت التسجيل (الجزء اللي بيخلّيه فوري)
لازم لما صف جديد يدخل جدول `mqs_regs`، Supabase يبعت FCM لكل التوكنات.

الطريقة: **Supabase Edge Function + Database Webhook**.

### A) سر Firebase Service Account (مهم — سر)
1. Firebase Console > Project settings > **Service accounts**.
2. اضغط **Generate new private key** (ملف JSON). ده سر — ما ترفعوش على Git.
3. في Supabase Dashboard > Project Settings > Edge Functions > Secrets ضيف:
   - `FIREBASE_SERVICE_ACCOUNT` = محتوى ملف JSON كله (سطر واحد).
   - `FIREBASE_PROJECT_ID` = نفس project id.

### B) انشر Edge Function
- الكود الجاهز في: `supabase_push_fcm_edge_function.ts`
- انشره باسم `push-reg` (من Supabase CLI أو من Dashboard حسب طريقتك).
- لازم تضبط Verify JWT حسب إعداد مشروعك (عادة webhook داخلي بيبقى بدون JWT أو بسر). الأسهل: خليها تتطلب header secret.

### C) Database Webhook
Supabase Dashboard > Database > Webhooks:
- Table: `mqs_regs`
- Events: **Insert**
- Type: HTTP Request / Edge Function
- Function: `push-reg`

## 5) بعد التفعيل
1. ابنِ APK جديد بعد ما تملا `firebase.properties`.
2. ثبّت APK عندك وعند أي أدمن فرعي مديله صلاحية التسجيلات.
3. افتح لوحة الأدمن مرة واحدة (عشان الجهاز يسجّل التوكن).
4. اسمح بالإشعارات للتطبيق، واقفل Battery optimization للتطبيق.
5. جرّب: سجّل من اللينك — المفروض يوصلك إشعار فوراً.

## لو FCM مش متفعّل
التطبيق هيشتغل زي قبل: سحب كل 15 ثانية وهو مفتوح + فحص خلفي تقريبي. (مش فوري وهو مقفول.)
