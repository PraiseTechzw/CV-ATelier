# Project-specific ProGuard / R8 keep rules for CV Atelier.

# Preserve Firestore data models and enums if R8 minification is enabled for release builds.
-keep class com.example.data.BaseCv { *; }
-keep class com.example.data.CvVariant { *; }
-keep class com.example.data.ExperienceRole { *; }
-keep class com.example.data.ParsedCvPayload { *; }
-keep class com.example.data.TailoredCvDraft { *; }
-keep class com.example.data.JobApplication { *; }
-keep class com.example.data.CoverEmailDraft { *; }
-keep class com.example.data.AgentPrepResult { *; }
-keep class com.example.data.AgentApplicationPacket { *; }
-keep class com.example.data.ExtraCertificateFile { *; }
-keepclassmembers enum com.example.data.* {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve line numbers for readable crash reports without exposing local file paths.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
