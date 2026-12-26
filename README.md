# ZEKRA
program that displays ahadith of Prophet Mohammed - peace be upon him -

| المجلد | المحتوى |
|---|---|
| `desktop/` | تطبيق سطح المكتب (Java Swing، مشروع NetBeans) مع ملفات بياناته وصوره |
| `android/` | تطبيق الأندرويد (Kotlin + Jetpack Compose) |
| `database/hadith.db.gz` | قاعدة بيانات SQLite مضغوطة: 75,691 حديثًا من 9 كتب |
| `tools/` | سكربتات بناء القاعدة وفحصها |

الملفات الموجودة في جذر المستودع هي الإصدارات السابقة كما رُفعت من قبل.

## قاعدة البيانات

فك الضغط: `gzip -dk database/hadith.db.gz`

الجداول: `books`، `sections`، `babs`، `narrators`، `hadiths`، `grades`، و`hadith_fts` للبحث بدون تشكيل.

```sql
SELECT b.name, h.number_label, n.name AS narrator, g.grader, g.grade, h.text
FROM hadiths h
JOIN books b ON b.id = h.book_id
LEFT JOIN narrators n ON n.id = h.narrator_id
LEFT JOIN grades g ON g.hadith_id = h.id AND g.position = 0
WHERE h.standalone = 1 ORDER BY random() LIMIT 1;
```

- **النصوص:** ملفات المكتبة الشاملة، ونسخة رقمية من صحيح البخاري، وسنن النسائي (المجتبى) من [hadith-api](https://github.com/fawazahmed0/hadith-api).
- **الأحكام:** لكل حكم اسم المحدّث ومصدره. السنن الكبرى للنسائي لا حكم فيها إلا لما طابق المجتبى.
- **الراوي:** مستخرج آليًا من السند وقد يقع فيه خطأ، وهو فارغ حين يتعذر تحديده.
- **`grade_class`:** تصنيف آلي لنص الحكم، والمعتمد هو النص في `grades.grade`.

لإعادة البناء (Windows مع محرك Access، وPython 3): `tools/export_bok.ps1` ثم `tools/build_db.py` ثم `tools/verify_db.py`.

## تطبيق الأندرويد

يحتاج JDK 17 وAndroid SDK 37.1 وGradle (جُرّب مع 9.9.4). تُفك قاعدة البيانات تلقائيًا أثناء البناء.

```
cd android
gradle :app:assembleRelease
```

## تطبيق سطح المكتب

افتح `desktop/` في NetBeans، أو:

```
cd desktop
javac -encoding UTF-8 -d build src/zekra2/*.java
java -cp build zekra2.ZEKRA2
```

هذه نسخة رقمية قد يقع فيها سهو؛ يُرجع إلى المصادر المطبوعة قبل الاستدلال.
