# ذكرى الحديث: تطبيق الأندرويد

Kotlin + Jetpack Compose. المجلد مستقل: فيه الكود والبيانات كاملة، ولا يحتاج إلى أي مجلد آخر.

## البناء

يحتاج JDK 17 وAndroid SDK 37.1. افتح المجلد في Android Studio، أو:

```
gradlew.bat :app:assembleRelease
gradlew.bat :app:testDebugUnitTest
```

ملف APK الناتج في `app/build/outputs/apk/release/`، وهو موقّع بمفتاح تجريبي؛ استخدم مفتاحك قبل النشر.

## تحديث الأحاديث

البيانات في `data/hadith.db.gz`، وهي نسخة من `HadithDatabase/hadith.db.gz`. بعد تعديل القاعدة هناك انسخ الملف هنا، وارفع `VERSION` في `Data.kt` ثم أعد البناء.
