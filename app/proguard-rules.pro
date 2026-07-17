# Keep the accessibility service; referenced from the manifest.
-keep public class com.skipperkit.service.SkipAccessibilityService { *; }

# Keep the Application class; referenced from manifest.
-keep public class com.skipperkit.SkipperApp { *; }

# Keep the launcher activity; referenced from manifest.
-keep public class com.skipperkit.MainActivity { *; }

# DataStore preference key strings are compile-time constants; but R8
# can inline and rename them under aggressive optimization. Keep the
# SettingsStore class members so key names stay stable across upgrades.
-keep class com.skipperkit.data.SettingsStore { *; }
-keep class com.skipperkit.data.SettingsStore$Companion { *; }

# JCA classes reflectively looked up by name via Signature.getInstance.
-keep class java.security.** { *; }
