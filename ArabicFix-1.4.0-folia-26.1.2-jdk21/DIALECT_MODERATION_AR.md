# حزم مراقبة اللهجات — ArabicFix 1.3.0

يحتوي `moderation.yml` على مجموعات مستقلة لكل لهجة. يمكن تعطيل أي حزمة دون التأثير على البقية:

```yaml
bad-language:
  groups:
    egyptian-arabic:
      enabled: false
```

## ترتيب الأولوية

كل مجموعة تحتوي على `priority`. الرقم الأعلى يُفحص أولًا. هذا يمنع القاعدة العربية العامة من أخذ الرسالة قبل حزمة اللهجة المناسبة.

```yaml
algerian-arabic:
  priority: 300
arabic:
  priority: 100
```

## الحزم

- `algerian-arabic` و`algerian-arabizi`
- `moroccan-arabic` و`moroccan-arabizi`
- `tunisian-arabic` و`tunisian-arabizi`
- `egyptian-arabic`
- `levantine-arabic`
- `gulf-arabic`
- `iraqi-arabic`
- `sudanese-arabic`
- `arabic` و`arabizi` كاحتياط عام
- `french` و`english`

## تقليل العقوبات الخاطئة

القوائم الافتراضية تركز على العبارات المباشرة. مع ذلك، اللهجات تعتمد على السياق، لذلك راقب اللوق وأضف الاستثناءات تحت `excludes` عند ظهور استعمال طبيعي لعبارة ما. يمكن تعطيل حزمة كاملة أو حذف كلمة بعينها من الملف.

## الترقية

`config-version: 3` يضيف الحزم والعبارات الناقصة إلى الملف القديم مع الحفاظ على قيمك الحالية. المجموعات الجديدة تعمل بالأولوية حتى لو أضيفت في نهاية الملف أثناء الترقية.
