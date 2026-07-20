package com.skipperkit.ui.settings

import com.skipperkit.config.CustomButton
import com.skipperkit.config.SkipTarget
import com.skipperkit.discovery.DiscoveredEntry
import com.skipperkit.discovery.DiscoveryRepository
import com.skipperkit.settings.CustomButtonsRepository
import com.skipperkit.teach.TeachCandidate
import com.skipperkit.teach.TeachModeRepository

/**
 * Orchestrates the outcome of a teach-mode pick + name dialog, so SettingsRoute
 * doesn't embed the domain logic inside a Composable lambda. The caller keeps the
 * UI state (clearing the pick key); this handles the repositories.
 */
internal class TeachPickCoordinator(private val onOfferForContribution: (String) -> Unit) {
    fun handleConfirm(
        kind: TeachKind,
        name: String,
        candidate: TeachCandidate,
        packageName: String,
    ) {
        when (kind) {
            TeachKind.OTHER -> CustomButtonsRepository.add(
                packageName,
                CustomButton(
                    key = candidate.key,
                    name = name,
                    viewIds = listOfNotNull(candidate.viewId),
                    labels = if (candidate.viewId == null) listOfNotNull(candidate.text) else emptyList(),
                ),
            )
            else -> {
                val target = if (kind == TeachKind.SKIP_INTRO) SkipTarget.SKIP_INTRO else SkipTarget.SKIP_RECAP
                DiscoveryRepository.addApproved(
                    listOf(
                        DiscoveredEntry(
                            packageName = packageName,
                            target = target,
                            viewId = candidate.viewId,
                            label = if (candidate.viewId == null) candidate.text else null,
                        ),
                    ),
                )
                // Taught a shareable skip button — offer to send it upstream.
                onOfferForContribution(packageName)
            }
        }
        TeachModeRepository.disarm()
    }
}
