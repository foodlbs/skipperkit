package com.skipperkit.ui.settings

import com.skipperkit.settings.AppFeature
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap

/* ── Per-app card ──────────────────────────────────────────────────────── */

@Composable
internal fun AppCard(
    app: AppUiState,
    masterEnabled: Boolean,
    callbacks: AppCardCallbacks = AppCardCallbacks(),
    teachActive: Boolean = false,
    teachCandidates: List<TeachCandidateUi> = emptyList(),
    // Teach-session actions the card renders but that act on screen-level state.
    onTeachCancel: () -> Unit = {},
    onTeachPick: (candidateKey: String) -> Unit = {},
) {
    val cs = MaterialTheme.colorScheme
    val subActive = masterEnabled && app.enabled
    val hasRows = app.skipIntroSupported || app.skipRecapSupported || app.customButtons.isNotEmpty()
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        // Header: brand mark + name + per-app enable switch
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 2.dp),
        ) {
            BrandMark(app)
            Spacer(Modifier.width(14.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .alpha(if (masterEnabled) 1f else 0.55f),
            ) {
                Text(app.displayName, color = cs.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text(
                    if (app.enabled) "Active" else "Off",
                    color = cs.onSurfaceVariant,
                    fontSize = 12.5.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            SkipperSwitch(
                checked = app.enabled,
                enabled = masterEnabled,
                onCheckedChange = { callbacks.onEnabledToggle(app.packageName, it) },
                contentDescription = "Enable ${app.displayName}",
            )
        }

        // Action strip: its own row, so a long app name and 1-4 actions never
        // fight for header width (inline they crushed the name column).
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 10.dp, end = 10.dp),
        ) {
            if (teachActive) {
                TextButton(onClick = onTeachCancel) {
                    Text("Cancel teaching")
                }
            } else {
                TextButton(onClick = { callbacks.onTeach(app.packageName) }) {
                    Text("Teach")
                }
            }
            if (app.contributable) {
                TextButton(onClick = { callbacks.onContribute(app.packageName) }) {
                    Text("Contribute")
                }
            }
            if (app.removable) {
                TextButton(onClick = { callbacks.onExport(app.packageName) }) {
                    Text("Share")
                }
                TextButton(onClick = { callbacks.onRemove(app.packageName) }) {
                    Text("Remove")
                }
            }
        }

        // Inline teach section — shown inside the card when this app is being taught.
        if (teachActive) {
            TeachSection(
                displayName = app.displayName,
                candidates = teachCandidates,
                onPick = onTeachPick,
            )
        }

        // Sub-toggles: only shown when there is something to display.
        if (hasRows) {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 6.dp)) {
                HorizontalDivider(color = cs.outlineVariant)
                if (app.skipIntroSupported) {
                    FeatureRow(
                        title = "Skip Intro",
                        subtitle = "Tap the intro skip button",
                        checked = app.skipIntro,
                        enabled = subActive,
                        onCheckedChange = { callbacks.onFeatureToggle(app.packageName, AppFeature.SKIP_INTRO, it) },
                        contentDescription = "Skip Intro for ${app.displayName}",
                    )
                }
                if (app.skipRecapSupported) {
                    FeatureRow(
                        title = "Skip Recap",
                        subtitle = "Tap \"Skip recap\" when shown",
                        checked = app.skipRecap,
                        enabled = subActive,
                        onCheckedChange = { callbacks.onFeatureToggle(app.packageName, AppFeature.SKIP_RECAP, it) },
                        contentDescription = "Skip Recap for ${app.displayName}",
                    )
                }
                if (app.autoNextSupported || app.skipIntroSupported || app.skipRecapSupported) {
                    FeatureRow(
                        title = "Auto-play Next Episode",
                        subtitle = if (app.autoNextSupported) {
                            "Hit \"Next episode\" automatically"
                        } else {
                            "Not available in this app"
                        },
                        checked = app.autoNext && app.autoNextSupported,
                        enabled = subActive && app.autoNextSupported,
                        onCheckedChange = { callbacks.onFeatureToggle(app.packageName, AppFeature.AUTO_NEXT, it) },
                        contentDescription = "Auto-play Next Episode for ${app.displayName}",
                    )
                }
                for (button in app.customButtons) {
                    CustomButtonRow(
                        button = button,
                        subActive = subActive,
                        onToggle = { callbacks.onCustomButtonToggle(app.packageName, button.key, it) },
                        onRemove = { callbacks.onCustomButtonRemove(app.packageName, button.key) },
                        contentDescription = "Enable ${button.name} for ${app.displayName}",
                    )
                }
            }
        } else {
            Spacer(Modifier.height(6.dp))
        }
    }
}

/* ── Teach-mode inline section (rendered inside the app's own card) ──────── */

@Composable
private fun TeachSection(
    displayName: String,
    candidates: List<TeachCandidateUi>,
    onPick: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 8.dp)) {
        if (candidates.isEmpty()) {
            Text(
                "Open $displayName and reach the screen with the button you want — " +
                    "SkipperKit is collecting what it sees. Come back here to pick.",
                color = cs.onSurfaceVariant,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
            )
        } else {
            Text(
                "Pick the button to automate:",
                color = cs.onSurfaceVariant,
                fontSize = 12.5.sp,
            )
            Spacer(Modifier.height(4.dp))
            for (candidate in candidates) {
                val primaryLabel = candidate.text ?: candidate.viewId ?: "?"
                val secondaryLabel = if (candidate.text != null && candidate.viewId != null) candidate.viewId else null
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(candidate.key) }
                        .padding(vertical = 12.dp),
                ) {
                    Text(
                        primaryLabel,
                        color = cs.onSurface,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (secondaryLabel != null) {
                        Text(
                            secondaryLabel,
                            color = cs.onSurfaceVariant,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentDescription: String,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .alpha(if (enabled) 1f else 0.45f),
        ) {
            Text(title, color = cs.onSurface, fontSize = 15.sp)
            Text(subtitle, color = cs.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(14.dp))
        SkipperSwitch(checked = checked, enabled = enabled, onCheckedChange = onCheckedChange, contentDescription = contentDescription)
    }
}

/*
 * Brand mark — shows each app's REAL launcher icon, loaded at runtime from
 * PackageManager. Nothing is bundled and no logo is recreated, so there are no
 * trademark/asset concerns: it's simply the icon the streaming app ships with.
 * Falls back to a branded letter tile when the app isn't installed or in
 * @Preview (where the sample package names don't resolve).
 */
@Composable
private fun BrandMark(app: AppUiState) {
    val cs = MaterialTheme.colorScheme
    val (color, letter) = Brand.accentFor(app.packageName, app.displayName)
    val context = LocalContext.current
    val icon: ImageBitmap? = remember(app.packageName) {
        runCatching {
            // Explicit size: adaptive icons can report no intrinsic size, which
            // makes the no-arg toBitmap() throw.
            context.packageManager
                .getApplicationIcon(app.packageName)
                .toBitmap(width = 96, height = 96)
                .asImageBitmap()
        }.getOrNull()
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(cs.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = app.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(color),
            )
            Text(letter.toString(), color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/* ── Brand accent used by BrandMark's letter-tile fallback ─────────────── */

internal object Brand {
    val Netflix = Color(0xFFE50914)
    val Prime = Color(0xFF00A8E1)
    val Disney = Color(0xFF1F4FE0)
    val Crunchyroll = Color(0xFFF47521)
    val HboMax = Color(0xFF991EFF)
    val Hulu = Color(0xFF1CE783)
    val Paramount = Color(0xFF0064FF)
    val Peacock = Color(0xFFFFC900)
    val AppleTv = Color(0xFFD7D9DC)

    fun accentFor(packageName: String, displayName: String): Pair<Color, Char> =
        when (packageName) {
            "com.netflix.mediaclient" -> Netflix to 'N'
            "com.amazon.avod.thirdpartyclient" -> Prime to 'P'
            "com.disney.disneyplus" -> Disney to 'D'
            "com.crunchyroll.crunchyroid" -> Crunchyroll to 'C'
            "com.wbd.stream" -> HboMax to 'M'
            "com.hulu.plus" -> Hulu to 'H'
            "com.cbs.app" -> Paramount to 'P'
            "com.peacocktv.peacockandroid" -> Peacock to 'P'
            "com.apple.atve.androidtv.appletv" -> AppleTv to 'A'
            else -> Color(0xFF8E9099) to (displayName.firstOrNull() ?: '?')
        }
}
