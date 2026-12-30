# ART rejected HayBookPageKt (Ge.U) on Android 13 in local.100034.
# Avoid R8's optimizer register/type rewriting across the giant Compose methods.
# Resource/code shrinking and obfuscation remain enabled; keep critical reader classes intact.
-dontoptimize
-keep class com.hayalos.launcher.HayBookPageKt { *; }
-keep class com.hayalos.launcher.HayBookPageKt$** { *; }
-keep class com.hayalos.launcher.ComposableSingletons$HayBookPageKt** { *; }

# Binary contracts outside R8's view (speech APK, Shizuku user service, native callbacks).
-keep class com.hayalos.components.api.** { *; }
-keep class com.hayalos.launcher.HayalShizukuUserService { *; }
-keep class org.webrtc.** { *; }
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*
-keep class * extends com.google.gson.reflect.TypeToken
-keep class com.google.gson.reflect.TypeToken
-keep class com.hayalos.launcher.**RemoteProfile** { *; }

# Target R8 optimization exceptions for HayTvPlayer / HayCast / detail classes to prevent ART VerifyError (Long register pair corruption on Android 13)
-keep class com.hayalos.launcher.HayTvPlayerKt { *; }
-keep class com.hayalos.launcher.HayTvPlayerKt$** { *; }
-keep class com.hayalos.launcher.ComposableSingletons$HayTvPlayerKt** { *; }
-keepclassmembers class com.hayalos.launcher.HayTvPlayerKt { *; }
-keepclassmembers class com.hayalos.launcher.HayTvPlayerKt$** { *; }
-keep class com.hayalos.launcher.HayTv** { *; }
-keep class com.hayalos.launcher.HayTv**$** { *; }
-keepclassmembers class com.hayalos.launcher.HayTv** { *; }
-keep class com.hayalos.launcher.HayCast** { *; }
-keep class com.hayalos.launcher.HayCast**$** { *; }
# SettingsPage's generated Compose method exceeded safe ART register allocation.
# Keep only that method family (including synthetic lambdas), not the whole app.
-keepclassmembers class com.hayalos.launcher.PagesKt { *** SettingsPage*(...); }
-keep class com.hayalos.launcher.PagesKt$SettingsPage$** { *; }
-keep class com.hayalos.launcher.PhoneEditCenterKt { *; }
-keep class com.hayalos.launcher.PhoneEditCenterKt$** { *; }
-keep class com.hayalos.launcher.ComposableSingletons$PhoneEditCenterKt** { *; }
-keep class com.hayalos.launcher.HayalMediaDetail** { *; }
-keep class com.hayalos.launcher.HayalMediaDetail**$** { *; }
-keep class com.hayalos.launcher.ComposableSingletons$HayalMediaDetail** { *; }
# Google Cast SDK instantiates OptionsProvider via reflection from AndroidManifest meta-data.
-keep class com.hayalos.launcher.HayalCastOptionsProvider { *; }
-keepattributes SourceFile,LineNumberTable,LocalVariableTable
