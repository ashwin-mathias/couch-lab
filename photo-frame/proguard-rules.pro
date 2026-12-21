# Sparky Photo Frame R8 rules.
# Shrink and optimise, but keep names so the Diagnostics log and crash traces stay readable.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# OkHttp's optional TLS providers, not present on Android TV.
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
