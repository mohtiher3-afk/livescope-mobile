# معمارية Local Screen Recorder & Telegram Backup في LiveScope

## النطاق وحدود الاستخدام

تسجل الميزة **ما يوافق المستخدم صراحة على مشاركته من شاشة جهازه** عبر نافذة موافقة نظام Android. لا يوجد كاشط لمنصات البث، ولا التقاط خفي، ولا بدء تلقائي بعد إعادة تشغيل الهاتف، ولا تشغيل تسجيل من الخلفية بلا تفاعل مباشر. يجب على المستخدم الالتزام بحقوق المحتوى وسياسات المنصة عند تسجيل أي محتوى أو مشاركته.

## تدفق التسجيل والنسخ الاحتياطي

```text
RecorderScreen
  └─ طلب RECORD_AUDIO عند اختيار الصوت من الميكروفون
  └─ طلب موافقة MediaProjection من نظام Android
      └─ ScreenRecordingService (Foreground + إشعار ظاهر)
          └─ MediaRecorder → ملف MP4 في MediaStore / Movies/LiveScope
          └─ عند الإيقاف: RecordingRepository يسجل الملف في Room
              └─ TelegramUploadWorker (WorkManager)
                  └─ يقرأ Bot Token من Android Keystore المشفر
                  └─ POST multipart/form-data إلى Telegram sendDocument
                  └─ يحدث حالة الرفع في Room → واجهة Compose
```

## قرارات الأمان

| الموضوع | القرار |
|---|---|
| تصريح الشاشة | موافقة جديدة لكل جلسة، ولا يعاد استخدام رمز MediaProjection. |
| مؤشر الخصوصية | خدمة أمامية مع إشعار مستمر وزر إيقاف ظاهر؛ نظام Android يعرض مؤشر تسجيل الشاشة. |
| الملفات | يحفظ التسجيل ضمن MediaStore في مجلد `Movies/LiveScope`، ولا يلزم تصريح مساحة تخزين شامل. |
| رمز البوت | تشفير AES/GCM بمفتاح Android Keystore؛ لا يحفظ في DataStore أو Room أو ملفات النسخ الاحتياطي. |
| التوكن في الشبكة | يستخدم فقط ضمن HTTPS إلى `api.telegram.org` ولا يكتب في Logcat أو الأخطاء التشخيصية. |
| الرفع | مهمة WorkManager مقيدة بالشبكة، تدعم إعادة المحاولة بتدرج backoff، ولا تحذف الملف المحلي عند الرفع الناجح. |
| الحجم | الواجهة تعرض حجم الملف وتحذر عند تجاوز حد رفع البوت الساري؛ لا تقطع الفيديو أو تعيد ترميزه خفية. |

## مكونات التطبيق الجديدة

| الطبقة | المكون | المسؤولية |
|---|---|---|
| `recorder` | `ScreenRecordingService` | إدارة MediaProjection وMediaRecorder والإشعار الأمامي وعمر جلسة التسجيل. |
| `recorder` | `RecordingRepository` | قراءة سجلات التسجيلات وتسجيلها وتحديث الحالة وجدولة الرفع. |
| `recorder` | `TelegramUploader` | طلب HTTP multipart آمن إلى Telegram Bot API وتفسير الاستجابة. |
| `recorder` | `SecureTelegramConfigStore` | حفظ Bot Token مشفرًا وChat ID غير السري محليًا. |
| `recorder` | `TelegramUploadWorker` | تنفيذ الرفع القابل لإعادة المحاولة خارج دورة حياة الشاشة. |
| `data.local` | `RecordingEntity` + `RecordingDao` | سجل الملفات وحالة الرفع ورسالة خطأ مختصرة ووقت الإنشاء. |
| `ui` | `RecorderViewModel` + `RecorderScreen` | حالة الواجهة، طلب الأذونات، بدء/إيقاف التسجيل، إعداد البوت وقائمة الملفات. |

## القيود المعلنة

- يسجل الإصدار الأول الفيديو مع **صوت ميكروفون اختياري فقط**. التقاط صوت التطبيقات الداخلية أو المحتوى المحمي DRM غير مضمون ولا يُوعد به.
- ينفذ البوت الرفع إلى `chat_id` يملكه المستخدم. للوصول إلى قناة، يجب أن يضيف المستخدم البوت ويمنحه إذن النشر.
- يلتزم حجم الرفع بحد Telegram Bot API عند التنفيذ؛ التطبيق لا يضمن سعة تخزين أو رفعًا بلا حدود.

## المراجع

[1]: https://developer.android.com/media/grow/media-projection "Media projection — Android Developers"
[2]: https://developer.android.com/develop/background-work/services/fgs/service-types "Foreground service types — Android Developers"
[3]: https://core.telegram.org/bots/api "Telegram Bot API"
