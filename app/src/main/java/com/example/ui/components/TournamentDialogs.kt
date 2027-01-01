package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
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
            EditableTeamDraft(colorHex = TeamColorOption.PALETTE.getOrNull(0)?.hex.orEmpty()),
            EditableTeamDraft(colorHex = TeamColorOption.PALETTE.getOrNull(1)?.hex.orEmpty())
        )
    }

    fun setTeamCount(target: Int) {
        val safe = target.coerceIn(0, 16)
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
                        Text("New Tournament", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("create_tournament_close_btn")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                Text(
                    "Set up everything now or create it first and add teams, players, and matches anytime later.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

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
                    label = { Text("Default Venue (optional)") },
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

                // Team Count selector (0 allowed so users can configure later!)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Teams (${teamDrafts.size}) • Optional Now",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = { setTeamCount(teamDrafts.size + 1) },
                            enabled = teamDrafts.size < 16,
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
                        listOf(0, 2, 3, 4, 5, 6, 8).forEach { count ->
                            FilterChip(
                                selected = teamDrafts.size == count,
                                onClick = { setTeamCount(count) },
                                label = { Text(if (count == 0) "Later" else "$count Teams") },
                                modifier = Modifier.testTag("tournament_count_$count")
                            )
                        }
                    }
                }

                if (teamDrafts.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "No teams added yet. You can add teams, players, and schedule matches later inside the tournament hub.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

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
                                IconButton(
                                    onClick = { teamDrafts.removeAt(idx) },
                                    modifier = Modifier.testTag("tournament_remove_team_$idx")
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove team ${idx + 1}", modifier = Modifier.size(18.dp))
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = draft.name,
                                    onValueChange = { teamDrafts[idx] = draft.copy(name = it) },
                                    label = { Text("Team Name") },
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
                                label = { Text("Players (optional, comma-separated)") },
                                placeholder = { Text("Add now or later") },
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

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            attempted = true
                            if (name.isBlank()) return@Button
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
                        Text("Create Tournament")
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
    var activeTab by remember { mutableIntStateOf(0) } // 0=Fixtures, 1=Points, 2=Teams, 3=Settings
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddFixture by remember { mutableStateOf(false) }
    var editingFixture by remember { mutableStateOf<TournamentFixture?>(null) }
    var showAddTeam by remember { mutableStateOf(false) }
    var editingTeam by remember { mutableStateOf<TournamentTeam?>(null) }
    var teamPendingDelete by remember { mutableStateOf<TournamentTeam?>(null) }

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

                // 4-tab bar for fully independent management
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Fixtures", "Points", "Teams", "Settings").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = activeTab == idx,
                            onClick = { activeTab = idx },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            modifier = Modifier.testTag("tournament_tab_$idx")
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
                            Text("Matches (${tournament.fixtures.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (tournament.teams.size >= 2) {
                                    TextButton(
                                        onClick = {
                                            val merged = TournamentCodec.mergeRoundRobinFixtures(
                                                tournament.fixtures,
                                                tournament.teams,
                                                tournament.doubleRoundRobin
                                            )
                                            onSaveTournament(tournament.copy(fixtures = merged, updatedAtMillis = System.currentTimeMillis()))
                                        },
                                        modifier = Modifier.testTag("tournament_auto_schedule_btn")
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Auto")
                                    }
                                    TextButton(
                                        onClick = { showAddFixture = true },
                                        modifier = Modifier.testTag("tournament_add_fixture_btn")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add Match")
                                    }
                                }
                            }
                        }

                        if (tournament.teams.size < 2) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "Add at least 2 teams to schedule fixtures and start tournament matches.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(onClick = { activeTab = 2; showAddTeam = true }) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Add Team")
                                    }
                                }
                            }
                        } else if (tournament.fixtures.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "No matches scheduled yet. Generate a round-robin schedule automatically or add matches manually.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            val merged = TournamentCodec.mergeRoundRobinFixtures(
                                                tournament.fixtures,
                                                tournament.teams,
                                                tournament.doubleRoundRobin
                                            )
                                            onSaveTournament(tournament.copy(fixtures = merged, updatedAtMillis = System.currentTimeMillis()))
                                        }) {
                                            Text("Generate Round-Robin")
                                        }
                                        OutlinedButton(onClick = { showAddFixture = true }) {
                                            Text("Manual")
                                        }
                                    }
                                }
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
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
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
                                    if (linkedMatch == null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            IconButton(onClick = { editingFixture = fx }, modifier = Modifier.testTag("fixture_edit_${fx.id}")) {
                                                Icon(Icons.Rounded.Edit, contentDescription = "Edit fixture M${fx.matchNumber}", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(
                                                onClick = {
                                                    val remaining = tournament.fixtures.filterNot { it.id == fx.id }
                                                    onSaveTournament(tournament.copy(fixtures = remaining, updatedAtMillis = System.currentTimeMillis()))
                                                },
                                                modifier = Modifier.testTag("fixture_delete_${fx.id}")
                                            ) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete fixture M${fx.matchNumber}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                            }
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Teams (${tournament.teams.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Button(
                                onClick = { showAddTeam = true },
                                modifier = Modifier.testTag("hub_add_team_btn")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Team")
                            }
                        }

                        if (tournament.teams.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "No teams yet. Tap \"Add Team\" to register squads anytime.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }

                        tournament.teams.forEach { team ->
                            var newPlayerName by remember(team.id) { mutableStateOf("") }
                            val badgeColor = DlsAndSeries.parseColorHexOrNull(team.colorHex)?.let { Color(it) }
                                ?: MaterialTheme.colorScheme.primary
                            val isLockedByStartedMatch = tournament.fixtures.any {
                                it.matchId.isNotBlank() && (it.teamAId == team.id || it.teamBId == team.id)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(modifier = Modifier.size(12.dp).background(badgeColor, CircleShape))
                                        Text(
                                            "${team.name} (${team.code})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("${team.players.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        IconButton(onClick = { editingTeam = team }, modifier = Modifier.testTag("team_edit_${team.id}")) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit ${team.name}", modifier = Modifier.size(18.dp))
                                        }
                                        if (!isLockedByStartedMatch) {
                                            IconButton(onClick = { teamPendingDelete = team }, modifier = Modifier.testTag("team_delete_${team.id}")) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete ${team.name}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                    if (team.players.isEmpty()) {
                                        Text("No players added yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                                            label = { Text("Add player(s), comma-sep") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = {
                                                val parsed = newPlayerName.split(",", "\n").map { it.trim() }.filter { it.isNotBlank() }
                                                if (parsed.isEmpty()) return@Button
                                                val updatedTeams = tournament.teams.map {
                                                    if (it.id == team.id) it.copy(players = (it.players + parsed).distinct()) else it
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

                    3 -> {
                        TournamentSettingsTab(
                            tournament = tournament,
                            onSave = { updated ->
                                onSaveTournament(updated)
                            }
                        )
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

    teamPendingDelete?.let { tm ->
        AlertDialog(
            onDismissRequest = { teamPendingDelete = null },
            title = { Text("Remove ${tm.name}?") },
            text = { Text("This also removes any unplayed fixtures involving ${tm.code}.") },
            dismissButton = { TextButton(onClick = { teamPendingDelete = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val updatedTeams = tournament.teams.filterNot { it.id == tm.id }
                        val updatedFixtures = tournament.fixtures.filterNot {
                            it.matchId.isBlank() && (it.teamAId == tm.id || it.teamBId == tm.id)
                        }
                        teamPendingDelete = null
                        onSaveTournament(tournament.copy(teams = updatedTeams, fixtures = updatedFixtures, updatedAtMillis = System.currentTimeMillis()))
                    }
                ) { Text("Remove") }
            }
        )
    }

    if (showAddTeam || editingTeam != null) {
        val target = editingTeam
        TeamEditorDialog(
            existing = target,
            defaultColorHex = TeamColorOption.PALETTE.getOrNull(tournament.teams.size % TeamColorOption.PALETTE.size)?.hex.orEmpty(),
            onDismiss = { showAddTeam = false; editingTeam = null },
            onSave = { savedTeam ->
                val updatedTeams = if (target == null) {
                    tournament.teams + savedTeam
                } else {
                    tournament.teams.map { if (it.id == target.id) savedTeam else it }
                }
                showAddTeam = false
                editingTeam = null
                onSaveTournament(tournament.copy(teams = updatedTeams, updatedAtMillis = System.currentTimeMillis()))
            }
        )
    }

    if ((showAddFixture || editingFixture != null) && tournament.teams.size >= 2) {
        val existingFx = editingFixture
        var roundLabel by remember(existingFx) { mutableStateOf(existingFx?.roundLabel ?: "League") }
        var teamAId by remember(existingFx) { mutableStateOf(existingFx?.teamAId ?: tournament.teams[0].id) }
        var teamBId by remember(existingFx) { mutableStateOf(existingFx?.teamBId ?: tournament.teams[1].id) }
        AlertDialog(
            onDismissRequest = { showAddFixture = false; editingFixture = null },
            title = { Text(if (existingFx == null) "Add Match" else "Edit Match M${existingFx.matchNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = roundLabel,
                        onValueChange = { roundLabel = it },
                        label = { Text("Round Label") },
                        placeholder = { Text("League, Semi-Final, Final") },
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
            dismissButton = { TextButton(onClick = { showAddFixture = false; editingFixture = null }) { Text("Cancel") } },
            confirmButton = {
                Button(
                    enabled = teamAId != teamBId,
                    onClick = {
                        val updatedFixtures = if (existingFx == null) {
                            val nextNum = (tournament.fixtures.maxOfOrNull { it.matchNumber } ?: 0) + 1
                            tournament.fixtures + TournamentFixture(
                                id = "fx_${nextNum}_${UUID.randomUUID().toString().take(4)}",
                                roundLabel = roundLabel.trim().ifBlank { "League" },
                                matchNumber = nextNum,
                                teamAId = teamAId,
                                teamBId = teamBId
                            )
                        } else {
                            tournament.fixtures.map {
                                if (it.id == existingFx.id) it.copy(
                                    roundLabel = roundLabel.trim().ifBlank { "League" },
                                    teamAId = teamAId,
                                    teamBId = teamBId
                                ) else it
                            }
                        }
                        showAddFixture = false
                        editingFixture = null
                        onSaveTournament(tournament.copy(fixtures = updatedFixtures, updatedAtMillis = System.currentTimeMillis()))
                    }
                ) { Text(if (existingFx == null) "Add" else "Save") }
            }
        )
    }
}

@Composable
private fun TeamEditorDialog(
    existing: TournamentTeam?,
    defaultColorHex: String,
    onDismiss: () -> Unit,
    onSave: (TournamentTeam) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var code by remember(existing) { mutableStateOf(existing?.code.orEmpty()) }
    var colorHex by remember(existing) { mutableStateOf(existing?.colorHex ?: defaultColorHex) }
    var playersText by remember(existing) { mutableStateOf(existing?.players?.joinToString(", ").orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Team" else "Edit Team") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Team Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = code, onValueChange = { code = it.uppercase().take(5) }, label = { Text("Short Code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Jersey Color", style = MaterialTheme.typography.labelSmall)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TeamColorOption.PALETTE.forEach { opt ->
                        val parsed = DlsAndSeries.parseColorHexOrNull(opt.hex) ?: 0xFF0F6E56L
                        val selected = colorHex.equals(opt.hex, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { colorHex = if (selected) "" else opt.hex },
                            label = {
                                Box(modifier = Modifier.size(14.dp).background(Color(parsed), CircleShape))
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = playersText,
                    onValueChange = { playersText = it },
                    label = { Text("Players (comma-separated)") },
                    placeholder = { Text("Add now or later") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val cleanName = name.trim()
                    val cleanPlayers = playersText.split(",", "\n").map { it.trim() }.filter { it.isNotBlank() }.distinct()
                    onSave(
                        TournamentTeam(
                            id = existing?.id ?: UUID.randomUUID().toString().take(8),
                            name = cleanName,
                            code = code.trim().uppercase().ifBlank { cleanName.take(3).uppercase() },
                            colorHex = colorHex,
                            players = cleanPlayers
                        )
                    )
                }
            ) { Text(if (existing == null) "Add Team" else "Save") }
        }
    )
}

@Composable
private fun TournamentSettingsTab(
    tournament: CricketTournament,
    onSave: (CricketTournament) -> Unit
) {
    var name by remember(tournament.id, tournament.name) { mutableStateOf(tournament.name) }
    var format by remember(tournament.id, tournament.format) { mutableStateOf(tournament.formatEnum) }
    var oversText by remember(tournament.id, tournament.totalOvers) { mutableStateOf(tournament.totalOvers.toString()) }
    var maxBowlerText by remember(tournament.id, tournament.maxOversPerBowler) { mutableStateOf(tournament.maxOversPerBowler.toString()) }
    var drsText by remember(tournament.id, tournament.drsPerTeam) { mutableStateOf(tournament.drsPerTeam.toString()) }
    var venue by remember(tournament.id, tournament.venue) { mutableStateOf(tournament.venue) }
    var doubleRoundRobin by remember(tournament.id, tournament.doubleRoundRobin) { mutableStateOf(tournament.doubleRoundRobin) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tournament Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Format", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            OutlinedTextField(value = oversText, onValueChange = { oversText = it.filter(Char::isDigit).take(3) }, label = { Text("Overs") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            OutlinedTextField(value = maxBowlerText, onValueChange = { maxBowlerText = it.filter(Char::isDigit).take(2) }, label = { Text("Max/Bowler") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            OutlinedTextField(value = drsText, onValueChange = { drsText = it.filter(Char::isDigit).take(1) }, label = { Text("DRS") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.8f))
        }
        OutlinedTextField(value = venue, onValueChange = { venue = it }, label = { Text("Default Venue") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Double Round-Robin", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("Used when auto-generating fixtures", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = doubleRoundRobin, onCheckedChange = { doubleRoundRobin = it })
            }
        }
        Button(
            enabled = name.isNotBlank(),
            onClick = {
                onSave(
                    tournament.copy(
                        name = name.trim(),
                        format = format.name,
                        totalOvers = oversText.toIntOrNull()?.coerceIn(1, 200)?.toLong() ?: format.defaultOvers.toLong(),
                        maxOversPerBowler = maxBowlerText.toIntOrNull()?.coerceIn(1, 100)?.toLong() ?: format.defaultMaxPerBowler.toLong(),
                        drsPerTeam = drsText.toIntOrNull()?.coerceIn(0, 10) ?: 2,
                        venue = venue.trim().ifBlank { "Stadium" },
                        doubleRoundRobin = doubleRoundRobin,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            },
            modifier = Modifier.fillMaxWidth().testTag("tournament_save_settings_btn")
        ) {
            Text("Save Settings")
        }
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
