# قاعدة بيانات الأحاديث

75,691 حديثًا من 9 كتب، مع الراوي وأحكام المحدّثين.

| الملف | المحتوى |
|---|---|
| `hadith.db` | قاعدة SQLite جاهزة للفتح |
| `hadith.db.gz` | النسخة المضغوطة نفسها التي داخل كل تطبيق في `data/` |
| `tools/` | سكربتات بناء القاعدة وفحصها |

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

التطبيقان لا يقرآن من هذا المجلد. بعد أي تعديل اضغط القاعدة إلى `hadith.db.gz` وانسخها إلى مجلد `data/` في كل تطبيق، ثم أعد بناءه.
