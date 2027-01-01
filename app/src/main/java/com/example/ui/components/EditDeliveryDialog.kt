package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BallEvent
import com.example.data.model.DeliveryInput
import com.example.data.model.ExtraType
import com.example.data.model.WicketType

@Composable
fun EditDeliveryDialog(
    ball: BallEvent,
    onSave: (DeliveryInput) -> Unit,
    onDismiss: () -> Unit
) {
    var runsBat by remember(ball.sequence) { mutableIntStateOf(ball.runsBat.toInt().coerceIn(0, 6)) }
    var extraType by remember(ball.sequence) {
        mutableStateOf(runCatching { ExtraType.valueOf(ball.extraType) }.getOrDefault(ExtraType.NONE))
    }
    var extraRuns by remember(ball.sequence) { mutableIntStateOf(ball.extraRuns.toInt().coerceIn(0, 4)) }
    var isWicket by remember(ball.sequence) { mutableStateOf(ball.wicket) }
    var wicketType by remember(ball.sequence) {
        mutableStateOf(
            WicketType.entries.firstOrNull {
                it.name.equals(ball.wicketType, ignoreCase = true) || it.label.equals(ball.wicketType, ignoreCase = true)
            } ?: WicketType.CAUGHT
        )
    }
    var dismissedName by remember(ball.sequence) { mutableStateOf(ball.dismissedBatter.ifBlank { ball.batterName }) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Edit Ball ${ball.overNumber}.${ball.ballInOver}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("${ball.batterName} • ${ball.bowlerName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close editor")
                    }
                }

                Text("Runs off bat", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0, 1, 2, 3, 4, 6).forEach { r ->
                        FilterChip(
                            selected = runsBat == r,
                            onClick = { runsBat = r },
                            label = { Text("$r") },
                            modifier = Modifier.testTag("edit_ball_run_$r")
                        )
                    }
                }

                Text("Extra type", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExtraType.entries.filter { it != ExtraType.PENALTY }.forEach { ext ->
                        FilterChip(
                            selected = extraType == ext,
                            onClick = {
                                extraType = ext
                                if (ext == ExtraType.NONE) extraRuns = 0
                                else if (ext == ExtraType.BYE || ext == ExtraType.LEG_BYE) {
                                    if (extraRuns < 1) extraRuns = 1
                                    runsBat = 0
                                } else if (ext == ExtraType.WIDE) {
                                    runsBat = 0
                                }
                            },
                            label = { Text(ext.label) }
                        )
                    }
                }

                if (extraType != ExtraType.NONE) {
                    Text("Additional extra runs", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val range = if (extraType == ExtraType.BYE || extraType == ExtraType.LEG_BYE) listOf(1, 2, 3, 4) else listOf(0, 1, 2, 4)
                        range.forEach { er ->
                            FilterChip(
                                selected = extraRuns == er,
                                onClick = { extraRuns = er },
                                label = { Text("$er") }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Wicket on this ball", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Switch(checked = isWicket, onCheckedChange = { isWicket = it }, modifier = Modifier.testTag("edit_ball_wicket_switch"))
                }

                if (isWicket) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(WicketType.CAUGHT, WicketType.BOWLED, WicketType.LBW, WicketType.RUN_OUT, WicketType.STUMPED).forEach { wt ->
                            FilterChip(
                                selected = wicketType == wt,
                                onClick = { wicketType = wt },
                                label = { Text(wt.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = dismissedName,
                        onValueChange = { dismissedName = it },
                        label = { Text("Dismissed batter") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    "Saving recalculates all subsequent balls and stats for this innings automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            onSave(
                                DeliveryInput(
                                    runsBat = if (extraType == ExtraType.WIDE || extraType == ExtraType.BYE || extraType == ExtraType.LEG_BYE) 0 else runsBat,
                                    extraType = extraType,
                                    extraRuns = if (extraType == ExtraType.NONE) 0 else extraRuns,
                                    isWicket = isWicket,
                                    wicketType = wicketType,
                                    dismissedBatterName = dismissedName.trim().ifBlank { ball.batterName }
                                )
                            )
                            onDismiss()
                        },
                        modifier = Modifier.weight(1.2f).testTag("edit_ball_save_btn")
                    ) {
                        Text("Save & Replay")
                    }
                }
            }
        }
    }
}
