# قواعد R8 المتحفّظة: تقليص وتحسين دون تشويش الأسماء (لتبقى سجلات الأخطاء مقروءة وأقل مخاطرة)
-dontobfuscate
-ignorewarnings

# أصناف قاعدة البيانات والكيانات
-keep class com.alalamiya.bos.data.** { *; }

# عمّال الخلفية والنشاطات تُنشأ بالاسم
-keep class * extends androidx.work.ListenableWorker { <init>(...); }
-keep class com.alalamiya.bos.MainActivity { *; }

# ZXing
-dontwarn com.google.zxing.**
-dontwarn com.journeyapps.**
