# خلاصات بحث Material 3 Expressive لتحديث LiveScope

## المصادر الرسمية المراجعة

1. [Start building with Material 3 Expressive](https://m3.material.io/blog/building-with-m3-expressive) — Material Design، 13 مايو 2025.
2. [Material Design 3 in Compose](https://developer.android.com/develop/ui/compose/designsystems/material3) — Android Developers.
3. [Jetpack Compose — Material 3](https://m3.material.io/develop/android/jetpack-compose) — Material Design.
4. [M3 Expressive Lists](https://m3.material.io/components/lists/overview) — Material Design.

## عناصر ذات صلة مباشرة بـLiveScope

| مبدأ رسمي | تطبيقه في LiveScope |
|---|---|
| استخدم شكلًا متنوعًا لشد الانتباه، دون تقليل بروز الأفعال الأساسية | تحديث مقياس الأشكال: حواف كبيرة لحاوية البطل في Home، وحواف متوسطة للقوائم، وأشكال مستديرة لأيقونات الحساب وحالة LIVE فقط. |
| استخدم أدوار الألوان المتباينة لتحديد الأهم | اعتماد primaryContainer للبحث وإجراء CHECK LIVE، وerrorContainer/HIGH contrast لحالة LIVE غير القابلة للتشغيل، وtertiaryContainer للمؤشرات الإيجابية. |
| وجه الانتباه بطباعة مؤكدّة | وضع عرض مبالغ فيه نسبيًا لعنوان LiveScope، وعناوين قوية لنتائج LIVE، وأوزان أخف للمعلومات الثانوية. |
| احتوِ المحتوى وفق مجموعات منطقية | تنظيم بطاقة النتيجة في مجموعات: منشئ المحتوى، حالة البث، التشغيل، والإجراء التالي؛ تجميع عناصر المفضلة والسجل في قوائم مقسمة. |
| استخدم حركة طبيعية على أهم التفاعلات فقط | تطبيق انتقالات Compose بسيطة منخفضة المخاطر لحالة نتيجة البحث وبطاقة LIVE؛ احترام إعداد تقليل الحركة ومقياس رسوم النظام. |
| استثمر في لحظة بطل أو اثنتين فقط | لحظة البطل الرئيسية: نتيجة البحث عند اكتشاف LIVE أو عدم توفر مصدر تشغيل معتمد. لحظة ثانوية: زر CHECK LIVE/نتيجة التحميل. |
| قوائم Expressive الحديثة | استخدام معالجة اختيار أوضح لعناصر المفضلة والسجل، ومحاذاة ومسافات متسقة، مع الحفاظ على قابلية المسح. |
| التخصيص Material You | إضافة خيار ألوان النظام الديناميكية على Android 12+ مع بديل LiveScope الداكن عالي التباين. |

## القيود التقنية

تنص الوثائق على أن Material 3 Expressive هو توسعة لـMaterial 3 وليس إصدارًا بديلًا. يمكن تنفيذ جزء كبير من التصميم (الألوان، الطباعة، الأشكال، الحاويات، والحركة) مباشرةً باستخدام Compose Material 3 الحالي. ستُستخدم عناصر تجريبية فقط عند توفرها في النسخة المثبتة من Compose، مع إبقاء بدائل مستقرة لتفادي كسر بناء التطبيق.

## مصادر

[1]: https://m3.material.io/blog/building-with-m3-expressive "Start building with Material 3 Expressive"
[2]: https://developer.android.com/develop/ui/compose/designsystems/material3 "Material Design 3 in Compose"
[3]: https://m3.material.io/develop/android/jetpack-compose "Jetpack Compose"
[4]: https://m3.material.io/components/lists/overview "Lists — Material Design 3"
