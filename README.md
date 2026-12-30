# Marka Studio
تطبيق أندرويد لإضافة العلامة المائية الخاصة بك إلى ملفاتك المصرح لك بتعديلها.

## المزايا
- اختيار PDF أو صورة من الهاتف.
- إضافة علامة نصية أو رفع شعار PNG/JPG.
- إنشاء شعار بالذكاء الاصطناعي عبر Cloudflare Workers AI باستخدام نموذج FLUX.1 [schnell].
- إدخال Cloudflare Account ID وAPI Token من داخل التطبيق وحفظهما مشفّرين باستخدام Android Keystore.
- اختبار صلاحية رمز Cloudflare.
- التحكم في الشفافية والحجم والموقع.
- تصدير نسخة جديدة دون الكتابة فوق الأصل.
- بناء APK تلقائياً عبر GitHub Actions.

## إعداد Cloudflare Workers AI
1. أنشئ حساب Cloudflare، وافتح صفحة Workers AI ثم اختر استخدام REST API.
2. أنشئ رمز API بصلاحيات Workers AI المطلوبة، وانسخ Account ID.
3. افتح التطبيق واختر «إعداد Cloudflare AI».
4. أدخل Account ID وAPI Token ثم اضغط «حفظ».
5. استخدم «اختبار الرمز» للتحقق من صلاحية الرمز.
6. اكتب وصف الشعار واضغط «إنشاء شعار بالذكاء الاصطناعي».

المراجع الرسمية:
- [إعداد REST API والحصول على Account ID والرمز](https://developers.cloudflare.com/workers-ai/get-started/rest-api/)
- [نموذج FLUX.1 schnell](https://developers.cloudflare.com/workers-ai/models/flux-1-schnell/)

يتم حفظ بيانات Cloudflare مشفّرة محلياً على الجهاز ولا تُضمّن في APK أو المستودع. التشفير يحمي التخزين المحلي، لكنه لا يمنع تماماً استخراج البيانات من جهاز مخترق أو تطبيق قيد التشغيل. الاستخدام المجاني وحدوده يخضعان لشروط وحصة Cloudflare الحالية، وقد يتطلب توليد الصور حساباً مؤهلاً وحدود استخدام متاحة.

## البناء
من تبويب Actions انتظر نجاح Build Marka Studio APK، ثم نزّل artifact باسم MarkaStudio-debug-apk.

## الاستخدام المسؤول
هذه النسخة تضيف علامتك الخاصة. لا تتضمن إزالة علامات حقوق النشر أو الناشر أو نسب الملكية من ملفات الغير دون إذن.
