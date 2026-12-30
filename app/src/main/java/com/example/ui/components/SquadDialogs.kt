package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CricketMatch
import com.example.domain.CricketEngine
import com.example.ui.localization.LocalAppStrings

/**
 * Reusable optional player list editor supporting single or comma-separated add,
 * inline rename, removal, and clearing.
 */
@Composable
fun TeamSquadEditor(
    teamLabel: String,
    players: List<String>,
    onPlayersChange: (List<String>) -> Unit,
    onRename: ((oldName: String, newName: String) -> Unit)? = null,
    testTagPrefix: String = "squad",
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val dialogs = strings.dialogs
    var input by remember { mutableStateOf("") }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var editingText by remember { mutableStateOf("") }

    fun addFromInput() {
        val parts = input.split(",", "\n", "،")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (parts.isEmpty()) return
        var updated = players
        parts.forEach { name ->
            updated = CricketEngine.appendPlayerIfMissing(updated, name)
        }
        onPlayersChange(updated)
        input = ""
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Group,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "$teamLabel (${dialogs.playersCountFormat.replace("{count}", players.size.toString())})",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (players.isNotEmpty()) {
                TextButton(
                    onClick = { onPlayersChange(emptyList()) },
                    modifier = Modifier.testTag("${testTagPrefix}_clear_button")
                ) {
                    Text(dialogs.clearSquadButton, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text(dialogs.addPlayerLabel) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("${testTagPrefix}_add_input")
            )
            FilledTonalButton(
                onClick = ::addFromInput,
                enabled = input.isNotBlank(),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("${testTagPrefix}_add_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = dialogs.addPlayerButton, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(dialogs.addPlayerButton, style = MaterialTheme.typography.labelMedium)
            }
        }

        if (players.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = dialogs.noSquadPlayersYet,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                players.forEachIndexed { index, playerName ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${index + 1}.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(24.dp)
                            )
                            Text(
                                text = playerName,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    editingIndex = index
                                    editingText = playerName
                                },
                                modifier = Modifier.testTag("${testTagPrefix}_edit_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "${dialogs.editActionLabel} $playerName",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    onPlayersChange(players.filterIndexed { i, _ -> i != index })
                                },
                                modifier = Modifier.testTag("${testTagPrefix}_remove_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "${dialogs.removeActionLabel} $playerName",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val targetIdx = editingIndex
    if (targetIdx != null && targetIdx in players.indices) {
        val originalName = players[targetIdx]
        val trimmedEdit = editingText.trim()
        val isDuplicate = trimmedEdit.isNotEmpty() &&
            players.indices.any { it != targetIdx && players[it].equals(trimmedEdit, ignoreCase = true) }

        AlertDialog(
            onDismissRequest = { editingIndex = null },
            title = { Text(dialogs.editPlayerNameTitle, style = MaterialTheme.typography.headlineSmall) },
            text = {
                OutlinedTextField(
                    value = editingText,
                    onValueChange = { editingText = it },
                    label = { Text(originalName) },
                    isError = isDuplicate,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${testTagPrefix}_rename_input")
                )
            },
            dismissButton = {
                TextButton(onClick = { editingIndex = null }) { Text(strings.cancel) }
            },
            confirmButton = {
                Button(
                    enabled = trimmedEdit.isNotBlank() && !isDuplicate,
                    onClick = {
                        val updated = players.toMutableList()
                        updated[targetIdx] = trimmedEdit
                        onPlayersChange(updated)
                        if (!originalName.equals(trimmedEdit, ignoreCase = true)) {
                            onRename?.invoke(originalName, trimmedEdit)
                        }
                        editingIndex = null
                    },
                    modifier = Modifier.testTag("${testTagPrefix}_rename_confirm_button")
                ) {
                    Text(strings.save)
                }
            }
        )
    }
}

/**
 * Mid-match dialog allowing users to add, edit/rename (updating live scorecard stats),
 * or remove players in either team's squad at any time before match completion.
 */
@Composable
fun ManageSquadsDialog(
    match: CricketMatch,
    onDismiss: () -> Unit,
    onSave: (
        teamASquad: List<String>,
        teamBSquad: List<String>,
        teamARenames: Map<String, String>,
        teamBRenames: Map<String, String>
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    val dialogs = strings.dialogs
    val snap = match.snapshot

    val initialA = remember(match.id, snap.teamASquad, snap.innings1, snap.innings2) {
        val activeBatA = buildList {
            if (snap.innings1.battingTeam.equals(match.teamA, ignoreCase = true)) {
                addAll(snap.innings1.batters.map { it.name })
            } else {
                addAll(snap.innings1.bowlers.map { it.name })
            }
            snap.innings2?.let { i2 ->
                if (i2.battingTeam.equals(match.teamA, ignoreCase = true)) {
                    addAll(i2.batters.map { it.name })
                } else {
                    addAll(i2.bowlers.map { it.name })
                }
            }
        }
        CricketEngine.normalizeSquad(snap.teamASquad + activeBatA)
    }
    val initialB = remember(match.id, snap.teamBSquad, snap.innings1, snap.innings2) {
        val activeBatB = buildList {
            if (snap.innings1.battingTeam.equals(match.teamB, ignoreCase = true)) {
                addAll(snap.innings1.batters.map { it.name })
            } else {
                addAll(snap.innings1.bowlers.map { it.name })
            }
            snap.innings2?.let { i2 ->
                if (i2.battingTeam.equals(match.teamB, ignoreCase = true)) {
                    addAll(i2.batters.map { it.name })
                } else {
                    addAll(i2.bowlers.map { it.name })
                }
            }
        }
        CricketEngine.normalizeSquad(snap.teamBSquad + activeBatB)
    }

    var teamAPlayers by remember(match.id) { mutableStateOf(initialA) }
    var teamBPlayers by remember(match.id) { mutableStateOf(initialB) }
    var editingTeamA by remember { mutableStateOf(true) }
    val renamesA = remember(match.id) { mutableStateMapOf<String, String>() }
    val renamesB = remember(match.id) { mutableStateMapOf<String, String>() }

    fun recordRename(target: MutableMap<String, String>, oldName: String, newName: String) {
        val originalKey = target.entries.firstOrNull { it.value.equals(oldName, ignoreCase = true) }?.key ?: oldName
        target[originalKey] = newName
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(dialogs.manageSquadsTitle, style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = match.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = editingTeamA,
                        onClick = { editingTeamA = true },
                        label = {
                            Text(
                                "${match.teamACode} (${teamAPlayers.size})",
                                fontWeight = if (editingTeamA) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier.testTag("manage_squad_tab_a")
                    )
                    FilterChip(
                        selected = !editingTeamA,
                        onClick = { editingTeamA = false },
                        label = {
                            Text(
                                "${match.teamBCode} (${teamBPlayers.size})",
                                fontWeight = if (!editingTeamA) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier.testTag("manage_squad_tab_b")
                    )
                }

                HorizontalDivider()

                if (editingTeamA) {
                    TeamSquadEditor(
                        teamLabel = match.teamA,
                        players = teamAPlayers,
                        onPlayersChange = { teamAPlayers = it },
                        onRename = { oldN, newN -> recordRename(renamesA, oldN, newN) },
                        testTagPrefix = "manage_squad_a"
                    )
                } else {
                    TeamSquadEditor(
                        teamLabel = match.teamB,
                        players = teamBPlayers,
                        onPlayersChange = { teamBPlayers = it },
                        onRename = { oldN, newN -> recordRename(renamesB, oldN, newN) },
                        testTagPrefix = "manage_squad_b"
                    )
                }

                Spacer(Modifier.height(2.dp))
                Text(
                    text = dialogs.optionalSquadsHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        teamAPlayers,
                        teamBPlayers,
                        renamesA.toMap(),
                        renamesB.toMap()
                    )
                },
                modifier = Modifier.testTag("save_squads_button")
            ) {
                Text(dialogs.saveSquadsButton)
            }
        }
    )
}
