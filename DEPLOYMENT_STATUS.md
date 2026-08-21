# حالة نشر LiveScope

## الخدمة المنشورة

تم نشر خدمة LiveScope الخلفية بنجاح على عنوان HTTPS التالي:

```text
https://livescope-mobile.onrender.com
```

| الفحص | الرابط | النتيجة |
|---|---|---|
| Health check | `https://livescope-mobile.onrender.com/api/health` | يعيد `status: ok` وموفر البيانات `mock`. |
| Live API | `https://livescope-mobile.onrender.com/api/live/playable_demo` | متاح ويعيد بيانات تجريبية قابلة للاستخدام في تطبيق LiveScope. |
| إعداد Android | `BuildConfig.API_BASE_URL` | مضمّن في APK النهائي كرابط HTTPS الدائم أعلاه. |

## إعدادات النشر الحالية

| الإعداد | القيمة |
|---|---|
| نوع الخدمة | خدمة Node.js ويب دائمة |
| فرع Git | `main` |
| مجلد الخدمة | `backend` |
| أمر البناء | `npm ci && npm run build` |
| أمر التشغيل | `npm start` |
| إصدار Node | `22.x` |
| مسار الصحة | `/api/health` |
| موفر البيانات | `mock` |

> يعمل التطبيق حاليًا بموفر بيانات تجريبي واضح التسمية؛ لا يصل إلى TikTok ولا يقدم تكامل LIVE غير مصرح به. قبل الإطلاق التجاري يجب ربط `AuthorizedLiveProvider` بمصدر لديه موافقة وتوثيق مناسبين.

## إعادة بناء APK بعنوان الخدمة الدائم

عنوان الخدمة لا يُحفظ في Git لأنه يوضع محليًا في `android/local.properties`. عند بناء APK جديد، أضف:

```properties
LIVESCOPE_API_BASE_URL=https\://livescope-mobile.onrender.com/
```

ثم نفّذ:

```bash
cd android
./gradlew testDebugUnitTest assembleDebug
```

## التشغيل والمراقبة

استخدم صفحة Logs في منصة الاستضافة لمراجعة بدء الخدمة والأخطاء. يمكن اختبار صحة الخدمة من أي جهاز بالشكل التالي:

```bash
curl https://livescope-mobile.onrender.com/api/health
```

## المراجع

[1]: https://render.com/docs/web-services "Render Web Services"
[2]: https://developer.android.com/build "Build your app — Android Developers"
