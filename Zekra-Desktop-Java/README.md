# ذكرى: تطبيق سطح المكتب القديم

Java Swing، مشروع NetBeans. المجلد مستقل: فيه الكود والبيانات والصور كاملة.

| الملف | المحتوى |
|---|---|
| `src/` و`nbproject/` و`build.xml` | الكود ومشروع NetBeans |
| `zekra2.jar` | البرنامج جاهزًا للتشغيل، ويحتاج إلى Java |
| `installer/ZEKRA-5.msi` | ملف التثبيت القديم لويندوز |
| `h_*.txt` و`data.txt` و`saleh.txt` | نصوص الأحاديث والأذكار |
| `images/` والصور | صور الخلفيات |

للتشغيل من داخل المجلد نفسه، لأن البرنامج يقرأ ملفاته من المجلد الحالي:

```
java -jar zekra2.jar
```

البرنامج يعمل كأيقونة بجوار الساعة، ولا يفتح نافذة عند بدئه.

للبناء من الكود:

```
javac -encoding UTF-8 -d build src/zekra2/*.java
java -cp build zekra2.ZEKRA2
```

النسخة الجديدة من التطبيق في `ZekraHadith-Desktop`.
