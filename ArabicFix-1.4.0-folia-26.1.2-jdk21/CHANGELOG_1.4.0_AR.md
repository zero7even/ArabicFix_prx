# ArabicFix 1.4.0

- إضافة نظام Chat Actions مستقل في `chat-actions.yml`.
- دعم `COMMAND` و`REPLY` و`REPLY_AND_COMMAND`.
- دعم EXACT وWORD وANY_PHRASE وALL_WORDS.
- تنفيذ الأوامر باسم اللاعب عبر Entity Scheduler المتوافق مع Folia.
- إخفاء رسالة الاختصار من الشات اختياريًا.
- Cooldown مستقل لكل لاعب ولكل قاعدة.
- صلاحية تجاوز `arabicfix.actions.bypass`.
- رسائل خاصة عند انتهاء الصلاحية أو فشل الأمر أو وجود Cooldown.
- إضافة اختصارات افتراضية لـ `/ok`, `/shop`, `/ah`, `/rtp`, `/carets`, `/stats`, `/afk`.
- تحديث `/arabicfix reload` ليعيد تحميل `chat-actions.yml`.
