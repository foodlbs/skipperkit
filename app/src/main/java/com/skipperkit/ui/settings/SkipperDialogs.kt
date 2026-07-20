package com.skipperkit.ui.settings

import com.skipperkit.config.RISKY_BUTTON_REGEX
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ContributionConsentDialog(payload: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share with the project?") },
        text = {
            Column {
                Text(
                    "This sends exactly the following to the SkipperKit project, where it " +
                        "becomes a public pull request a maintainer reviews:",
                    color = cs.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 17.sp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    payload,
                    color = cs.onSurface, fontSize = 11.sp, lineHeight = 15.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .verticalScroll(rememberScrollState())
                        .background(cs.surfaceContainerHighest, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                )
                Spacer(Modifier.height(6.dp))
                Text("You won't be asked again.", color = cs.onSurfaceVariant, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Send") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/* ── Custom button row with inline Remove ──────────────────────────────── */

@Composable
internal fun CustomButtonRow(
    button: CustomButtonUi,
    subActive: Boolean,
    onToggle: (Boolean) -> Unit,
    onRemove: () -> Unit,
    contentDescription: String,
) {
    val cs = MaterialTheme.colorScheme
    var showConfirm by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .alpha(if (subActive) 1f else 0.45f),
        ) {
            Text(button.name, color = cs.onSurface, fontSize = 15.sp)
            Text(
                if (button.isCurated) "Built-in — off by default" else "Custom button",
                color = cs.onSurfaceVariant, fontSize = 12.5.sp, lineHeight = 16.sp,
            )
        }
        // Curated (bundled) buttons can't be removed, only toggled.
        if (!button.isCurated) {
            TextButton(onClick = { showConfirm = true }) { Text("Remove") }
        }
        Spacer(Modifier.width(4.dp))
        SkipperSwitch(checked = button.enabled, enabled = subActive, onCheckedChange = onToggle, contentDescription = contentDescription)
    }
    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Remove '${button.name}'?") },
            confirmButton = {
                TextButton(onClick = { showConfirm = false; onRemove() }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
internal fun ImportAppDialog(
    onImport: (String) -> Boolean,
    onClose: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    // Saveable so a rotation mid-paste doesn't wipe the pasted JSON.
    var text by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Import a shared app") },
        text = {
            Column {
                Text(
                    "Paste a configuration another SkipperKit user shared. It can only " +
                        "add skip buttons for the one app it names — you can remove it anytime.",
                    color = cs.onSurfaceVariant,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; error = false },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "That doesn't look like a shared SkipperKit app.",
                        color = cs.error,
                        fontSize = 12.5.sp,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (onImport(text)) onClose() else error = true }) {
                Text("Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onClose) { Text("Cancel") }
        },
    )
}
