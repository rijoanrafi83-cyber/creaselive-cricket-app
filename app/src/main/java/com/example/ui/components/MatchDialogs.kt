package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BattingStyle
import com.example.data.model.BowlerStat
import com.example.data.model.BowlingStyle
import com.example.data.model.DeliveryInput
import com.example.data.model.DrsOutcome
import com.example.data.model.ExtraType
import com.example.data.model.InningsState
import com.example.data.model.MatchFormat
import com.example.data.model.MatchPreset
import com.example.data.model.PlayerRole
import com.example.data.model.ShotZone
import com.example.data.model.TossDecision
import com.example.data.model.UserProfile
import com.example.data.model.WicketType
import com.example.domain.CricketEngine
import com.example.ui.localization.LocalAppStrings
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewMatchDialog(
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        format: MatchFormat,
        venue: String,
        teamA: String,
        teamACode: String,
        teamB: String,
        teamBCode: String,
        totalOvers: Int,
        maxOversPerBowler: Int,
        tossWinner: String,
        tossDecision: TossDecision,
        opener1: String,
        opener2: String,
        openingBowler: String,
        streamUrl: String,
        teamASquad: List<String>,
        teamBSquad: List<String>,
        pitchCondition: String,
        umpires: String,
        seriesName: String,
        teamAColorHex: String,
        teamBColorHex: String
    ) -> Unit
) {
    var format by remember { mutableStateOf(MatchFormat.T20I) }
    var teamA by remember { mutableStateOf("") }
    var teamACode by remember { mutableStateOf("") }
    var teamB by remember { mutableStateOf("") }
    var teamBCode by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var teamAColorHex by remember { mutableStateOf("") }
    var teamBColorHex by remember { mutableStateOf("") }
    var venue by remember { mutableStateOf("") }
    var pitchCondition by remember { mutableStateOf("") }
    var umpires by remember { mutableStateOf("") }
    var oversText by remember { mutableStateOf(MatchFormat.T20I.defaultOvers.toString()) }
    var maxBowlerText by remember { mutableStateOf(MatchFormat.T20I.defaultMaxPerBowler.toString()) }
    var tossWinnerIsA by remember { mutableStateOf(true) }
    var tossDecision by remember { mutableStateOf(TossDecision.BAT) }
    var opener1 by remember { mutableStateOf("") }
    var opener2 by remember { mutableStateOf("") }
    var bowler by remember { mutableStateOf("") }
    var teamASquad by remember { mutableStateOf<List<String>>(emptyList()) }
    var teamBSquad by remember { mutableStateOf<List<String>>(emptyList()) }
    var showOptionalSquads by remember { mutableStateOf(true) }
    var editingSquadIsA by remember { mutableStateOf(true) }
    var streamUrl by remember { mutableStateOf("") }
    var attemptedSubmit by remember { mutableStateOf(false) }
    val strings = LocalAppStrings.current
    val dialogs = strings.dialogs
    val teamAInvalid = attemptedSubmit && teamA.isBlank()
    val teamBInvalid = attemptedSubmit && teamB.isBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(dialogs.startIntlMatchTitle, style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(dialogs.quickPresetsLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MatchPreset.ALL.forEach { preset ->
                        FilterChip(
                            selected = title == preset.label,
                            onClick = {
                                format = preset.format
                                teamA = preset.teamA
                                teamACode = preset.teamACode
                                teamB = preset.teamB
                                teamBCode = preset.teamBCode
                                title = preset.label
                                venue = preset.venue
                                pitchCondition = preset.pitchCondition
                                oversText = preset.format.defaultOvers.toString()
                                maxBowlerText = preset.format.defaultMaxPerBowler.toString()
                                teamASquad = preset.teamASquad
                                teamBSquad = preset.teamBSquad
                                opener1 = preset.teamASquad.getOrNull(0).orEmpty()
                                opener2 = preset.teamASquad.getOrNull(1).orEmpty()
                                bowler = preset.teamBSquad.getOrNull(7).orEmpty()
                                tossWinnerIsA = true
                                tossDecision = TossDecision.BAT
                            },
                            label = { Text(preset.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                HorizontalDivider()
                Text(dialogs.matchFormatLabel, style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MatchFormat.entries.forEach { f ->
                        FilterChip(
                            selected = format == f,
                            onClick = {
                                format = f
                                oversText = f.defaultOvers.toString()
                                maxBowlerText = f.defaultMaxPerBowler.toString()
                                if (teamACode.isNotBlank() && teamBCode.isNotBlank()) {
                                    title = "$teamACode vs $teamBCode • ${f.label}"
                                }
                            },
                            label = { Text(f.label) }
                        )
                    }
                }
                Text(
                    text = format.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = teamA,
                        onValueChange = { teamA = it },
                        label = { Text(dialogs.teamALabel) },
                        isError = teamAInvalid,
                        supportingText = if (teamAInvalid) ({ Text(dialogs.requiredField) }) else null,
                        singleLine = true,
                        modifier = Modifier.weight(1.7f)
                    )
                    OutlinedTextField(value = teamACode, onValueChange = { teamACode = it.take(5).uppercase() }, label = { Text(dialogs.codeLabel) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = teamB,
                        onValueChange = { teamB = it },
                        label = { Text(dialogs.teamBLabel) },
                        isError = teamBInvalid,
                        supportingText = if (teamBInvalid) ({ Text(dialogs.requiredField) }) else null,
                        singleLine = true,
                        modifier = Modifier.weight(1.7f)
                    )
                    OutlinedTextField(value = teamBCode, onValueChange = { teamBCode = it.take(5).uppercase() }, label = { Text(dialogs.codeLabel) }, singleLine = true, modifier = Modifier.weight(1f))
                }

                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(dialogs.matchTitleLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = venue, onValueChange = { venue = it }, label = { Text(dialogs.venueLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pitchCondition, onValueChange = { pitchCondition = it }, label = { Text(dialogs.pitchConditionsLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = umpires, onValueChange = { umpires = it }, label = { Text(dialogs.umpiresLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())

                if (format != MatchFormat.TEST) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = oversText,
                            onValueChange = { oversText = it.filter(Char::isDigit).take(3) },
                            label = { Text(dialogs.oversLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxBowlerText,
                            onValueChange = { maxBowlerText = it.filter(Char::isDigit).take(2) },
                            label = { Text(dialogs.maxPerBowlerLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text(dialogs.tossWinnerLabel, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tossWinnerIsA, onClick = { tossWinnerIsA = true }, label = { Text(teamACode.ifBlank { dialogs.teamALabel }) })
                    FilterChip(selected = !tossWinnerIsA, onClick = { tossWinnerIsA = false }, label = { Text(teamBCode.ifBlank { dialogs.teamBLabel }) })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TossDecision.entries.forEach { d ->
                        FilterChip(selected = tossDecision == d, onClick = { tossDecision = d }, label = { Text(d.label) })
                    }
                }

                HorizontalDivider()
                val batFirstIsA = (tossWinnerIsA && tossDecision == TossDecision.BAT) ||
                    (!tossWinnerIsA && tossDecision == TossDecision.BOWL)
                val openingBatSquad = if (batFirstIsA) teamASquad else teamBSquad
                val openingBowlSquad = if (batFirstIsA) teamBSquad else teamASquad

                Surface(
                    onClick = { showOptionalSquads = !showOptionalSquads },
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("toggle_optional_squads_section")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(dialogs.optionalSquadsTitle, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${teamACode.ifBlank { "A" }}: ${teamASquad.size} • ${teamBCode.ifBlank { "B" }}: ${teamBSquad.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = if (showOptionalSquads) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = dialogs.optionalSquadsTitle
                        )
                    }
                }

                if (showOptionalSquads) {
                    Text(
                        text = dialogs.optionalSquadsHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = editingSquadIsA,
                            onClick = { editingSquadIsA = true },
                            label = { Text("${teamACode.ifBlank { dialogs.teamALabel }} (${teamASquad.size})") },
                            modifier = Modifier.testTag("new_match_squad_tab_a")
                        )
                        FilterChip(
                            selected = !editingSquadIsA,
                            onClick = { editingSquadIsA = false },
                            label = { Text("${teamBCode.ifBlank { dialogs.teamBLabel }} (${teamBSquad.size})") },
                            modifier = Modifier.testTag("new_match_squad_tab_b")
                        )
                    }
                    if (editingSquadIsA) {
                        TeamSquadEditor(
                            teamLabel = teamA.ifBlank { dialogs.teamALabel },
                            players = teamASquad,
                            onPlayersChange = { teamASquad = it },
                            testTagPrefix = "new_match_squad_a"
                        )
                    } else {
                        TeamSquadEditor(
                            teamLabel = teamB.ifBlank { dialogs.teamBLabel },
                            players = teamBSquad,
                            onPlayersChange = { teamBSquad = it },
                            testTagPrefix = "new_match_squad_b"
                        )
                    }
                }

                HorizontalDivider()
                Text(dialogs.openingPlayersLabel, style = MaterialTheme.typography.titleSmall)
                if (openingBatSquad.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        openingBatSquad.forEach { p ->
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
                OutlinedTextField(value = opener1, onValueChange = { opener1 = it }, label = { Text(dialogs.openingStrikerLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = opener2, onValueChange = { opener2 = it }, label = { Text(dialogs.nonStrikerLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (openingBowlSquad.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        openingBowlSquad.reversed().forEach { bw ->
                            FilterChip(
                                selected = bowler == bw,
                                onClick = { bowler = bw },
                                label = { Text(bw, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                OutlinedTextField(value = bowler, onValueChange = { bowler = it }, label = { Text(dialogs.openingBowlerLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Team A color (optional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.example.data.model.TeamColorOption.PALETTE.forEach { opt ->
                        val parsed = com.example.domain.DlsAndSeries.parseColorHexOrNull(opt.hex) ?: 0xFF0F6E56L
                        val selected = teamAColorHex.equals(opt.hex, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { teamAColorHex = if (selected) "" else opt.hex },
                            label = {
                                androidx.compose.foundation.layout.Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .background(androidx.compose.ui.graphics.Color(parsed), androidx.compose.foundation.shape.CircleShape)
                                )
                            }
                        )
                    }
                }
                Text("Team B color (optional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.example.data.model.TeamColorOption.PALETTE.forEach { opt ->
                        val parsed = com.example.domain.DlsAndSeries.parseColorHexOrNull(opt.hex) ?: 0xFF1D4ED8L
                        val selected = teamBColorHex.equals(opt.hex, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { teamBColorHex = if (selected) "" else opt.hex },
                            label = {
                                androidx.compose.foundation.layout.Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .background(androidx.compose.ui.graphics.Color(parsed), androidx.compose.foundation.shape.CircleShape)
                                )
                            }
                        )
                    }
                }
                OutlinedTextField(value = streamUrl, onValueChange = { streamUrl = it }, label = { Text(dialogs.liveStreamUrlLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
        confirmButton = {
            Button(
                onClick = {
                    attemptedSubmit = true
                    if (teamA.isBlank() || teamB.isBlank()) return@Button
                    val cleanTeamA = teamA.trim()
                    val cleanTeamB = teamB.trim()
                    val cleanCodeA = teamACode.trim().uppercase().ifBlank { cleanTeamA.take(3).uppercase() }
                    val cleanCodeB = teamBCode.trim().uppercase().ifBlank { cleanTeamB.take(3).uppercase() }
                    val effectiveTitle = title.trim().ifBlank { "$cleanCodeA vs $cleanCodeB • ${format.label}" }
                    val effectiveVenue = venue.trim().ifBlank { "Stadium" }
                    val effectivePitch = pitchCondition.trim().ifBlank { "Balanced Track" }
                    val overs = if (format == MatchFormat.TEST) 0 else oversText.toIntOrNull()?.coerceIn(1, 200) ?: format.defaultOvers
                    val maxB = if (format == MatchFormat.TEST) 0 else maxBowlerText.toIntOrNull()?.coerceIn(0, 100) ?: format.defaultMaxPerBowler
                    val winner = if (tossWinnerIsA) cleanTeamA else cleanTeamB
                    onCreate(
                        effectiveTitle, format, effectiveVenue, cleanTeamA, cleanCodeA, cleanTeamB, cleanCodeB,
                        overs, maxB, winner, tossDecision, opener1.trim(), opener2.trim(), bowler.trim(), streamUrl.trim(),
                        teamASquad, teamBSquad, effectivePitch, umpires.trim(),
                        "", teamAColorHex, teamBColorHex
                    )
                },
                modifier = Modifier.testTag("confirm_create_match_button")
            ) {
                Text(dialogs.startMatchButton)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WicketDialog(
    innings: InningsState,
    battingSquad: List<String>,
    maxWickets: Int = 10,
    onManageSquads: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: (DeliveryInput) -> Unit
) {
    var extraOnWicket by remember { mutableStateOf(ExtraType.NONE) }
    val allowedTypes = remember(innings.freeHitActive, extraOnWicket) {
        CricketEngine.allowedWicketTypes(extraOnWicket, innings.freeHitActive)
    }
    var wicketType by remember { mutableStateOf(allowedTypes.first()) }
    var dismissedIsStriker by remember { mutableStateOf(true) }
    var fielder by remember { mutableStateOf("") }
    var nextBatter by remember { mutableStateOf("") }
    var runsCompleted by remember { mutableIntStateOf(0) }

    val strings = LocalAppStrings.current
    val dialogs = strings.dialogs
    val availableBatters = remember(battingSquad, innings.batters) {
        val used = innings.batters.map { it.name }.toSet()
        battingSquad.filterNot { it in used }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(dialogs.recordWicketTitle, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.error)
                if (innings.freeHitActive) {
                    Text(
                        dialogs.freeHitWicketHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(dialogs.deliveryTypeLabel, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ExtraType.NONE, ExtraType.WIDE, ExtraType.NO_BALL).forEach { ext ->
                        FilterChip(
                            selected = extraOnWicket == ext,
                            onClick = {
                                extraOnWicket = ext
                                val nextAllowed = CricketEngine.allowedWicketTypes(ext, innings.freeHitActive)
                                if (wicketType !in nextAllowed && nextAllowed.isNotEmpty()) wicketType = nextAllowed.first()
                            },
                            label = { Text(if (ext == ExtraType.NONE) dialogs.legalLabel else ext.shortCode, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text(dialogs.dismissalTypeLabel, style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    allowedTypes.forEach { t ->
                        FilterChip(
                            selected = wicketType == t,
                            onClick = { wicketType = t },
                            label = { Text(t.label, style = MaterialTheme.typography.bodySmall) }
                        )
                    }
                }

                if (wicketType == WicketType.RUN_OUT) {
                    Text(dialogs.whoIsOutLabel, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = dismissedIsStriker, onClick = { dismissedIsStriker = true }, label = { Text("${innings.strikerName} *") })
                        FilterChip(selected = !dismissedIsStriker, onClick = { dismissedIsStriker = false }, label = { Text(innings.nonStrikerName) })
                    }
                    Text(dialogs.completedRunsLabel, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 1, 2, 3).forEach { r ->
                            FilterChip(selected = runsCompleted == r, onClick = { runsCompleted = r }, label = { Text("$r") })
                        }
                    }
                }

                if (wicketType == WicketType.CAUGHT || wicketType == WicketType.RUN_OUT || wicketType == WicketType.STUMPED) {
                    OutlinedTextField(
                        value = fielder,
                        onValueChange = { fielder = it },
                        label = { Text(if (wicketType == WicketType.STUMPED) dialogs.wicketKeeperNameLabel else dialogs.fielderNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (innings.wickets < maxWickets - 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(dialogs.quickPickNextBatter, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        if (onManageSquads != null) {
                            TextButton(
                                onClick = onManageSquads,
                                modifier = Modifier.testTag("wicket_manage_squads_button")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(dialogs.manageSquadsButton, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    if (availableBatters.isNotEmpty()) {
                        Text(dialogs.selectOrEditHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableBatters.forEach { name ->
                                FilterChip(
                                    selected = nextBatter == name,
                                    onClick = { nextBatter = name },
                                    label = { Text(name, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = nextBatter,
                        onValueChange = { nextBatter = it },
                        label = { Text(dialogs.newIncomingBatterLabel) },
                        placeholder = { Text("${innings.battingCode} #${innings.wickets + 3}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                onClick = {
                    onConfirm(
                        DeliveryInput(
                            runsBat = if (wicketType == WicketType.RUN_OUT && extraOnWicket != ExtraType.WIDE) runsCompleted else 0,
                            extraType = extraOnWicket,
                            extraRuns = if (wicketType == WicketType.RUN_OUT && extraOnWicket == ExtraType.WIDE) runsCompleted else 0,
                            isWicket = true,
                            wicketType = wicketType,
                            dismissedBatterName = if (dismissedIsStriker || wicketType != WicketType.RUN_OUT) innings.strikerName else innings.nonStrikerName,
                            fielderName = fielder,
                            newBatterName = nextBatter
                        )
                    )
                },
                modifier = Modifier.testTag("confirm_wicket_button")
            ) {
                Text(strings.confirmOut)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExtrasDialog(
    initialType: ExtraType,
    onDismiss: () -> Unit,
    onConfirm: (DeliveryInput) -> Unit
) {
    val strings = com.example.ui.localization.LocalAppStrings.current
    var extraType by remember { mutableStateOf(initialType) }
    var runs by remember { mutableIntStateOf(if (initialType == ExtraType.BYE || initialType == ExtraType.LEG_BYE) 1 else 0) }
    var batRunsOnNb by remember { mutableIntStateOf(0) }

    val totalAdded = when (extraType) {
        ExtraType.WIDE -> 1 + runs
        ExtraType.NO_BALL -> 1 + batRunsOnNb
        ExtraType.BYE, ExtraType.LEG_BYE -> runs
        else -> 0
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.extrasTitle} — ${extraType.label}", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(ExtraType.WIDE, ExtraType.NO_BALL, ExtraType.BYE, ExtraType.LEG_BYE).forEach { t ->
                        FilterChip(
                            selected = extraType == t,
                            onClick = {
                                extraType = t
                                runs = if (t == ExtraType.BYE || t == ExtraType.LEG_BYE) 1 else 0
                                if (t != ExtraType.NO_BALL) batRunsOnNb = 0
                            },
                            label = { Text(t.shortCode) }
                        )
                    }
                }
                Text(
                    text = when (extraType) {
                        ExtraType.WIDE -> strings.wideHint
                        ExtraType.NO_BALL -> strings.noBallHint
                        ExtraType.BYE -> strings.byeHint
                        ExtraType.LEG_BYE -> strings.legByeHint
                        else -> ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val options = when (extraType) {
                        ExtraType.WIDE -> listOf(0, 1, 2, 3, 4)
                        ExtraType.NO_BALL -> listOf(0, 1, 2, 3, 4, 6)
                        else -> listOf(1, 2, 3, 4, 5)
                    }
                    options.forEach { r ->
                        val selected = if (extraType == ExtraType.NO_BALL) batRunsOnNb == r else runs == r
                        FilterChip(
                            selected = selected,
                            onClick = { if (extraType == ExtraType.NO_BALL) batRunsOnNb = r else runs = r },
                            modifier = Modifier.testTag("extra_opt_${extraType.shortCode.lowercase()}_$r"),
                            label = {
                                Text(
                                    when (extraType) {
                                        ExtraType.WIDE -> if (r == 0) "WD (+1)" else "WD+$r (+${1 + r})"
                                        ExtraType.NO_BALL -> if (r == 0) "NB (+1)" else "NB+$r (+${1 + r})"
                                        else -> "+$r"
                                    }
                                )
                            }
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = buildString {
                            append("${strings.totalLabel}: +$totalAdded ${strings.runsWord}")
                            if (extraType == ExtraType.NO_BALL && batRunsOnNb > 0) {
                                append(" (1 NB + $batRunsOnNb bat)")
                            }
                            if (extraType == ExtraType.NO_BALL) {
                                append(" • FREE HIT")
                            }
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        DeliveryInput(
                            runsBat = if (extraType == ExtraType.NO_BALL) batRunsOnNb else 0,
                            extraType = extraType,
                            extraRuns = if (extraType == ExtraType.NO_BALL) 0 else runs
                        )
                    )
                },
                modifier = Modifier.testTag("confirm_extras_button")
            ) {
                Text(strings.addExtra)
            }
        }
    )
}

@Composable
fun DrsReviewDialog(
    innings: InningsState,
    onDismiss: () -> Unit,
    onConfirm: (byBattingTeam: Boolean, outcome: DrsOutcome) -> Unit
) {
    val strings = LocalAppStrings.current
    val dialogs = strings.dialogs
    var byBatting by remember { mutableStateOf(false) }
    val remaining = if (byBatting) innings.drsRemainingBatting else innings.drsRemainingBowling
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogs.drsDialogTitle, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(dialogs.drsWhoChallenged, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = byBatting,
                        onClick = { byBatting = true },
                        label = { Text("${innings.battingCode} (${innings.drsRemainingBatting} ${dialogs.drsLeftSuffix})") }
                    )
                    FilterChip(
                        selected = !byBatting,
                        onClick = { byBatting = false },
                        label = { Text("${innings.bowlingCode} (${innings.drsRemainingBowling} ${dialogs.drsLeftSuffix})") }
                    )
                }
                if (remaining == 0) {
                    Text(
                        dialogs.drsNoneLeft,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text(dialogs.drsSelectDecision, style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(
                        onClick = { onConfirm(byBatting, DrsOutcome.RETAINED) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(dialogs.drsRetainButton) }
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        onClick = { onConfirm(byBatting, DrsOutcome.LOST) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(dialogs.drsLoseButton) }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.close) } },
        confirmButton = {}
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShotZonePickerDialog(
    runs: Int,
    onDismiss: () -> Unit,
    onSelect: (ShotZone?) -> Unit
) {
    val strings = LocalAppStrings.current
    val dialogs = strings.dialogs
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogs.shotDirectionTitle.replace("{runs}", runs.toString()), style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    dialogs.shotDirectionHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShotZone.entries.forEach { zone ->
                        FilterChip(
                            selected = false,
                            onClick = { onSelect(zone) },
                            label = { Text(zone.label) }
                        )
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = { onSelect(null) }) { Text(dialogs.skipZoneButton) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@Composable
fun SelectBowlerDialog(
    innings: InningsState,
    bowlingSquad: List<String>,
    maxOversPerBowler: Int,
    onManageSquads: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val dialogs = strings.dialogs
    var newBowlerName by remember { mutableStateOf("") }
    val trimmedBowler = newBowlerName.trim()
    val matchingBowler = innings.bowlers.firstOrNull { it.name.equals(trimmedBowler, ignoreCase = true) }
    val isPrevManual = matchingBowler != null &&
        matchingBowler.name.equals(innings.previousBowlerName, ignoreCase = true) &&
        innings.legalBalls % 6 == 0 && innings.legalBalls > 0
    val quotaMetManual = matchingBowler != null && maxOversPerBowler > 0 && matchingBowler.legalBalls >= maxOversPerBowler * 6
    val bowlerError = when {
        trimmedBowler.isEmpty() -> null
        isPrevManual -> dialogs.prevOverError.replace("{name}", matchingBowler!!.name)
        quotaMetManual -> dialogs.quotaError.replace("{name}", matchingBowler!!.name).replace("{max}", maxOversPerBowler.toString())
        else -> null
    }
    val unusedSquadBowlers = remember(bowlingSquad, innings.bowlers) {
        val existingNames = innings.bowlers.map { it.name.lowercase() }.toSet()
        bowlingSquad.filterNot { it.lowercase() in existingNames }.reversed()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogs.selectNextBowlerTitle, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (maxOversPerBowler > 0) dialogs.bowlerRuleWithMax.replace("{max}", maxOversPerBowler.toString())
                    else dialogs.bowlerRuleNoMax,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                innings.bowlers.forEach { bw: BowlerStat ->
                    val isPrev = bw.name.equals(innings.previousBowlerName, ignoreCase = true) && innings.legalBalls % 6 == 0 && innings.legalBalls > 0
                    val quotaMet = maxOversPerBowler > 0 && bw.legalBalls >= maxOversPerBowler * 6
                    Surface(
                        onClick = { if (!isPrev && !quotaMet) onSelect(bw.name) },
                        enabled = !isPrev && !quotaMet,
                        color = if (isPrev || quotaMet) MaterialTheme.colorScheme.surfaceContainerLow
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(bw.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = when {
                                        isPrev -> dialogs.bowledPrevOver
                                        quotaMet -> dialogs.quotaComplete.replace("{ov}", bw.oversText)
                                        else -> "${bw.oversText} ${strings.charts.ovShortLabel} • ${bw.wickets}/${bw.runsConceded}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "ECON ${"%.1f".format(Locale.US, bw.economy)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (unusedSquadBowlers.isNotEmpty()) dialogs.squadBowlersLabel else dialogs.orNewBowlerLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (onManageSquads != null) {
                        TextButton(
                            onClick = onManageSquads,
                            modifier = Modifier.testTag("bowler_manage_squads_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(dialogs.manageSquadsButton, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (unusedSquadBowlers.isNotEmpty()) {
                    Text(dialogs.selectOrEditHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        unusedSquadBowlers.forEach { name ->
                            FilterChip(selected = newBowlerName == name, onClick = { newBowlerName = name }, label = { Text(name, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                OutlinedTextField(
                    value = newBowlerName,
                    onValueChange = { newBowlerName = it },
                    label = { Text(dialogs.orNewBowlerLabel) },
                    isError = bowlerError != null,
                    supportingText = if (bowlerError != null) ({ Text(bowlerError) }) else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.close) } },
        confirmButton = {
            Button(
                enabled = trimmedBowler.isNotBlank() && bowlerError == null,
                onClick = { onSelect(trimmedBowler) }
            ) {
                Text(dialogs.assignBowlerButton)
            }
        }
    )
}

@Composable
fun StartSecondInningsDialog(
    chasingTeam: String,
    target: Int,
    chasingSquad: List<String>,
    bowlingSquad: List<String>,
    onDismiss: () -> Unit,
    onStart: (opener1: String, opener2: String, bowler: String) -> Unit
) {
    val dialogs = LocalAppStrings.current.dialogs
    var o1 by remember { mutableStateOf(chasingSquad.getOrNull(0).orEmpty()) }
    var o2 by remember { mutableStateOf(chasingSquad.getOrNull(1).orEmpty()) }
    var bw by remember { mutableStateOf(bowlingSquad.getOrNull(7) ?: bowlingSquad.lastOrNull().orEmpty()) }
    val duplicateOpeners = o1.trim().isNotEmpty() && o1.trim().equals(o2.trim(), ignoreCase = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogs.startSecondInningsTitle, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    dialogs.needRunsToWin.replace("{team}", chasingTeam).replace("{target}", target.toString()),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (chasingSquad.isNotEmpty()) {
                    Text(dialogs.selectOrEditHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        chasingSquad.forEach { p ->
                            FilterChip(
                                selected = o1 == p || o2 == p,
                                onClick = {
                                    when {
                                        o1 == p -> o1 = ""
                                        o2 == p -> o2 = ""
                                        o1.isBlank() -> o1 = p
                                        o2.isBlank() -> o2 = p
                                        else -> o1 = p
                                    }
                                },
                                label = { Text(p, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                OutlinedTextField(value = o1, onValueChange = { o1 = it }, label = { Text(dialogs.openingStrikerLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = o2,
                    onValueChange = { o2 = it },
                    label = { Text(dialogs.nonStrikerLabel) },
                    isError = duplicateOpeners,
                    supportingText = if (duplicateOpeners) ({ Text(dialogs.duplicateOpenersError) }) else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (bowlingSquad.isNotEmpty()) {
                    Text(dialogs.squadBowlersLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        bowlingSquad.reversed().forEach { bwName ->
                            FilterChip(
                                selected = bw == bwName,
                                onClick = { bw = bwName },
                                label = { Text(bwName, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                OutlinedTextField(value = bw, onValueChange = { bw = it }, label = { Text(dialogs.openingBowlerLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dialogs.laterButton) } },
        confirmButton = {
            Button(
                enabled = !duplicateOpeners,
                onClick = { onStart(o1.trim(), o2.trim(), bw.trim()) }
            ) { Text(dialogs.beginChaseButton) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuperOverDialog(
    match: com.example.data.model.CricketMatch,
    onDismiss: () -> Unit,
    onStart: (battingFirstTeam: String, opener1: String, opener2: String, bowler: String) -> Unit
) {
    val strings = LocalAppStrings.current
    val dialogs = strings.dialogs
    val snap = match.snapshot
    val inn1 = snap.innings1
    val inn2 = snap.innings2

    // ICC Super Over law: team that batted second in the tied match bats first in the Super Over
    val defaultBatFirstIsTeamA = remember(match.id, inn2?.battingTeam) {
        val battedSecond = inn2?.battingTeam ?: match.teamB
        battedSecond.equals(match.teamA, ignoreCase = true)
    }
    var batFirstIsTeamA by remember { mutableStateOf(defaultBatFirstIsTeamA) }

    val battingSquad = if (batFirstIsTeamA) snap.teamASquad else snap.teamBSquad
    val bowlingSquad = if (batFirstIsTeamA) snap.teamBSquad else snap.teamASquad

    var o1 by remember(batFirstIsTeamA) { mutableStateOf(battingSquad.getOrNull(0).orEmpty()) }
    var o2 by remember(batFirstIsTeamA) { mutableStateOf(battingSquad.getOrNull(1).orEmpty()) }
    var bw by remember(batFirstIsTeamA) { mutableStateOf(bowlingSquad.getOrNull(7) ?: bowlingSquad.lastOrNull().orEmpty()) }

    val duplicateOpeners = o1.trim().isNotEmpty() && o1.trim().equals(o2.trim(), ignoreCase = true)
    val battingFirstTeamName = if (batFirstIsTeamA) match.teamA else match.teamB
    val battingFirstCode = if (batFirstIsTeamA) match.teamACode else match.teamBCode
    val bowlingFirstCode = if (batFirstIsTeamA) match.teamBCode else match.teamACode

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(dialogs.superOverDialogTitle, style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = if (inn2 != null) {
                        "${inn1.battingCode} ${inn1.runs}/${inn1.wickets} vs ${inn2.battingCode} ${inn2.runs}/${inn2.wickets}"
                    } else {
                        "${match.teamACode} vs ${match.teamBCode}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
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
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = dialogs.superOverRuleSummary,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                Text(dialogs.superOverBattingFirstLabel, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = batFirstIsTeamA,
                        onClick = { batFirstIsTeamA = true },
                        label = { Text(match.teamACode.ifBlank { match.teamA }) }
                    )
                    FilterChip(
                        selected = !batFirstIsTeamA,
                        onClick = { batFirstIsTeamA = false },
                        label = { Text(match.teamBCode.ifBlank { match.teamB }) }
                    )
                }

                if (battingSquad.isNotEmpty()) {
                    Text(
                        text = "$battingFirstCode • ${dialogs.openingPlayersLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        battingSquad.forEach { player ->
                            val isSelected = o1 == player || o2 == player
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    when {
                                        o1 == player -> o1 = ""
                                        o2 == player -> o2 = ""
                                        o1.isBlank() -> o1 = player
                                        o2.isBlank() -> o2 = player
                                        else -> o1 = player
                                    }
                                },
                                label = { Text(player, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = o1,
                    onValueChange = { o1 = it },
                    label = { Text(dialogs.openingStrikerLabel) },
                    placeholder = { Text("$battingFirstCode Batter 1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = o2,
                    onValueChange = { o2 = it },
                    label = { Text(dialogs.nonStrikerLabel) },
                    placeholder = { Text("$battingFirstCode Batter 2") },
                    isError = duplicateOpeners,
                    supportingText = if (duplicateOpeners) ({ Text(dialogs.duplicateOpenersError) }) else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (bowlingSquad.isNotEmpty()) {
                    Text(
                        text = "$bowlingFirstCode • ${dialogs.openingBowlerLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        bowlingSquad.reversed().forEach { bowlerName ->
                            FilterChip(
                                selected = bw == bowlerName,
                                onClick = { bw = bowlerName },
                                label = { Text(bowlerName, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = bw,
                    onValueChange = { bw = it },
                    label = { Text(dialogs.openingBowlerLabel) },
                    placeholder = { Text("$bowlingFirstCode Bowler 1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
        confirmButton = {
            Button(
                enabled = !duplicateOpeners,
                onClick = { onStart(battingFirstTeamName, o1.trim(), o2.trim(), bw.trim()) },
                modifier = Modifier.testTag("confirm_start_super_over_button")
            ) {
                Text(dialogs.superOverStartButton)
            }
        }
    )
}

@Composable
fun ReplaceBatterDialog(
    currentName: String,
    otherEndName: String,
    innings: InningsState,
    squad: List<String>,
    onManageSquads: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val dialogs = strings.dialogs
    var name by remember { mutableStateOf("") }
    val outNames = remember(innings.batters) {
        innings.batters.filter { it.isOut }.map { it.name.lowercase() }.toSet()
    }
    val trimmed = name.trim()
    val errorText = when {
        trimmed.isEmpty() -> null
        trimmed.equals(currentName, ignoreCase = true) -> dialogs.alreadyInPositionError.replace("{name}", trimmed)
        trimmed.equals(otherEndName, ignoreCase = true) -> dialogs.alreadyOtherEndError.replace("{name}", trimmed)
        trimmed.lowercase() in outNames -> dialogs.alreadyDismissedError.replace("{name}", trimmed)
        else -> null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogs.retireReplaceTitle.replace("{name}", currentName)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (squad.isNotEmpty()) dialogs.selectOrEditHint else dialogs.replacementBatterLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (onManageSquads != null) {
                        TextButton(
                            onClick = onManageSquads,
                            modifier = Modifier.testTag("replace_batter_manage_squads_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(dialogs.manageSquadsButton, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (squad.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        squad.forEach { s ->
                            val disabled = s.equals(currentName, ignoreCase = true) ||
                                s.equals(otherEndName, ignoreCase = true) ||
                                s.lowercase() in outNames
                            FilterChip(
                                selected = name == s,
                                enabled = !disabled,
                                onClick = { name = s },
                                label = { Text(s, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(dialogs.replacementBatterLabel) },
                    isError = errorText != null,
                    supportingText = if (errorText != null) ({ Text(errorText) }) else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
        confirmButton = {
            Button(
                enabled = trimmed.isNotBlank() && errorText == null,
                onClick = { onConfirm(trimmed) }
            ) { Text(dialogs.replaceButton) }
        }
    )
}

@Composable
fun ConfirmDeleteMatchDialog(
    matchTitle: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val strings = LocalAppStrings.current
    val dialogs = strings.dialogs
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogs.deleteMatchTitle, style = MaterialTheme.typography.headlineSmall) },
        text = { Text(dialogs.deleteMatchBody.replace("{title}", matchTitle)) },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                onClick = onConfirm
            ) { Text(dialogs.deleteButton) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditProfileDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (String, PlayerRole, BattingStyle, BowlingStyle, String) -> Unit
) {
    val strings = LocalAppStrings.current
    val dialogs = strings.dialogs
    var displayName by remember { mutableStateOf(profile.displayName) }
    var role by remember { mutableStateOf(PlayerRole.safeValueOf(profile.playerRole)) }
    var batStyle by remember { mutableStateOf(BattingStyle.safeValueOf(profile.battingStyle)) }
    var bowlStyle by remember { mutableStateOf(BowlingStyle.safeValueOf(profile.bowlingStyle)) }
    var favoriteTeam by remember { mutableStateOf(profile.favoriteTeam) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogs.editProfileTitle, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text(dialogs.displayNameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(dialogs.roleLabel, style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayerRole.entries.forEach { r ->
                        FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.label) })
                    }
                }
                Text(dialogs.battingStyleLabel, style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BattingStyle.entries.forEach { b ->
                        FilterChip(selected = batStyle == b, onClick = { batStyle = b }, label = { Text(b.label) })
                    }
                }
                Text(dialogs.bowlingStyleLabel, style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BowlingStyle.entries.forEach { bw ->
                        FilterChip(selected = bowlStyle == bw, onClick = { bowlStyle = bw }, label = { Text(bw.label) })
                    }
                }
                OutlinedTextField(value = favoriteTeam, onValueChange = { favoriteTeam = it }, label = { Text(dialogs.favoriteTeamLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
        confirmButton = {
            Button(enabled = displayName.isNotBlank(), onClick = { onSave(displayName, role, batStyle, bowlStyle, favoriteTeam) }) {
                Text(dialogs.saveProfileButton)
            }
        }
    )
}

@Composable
fun LogPersonalStatDialog(
    onDismiss: () -> Unit,
    onLog: (runs: Int, balls: Int, isOut: Boolean, fours: Int, sixes: Int, wickets: Int, ballsBowled: Int, runsConceded: Int) -> Unit
) {
    val strings = LocalAppStrings.current
    val dialogs = strings.dialogs
    var runs by remember { mutableStateOf("0") }
    var balls by remember { mutableStateOf("0") }
    var isOut by remember { mutableStateOf(true) }
    var fours by remember { mutableStateOf("0") }
    var sixes by remember { mutableStateOf("0") }
    var wickets by remember { mutableStateOf("0") }
    var oversBowled by remember { mutableStateOf("0") }
    var runsConceded by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogs.logPerfTitle, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(dialogs.battingFiguresLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = runs, onValueChange = { runs = it.filter(Char::isDigit).take(3) }, label = { Text(strings.runsWord) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = balls, onValueChange = { balls = it.filter(Char::isDigit).take(3) }, label = { Text(strings.ballsWord) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = fours, onValueChange = { fours = it.filter(Char::isDigit).take(2) }, label = { Text("4s") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sixes, onValueChange = { sixes = it.filter(Char::isDigit).take(2) }, label = { Text("6s") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(dialogs.dismissedSwitchLabel, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isOut, onCheckedChange = { isOut = it })
                }
                HorizontalDivider()
                Text(dialogs.bowlingFiguresLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = wickets, onValueChange = { wickets = it.filter(Char::isDigit).take(2) }, label = { Text(strings.charts.wktShortLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = oversBowled, onValueChange = { oversBowled = it.filter(Char::isDigit).take(2) }, label = { Text(dialogs.oversLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = runsConceded, onValueChange = { runsConceded = it.filter(Char::isDigit).take(3) }, label = { Text(strings.runsWord) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
        confirmButton = {
            Button(
                onClick = {
                    onLog(
                        runs.toIntOrNull() ?: 0,
                        balls.toIntOrNull() ?: 0,
                        isOut,
                        fours.toIntOrNull() ?: 0,
                        sixes.toIntOrNull() ?: 0,
                        wickets.toIntOrNull() ?: 0,
                        (oversBowled.toIntOrNull() ?: 0) * 6,
                        runsConceded.toIntOrNull() ?: 0
                    )
                },
                modifier = Modifier.testTag("confirm_log_stat_button")
            ) {
                Text(dialogs.addToCareerButton)
            }
        }
    )
}

@Composable
fun InternationalRulesDialog(onDismiss: () -> Unit) {
    val dialogs = LocalAppStrings.current.dialogs
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogs.mccRulesTitle, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RuleRow(dialogs.ruleT20Title, dialogs.ruleT20Body)
                RuleRow(dialogs.ruleOdiTitle, dialogs.ruleOdiBody)
                RuleRow(dialogs.ruleTestTitle, dialogs.ruleTestBody)
                RuleRow(dialogs.ruleDrsTitle, dialogs.ruleDrsBody)
                RuleRow(dialogs.ruleShortRunTitle, dialogs.ruleShortRunBody)
                RuleRow(dialogs.ruleFreeHitTitle, dialogs.ruleFreeHitBody)
                RuleRow(dialogs.ruleExtrasTitle, dialogs.ruleExtrasBody)
                RuleRow(dialogs.ruleMaidenHatTitle, dialogs.ruleMaidenHatBody)
            }
        },
        confirmButton = { OutlinedButton(onClick = onDismiss) { Text(dialogs.gotItButton) } }
    )
}

@Composable
private fun RuleRow(title: String, body: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
