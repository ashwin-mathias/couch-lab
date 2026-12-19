# The decoder's Java side is called from native code and found by reflection (DefaultRenderersFactory).
-keepclasseswithmembernames class * { native <methods>; }
-keep class androidx.media3.decoder.ffmpeg.** { *; }
