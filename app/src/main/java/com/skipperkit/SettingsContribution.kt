package com.skipperkit

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.skipperkit.config.CustomButton
import com.skipperkit.config.DefaultConfigs
import com.skipperkit.contribute.ContributionPort
import com.skipperkit.contribute.ContributionSender
import com.skipperkit.data.SettingsStore
import com.skipperkit.discovery.DiscoveryRepository
import com.skipperkit.settings.CustomButtonsRepository
import com.skipperkit.settings.TaughtAppsRepository
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The contribution flow, extracted from SettingsRoute: payload assembly,
 * the one-time consent dialog state, the post-approval "send to project?"
 * offer, and the actual sends. Reads the repositories directly (house
 * convention: single-process object singletons); holds Compose state so the
 * dialogs survive recomposition. Created once per composition via remember.
 *
 * Lives beside MainActivity (its only creator) rather than ui/settings —
 * it binds Context/Toast and repositories, not screen composables.
 *
 * Deliberately not unit-tested: orchestration only — the payload logic
 * lives in ContributionPort and the transport in ContributionSender, both
 * tested; Toast/Context bind the rest to instrumentation.
 */
internal class SettingsContribution(
    private val context: Context,
    private val scope: CoroutineScope,
    private val store: SettingsStore,
) {

    /** Payloads awaiting the one-time consent dialog; null = dialog hidden. */
    var consentPayloads by mutableStateOf<List<String>?>(null)
        private set

    /** Package whose post-approval "send to project?" offer is showing. */
    var offerPkg by mutableStateOf<String?>(null)
        private set

    /** Show (or clear, with null) the "send to project?" offer for a package. */
    fun offerFor(pkg: String?) {
        offerPkg = pkg
    }

    // Only ever touched on Dispatchers.Main (UI callbacks and this scope's
    // coroutines); withContext(IO) suspends and resumes back on Main.
    private var sendInFlight = false

    fun contribute(pkg: String) = request(listOfNotNull(buildPayload(pkg)))

    fun contributeAll(packages: List<String>) = request(
        packages
            .filter(::isContributable)
            .mapNotNull(::buildPayload)
            .take(MAX_CONTRIBUTE_ALL), // server allows 10 submissions/IP/day
    )

    fun isContributable(pkg: String) =
        contributableEntries(pkg).isNotEmpty() || contributableCustoms(pkg).isNotEmpty()

    fun sendOffer() {
        offerPkg?.let { contribute(it) }
        offerPkg = null
    }

    fun dismissOffer() {
        offerPkg = null
    }

    fun confirmConsent() {
        consentPayloads?.let { payloads ->
            scope.launch { store.saveContributionConsent(true) }
            send(payloads)
        }
        consentPayloads = null
    }

    fun dismissConsent() {
        consentPayloads = null
    }

    private fun request(payloads: List<String>) {
        if (payloads.isEmpty()) return
        scope.launch {
            try {
                if (store.contributionConsent()) send(payloads)
                else consentPayloads = payloads
            } catch (t: Throwable) {
                Log.w(TAG, "Could not read contribution consent", t)
                Toast.makeText(context, "Couldn't send — try again later", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun send(payloads: List<String>) {
        if (sendInFlight || payloads.isEmpty()) return
        sendInFlight = true
        scope.launch {
            try {
                // Concurrent sends: worst case is one 8 s timeout, not payloads × 8 s.
                val results = withContext(Dispatchers.IO) {
                    payloads.map { p ->
                        async { ContributionSender.send(SettingsStore.CONTRIBUTION_URL, p) }
                    }.awaitAll()
                }
                val sent = results.count { it == ContributionSender.Result.SENT }
                Toast.makeText(
                    context,
                    when {
                        sent == payloads.size -> "Sent — thank you!"
                        sent > 0 -> "Sent $sent of ${payloads.size} — thank you!"
                        results.any { it == ContributionSender.Result.RATE_LIMITED } ->
                            "Daily contribution limit reached — try again tomorrow"
                        else -> "Couldn't send — try again later"
                    },
                    Toast.LENGTH_SHORT,
                ).show()
            } finally {
                sendInFlight = false
            }
        }
    }

    private fun buildPayload(pkg: String): String? = ContributionPort.build(
        packageName = pkg,
        displayName = TaughtAppsRepository.taughtApps.value
            .firstOrNull { it.packageName == pkg }?.displayName
            ?: DefaultConfigs.displayName(pkg),
        entries = contributableEntries(pkg),
        appVersionName = runCatching {
            context.packageManager.getPackageInfo(pkg, 0).versionName
        }.getOrNull(),
        skipperkitVersion = BuildConfig.VERSION_NAME,
        locale = Locale.getDefault().language,
        customButtons = contributableCustoms(pkg),
    )

    private fun contributableEntries(pkg: String) = DiscoveryRepository.approvedForPackage(pkg)

    // Bundled curated buttons are already public — never contribute them back.
    private fun contributableCustoms(pkg: String): List<CustomButton> {
        val curatedKeys = DefaultConfigs.forPackage(pkg)?.customButtons?.map { it.key }?.toSet() ?: emptySet()
        return CustomButtonsRepository.forPackage(pkg).filter { it.enabled && it.key !in curatedKeys }
    }

    private companion object {
        const val TAG = "SkipperKit"
        const val MAX_CONTRIBUTE_ALL = 10
    }
}
