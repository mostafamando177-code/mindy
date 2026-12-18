# MINDY - offline life manager. No reflection heavy frameworks beyond Room/Compose.
-keepattributes *Annotation*, InnerClasses, Signature
-dontwarn org.jetbrains.annotations.**
-keep class com.mindy.app.data.db.** { *; }
