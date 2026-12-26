# ZEKRA
program that displays ahadith of Prophet Mohammed - peace be upon him -

| المجلد | المحتوى |
|---|---|
| `ZekraHadith-Desktop/` | تطبيق سطح المكتب (Kotlin + Compose Desktop)، مستقل بكوده وبياناته |
| `ZekraHadith-Android/` | تطبيق الأندرويد (Kotlin + Jetpack Compose)، مستقل بكوده وبياناته |
| `HadithDatabase/` | قاعدة بيانات SQLite: 75,691 حديثًا من 9 كتب، مع أدوات بنائها وفحصها |
| `desktop/` | تطبيق سطح المكتب القديم (Java Swing، مشروع NetBeans) مع ملفات بياناته وصوره |

في كل مجلد من الثلاثة الأولى ملف README فيه طريقة البناء والاستخدام. الملفات الموجودة في جذر المستودع هي الإصدارات السابقة كما رُفعت من قبل.

لتشغيل التطبيق القديم افتح `desktop/` في NetBeans، أو:

```
cd desktop
javac -encoding UTF-8 -d build src/zekra2/*.java
java -cp build zekra2.ZEKRA2
```

هذه نسخة رقمية قد يقع فيها سهو؛ يُرجع إلى المصادر المطبوعة قبل الاستدلال.
