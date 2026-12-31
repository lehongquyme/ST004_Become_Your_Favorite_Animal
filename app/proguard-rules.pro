# ── Chung ────────────────────────────────────────────────────────────────────
# Hilt, Room, Compose, WorkManager, Firebase đã kèm consumer rules; ở đây chỉ thêm phần còn thiếu.
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes AnnotationDefault,RuntimeVisibleAnnotations

# Crashlytics: giữ tên file + số dòng để log crash đọc được
-keepattributes SourceFile,LineNumberTable
-keep public class * extends java.lang.Exception

# Resource R (giống ST002)
-keep class *.R
-keepclasseswithmembers class **.R$* {
    public static <fields>;
}

# ── Quảng cáo (giống ST002) ──────────────────────────────────────────────────
# Adsmod (com.leking.ads) đã tự kèm rule giữ toàn bộ class của nó.
-keep public class com.google.android.gms.** { public protected *; }
# Adapter mediation được AdMob nạp theo tên class
-keep class com.google.ads.mediation.** { *; }
-dontwarn com.google.ads.mediation.**

# ── Hilt (giống ST002) ───────────────────────────────────────────────────────
-keep class dagger.hilt.** { *; }
-keep class * implements dagger.hilt.internal.GeneratedComponent { *; }
-dontwarn dagger.hilt.**

# ── Coroutines ───────────────────────────────────────────────────────────────
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# ── Màn hình (Activity) của app ──────────────────────────────────────────────
# Giữ tên Activity để log/AdMob/Firebase hiển thị đúng tên màn (giống keep ui.** của ST002)
-keep class * extends com.tqascend.becomeanimal.app.ui.base.BaseActivity

# ── SDK quảng cáo mediation: bỏ cảnh báo class thiếu (class tuỳ chọn, SDK không bắt buộc có) ──
-dontwarn com.bytedance.sdk.openadsdk.**
-dontwarn com.facebook.infer.annotation.**
