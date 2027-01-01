package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material.icons.rounded.Stadium
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CricketMatch
import com.example.data.model.MatchFormat
import com.example.data.model.MatchStatus
import com.example.domain.CricketEngine
import com.example.ui.components.ConfirmDeleteMatchDialog
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.MatchPreviewDialog
import com.example.ui.components.MatchSummaryShareDialog
import com.example.ui.components.WinProbabilityBar
import com.example.ui.localization.LocalAppStrings
import com.example.ui.viewmodel.UiState

private enum class MatchFilterOption(val label: String) {
    ALL("All"),
    LIVE("Live"),
    COMPLETED("Completed"),
    T20I("T20I"),
    ODI("ODI"),
    TEST("Test")
}

@Composable
fun MatchesScreen(
    matchesState: UiState<List<CricketMatch>>,
    tournamentsState: UiState<List<com.example.data.model.CricketTournament>>,
    selectedMatchId: String?,
    isGuestMode: Boolean,
    onSignInWithGoogle: () -> Unit,
    onSelectMatch: (String) -> Unit,
    onNewMatchClick: () -> Unit,
    onDeleteMatch: (String) -> Unit,
    onOpenRules: () -> Unit,
    onCreateTournament: (
        name: String,
        format: MatchFormat,
        totalOvers: Int,
        maxOversPerBowler: Int,
        venue: String,
        drsPerTeam: Int,
        doubleRoundRobin: Boolean,
        teams: List<com.example.data.model.TournamentTeam>,
        tournamentType: com.example.data.model.TournamentType,
        shuffleKnockout: Boolean
    ) -> Unit,
    onSaveTournament: (com.example.data.model.CricketTournament) -> Unit,
    onDeleteTournament: (String) -> Unit,
    onStartFixtureMatch: (
        tournament: com.example.data.model.CricketTournament,
        fixture: com.example.data.model.TournamentFixture,
        tossWinner: String,
        tossDecision: com.example.data.model.TossDecision,
        opener1: String,
        opener2: String,
        openingBowler: String,
        pitch: String,
        umpires: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_stadium_stream)
    } else null

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(MatchFilterOption.ALL) }
    var matchPendingDelete by remember { mutableStateOf<CricketMatch?>(null) }
    var matchPendingShare by remember { mutableStateOf<CricketMatch?>(null) }
    var matchPendingPreview by remember { mutableStateOf<CricketMatch?>(null) }
    var showStandingsDialog by remember { mutableStateOf(false) }
    var showDlsDialog by remember { mutableStateOf(false) }
    var showCreateTournamentDialog by remember { mutableStateOf(false) }
    var activeTournamentId by remember { mutableStateOf<String?>(null) }
    var pendingFixtureStart by remember { mutableStateOf<Pair<com.example.data.model.CricketTournament, com.example.data.model.TournamentFixture>?>(null) }

    val allTournaments = (tournamentsState as? UiState.Success)?.data ?: emptyList()
    val activeTournament = remember(allTournaments, activeTournamentId) {
        allTournaments.firstOrNull { it.id == activeTournamentId }
    }

    fun shareMatch(match: CricketMatch) {
        matchPendingShare = match
    }

    val allSuccessMatches = (matchesState as? UiState.Success)?.data ?: emptyList()
    val filteredMatches = remember(allSuccessMatches, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        allSuccessMatches.filter { m ->
            val matchesQuery = q.isEmpty() ||
                m.title.lowercase().contains(q) ||
                m.teamA.lowercase().contains(q) ||
                m.teamB.lowercase().contains(q) ||
                m.venue.lowercase().contains(q)
            val matchesFilter = when (activeFilter) {
                MatchFilterOption.ALL -> true
                MatchFilterOption.LIVE -> m.statusEnum == MatchStatus.LIVE || m.statusEnum == MatchStatus.INNINGS_BREAK
                MatchFilterOption.COMPLETED -> m.statusEnum == MatchStatus.COMPLETED
                MatchFilterOption.T20I -> m.formatEnum == MatchFormat.T20I
                MatchFilterOption.ODI -> m.formatEnum == MatchFormat.ODI
                MatchFilterOption.TEST -> m.formatEnum == MatchFormat.TEST
            }
            matchesQuery && matchesFilter
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Broadcast Stadium Banner
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, Color(0x55476072)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 216.dp)
                ) {
                    AsyncImage(
                        model = R.drawable.img_stadium_stream,
                        contentDescription = "Night cricket stadium floodlights",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color(0x38080E12),
                                    0.46f to Color(0x9E080E12),
                                    1.0f to Color(0xF0080E12)
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0x2810B981), Color.Transparent),
                                    radius = 520f
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LivePulseBadge(label = "CREASELIVE STUDIO", accentColor = MaterialTheme.colorScheme.primary)
                            IconButton(
                                onClick = onOpenRules,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0x880A1116))
                                    .testTag("open_rules_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Gavel,
                                    contentDescription = "International cricket rules",
                                    tint = Color(0xFFECF3F8)
                                )
                            }
                        }

                        Column(modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)) {
                            Text(
                                text = strings.liveMatchCenter,
                                style = MaterialTheme.typography.displaySmall,
                                color = Color(0xFFECF3F8)
                            )
                            Text(
                                text = strings.heroSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFC2D4E2),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = onNewMatchClick,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("hero_new_match_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.newMatch, fontWeight = FontWeight.Bold)
                                }
                                FilledTonalButton(
                                    onClick = onOpenRules,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = Color(0xB8111D25),
                                        contentColor = Color(0xFFECF3F8)
                                    ),
                                    border = BorderStroke(1.dp, Color(0x38FFFFFF)),
                                    modifier = Modifier.testTag("matches_mcc_rules_button")
                                ) {
                                    Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.mccRules, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Optional Guest Mode banner with 1-tap Google Sign-In
        if (isGuestMode) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.guestBannerTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.guestBannerSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        FilledTonalButton(
                            onClick = onSignInWithGoogle,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("matches_guest_sign_in_button")
                        ) {
                            Text(strings.signInWithGoogle, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // Section header & symmetric 50/50 quick tools strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { showCreateTournamentDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("matches_create_tournament_button")
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tournament", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = { showDlsDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("matches_dls_button")
                    ) {
                        Icon(Icons.Rounded.WaterDrop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("DLS Calculator", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.yourMatches, style = MaterialTheme.typography.headlineMedium)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = RoundedCornerShape(99.dp)
                    ) {
                        Text(
                            text = "${allSuccessMatches.size} ${if (allSuccessMatches.size == 1) "match" else "matches"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Dedicated Tournaments section
        if (allTournaments.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Tournaments (${allTournaments.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    allTournaments.forEach { tn ->
                        val st = com.example.data.model.TournamentCodec.computeStandings(tn, allSuccessMatches)
                        val bracket = if (tn.isKnockout) {
                            com.example.data.model.TournamentCodec.resolveKnockoutBracket(tn, allSuccessMatches)
                        } else null
                        val doneCount = bracket?.completedMatches ?: st.completedMatches
                        val totalCount = bracket?.totalMatches ?: st.totalMatches
                        val typeLabel = if (tn.isKnockout) "Knockout" else "Points Table"
                        Surface(
                            onClick = { activeTournamentId = tn.id },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth().testTag("tournament_card_${tn.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.EmojiEvents,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                tn.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (tn.isKnockout) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    typeLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (tn.isKnockout) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            if (bracket?.championTeam != null) {
                                                "Champion: ${bracket.championTeam.name} • $doneCount/$totalCount done"
                                            } else {
                                                "${tn.formatEnum.label} • ${tn.totalOvers} ov • ${tn.teams.size} teams • $doneCount/$totalCount done"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (bracket?.championTeam != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(
                                    "Open",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Search & filter bar (only shown when matches exist)
        if (matchesState is UiState.Success && matchesState.data.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.searchPlaceholder) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("matches_search_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MatchFilterOption.entries.forEach { option ->
                            val chipLabel = when (option) {
                                MatchFilterOption.ALL -> strings.filterAll
                                MatchFilterOption.LIVE -> strings.filterLive
                                MatchFilterOption.COMPLETED -> strings.filterCompleted
                                else -> option.label
                            }
                            FilterChip(
                                selected = activeFilter == option,
                                onClick = { activeFilter = option },
                                label = { Text(chipLabel, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("filter_${option.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        when (matchesState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            is UiState.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = matchesState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            is UiState.Success -> {
                val allMatches = matchesState.data

                if (allMatches.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SportsCricket,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = strings.emptyMatchesTitle,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = strings.emptyMatchesBody,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = onNewMatchClick,
                                    modifier = Modifier.testTag("empty_new_match_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.createFirstMatch)
                                }
                            }
                        }
                    }
                } else if (filteredMatches.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.noMatchesFiltered,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(filteredMatches, key = { it.id }) { match ->
                        MatchSummaryCard(
                            match = match,
                            isSelected = match.id == selectedMatchId,
                            onClick = { onSelectMatch(match.id) },
                            onPreview = { matchPendingPreview = match },
                            onShare = { shareMatch(match) },
                            onDelete = { matchPendingDelete = match }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }

    matchPendingDelete?.let { pending ->
        ConfirmDeleteMatchDialog(
            matchTitle = pending.title,
            onDismiss = { matchPendingDelete = null },
            onConfirm = {
                val id = pending.id
                matchPendingDelete = null
                onDeleteMatch(id)
            }
        )
    }

    matchPendingShare?.let { toShare ->
        MatchSummaryShareDialog(
            match = toShare,
            onDismiss = { matchPendingShare = null }
        )
    }

    matchPendingPreview?.let { previewing ->
        MatchPreviewDialog(
            match = previewing,
            allMatches = allSuccessMatches,
            onDismiss = { matchPendingPreview = null },
            onOpenMatch = {
                val id = previewing.id
                matchPendingPreview = null
                onSelectMatch(id)
            },
            onShare = {
                matchPendingPreview = null
                shareMatch(previewing)
            }
        )
    }

    if (showStandingsDialog) {
        com.example.ui.components.SeriesStandingsDialog(
            matches = allSuccessMatches,
            onDismiss = { showStandingsDialog = false }
        )
    }

    if (showDlsDialog) {
        com.example.ui.components.DlsCalculatorDialog(
            activeMatch = null,
            onApplyToMatch = null,
            onDismiss = { showDlsDialog = false }
        )
    }

    if (showCreateTournamentDialog) {
        com.example.ui.components.CreateTournamentDialog(
            onDismiss = { showCreateTournamentDialog = false },
            onCreate = { name, format, overs, maxB, venue, drs, doubleRR, teams, tournamentType, shuffleKo ->
                showCreateTournamentDialog = false
                onCreateTournament(name, format, overs, maxB, venue, drs, doubleRR, teams, tournamentType, shuffleKo)
            }
        )
    }

    activeTournament?.let { tn ->
        com.example.ui.components.TournamentHubDialog(
            tournament = tn,
            allMatches = allSuccessMatches,
            onDismiss = { activeTournamentId = null },
            onSaveTournament = onSaveTournament,
            onDeleteTournament = { id ->
                activeTournamentId = null
                onDeleteTournament(id)
            },
            onStartFixture = { tournament, fixture ->
                pendingFixtureStart = tournament to fixture
            },
            onOpenMatch = { matchId ->
                activeTournamentId = null
                onSelectMatch(matchId)
            }
        )
    }

    pendingFixtureStart?.let { (tn, fx) ->
        com.example.ui.components.StartTournamentFixtureDialog(
            tournament = tn,
            fixture = fx,
            onDismiss = { pendingFixtureStart = null },
            onStart = { tossW, tossD, o1, o2, bw, pitch, ump ->
                pendingFixtureStart = null
                activeTournamentId = null
                onStartFixtureMatch(tn, fx, tossW, tossD, o1, o2, bw, pitch, ump)
            }
        )
    }
}

@Composable
private fun MatchSummaryCard(
    match: CricketMatch,
    isSelected: Boolean,
    onClick: () -> Unit,
    onPreview: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val snap = match.snapshot
    val inn1 = snap.innings1
    val inn2 = snap.innings2
    val activeInn = snap.activeInnings
    Card(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (isSelected) 1.25.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh
            else MaterialTheme.colorScheme.surfaceContainer
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("match_card_${match.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (match.statusEnum == MatchStatus.LIVE) {
                        LivePulseBadge("LIVE")
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = RoundedCornerShape(99.dp)
                        ) {
                            Text(
                                text = match.statusEnum.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = match.formatEnum.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (snap.isSuperOver) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = LocalAppStrings.current.dialogs.superOverBadgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onShare, modifier = Modifier.testTag("share_match_${match.id}")) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share match scorecard",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_match_${match.id}")) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete match",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val colorA = com.example.domain.DlsAndSeries.parseColorHexOrNull(snap.teamAColorHex)
                val colorB = com.example.domain.DlsAndSeries.parseColorHexOrNull(snap.teamBColorHex)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (colorA != null) {
                        Box(Modifier.size(8.dp).background(Color(colorA), CircleShape))
                    }
                    if (colorB != null) {
                        Box(Modifier.size(8.dp).background(Color(colorB), CircleShape))
                    }
                    Text(
                        text = match.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                if (snap.seriesName.isNotBlank()) {
                    Text(
                        text = snap.seriesName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Stadium,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = buildString {
                            append(match.venue)
                            if (snap.pitchCondition.isNotBlank()) append(" • ${snap.pitchCondition}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = inn1.battingTeam,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = "${inn1.runs}/${inn1.wickets}",
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 25.sp, lineHeight = 27.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = "(${inn1.oversText})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 3.dp),
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = "VS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = inn2?.battingTeam ?: inn1.bowlingTeam,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (inn2 != null) {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = "${inn2.runs}/${inn2.wickets}",
                                style = MaterialTheme.typography.displaySmall.copy(fontSize = 25.sp, lineHeight = 27.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = "(${inn2.oversText})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 3.dp),
                                maxLines = 1
                            )
                        }
                    } else {
                        Text(
                            text = "Yet to bat",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            if (match.statusEnum == MatchStatus.LIVE && activeInn.legalBalls > 0) {
                val prob = CricketEngine.winProbabilityBatting(match, activeInn)
                WinProbabilityBar(
                    battingCode = activeInn.battingCode,
                    bowlingCode = activeInn.bowlingCode,
                    battingProbability = prob
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = match.resultText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onPreview)
                            .testTag("preview_match_${match.id}")
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.BarChart,
                                    contentDescription = "Head-to-head match preview",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "H2H",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (match.statusEnum == MatchStatus.COMPLETED) "View" else "Score",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
