package com.skipperkit.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.GppGood
import androidx.compose.material.icons.outlined.GppMaybe
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ── Status card — the most prominent element. Three visual states. ─────── */

@Composable
internal fun StatusCard(
    service: ServiceStatus,
    onOpenAccessibilitySettings: () -> Unit,
) {
    val isOn = service.enabledInSystem && service.running
    if (!isOn) ServiceOffCard(onOpenAccessibilitySettings) else ServiceOnCard(service)
}

@Composable
private fun ServiceOffCard(onOpenAccessibilitySettings: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    ElevatedCard(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = cs.errorContainer),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusGlyph(
                    icon = Icons.Outlined.GppMaybe,
                    tint = cs.error,
                    container = Color.Black.copy(alpha = 0.22f),
                )
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(
                        "SERVICE OFF",
                        color = cs.error,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    )
                    Text(
                        "Not running",
                        color = cs.onErrorContainer,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                "SkipperKit needs the accessibility service to work. " +
                    "It can't be turned on automatically.",
                color = cs.onErrorContainer,
                fontSize = 15.sp,
                lineHeight = 21.sp,
            )

            Spacer(Modifier.height(18.dp))
            FilledTonalButton(
                onClick = onOpenAccessibilitySettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = cs.error,
                    contentColor = cs.errorContainer,
                ),
            ) {
                Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("Open Accessibility settings", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(16.dp))
            Row {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = null,
                    tint = cs.onErrorContainer.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Some phones require enabling Restricted settings first before the toggle becomes available.",
                    color = cs.onErrorContainer.copy(alpha = 0.85f),
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                )
            }
        }
    }
}

@Composable
private fun ServiceOnCard(service: ServiceStatus) {
    val sem = LocalSkipperSemanticColors.current
    ElevatedCard(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = sem.successContainer),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusGlyph(
                    icon = Icons.Outlined.GppGood,
                    tint = sem.success,
                    container = Color.Black.copy(alpha = 0.18f),
                )
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(
                        "SERVICE ACTIVE",
                        color = sem.success,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    )
                    Text(
                        "Running & protected",
                        color = sem.onSuccessContainer,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            // Subtle health line — healthy vs. "no events" warning.
            val healthy = service.healthy
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = if (healthy) Color.Black.copy(alpha = 0.16f) else sem.warningContainer,
                        shape = RoundedCornerShape(16.dp),
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Icon(
                    imageVector = if (healthy) Icons.Outlined.Bolt else Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = if (healthy) sem.success else sem.warning,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (healthy) {
                        "Last activity: ${service.lastActivityText ?: "—"}"
                    } else {
                        "No events seen — open a supported app to test."
                    },
                    color = if (healthy) sem.onSuccessContainer else sem.onWarningContainer,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                )
            }
        }
    }
}

@Composable
private fun StatusGlyph(
    icon: ImageVector,
    tint: Color,
    container: Color,
) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .background(container, RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
    }
}
