package com.skipperkit.ui.settings

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

private val sampleApps = listOf(
    AppUiState(
        packageName = "com.netflix.mediaclient",
        displayName = "Netflix",
        enabled = true, skipIntro = true, skipRecap = true, autoNext = false,
    ),
    AppUiState(
        packageName = "com.amazon.avod.thirdpartyclient",
        displayName = "Prime Video",
        enabled = true, skipIntro = true, skipRecap = false, autoNext = false,
        autoNextSupported = false,
    ),
    AppUiState(
        packageName = "com.disney.disneyplus",
        displayName = "Disney+",
        enabled = false, skipIntro = true, skipRecap = true, autoNext = true,
    ),
)

@Preview(name = "Settings · Service OFF", showBackground = true, widthDp = 412, heightDp = 1100)
@Composable
private fun SettingsScreenOffPreview() {
    SkipperKitTheme(darkTheme = true) {
        Surface {
            SkipperKitSettingsScreen(
                state = SettingsUiState(
                    masterEnabled = true,
                    service = ServiceStatus(
                        enabledInSystem = false,
                        running = false,
                        lastActivityText = null,
                        healthy = false,
                    ),
                    apps = sampleApps,
                ),
                onMasterToggle = {},
                onAppEnabledToggle = { _, _ -> },
                onFeatureToggle = { _, _, _ -> },
                onOpenAccessibilitySettings = {},
            )
        }
    }
}

@Preview(name = "Settings · Service ON (healthy)", showBackground = true, widthDp = 412, heightDp = 1100)
@Composable
private fun SettingsScreenOnPreview() {
    SkipperKitTheme(darkTheme = true) {
        Surface {
            SkipperKitSettingsScreen(
                state = SettingsUiState(
                    masterEnabled = true,
                    service = ServiceStatus(
                        enabledInSystem = true,
                        running = true,
                        lastActivityText = "2 min ago",
                        healthy = true,
                    ),
                    apps = sampleApps,
                ),
                onMasterToggle = {},
                onAppEnabledToggle = { _, _ -> },
                onFeatureToggle = { _, _, _ -> },
                onOpenAccessibilitySettings = {},
            )
        }
    }
}

@Preview(name = "Settings · Light", showBackground = true, widthDp = 412, heightDp = 1100)
@Composable
private fun SettingsScreenLightPreview() {
    SkipperKitTheme(darkTheme = false) {
        Surface {
            SkipperKitSettingsScreen(
                state = SettingsUiState(
                    masterEnabled = true,
                    service = ServiceStatus(
                        enabledInSystem = true,
                        running = true,
                        lastActivityText = null,
                        healthy = false,
                    ),
                    apps = sampleApps,
                ),
                onMasterToggle = {},
                onAppEnabledToggle = { _, _ -> },
                onFeatureToggle = { _, _, _ -> },
                onOpenAccessibilitySettings = {},
            )
        }
    }
}
