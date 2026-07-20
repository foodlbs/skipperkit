package com.skipperkit.settings

import android.util.Log
import com.skipperkit.config.ConfigRepository
import com.skipperkit.config.DefaultConfigs
import com.skipperkit.discovery.DiscoveryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A streaming/video app the user added beyond the built-ins. */
data class TaughtApp(val packageName: String, val displayName: String)

/**
 * User-added apps. The accessibility service widens its scope to include these,
 * and [ConfigRepository] synthesizes an empty config stub for each so the existing
 * discovery + confirm-once pipeline can populate its skip buttons. Persistence is
 * handled by the caller (SkipperApp) via [onChanged] + [restore].
 */
object TaughtAppsRepository {

    private const val TAG = "TaughtAppsRepository"

    private val _taughtApps = MutableStateFlow<List<TaughtApp>>(emptyList())
    val taughtApps: StateFlow<List<TaughtApp>> = _taughtApps.asStateFlow()

    /** Invoked whenever the set changes, so the caller can persist it. */
    @Volatile var onChanged: ((List<TaughtApp>) -> Unit)? = null

    fun currentPackages(): List<String> = _taughtApps.value.map { it.packageName }

    /**
     * Add a user app. Returns false if [app] is a built-in (built-ins can never
     * become taught apps); returns true if it was added or is already taught.
     */
    @Synchronized
    fun add(app: TaughtApp): Boolean {
        if (DefaultConfigs.forPackage(app.packageName) != null) return false
        if (_taughtApps.value.any { it.packageName == app.packageName }) return true
        _taughtApps.value = _taughtApps.value + app
        ConfigRepository.setTaughtApps(currentPackages())
        SettingsRepository.ensureApp(app.packageName)
        onChanged?.invoke(_taughtApps.value)
        return true
    }

    /**
     * Remove a taught app and fan out the cleanup to every collaborator. Returns
     * false if the package wasn't taught. Each cleanup step is isolated: a failure
     * in one is logged and the rest still run, so a partial failure degrades to a
     * missing cleanup rather than leaving the primary list inconsistent with them.
     */
    @Synchronized
    fun remove(packageName: String): Boolean {
        if (_taughtApps.value.none { it.packageName == packageName }) return false
        _taughtApps.value = _taughtApps.value.filterNot { it.packageName == packageName }

        fun sub(name: String, block: () -> Unit) {
            try {
                block()
            } catch (t: Throwable) {
                Log.e(TAG, "$name failed for $packageName", t)
            }
        }

        sub("ConfigRepository.setTaughtApps") { ConfigRepository.setTaughtApps(currentPackages()) }
        sub("DiscoveryRepository.removeForPackage") { DiscoveryRepository.removeForPackage(packageName) }
        sub("CustomButtonsRepository.removeForPackage") { CustomButtonsRepository.removeForPackage(packageName) }
        sub("SettingsRepository.dropApp") { SettingsRepository.dropApp(packageName) }
        sub("onChanged") { onChanged?.invoke(_taughtApps.value) }
        return true
    }

    /** Re-hydrate persisted apps on startup (before wiring [onChanged]). */
    @Synchronized
    fun restore(apps: List<TaughtApp>) {
        _taughtApps.value = apps
        ConfigRepository.setTaughtApps(currentPackages())
        apps.forEach { SettingsRepository.ensureApp(it.packageName) }
    }
}
