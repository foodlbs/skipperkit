package com.skipperkit.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skipperkit.config.RISKY_BUTTON_REGEX

private val SKIP_INTRO_HINT = Regex("(?i)skip.{0,3}(intro|opening)")
private val SKIP_RECAP_HINT = Regex("(?i)skip.{0,3}recap")

/* ── Teach name dialog with risky-label guardrail ──────────────────────── */


private fun guessKind(text: String?): TeachKind = when {
    text == null -> TeachKind.OTHER
    SKIP_INTRO_HINT.containsMatchIn(text) -> TeachKind.SKIP_INTRO
    SKIP_RECAP_HINT.containsMatchIn(text) -> TeachKind.SKIP_RECAP
    else -> TeachKind.OTHER
}

@Composable
fun TeachNameDialog(
    candidate: TeachCandidateUi,
    onConfirm: (TeachKind, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    var kind by remember { mutableStateOf(guessKind(candidate.text)) }
    var name by remember { mutableStateOf(candidate.text ?: "") }
    var riskChecked by remember { mutableStateOf(false) }
    val riskySource = listOfNotNull(
        candidate.text,
        candidate.viewId?.substringAfterLast('/')?.replace('_', ' '),
    ).joinToString(" ")
    val isRisky = RISKY_BUTTON_REGEX.containsMatchIn(riskySource)
    val canConfirm = kind != TeachKind.OTHER || (name.isNotBlank() && (!isRisky || riskChecked))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Name this button") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = kind == TeachKind.SKIP_INTRO,
                        onClick = { kind = TeachKind.SKIP_INTRO },
                        label = { Text("Skip Intro") },
                    )
                    FilterChip(
                        selected = kind == TeachKind.SKIP_RECAP,
                        onClick = { kind = TeachKind.SKIP_RECAP },
                        label = { Text("Skip Recap") },
                    )
                    FilterChip(
                        selected = kind == TeachKind.OTHER,
                        onClick = { kind = TeachKind.OTHER },
                        label = { Text("Other") },
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (kind == TeachKind.OTHER) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 50) name = it },
                        label = { Text("Button name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (isRisky) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "This looks like it could be a payment, confirmation, or destructive button. " +
                                "SkipperKit would tap it automatically every time it appears.",
                            color = cs.error,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Checkbox(
                                checked = riskChecked,
                                onCheckedChange = { riskChecked = it },
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("I understand the risk", color = cs.onSurface, fontSize = 13.sp)
                        }
                    }
                } else {
                    Text(
                        "Will be tapped by this app's Skip toggle — and you can send it to the project so everyone benefits.",
                        color = cs.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(kind, name.trim()) }, enabled = canConfirm) {
                Text("Confirm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
