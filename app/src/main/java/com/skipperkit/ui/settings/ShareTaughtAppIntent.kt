package com.skipperkit.ui.settings

import android.content.Context
import android.content.Intent
import com.skipperkit.config.CustomButton
import com.skipperkit.discovery.DiscoveredEntry
import com.skipperkit.settings.TaughtApp
import com.skipperkit.settings.TaughtAppPort

/**
 * Exports a taught app's approved skip buttons + custom buttons as a shareable
 * JSON snippet and launches the system share sheet. Extracted from SettingsRoute
 * so the composable's onExport callback is a one-line delegation.
 */
fun shareTaughtApp(
    context: Context,
    app: TaughtApp,
    entries: List<DiscoveredEntry>,
    customButtons: List<CustomButton>,
) {
    val json = TaughtAppPort.export(app, entries, customButtons)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "SkipperKit config: ${app.displayName}")
        putExtra(Intent.EXTRA_TEXT, json)
    }
    context.startActivity(Intent.createChooser(send, "Share ${app.displayName} config"))
}
