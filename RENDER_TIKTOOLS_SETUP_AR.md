# تفعيل TikTools في Render لـ LiveScope

## قبل البدء

TikTools مزود بيانات LIVE مستقل من طرف ثالث، وليس تكامل TikTok رسميًا. استخدمه لاختبار الحالة في LiveScope مع إبقاء مصدر النتيجة واضحًا للمستخدم. لا تضع مفتاح API في APK أو GitHub أو ملف `.env` المرفوع.

## 1. الحصول على المفتاح

1. افتح لوحة TikTools: <https://tik.tools/dashboard>.
2. أنشئ API key لخدمة LiveScope.
3. ابدأ بطبقة Sandbox للاختبار المحدود فقط. راجع حد الطلبات والجلسات في باقتك قبل تفعيل الفحص واسع النطاق.
4. انسخ المفتاح إلى مدير أسرار مؤقتًا. لا ترسله في المحادثة.

## 2. إضافة متغيرات Render

في Render، افتح خدمة `livescope-mobile` ثم **Environment**، وأضف القيم التالية:

| المتغير | القيمة |
|---|---|
| `TIKTOOLS_API_KEY` | مفتاح TikTools الذي أنشأته. |
| `TIKTOOLS_API_BASE_URL` | `https://api.tik.tools` |
| `TIKTOOLS_STATUS_TIMEOUT_MS` | `12000` |
| `LIVE_PROVIDER` | `tiktools` |
| `CACHE_TTL_SECONDS` | ابدأ بـ `300` للفحص اليدوي أو الدوري المحافظ. |

لا تغيّر إعدادات Telegram أو FCM في هذه الخطوة. التنبيهات لا تصبح حية إلا بعد اجتياز اختبار حالة LIVE من المصدر.

## 3. النشر والتحقق

بعد حفظ المتغيرات، انشر أحدث نسخة من الخدمة. تحقق من:

```text
GET https://livescope-mobile.onrender.com/api/health
```

يجب أن تعرض الاستجابة `provider: "tiktools"`.

ثم اختر حسابًا تعرف أنه في بث مباشر واختبر:

```text
GET https://livescope-mobile.onrender.com/api/live/<username>
```

النتائج المتوقعة:

| النتيجة | التصرف |
|---|---|
| `isLive: true` | يعتبر التطبيق الحساب مباشرًا ويعرض مصدر TikTools المستقل. |
| `isLive: false` | يعتبر التطبيق الحساب غير مباشر فقط عندما يعيد TikTools `offline` صراحةً. |
| HTTP `503` | الحالة غير مؤكدة، أو انتهت الحصة، أو تعطل المورد. لا تعاملها كـ Offline. |
| HTTP `429` من TikTools في السجلات | خفف الفحص أو ارفع الباقة؛ لا تعد المحاولة بسرعة. |

## 4. الفحص الدوري والتنبيهات

بعد نجاح ثلاث حالات اختبار على الأقل — حساب مباشر، حساب غير مباشر، وحالة فشل/حصة — فعّل الفحص الدوري بشكل محافظ. استخدم حالة انتقالية فقط:

```text
offline -> live = إرسال FCM وتيليجرام مرة واحدة
live -> offline = تحديث الحالة من دون تنبيه بدء
unknown/error = لا تغيّر آخر حالة موثقة ولا ترسل تنبيهًا
```

إذا كانت باقتك في TikTools تدعم Webhooks من نوع `live.start` و`live.end`، اربطها بمسار LiveScope الموقع الموجود مسبقًا. لا تفعّل webhook إلا بعد تأكيد نوع الحدث وتوقيع HMAC في وثائق الباقة الفعلية.

## 5. عناصر الأمان

- المفتاح في Render فقط؛ لا تمرره إلى Android أو WebView.
- لا تستقبل أو تخزن cookies أو OAuth tokens الخاصة بـ TikTok.
- لا تصف الميزة بأنها مصدر رسمي من TikTok؛ التطبيق يعرض إفصاح مصدر طرف ثالث.
- راقب الاستهلاك والحدود، وأبقِ قائمة المراقبة قصيرة أثناء مرحلة Sandbox.

## المراجع

[1] [TikTools Documentation](https://tik.tools/docs)

[2] [TikTools Pricing](https://tik.tools/pricing)

[3] [TikTools Getting Started](https://tik.tools/guides/getting-started)
