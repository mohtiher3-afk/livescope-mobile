# متطلبات التسجيل المحلي والنسخ الاحتياطي إلى تيليجرام

## متطلبات Android الرسمية

| الموضوع | المتطلب الذي سيطبقه LiveScope |
|---|---|
| موافقة المستخدم | يستدعي التطبيق `createScreenCaptureIntent()` في كل جلسة جديدة؛ لا يعاد استخدام تصريح الجلسة أو رمز MediaProjection. |
| الخدمة الأمامية | يعرّف التطبيق خدمة `foregroundServiceType="mediaProjection"` مع `FOREGROUND_SERVICE` و`FOREGROUND_SERVICE_MEDIA_PROJECTION` في manifest. |
| الترتيب الصحيح | يحصل المستخدم على نافذة التفويض أولًا، ثم تبدأ الخدمة الأمامية المرئية، ثم يُنشأ `MediaProjection` و`VirtualDisplay`. |
| إنهاء الجلسة | يسجل التطبيق `MediaProjection.Callback.onStop()` لإيقاف MediaRecorder وVirtualDisplay والخدمة وإعادة الواجهة للحالة الصحيحة. |
| خصوصية أندرويد 14+ | يسمح `createScreenCaptureIntent()` للمستخدم باختيار نافذة تطبيق واحدة أو الشاشة كاملة. لا يتجاوز LiveScope هذا الاختيار. |
| حدود الاستخدام | لا يبدأ التسجيل من الخلفية أو بعد إعادة تشغيل الجهاز؛ لا بد من تفاعل المستخدم وموافقته الصريحة في كل تسجيل. |

## متطلبات Telegram Bot API الرسمية

| الموضوع | التنفيذ في LiveScope |
|---|---|
| المصادقة | يضع المستخدم Bot Token الخاص به محليًا. لا يمر الرمز بخادم LiveScope. |
| الوجهة | المستخدم يحدد `chat_id` لقناته أو محادثته الخاصة، ويجب إضافة البوت للقناة ومنحه صلاحية النشر عند استخدام قناة. |
| الرفع | يستخدم العميل طلب HTTPS إلى `https://api.telegram.org/bot<TOKEN>/sendDocument` مع `multipart/form-data` والحقول `chat_id` و`document`. |
| صحة الاستجابة | يستقبل العميل JSON يحتوي `ok`; تظهر الأخطاء للمستخدم ولا تُرسل الرموز إلى السجلات. |
| الأمان المحلي | يُحفظ Bot Token بتشفير AES/GCM مدعوم من Android Keystore، وليس في DataStore أو السجلات أو ملفات النسخ الاحتياطي. |
| حجم الملف | يوضح التطبيق حجم التسجيل قبل الرفع ولا يعد برفع غير محدود؛ قيود حجم الرفع تخضع لإعداد حساب Telegram وBot API الساري. |

## المراجع

[1]: https://developer.android.com/media/grow/media-projection "Media projection — Android Developers"
[2]: https://developer.android.com/develop/background-work/services/fgs/service-types "Foreground service types — Android Developers"
[3]: https://core.telegram.org/bots/api "Telegram Bot API"
