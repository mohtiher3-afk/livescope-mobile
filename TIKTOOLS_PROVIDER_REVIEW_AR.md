# مراجعة TikTools كمزود لحالة TikTok LIVE

**تاريخ المراجعة:** 22 أغسطس 2026

## ما توضحه الوثائق

تقدم TikTools API مستقلة من طرف ثالث ولا تدعي الانتماء أو الاعتماد من TikTok أو ByteDance.[1] توضح الوثائق أن الحصول على مفتاح API يبدأ من طبقة Sandbox المجانية، وأن API تدعم اتصال WebSocket بمتغير `uniqueId` ومفتاح API، إضافة إلى JWT قصير المدة.[2]

تظهر صفحة الأسعار أن طبقة Sandbox تتضمن 5,000 طلب يوميًا و3 اتصالات WebSocket متزامنة و50 جلسة يوميًا، بينما طبقة Pro المعلنة للاستخدامات الإنتاجية تبدأ من 15 دولارًا أسبوعيًا وتضم 75,000 طلب يوميًا و50 اتصالًا متزامنًا وwebhooks تصل إلى 5,000 تسليم يوميًا.[3]

## ملاءمة LiveScope

| البند | النتيجة |
|---|---|
| اسم الحساب العام | الأمثلة تستخدم `uniqueId`، وهو اسم الحساب العام، بلا OAuth أو cookies ظاهرة في مسار WebSocket. |
| اكتشاف البث | فتح WebSocket لحساب محدد يعطي حالة اتصال أو أحداث غرفة LIVE؛ يمكن تحويل نجاح الاتصال/حدث `roomInfo` إلى حالة LIVE، وفشل الاتصال إلى حالة غير متاحة وليس `offline` تلقائيًا. |
| تنبيهات البدء | صفحة الأسعار تذكر أحداث webhook مثل `live.start` و`live.end` ضمن الطبقات المدفوعة؛ يلزم تأكيد توفرها في حساب العميل قبل الاعتماد عليها. |
| الهوية والامتثال | TikTools طرف ثالث مستقل، لذلك يجب وسم المصدر بوضوح ولا يوصف بأنه تكامل TikTok رسمي. |
| المفتاح | يجب أن يبقى في Render فقط ضمن `TIKTOOLS_API_KEY`، ولا يدخل APK أو مستودع المصدر. |
| تجربة المستخدم | يظل WebView هو مشغل صفحة TikTok العامة؛ لا يقبل LiveScope رابط تشغيل مباشر من المزود. |

## المسار المقترح للتنفيذ

1. ينشئ مالك LiveScope مفتاح Sandbox في TikTools ويجرب 1–3 حسابات فقط.
2. يضاف موصل خادم يتحقق من دخول WebSocket أو `roomInfo` خلال مهلة محدودة لكل اسم حساب، ويعيد `UNAVAILABLE` عند خطأ API أو انتهاء الحصة، بدلاً من نتيجة LIVE خاطئة.
3. في مستوى يدعم webhooks، يربط `live.start` و`live.end` بمسار LiveScope الموقع الموجود مسبقًا لتسليم FCM وتيليجرام.
4. يظل وضع `mock` الافتراضي حتى يتم إدخال المفتاح في Render وإجراء اختبار ناجح على حساب في بث فعلي.

## المراجع

[1] [TikTools Getting Started](https://tik.tools/guides/getting-started)

[2] [TikTools Documentation](https://tik.tools/docs)

[3] [TikTools Pricing](https://tik.tools/pricing)

## endpoint الحالة المستخدم في LiveScope

تستخدم النسخة المحدثة endpoint الموثق التالي بدلاً من استنتاج الحالة من WebSocket:

```text
POST https://api.tik.tools/webcast/room_id?apiKey=<TIKTOOLS_API_KEY>
{"unique_id":"username"}
```

يعيد المورد `alive` و`alive_status`. تقبل LiveScope فقط التطابقات المتسقة: `true/live` أو `false/offline`. إذا أعاد المصدر `null/unknown` أو رفض الطلب أو تجاوزت الحصة، يعيد الخادم `503` ولا يغيّر الحساب إلى Offline. تذكر وثائق TikTools أن الفحص آمن دوريًا كل 5–10 دقائق وأن نتيجة `unknown` لا ينبغي معاملتها كـ offline.[4]

[4] [TikTools API Reference — `/webcast/room_id`](https://tik.tools/docs)
