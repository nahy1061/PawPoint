# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Stage 9 (release minify): Gson builds these classes with reflection, so R8
# must not rename or strip their fields. Covers model/ and the Overpass
# response DTOs in data/remote/ that Gson maps from JSON.
-keep class com.example.pawpoint.model.** { *; }
-keep class com.example.pawpoint.data.remote.** { *; }

# Keep line numbers so release crash reports show real source lines.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile