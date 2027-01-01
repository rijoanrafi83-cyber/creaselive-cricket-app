package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CricketMatch
import com.example.data.model.CricketTournament
import com.example.data.model.MatchFormat
import com.example.data.model.MatchStatus
import com.example.data.model.TeamColorOption
import com.example.data.model.TossDecision
import com.example.data.model.TournamentCodec
import com.example.data.model.TournamentFixture
import com.example.data.model.TournamentTeam
import com.example.domain.DlsAndSeries
import java.util.UUID

private data class EditableTeamDraft(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String = "",
    val code: String = "",
    val colorHex: String = "",
    val playersText: String = ""
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateTournamentDialog(
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        format: MatchFormat,
        totalOvers: Int,
        maxOversPerBowler: Int,
        venue: String,
        drsPerTeam: Int,
        doubleRoundRobin: Boolean,
        teams: List<TournamentTeam>
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var format by remember { mutableStateOf(MatchFormat.T20I) }
    var oversText by remember { mutableStateOf("20") }
    var maxBowlerText by remember { mutableStateOf("4") }
    var venue by remember { mutableStateOf("") }
    var drsText by remember { mutableStateOf("2") }
    var doubleRoundRobin by remember { mutableStateOf(false) }
    var attempted by remember { mutableStateOf(false) }

    val teamDrafts = remember {
        mutableStateListOf(
            EditableTeamDraft(name = "", code = "", colorHex = TeamColorOption.PALETTE.getOrNull(0)?.hex.orEmpty()),
            EditableTeamDraft(name = "", code = "", colorHex = TeamColorOption.PALETTE.getOrNull(1)?.hex.orEmpty()),
            EditableTeamDraft(name = "", code = "", colorHex = TeamColorOption.PALETTE.getOrNull(2)?.hex.orEmpty()),
            EditableTeamDraft(name = "", code = "", colorHex = TeamColorOption.PALETTE.getOrNull(3)?.hex.orEmpty())
        )
    }

    fun setTeamCount(target: Int) {
        val safe = target.coerceIn(2, 12)
        while (teamDrafts.size < safe) {
            val paletteHex = TeamColorOption.PALETTE.getOrNull(teamDrafts.size % TeamColorOption.PALETTE.size)?.hex.orEmpty()
            teamDrafts.add(EditableTeamDraft(colorHex = paletteHex))
        }
        while (teamDrafts.size > safe) {
            teamDrafts.removeAt(teamDrafts.lastIndex)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Create Tournament", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("create_tournament_close_btn")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tournament Name *") },
                    placeholder = { Text("e.g. Dhaka Premier Cup 2026") },
                    isError = attempted && name.isBlank(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tournament_name_input")
                )

                Text("Format & Rules", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(MatchFormat.T20I, MatchFormat.ODI, MatchFormat.CUSTOM).forEach { fmt ->
                        FilterChip(
                            selected = format == fmt,
                            onClick = {
                                format = fmt
                                oversText = fmt.defaultOvers.toString()
                                maxBowlerText = fmt.defaultMaxPerBowler.toString()
                            },
                            label = { Text(fmt.label) }
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = oversText,
                        onValueChange = { oversText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Overs") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxBowlerText,
                        onValueChange = { maxBowlerText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Max/Bowler") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = drsText,
                        onValueChange = { drsText = it.filter(Char::isDigit).take(1) },
                        label = { Text("DRS") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.8f)
                    )
                }

                OutlinedTextField(
                    value = venue,
                    onValueChange = { venue = it },
                    label = { Text("Default Venue") },
                    placeholder = { Text("Stadium name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Double Round-Robin", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("Each team plays every other team twice", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = doubleRoundRobin, onCheckedChange = { doubleRoundRobin = it })
                    }
                }

                HorizontalDivider()

                // Team Count selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Teams (${teamDrafts.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = { setTeamCount(teamDrafts.size + 1) },
                            enabled = teamDrafts.size < 12,
                            modifier = Modifier.testTag("tournament_add_team_btn")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Team")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(2, 3, 4, 5, 6, 8).forEach { count ->
                            FilterChip(
                                selected = teamDrafts.size == count,
                                onClick = { setTeamCount(count) },
                                label = { Text("$count Teams") },
                                modifier = Modifier.testTag("tournament_count_$count")
                            )
                        }
                    }
                }

                // Per-team editor cards
                teamDrafts.forEachIndexed { idx, draft ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Team ${idx + 1}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                if (teamDrafts.size > 2) {
                                    IconButton(
                                        onClick = { teamDrafts.removeAt(idx) },
                                        modifier = Modifier.testTag("tournament_remove_team_$idx")
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove team ${idx + 1}", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = draft.name,
                                    onValueChange = { teamDrafts[idx] = draft.copy(name = it) },
                                    label = { Text("Team Name *") },
                                    isError = attempted && draft.name.isBlank(),
                                    singleLine = true,
                                    modifier = Modifier.weight(1.7f).testTag("tournament_team_name_$idx")
                                )
                                OutlinedTextField(
                                    value = draft.code,
                                    onValueChange = { teamDrafts[idx] = draft.copy(code = it.uppercase().take(5)) },
                                    label = { Text("Code") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.9f)
                                )
                            }
                            OutlinedTextField(
                                value = draft.playersText,
                                onValueChange = { teamDrafts[idx] = draft.copy(playersText = it) },
                                label = { Text("Players (comma-separated)") },
                                placeholder = { Text("e.g. Player 1, Player 2, Player 3") },
                                minLines = 1,
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth().testTag("tournament_team_players_$idx")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TeamColorOption.PALETTE.forEach { opt ->
                                    val parsed = DlsAndSeries.parseColorHexOrNull(opt.hex) ?: 0xFF0F6E56L
                                    val selected = draft.colorHex.equals(opt.hex, ignoreCase = true)
                                    FilterChip(
                                        selected = selected,
                                        onClick = { teamDrafts[idx] = draft.copy(colorHex = if (selected) "" else opt.hex) },
                                        label = {
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .background(Color(parsed), CircleShape)
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                val validCount = teamDrafts.count { it.name.isNotBlank() }
                if (attempted && validCount < 2) {
                    Text(
                        "Enter at least 2 team names to create the tournament.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            attempted = true
                            val builtTeams = teamDrafts.mapNotNull { d ->
                                val cleanName = d.name.trim()
                                if (cleanName.isBlank()) return@mapNotNull null
                                val cleanPlayers = d.playersText.split(",", "\n")
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }
                                    .distinct()
                                TournamentTeam(
                                    id = d.id,
                                    name = cleanName,
                                    code = d.code.trim().uppercase().ifBlank { cleanName.take(3).uppercase() },
                                    colorHex = d.colorHex,
                                    players = cleanPlayers
                                )
                            }
                            if (name.isBlank() || builtTeams.size < 2) return@Button
                            onCreate(
                                name.trim(),
                                format,
                                oversText.toIntOrNull()?.coerceIn(1, 200) ?: format.defaultOvers,
                                maxBowlerText.toIntOrNull()?.coerceIn(1, 100) ?: format.defaultMaxPerBowler,
                                venue.trim().ifBlank { "Stadium" },
                                drsText.toIntOrNull()?.coerceIn(0, 10) ?: 2,
                                doubleRoundRobin,
                                builtTeams
                            )
                        },
                        modifier = Modifier.weight(1.4f).testTag("confirm_create_tournament_btn")
                    ) {
                        Text("Start Tournament")
                    }
                }
            }
        }
    }
}

@Composable
fun TournamentHubDialog(
    tournament: CricketTournament,
    allMatches: List<CricketMatch>,
    onDismiss: () -> Unit,
    onSaveTournament: (CricketTournament) -> Unit,
    onDeleteTournament: (String) -> Unit,
    onStartFixture: (CricketTournament, TournamentFixture) -> Unit,
    onOpenMatch: (String) -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0=Fixtures, 1=Points, 2=Teams
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddFixture by remember { mutableStateOf(false) }

    val standings = remember(tournament, allMatches) {
        TournamentCodec.computeStandings(tournament, allMatches)
    }
    val matchesById = remember(allMatches) { allMatches.associateBy { it.id } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Text(tournament.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            "${tournament.formatEnum.label} • ${tournament.totalOvers} ov • ${tournament.teams.size} teams • ${standings.completedMatches}/${standings.totalMatches} done",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row {
                        IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.testTag("tournament_delete_btn")) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete tournament", tint = MaterialTheme.colorScheme.error)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("tournament_hub_close_btn")) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close tournament hub")
                        }
                    }
                }

                // Segmented tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Fixtures", "Points Table", "Teams").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = activeTab == idx,
                            onClick = { activeTab = idx },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("tournament_tab_$idx")
                        )
                    }
                }

                when (activeTab) {
                    0 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Schedule (${tournament.fixtures.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            TextButton(
                                onClick = { showAddFixture = true },
                                modifier = Modifier.testTag("tournament_add_fixture_btn")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Knockout / Match")
                            }
                        }
                        tournament.fixtures.forEach { fx ->
                            val tA = tournament.teamById(fx.teamAId)
                            val tB = tournament.teamById(fx.teamBId)
                            val linkedMatch = fx.matchId.takeIf(String::isNotBlank)?.let { matchesById[it] }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            "M${fx.matchNumber} • ${fx.roundLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            "${tA?.code ?: "TBA"} vs ${tB?.code ?: "TBA"}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (linkedMatch != null) {
                                            val scoreLine = when (linkedMatch.statusEnum) {
                                                MatchStatus.COMPLETED -> linkedMatch.resultText.ifBlank { "Completed" }
                                                else -> "${linkedMatch.snapshot.activeInnings.battingCode} ${linkedMatch.snapshot.activeInnings.runs}/${linkedMatch.snapshot.activeInnings.wickets} (${linkedMatch.snapshot.activeInnings.oversText})"
                                            }
                                            Text(
                                                scoreLine,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (linkedMatch != null) {
                                        OutlinedButton(
                                            onClick = { onOpenMatch(linkedMatch.id) },
                                            modifier = Modifier.testTag("fixture_open_${fx.id}")
                                        ) {
                                            Text(if (linkedMatch.statusEnum == MatchStatus.COMPLETED) "Summary" else "Score Live")
                                        }
                                    } else if (tA != null && tB != null) {
                                        Button(
                                            onClick = { onStartFixture(tournament, fx) },
                                            modifier = Modifier.testTag("fixture_start_${fx.id}")
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Start")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        Text(
                            "2 pts Win  •  1 pt Tie / No Result  •  ICC NRR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        PointsTableContent(standings = standings)
                    }

                    2 -> {
                        tournament.teams.forEach { team ->
                            var newPlayerName by remember(team.id) { mutableStateOf("") }
                            val badgeColor = DlsAndSeries.parseColorHexOrNull(team.colorHex)?.let { Color(it) }
                                ?: MaterialTheme.colorScheme.primary
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(modifier = Modifier.size(12.dp).background(badgeColor, CircleShape))
                                        Text("${team.name} (${team.code})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.weight(1f))
                                        Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("${team.players.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (team.players.isEmpty()) {
                                        Text("No players added yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            team.players.forEach { p ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(p, style = MaterialTheme.typography.bodySmall)
                                                    IconButton(
                                                        onClick = {
                                                            val updatedTeams = tournament.teams.map {
                                                                if (it.id == team.id) it.copy(players = it.players.filterNot { x -> x == p }) else it
                                                            }
                                                            onSaveTournament(tournament.copy(teams = updatedTeams, updatedAtMillis = System.currentTimeMillis()))
                                                        }
                                                    ) {
                                                        Icon(Icons.Rounded.Close, contentDescription = "Remove $p", modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(
                                            value = newPlayerName,
                                            onValueChange = { newPlayerName = it },
                                            label = { Text("Add player") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = {
                                                val clean = newPlayerName.trim()
                                                if (clean.isBlank()) return@Button
                                                val updatedTeams = tournament.teams.map {
                                                    if (it.id == team.id) it.copy(players = (it.players + clean).distinct()) else it
                                                }
                                                newPlayerName = ""
                                                onSaveTournament(tournament.copy(teams = updatedTeams, updatedAtMillis = System.currentTimeMillis()))
                                            }
                                        ) {
                                            Text("Add")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Tournament?") },
            text = { Text("This deletes \"${tournament.name}\" schedule and team list. Already-played match scorecards remain safe in Matches.") },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteTournament(tournament.id)
                        onDismiss()
                    }
                ) { Text("Delete") }
            }
        )
    }

    if (showAddFixture && tournament.teams.size >= 2) {
        var roundLabel by remember { mutableStateOf("Final") }
        var teamAId by remember { mutableStateOf(tournament.teams[0].id) }
        var teamBId by remember { mutableStateOf(tournament.teams[1].id) }
        AlertDialog(
            onDismissRequest = { showAddFixture = false },
            title = { Text("Add Fixture") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = roundLabel,
                        onValueChange = { roundLabel = it },
                        label = { Text("Round Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Team A", style = MaterialTheme.typography.labelSmall)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tournament.teams.forEach { t ->
                            FilterChip(selected = teamAId == t.id, onClick = { teamAId = t.id }, label = { Text(t.code) })
                        }
                    }
                    Text("Team B", style = MaterialTheme.typography.labelSmall)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tournament.teams.forEach { t ->
                            FilterChip(selected = teamBId == t.id, onClick = { teamBId = t.id }, label = { Text(t.code) })
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showAddFixture = false }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    enabled = teamAId != teamBId,
                    onClick = {
                        val nextNum = (tournament.fixtures.maxOfOrNull { it.matchNumber } ?: 0) + 1
                        val fx = TournamentFixture(
                            id = "fx_${nextNum}_${UUID.randomUUID().toString().take(4)}",
                            roundLabel = roundLabel.trim().ifBlank { "Knockout" },
                            matchNumber = nextNum,
                            teamAId = teamAId,
                            teamBId = teamBId
                        )
                        showAddFixture = false
                        onSaveTournament(tournament.copy(fixtures = tournament.fixtures + fx, updatedAtMillis = System.currentTimeMillis()))
                    }
                ) { Text("Add") }
            }
        )
    }
}

@Composable
fun StartTournamentFixtureDialog(
    tournament: CricketTournament,
    fixture: TournamentFixture,
    onDismiss: () -> Unit,
    onStart: (
        tossWinner: String,
        tossDecision: TossDecision,
        opener1: String,
        opener2: String,
        openingBowler: String,
        pitch: String,
        umpires: String
    ) -> Unit
) {
    val teamA = tournament.teamById(fixture.teamAId) ?: return
    val teamB = tournament.teamById(fixture.teamBId) ?: return

    var tossWinnerIsA by remember { mutableStateOf(true) }
    var tossDecision by remember { mutableStateOf(TossDecision.BAT) }
    val battingFirstIsA = (tossWinnerIsA && tossDecision == TossDecision.BAT) || (!tossWinnerIsA && tossDecision == TossDecision.BOWL)
    val battingSquad = if (battingFirstIsA) teamA.players else teamB.players
    val bowlingSquad = if (battingFirstIsA) teamB.players else teamA.players

    var opener1 by remember { mutableStateOf("") }
    var opener2 by remember { mutableStateOf("") }
    var bowler by remember { mutableStateOf("") }
    var pitch by remember { mutableStateOf("") }
    var umpires by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.SportsCricket, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("${teamA.code} vs ${teamB.code}")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "${tournament.name} • M${fixture.matchNumber} (${fixture.roundLabel})\n${tournament.formatEnum.label} • ${tournament.totalOvers} ov • ${tournament.venue}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("Toss Winner", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tossWinnerIsA, onClick = { tossWinnerIsA = true }, label = { Text(teamA.code) })
                    FilterChip(selected = !tossWinnerIsA, onClick = { tossWinnerIsA = false }, label = { Text(teamB.code) })
                }

                Text("Decision", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tossDecision == TossDecision.BAT, onClick = { tossDecision = TossDecision.BAT }, label = { Text("Bat First") })
                    FilterChip(selected = tossDecision == TossDecision.BOWL, onClick = { tossDecision = TossDecision.BOWL }, label = { Text("Bowl First") })
                }

                if (battingSquad.isNotEmpty()) {
                    Text("Tap Openers (${if (battingFirstIsA) teamA.code else teamB.code})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        battingSquad.forEach { p ->
                            FilterChip(
                                selected = opener1 == p || opener2 == p,
                                onClick = {
                                    when {
                                        opener1 == p -> opener1 = ""
                                        opener2 == p -> opener2 = ""
                                        opener1.isBlank() -> opener1 = p
                                        opener2.isBlank() -> opener2 = p
                                        else -> opener1 = p
                                    }
                                },
                                label = { Text(p, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                OutlinedTextField(value = opener1, onValueChange = { opener1 = it }, label = { Text("Striker") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = opener2, onValueChange = { opener2 = it }, label = { Text("Non-striker") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                if (bowlingSquad.isNotEmpty()) {
                    Text("Tap Opening Bowler (${if (battingFirstIsA) teamB.code else teamA.code})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        bowlingSquad.reversed().forEach { bw ->
                            FilterChip(selected = bowler == bw, onClick = { bowler = bw }, label = { Text(bw, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
                OutlinedTextField(value = bowler, onValueChange = { bowler = it }, label = { Text("Opening Bowler") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pitch, onValueChange = { pitch = it }, label = { Text("Pitch (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = umpires, onValueChange = { umpires = it }, label = { Text("Umpires (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = {
                    val winner = if (tossWinnerIsA) teamA.name else teamB.name
                    onStart(winner, tossDecision, opener1.trim(), opener2.trim(), bowler.trim(), pitch.trim().ifBlank { "Balanced Track" }, umpires.trim())
                },
                modifier = Modifier.testTag("confirm_start_fixture_btn")
            ) {
                Text("Start Match")
            }
        }
    )
}
