# معمارية LiveScope

## الهدف والنطاق

**LiveScope** تطبيق أندرويد لمتابعة حالة البث المباشر العامة لحسابات TikTok فقط من خلال مزود بيانات رسمي أو مصرح به. لا يتضمن المشروع تسجيل دخول TikTok، أو تخزين كلمات مرور أو ملفات تعريف ارتباط أو رموز جلسات، أو التحايل على CAPTCHA أو DRM أو حدود الاستخدام. في وضع التطوير، يعمل النظام بالكامل عبر `MockLiveProvider` ولا يزعم الوصول إلى بيانات TikTok الحية.

> لا يفعّل التشغيل داخل التطبيق إلا عندما يعيد المزود المعتمد رابطًا قابلاً للتشغيل صراحةً. إذا كان الحساب في بث مباشر لكن لا يوجد مصدر تشغيل معتمد، تعرض الواجهة الحالة بوضوح مع رابط اختياري لفتح المصدر الرسمي.

## مخطط الطبقات

```text
Android / Jetpack Compose
  └── UI screens + Navigation + Material 3 + accessibility
       └── ViewModels (StateFlow, events, state reducers)
            └── Domain / Repository interfaces
                 ├── Retrofit API client → LiveScope Backend
                 └── Room DAOs → Favorites / History / Notification Preferences

Node.js / TypeScript Backend
  └── Express routes → controllers → LiveStatusService
       ├── validation + API-key authentication + rate limiting + headers
       ├── short-lived cache (in-memory in development; Redis adapter-ready)
       └── LiveProvider interface
            ├── MockLiveProvider (development)
            └── AuthorizedLiveProvider (intentional not-configured stub)
```

## قرارات التقنية

| المجال | الاختيار | السبب |
|---|---|---|
| تطبيق أندرويد | Kotlin، Jetpack Compose، Material 3 | واجهة حديثة قابلة للصيانة مع دعم موضوعات النظام وRTL. |
| إدارة الحالة | MVVM، Coroutines، StateFlow | تدفق بيانات أحادي الاتجاه وحالات شبكة واضحة وقابلة للاختبار. |
| البيانات المحلية | Room وDataStore | Room للسجل والمفضلة؛ DataStore للتفضيلات غير العلائقية مثل اللغة والمظهر. |
| الوسائط | Android Media3/ExoPlayer | تشغيل روابط الوسائط المعتمدة فقط مع تحكم صريح في الحالة والملء/الكتم. |
| الخدمة الخلفية | Node.js، TypeScript، Express | واجهة REST صغيرة، طبقات قابلة للاستبدال، والتحقق المركزي من الاستجابة. |
| الأمان | Helmet، CORS مقيد، Zod، rate limiting، متغيرات بيئة | تقليل السطح المكشوف وعدم إدراج أسرار داخل APK. |
| الاختبارات | JUnit/Compose tests وVitest/Supertest | تغطية منطق الواجهة، المستودع، والـAPI والمزود التجريبي. |

## عقد واجهة API (الإصدار الأول)

كل الردود بصيغة JSON وتضم `requestId` عند الإمكان. رمز الحساب ينظف في الخادم والعميل ويجب أن يطابق `^[A-Za-z0-9._]{1,24}$` بعد حذف `@`.

| المسار | النتيجة | ملاحظات |
|---|---|---|
| `GET /api/health` | حالة الخدمة والإصدار واسم نوع المزود | لا يكشف أسرارًا أو إعدادات حساسة. |
| `GET /api/account/:username` | بيانات عامة متاحة للحساب | يعيد `NOT_FOUND` أو `UNAVAILABLE` عند الحاجة. |
| `GET /api/live/:username` | حالة LIVE ومصدر التشغيل المتحقق منه فقط | يعيد `playback.available=false` عندما لا يوجد تشغيل مصرح. |

### نموذج `LiveStatusResponse`

```json
{
  "username": "@sample_live",
  "displayName": "Sample Live Creator",
  "profileImage": "https://example.invalid/profile.jpg",
  "isLive": true,
  "title": "Building in public",
  "viewerCount": 12458,
  "category": "Technology",
  "startedAt": "2026-08-21T10:00:00.000Z",
  "sourceUrl": "https://www.tiktok.com/@sample_live/live",
  "lastCheckedAt": "2026-08-21T10:05:00.000Z",
  "playback": {
    "available": false,
    "reason": "Authorized playback source unavailable"
  }
}
```

## حالات العميل

| الرمز | واجهة المستخدم | الإجراء المقترح |
|---|---|---|
| `LIVE_PLAYABLE` | بطاقة LIVE ومشغل Media3 | تشغيل الرابط المعتمد فقط. |
| `LIVE_NO_PLAYBACK` | LIVE مكتشف بدون مشغل | توضيح السبب وفتح المصدر العام اختياريًا. |
| `OFFLINE` | الحساب غير مباشر | حفظه كمفضلة أو تفعيل متابعة الإشعارات. |
| `NOT_FOUND` | الحساب غير موجود أو غير متاح | السماح بتصحيح اسم المستخدم. |
| `RATE_LIMITED` | تم تجاوز حد الطلبات | عرض وقت إعادة المحاولة إن كان متاحًا. |
| `NETWORK_ERROR` | فشل شبكة أو انتهاء مهلة | زر إعادة محاولة لا يكرر الطلبات تلقائيًا. |

## تحسينات مدرجة فوق المتطلبات الأساسية

التطبيق يعرض **مصدر الحالة** ووقت التحقق بدل إعطاء انطباع بأن البيانات لحظية دون دليل. يتضمن وضع توفير البيانات لتعطيل صور الملف وتشغيل الفيديو تلقائيًا، وشاشة خصوصية توضح أن التطبيق لا يطلب بيانات دخول TikTok، ودعمًا كاملاً لاتجاه RTL، وتسميات وصول للمشغّل والحالات، ونظامًا لمراقبة الأخطاء غير الحساسة. وعند غياب مزود معتمد، تظل المفضلة والسجل وواجهات الحالات والاختبارات قابلة للاستخدام بواسطة البيانات التجريبية.

## حدود تكامل TikTok

تتطلب واجهة Display API الرسمية تفويض المستخدم للوصول إلى بيانات الملف والفيديوهات الأخيرة، ولا توثق واجهة عامة لفحص LIVE لحساب تعسفي أو لتسليم رابط تشغيل مباشر له.[1] لذلك تبقى `AuthorizedLiveProvider` واجهة محجوزة للاتصال لاحقًا بمزود تم اعتماده تعاقديًا وقانونيًا، ويعطي الوضع الافتراضي بيانات وهمية معلنة.

## المراجع

[1]: https://developers.tiktok.com/doc/display-api-get-started/ "TikTok Display API — Get Started"
[2]: https://developers.tiktok.com/ "TikTok for Developers"

[2] تُستخدم كمرجع عام لمنتجات المطور المتاحة علنًا.
