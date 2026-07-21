package com.skipperkit

import android.app.Application
import android.util.Log
import com.skipperkit.config.ConfigRepository
import com.skipperkit.config.DefaultConfigs
import com.skipperkit.config.RemoteConfigGate
import com.skipperkit.config.RemoteConfigParser
import com.skipperkit.config.RemoteConfigSync
import com.skipperkit.data.SettingsStore
import com.skipperkit.discovery.DiscoveryRepository
import com.skipperkit.settings.CustomButtonsRepository
import com.skipperkit.settings.SettingsRepository
import com.skipperkit.settings.TaughtAppsRepository
import com.skipperkit.util.catchNonCancelling
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Insert `.sig` into a URL just before the first `?` or `#`, so query
 * strings and fragments survive. Falls through to appending `.sig` for
 * a plain path.
 */
internal fun deriveSigUrl(url: String): String {
    val cut = url.indexOfAny(charArrayOf('?', '#'))
    return if (cut < 0) "$url.sig" else url.substring(0, cut) + ".sig" + url.substring(cut)
}

/**
 * Process entry point (Phase 6). On startup, in this order:
 *   1. restore persisted state from DataStore (taught apps, buttons, toggles, discoveries),
 *   2. wire persistence listeners and start the settings-persist collector,
 *   3. apply the cached remote config (works offline),
 *   4. fetch a fresh remote config over HTTPS; on success cache + apply it.
 *
 * Every step degrades gracefully: a missing/failed remote config just leaves the
 * bundled (or last cached) identifiers in place.
 */
class SkipperApp : Application() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val store = SettingsStore(this)

        scope.launch {
            // 1. Restore taught apps first — this seeds SettingsRepository entries via ensureApp.
            // Migration: an app the user taught before it became a BUILT-IN would be
            // double-tracked (and "Remove" would wipe its toggles), so silently drop
            // it from the taught list. Its approved discoveries, custom buttons, and
            // toggles are keyed by package and survive untouched.
            catchNonCancelling(
                block = {
                    val taught = store.loadTaughtApps()
                        .filterNot { DefaultConfigs.forPackage(it.packageName) != null }
                    TaughtAppsRepository.restore(taught)
                    store.saveTaughtApps(taught)
                },
                onFailure = { Log.w(TAG, "Could not load taught apps", it) },
            )

            catchNonCancelling(
                block = { CustomButtonsRepository.restore(store.loadCustomButtons()) },
                onFailure = { Log.w(TAG, "Could not load custom buttons", it) },
            )

            // 2. Load user settings using the current SettingsRepository state (which now includes
            //    taught packages) as defaults, so persisted taught-app toggles are restored.
            catchNonCancelling(
                block = { SettingsRepository.restore(store.loadUserSettings(SettingsRepository.settings.value)) },
                onFailure = { Log.w(TAG, "Could not load saved settings", it) },
            )

            // 3. Restore discovery decisions.
            catchNonCancelling(
                block = {
                    val (approved, dismissed) = store.loadDiscovered()
                    DiscoveryRepository.restore(approved, dismissed)
                },
                onFailure = { Log.w(TAG, "Could not load discovery state", it) },
            )

            // 4. Wire persistence listeners BEFORE any network work, so nothing
            //    mutated from here on can be lost — and never silently.
            TaughtAppsRepository.onChanged = { apps ->
                scope.launch {
                    catchNonCancelling(
                        block = { store.saveTaughtApps(apps) },
                        onFailure = { Log.e(TAG, "Failed to persist taught apps", it) },
                    )
                }
            }
            CustomButtonsRepository.onChanged = { buttons ->
                scope.launch {
                    catchNonCancelling(
                        block = { store.saveCustomButtons(buttons) },
                        onFailure = { Log.e(TAG, "Failed to persist custom buttons", it) },
                    )
                }
            }
            DiscoveryRepository.onApprovedChanged = { entries ->
                scope.launch {
                    catchNonCancelling(
                        block = { store.saveApprovedDiscovered(entries) },
                        onFailure = { Log.e(TAG, "Failed to persist approved discoveries", it) },
                    )
                }
            }
            DiscoveryRepository.onDismissedChanged = { keys ->
                scope.launch {
                    catchNonCancelling(
                        block = { store.saveDismissedDiscovered(keys) },
                        onFailure = { Log.e(TAG, "Failed to persist dismissed discoveries", it) },
                    )
                }
            }

            // 5. Persist all future toggle changes. Its own coroutine: a slow
            //    remote fetch below must not delay it, and a persistence failure
            //    must not take startup down with it.
            scope.launch {
                SettingsRepository.settings.collect {
                    catchNonCancelling(
                        block = { store.saveUserSettings(it) },
                        onFailure = { Log.e(TAG, "Failed to persist settings", it) },
                    )
                }
            }

            // 6. Apply cached remote config, if any — but only if it still passes
            //    the signing gate (signature present, verifies, version not older
            //    than the last applied). This holds the signing invariant at every
            //    startup, not just on live fetch: a cache poisoned before signing
            //    shipped, or by a local attacker, is never trusted, and self-heals
            //    on the next verified fetch. The floor is the cache's own version,
            //    so the gate here is really re-verifying the signature.
            val versionFloor = (
                catchNonCancelling(
                    block = { store.remoteConfigVersion() },
                    onFailure = { t -> Log.d(TAG, "Could not read cached config version; assuming 0", t) },
                ) ?: 0
                )
            catchNonCancelling(
                block = { store.cachedRemoteConfigJson() },
                onFailure = { t -> Log.d(TAG, "Could not read cached config", t) },
            )?.let { cached ->
                val cachedSig = catchNonCancelling(
                    block = { store.cachedRemoteConfigSig() },
                    onFailure = { t -> Log.d(TAG, "Could not read cached config signature", t) },
                )
                if (RemoteConfigGate.accepts(cached.toByteArray(Charsets.UTF_8), cachedSig, versionFloor, versionFloor)) {
                    catchNonCancelling(
                        block = { RemoteConfigParser.parse(cached) },
                        onFailure = { t -> Log.d(TAG, "Cached remote config failed to parse", t) },
                    )
                        ?.let { ConfigRepository.applyRemote(it) }
                } else {
                    Log.w(TAG, "Cached remote config unsigned/invalid; not applying")
                }
            }

            // 7. Fetch fresh; verify its detached signature and reject a rolled-back
            //    (older-versioned) config, then cache + apply only on a clean parse.
            //    A missing/invalid signature or a stale version is non-fatal: the
            //    cached/bundled config stays in effect. The signature covers the
            //    published bytes; the fetch's UTF-8 decode/re-encode is byte-
            //    identical for valid UTF-8 (anything else fails verification, which
            //    is the correct outcome). The version integer lives inside the
            //    signed bytes, so it can't be altered without breaking the signature.
            val url = SettingsStore.DEFAULT_REMOTE_CONFIG_URL
            val fresh = RemoteConfigSync.fetch(url)
            val sig = if (fresh != null) RemoteConfigSync.fetch(deriveSigUrl(url)) else null
            val version = fresh?.let {
                catchNonCancelling(
                    block = { JSONObject(it).optInt("version", 0) },
                    onFailure = { t -> Log.d(TAG, "Could not read version from fetched config", t) },
                ) ?: 0
            } ?: 0
            when {
                fresh == null -> Unit
                sig == null ->
                    Log.w(TAG, "Remote config signature missing; ignoring update")
                !RemoteConfigGate.accepts(fresh.toByteArray(Charsets.UTF_8), sig, version, versionFloor) -> {
                    if (version < versionFloor) {
                        Log.w(TAG, "Remote config version $version < applied $versionFloor; ignoring (rollback?)")
                    } else {
                        Log.w(TAG, "Remote config signature INVALID; ignoring update")
                    }
                }
                else -> {
                    val parsed = catchNonCancelling(
                        block = { RemoteConfigParser.parse(fresh) },
                        onFailure = { t -> Log.d(TAG, "Fetched remote config failed to parse", t) },
                    )
                    if (!parsed.isNullOrEmpty()) {
                        ConfigRepository.applyRemote(parsed)
                        catchNonCancelling(
                            block = { store.saveRemoteConfig(fresh, sig, version) },
                            onFailure = { Log.w(TAG, "Failed to cache remote config", it) },
                        )
                        Log.i(TAG, "Applied signed remote config v$version (${parsed.size} apps)")
                    }
                }
            }
        }
    }

    companion object {
        private const val TAG = "SkipperKit"
    }
}
