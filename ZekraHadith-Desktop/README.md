# ذكرى الحديث: تطبيق سطح المكتب

Kotlin + Compose Desktop. المجلد مستقل: فيه الكود والبيانات كاملة، ولا يحتاج إلى أي مجلد آخر.

## التشغيل والبناء

يحتاج JDK 17 (جُرّب على ويندوز).

```
gradlew.bat run
gradlew.bat test
gradlew.bat createDistributable
gradlew.bat packageMsi
```

`createDistributable` ينتج مجلدًا يعمل بدون تثبيت وبدون Java، و`packageMsi` ينتج ملف تثبيت. الناتج في `build/compose/binaries/main/`.

الاختصارات: `Ctrl+F` للبحث، `Ctrl+R` للحديث العشوائي، `Esc` للرجوع.

## تحديث الأحاديث

البيانات في `data/hadith.db.gz`، وهي نسخة من `HadithDatabase/hadith.db.gz`. بعد تعديل القاعدة هناك انسخ الملف هنا ثم أعد البناء.
