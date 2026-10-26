# 保留媒体库/播放器可能通过反射访问的成员；其余交给各 AAR 自带的 consumer rules
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Media3 / ExoPlayer
-dontwarn org.checkerframework.**
-dontwarn com.google.errorprone.annotations.**
-keep class androidx.media3.exoplayer.** { *; }
-keep interface androidx.media3.** { *; }

# Kotlin 协程内部
-dontwarn kotlinx.coroutines.**

# 保留行号，便于崩溃定位
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
