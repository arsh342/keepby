# KeepBy R8 rules (release minification enabled)

# kotlinx.serialization runtime serializers are preserved automatically by bundled rules.
# Preserve Room 3 entities/DAOs only if reflection is introduced; KSP codegen handles normal access.

# Keep deterministic JSON fixture DTOs referenced in RemoteRetailerRules
-keepattributes *Annotation*
-keepclassmembers class com.arsh.keepby.data.remote.** {
    <fields>;
}

# GMA Next-Gen SDK and UMP SDK ship consumer ProGuard rules inside their AARs.
# Verify release build behavior for ads, consent form, ML Kit OCR, and Document Scanner after R8.
