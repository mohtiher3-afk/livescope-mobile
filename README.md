# LiveScope

**LiveScope** مشروع كامل يتكون من تطبيق Android حديث وخدمة خلفية TypeScript. وظيفته هي عرض حالة البث المباشر العامة فقط عبر **مزود بيانات مصرح به**، مع واجهة غنية للمفضلة والسجل وحالات الخطأ. لا يتطلب التطبيق تسجيل الدخول إلى TikTok، ولا يجمع كلمات مرور أو ملفات تعريف الارتباط أو رموز جلسات أو بيانات حسابات خاصة.

> الوضع الافتراضي هو `mock`: إنه آمن وقابل للتشغيل فورًا، ولا يتصل بـTikTok. لا توجد نقطة نهاية TikTok مخترعة أو آلية تجاوز أو استخراج بيانات جلسة في هذا المشروع.

## المحتويات

| المسار | المحتوى |
|---|---|
| [`android/`](android/) | تطبيق Kotlin / Jetpack Compose / Material 3 / Hilt / Room / Media3. |
| [`backend/`](backend/) | واجهة Express مكتوبة بـTypeScript مع مزود تجريبي وطبقة مزود معتمد قابلة للوصل. |
| [`ARCHITECTURE.md`](ARCHITECTURE.md) | مخطط الطبقات وعقد API والحدود الأمنية. |

## القدرات المنفذة

يحتوي التطبيق على البحث والتحقق من صيغة اسم المستخدم وتطبيع `@username`، وحالة التحميل، ورسائل أخطاء صديقة، وواجهة نتيجة LIVE أو Offline، والمفضلة المحلية عبر Room، وسجل بحث محلي، وتفضيلات المظهر واللغة ووضع توفير البيانات، ودعم اتجاه RTL عند اختيار العربية، وطبقة Media3 لا تُنشئ مشغلًا إلا إذا أعادت الخدمة رابط HTTPS مصرحًا به. كما يتضمن التصميم قناة تنبيهات Firebase ومهمة صيانة محلية، دون إجراء استقصاء مباشر أو متكرر من APK.

| اسم مستخدم تجريبي | السلوك المتوقع |
|---|---|
| `@sample_live` | LIVE مكتشف، لكن لا يوجد مصدر تشغيل مصرح. |
| `@offline_creator` | الحساب غير مباشر. |
| `@playable_demo` | تشغيل HLS تجريبي عام لاختبار واجهة المشغل فقط؛ ليس بث TikTok. |
| `@missing_user` | حساب غير موجود. |
| `@network_error` | يحاكي فشل مزود مؤقت. |

## البنية

```text
Compose UI → ViewModel / StateFlow → Repository → Retrofit → Backend API
       └──────────────────────────→ Room / DataStore

Backend → validation + headers + rate limiting + cache → LiveProvider
                                                        ├─ MockLiveProvider
                                                        └─ AuthorizedLiveProvider (stub آمن)
```

تم تصميم `AuthorizedLiveProvider` عمدًا كـstub يفشل بوضوح حتى يُربط بعقد أو API معتمد. توثق واجهة TikTok Display API الرسمية الحاجة إلى تفويض المستخدم للوصول إلى الملف والفيديوهات الحديثة، ولا توثق واجهة عامة لفحص LIVE لأي حساب عشوائي أو لتسليم رابط تشغيل مباشر؛ لذلك لا يجوز استبدال الـstub بنداءات غير موثقة أو بآليات جمع جلسات.[1]

## تشغيل الواجهة الخلفية

يتطلب Node.js 20 أو أحدث.

```bash
cd backend
cp .env.example .env
npm install
npm run dev
```

تستمع الخدمة افتراضيًا على `http://localhost:8080`. للتأكد من أنها تعمل:

```bash
curl http://localhost:8080/api/health
curl http://localhost:8080/api/live/sample_live
```

| المتغير | الافتراضي | الغرض |
|---|---|---|
| `PORT` | `8080` | منفذ الخدمة. |
| `LIVE_PROVIDER` | `mock` | `mock` للتطوير؛ `authorized` يفشل حتى يُنفذ مزود معتمد. |
| `CACHE_TTL_SECONDS` | `45` | مدة حفظ حالة قصيرة لتقليل الطلبات. |
| `AUTH_MODE` | `development` | لا يستخدم أسرارًا داخل APK. في الإنتاج اجعله `attestation` بعد تنفيذ تحقق خادمي حقيقي. |
| `CORS_ORIGINS` | فارغ | أصول الويب المسموح بها إن وُجدت. لا تحتاج التطبيقات الأصلية CORS. |
| `MONITORING_ENABLED` | `false` | محجوز للتشغيل بعد إعداد المزود والتنبيهات والتخزين الدائم. |

## فتح وبناء تطبيق Android

يتطلب Android Studio حديثًا مع Android SDK 35 وJDK 17.

1. افتح مجلد `android/` في Android Studio.
2. إذا كانت الخدمة تعمل على جهازك وكنت تستخدم Android Emulator، اترك القيمة في `local.properties` كما هي: `http://10.0.2.2:8080/`.
3. على هاتف فعلي، استبدلها بعنوان HTTPS عام للخدمة؛ لا تستخدم اتصال HTTP صريح في نسخة الإصدار.
4. شغّل تطبيق `app` على محاكي Android 10 (API 29) أو أحدث.

للبناء من الطرفية:

```bash
cd android
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

ستظهر الحزمة التجريبية في:

```text
android/app/build/outputs/apk/debug/app-debug.apk
```

## Firebase Cloud Messaging والتنبيهات

توجد خدمة `LiveScopeMessagingService` وقناة تنبيه `LIVE alerts`. لا تُفعّل التنبيهات الإنتاجية إلا بعد الخطوات التالية:

1. أنشئ مشروع Firebase وأضف تطبيق Android بالمعرّف `com.livescope.app`.
2. ضع ملف `google-services.json` داخل `android/app/`، ولا ترفعه للمستودع.
3. أضف Google Services Gradle plugin كما في وثائق Firebase، ثم اختبر تسلم token وتسجيله في API محمي.
4. نفّذ API خادميًا لتسجيل رموز FCM بعد التحقق من جهاز التطبيق، واحفظها في قاعدة بيانات خادم آمنة.
5. شغّل العامل الخلفي فقط عند وجود مزود معتمد، قائمة اشتراكات مخزنة، وحدود طلبات متفق عليها، ومرسل FCM موثق.

لا يستخدم `WorkManager` للبحث عن حالات TikTok؛ دوره في التصميم المحلي فقط. أما الفحص الدوري المركزي، فيبقى على الخدمة الخلفية لأنه المكان الصحيح لتطبيق caching، حدود المعدل، exponential backoff، وسياسات المزود.

## ربط مزود بيانات معتمد لاحقًا

لا تعدل واجهة Android عند وصول تكامل شرعي. بدلاً من ذلك، أنشئ تنفيذًا جديدًا لـ`LiveProvider` داخل `backend/src/providers/`:

```ts
class ApprovedProvider implements LiveProvider {
  readonly name = "authorized" as const;
  async getAccount(username: string): Promise<Account> { /* documented provider call */ }
  async getLiveStatus(username: string): Promise<LiveStatus> { /* validate source */ }
}
```

قبل إرجاع التشغيل، تحقّق في الخادم من أن الرابط HTTPS، ومن أن اتفاقية المزود تخول التشغيل المضمن وإعادة توجيه الرابط، ومن أن الرابط خاص بالمصدر المصرح له وليس مخمّنًا. إذا لم يكن التشغيل مسموحًا، أعد `playback.available: false` مع سبب واضح. يحافظ التطبيق حينها على بطاقة LIVE الصادقة وخيار فتح المصدر العام إن عاد من المزود.

## الأمن والخصوصية

| الحماية | التطبيق |
|---|---|
| أسرار API | لا يوجد مفتاح مزود داخل APK؛ متغيرات البيئة للخادم فقط. |
| فحص الإدخال | الأسماء تنظف وتتحقق في التطبيق والخادم. |
| الوصول | لا توجد كلمات مرور TikTok أو cookies أو session tokens أو بيانات خاصة. |
| نقل البيانات | استخدم HTTPS في الإصدار؛ يسمح debug فقط بعنوان المحاكي المحلي. |
| الطلبات | `helmet` وrate limiting وCORS مقيد وrequest IDs ومعالجة أخطاء لا تسرب إعدادات. |
| الجهاز | مسار `attestation` يفشل في الإنتاج حتى يتم التحقق الفعلي من Firebase App Check أو Play Integrity خادميًا. |
| الوسائط | لا يمرر API رابط تشغيل إلا من مزود معتمد؛ الخادم يرفض الروابط غير HTTPS. |

## الاختبارات والتحقق

تم تضمين اختبارات اسم المستخدم وViewModel في Android، بالإضافة إلى خمسة اختبارات API للـmock provider وحالات عدم التشغيل، والصيغة الخاطئة، وعدم وجود الحساب. تحقق هذا المشروع أثناء إنشائه من:

| الأمر | النتيجة |
|---|---|
| `cd backend && npm run build` | ناجح. |
| `cd backend && npm test` | ناجح: 5 اختبارات. |
| `cd android && ./gradlew testDebugUnitTest` | ناجح. |
| `cd android && ./gradlew assembleDebug` | ناجح؛ تم إنشاء APK تجريبي. |

## تحسينات مقترحة للنسخة التالية

أولوية المنتج التالية هي واجهة اشتراكات خادمية للمفضلة بدلاً من بقائها محلية فقط، مع accountless device identity محمي بتصديق الجهاز، ولوحة إعدادات توضح حد التأخير والوقت الأخير للتحقق. بعد ذلك يمكن إضافة رابط مصدر رسمي دائم، ومركز تنبيهات محلي، وصور مصغرة موثوقة من المزود، ومراقبة قابلة للتدقيق لحدود معدل الطلبات. لا تبدأ تشغيلًا آليًا على نطاق واسع قبل توثيق شروط المزود ومعدلاته وسياسة الاحتفاظ بالبيانات.

## المراجع

[1]: https://developers.tiktok.com/doc/display-api-get-started/ "TikTok Display API — Get Started"
[2]: https://developers.tiktok.com/ "TikTok for Developers"
