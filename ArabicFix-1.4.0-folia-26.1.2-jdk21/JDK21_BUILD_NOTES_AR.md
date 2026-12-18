# نسخة البناء باستخدام JDK 21

هذه النسخة من ArabicFix مهيأة لكي يتم **بناء ملف الإضافة باستخدام JDK 21**، مع إبقاء الهدف التشغيلي هو خادم **Folia 26.1.2**.

## التغييرات

- `maven.compiler.release` أصبح `21`.
- إعداد `maven-compiler-plugin` أصبح `release 21`.
- الاعتماد البرمجي أثناء البناء أصبح:

```xml
<dependency>
    <groupId>dev.folia</groupId>
    <artifactId>folia-api</artifactId>
    <version>1.21.11-R0.1-SNAPSHOT</version>
    <scope>provided</scope>
</dependency>
```

هذا الإصدار من Folia API يعمل مع JDK 21 ويوفر واجهات Folia التي يستخدمها المشروع، مثل:

- `AsyncChatEvent`
- `GlobalRegionScheduler`
- `EntityScheduler`
- `folia-supported: true`

الإضافة لا تستخدم NMS أو دوال خاصة حصرية لإصدار 26.1.2، لذلك يتم تشغيل ملف JAR المبني ببايت كود Java 21 على خادم Folia 26.1.2 الذي يعمل بجافا أحدث.

## البناء

تحقق أولًا:

```bash
java -version
javac -version
mvn -version
```

يجب أن يعرض Maven Java 21، ثم نفّذ:

```bash
mvn clean package
```

الملف الناتج:

```text
target/ArabicFix-1.4.0-folia-26.1.2-jdk21.jar
```

## ملاحظة مهمة

هذا التعديل يعني أن **الإضافة تُبنى باستخدام JDK 21**. لا يعني أن خادم Folia 26.1.2 نفسه يمكن تشغيله باستخدام Java 21؛ استعمل إصدار Java المطلوب من الخادم لتشغيل Folia، بينما يمكن بناء الإضافة على جهاز آخر باستخدام JDK 21.
