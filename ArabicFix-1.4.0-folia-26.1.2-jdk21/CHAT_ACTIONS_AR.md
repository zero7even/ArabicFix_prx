# نظام Chat Actions

يحوّل النظام رسائل شات محددة إلى أوامر ينفذها اللاعب نفسه بطريقة متوافقة مع Folia.

## السلوك الافتراضي

- `اوكي` أو `القائمة` يفتح `/ok`.
- `شوب` أو `shop` يفتح `/shop`.
- `مزاد` أو `ah` يفتح `/ah`.
- `rtp` أو `عشوائي` ينفذ `/rtp`.
- `كريتات` أو `صناديق` يفتح `/carets`.
- `احصائيات` أو `stats` ينفذ `/stats`.
- `افك` أو `afk` ينفذ `/afk`.
- `اوامر` يرسل ردًا خاصًا ويفتح `/ok`.
- `بلاغ` يرسل طريقة استعمال `/report` دون تنفيذ أمر ناقص.

كل القواعد الافتراضية تعتمد `EXACT`، ولذلك كلمة مثل `شوب` داخل جملة عادية لا تفتح الواجهة.
الرسالة المطابقة تُخفى من الشات افتراضيًا.

## أنواع الإجراءات

- `COMMAND`: تنفيذ أمر أو عدة أوامر باسم اللاعب.
- `REPLY`: إرسال رد فقط.
- `REPLY_AND_COMMAND`: إرسال رد وتنفيذ الأمر.

## إعداد قاعدة

```yaml
rules:
  shop:
    enabled: true
    priority: 95
    match-mode: EXACT
    triggers:
      - "شوب"
      - "shop"
    excludes: []
    action: COMMAND
    command: "shop"
    responses: []
    reply-target: PLAYER
    cancel-chat-message: true
    permission: ""
    player-cooldown-seconds: 3
    delay-ticks: 1
```

الأوامر تنفذ باسم اللاعب، لذلك صلاحيات الأمر الأصلية تبقى مطبقة ولا يتم تجاوزها.
يدعم الأمر placeholders: `<player>` و`%player%` و`<uuid>` و`%uuid%`.

## تعطيل النظام للاعبين المحددين

الحقل `settings.bypass-permission` فارغ افتراضيًا حتى تعمل الاختصارات أيضًا مع الإدارة وOP.
يمكن وضع `arabicfix.actions.bypass` فيه ثم منح الصلاحية لمن تريد تجاهل رسائله.
