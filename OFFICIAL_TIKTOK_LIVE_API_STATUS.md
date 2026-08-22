# حالة TikTok LIVE API الرسمية

**تم التحقق:** 22 أغسطس 2026

راجعت قائمة أحداث Webhooks في وثائق TikTok للمطورين، والمحدّثة في 4 أغسطس 2026. تحتوي القائمة على `authorization.removed` و`video.upload.failed` و`video.publish.completed` و`portability.download.ready`، ولا تذكر حدثًا لبدء TikTok LIVE أو واجهة عامة لحالة بث الحسابات.[1]

بالتالي لا يمكن تحويل LiveScope من `mock` إلى حالة TikTok LIVE حقيقية باستعمال TikTok Developer Platform وحدها. كما أن التكامل الموجود في الجلسة باسم TikTok for Business خاص بإدارة الإعلانات والتقارير، وليس مصدرًا لحالة البث.

## خيارات التفعيل المتوافقة

| الخيار | متى يصلح | ما يلزم |
|---|---|---|
| مزود بيانات LIVE موثق بعقد يدعم Webhook `live.started` | عندما تحتاج تنبيهًا قريبًا من الفوري | اسم المزود، رابط وثائقه، سر توقيع webhook، وتفويض استخدام الخدمة. |
| مزود يسمح باستعلام حالة LIVE دوريًا | عندما يقبل المنتج تأخيرًا محدودًا بدل تنبيه فوري | اسم المزود، وثائق API، مفتاح خادم، وحدود استخدام/ميزانية طلبات. |

لا ينبغي استخدام مكتبات أو واجهات غير موثقة للتحايل على قيود TikTok أو الادعاء بأن المصدر رسمي.

## المرجع

[1] [TikTok for Developers — Webhook Events](https://developers.tiktok.com/doc/webhooks-events?enter_method=left_navigation)
