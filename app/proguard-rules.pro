# Модели и API читаются только через org.json вручную — рефлексии нет, но держим пакет целиком,
# чтобы стек-трейсы и getIdentifier-рендеры работали предсказуемо.
-keep class com.vladislav.carcontrol.** { *; }

# Glance / WorkManager создают воркеры и ресиверы по имени класса
-keep class * extends androidx.work.ListenableWorker { <init>(...); }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { <init>(); }

# security-crypto (Tink)
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn com.google.api.client.**
-dontwarn org.joda.time.**
-keep class com.google.crypto.tink.proto.** { *; }
-keepclassmembers class * extends com.google.crypto.tink.shaded.protobuf.GeneratedMessageLite { <fields>; }

# osmdroid
-dontwarn org.osmdroid.**
-keep class org.osmdroid.** { *; }
