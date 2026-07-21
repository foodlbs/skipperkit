# Keep the accessibility service; referenced from the manifest.
-keep public class com.skipperkit.service.SkipAccessibilityService { *; }

# Keep the Application class; referenced from manifest.
-keep public class com.skipperkit.SkipperApp { *; }

# Keep the launcher activity; referenced from manifest.
-keep public class com.skipperkit.MainActivity { *; }

# DataStore preference key NAMES are string literals, which R8 never
# rewrites — the keys are safe regardless. This keep guards the weaker
# risk: SettingsStore being shrunk or its members renamed by a future
# refactor that loses a direct reference chain. Belt-and-suspenders.
-keep class com.skipperkit.data.SettingsStore { *; }
-keep class com.skipperkit.data.SettingsStore$Companion { *; }

# NOTE: no keep is needed for JCA (Signature.getInstance("SHA256withECDSA"),
# KeyFactory.getInstance("EC")). Those resolve to platform providers in
# java.security.*, which live in the Android runtime and are never part of
# the app's dex — R8 cannot strip them.
