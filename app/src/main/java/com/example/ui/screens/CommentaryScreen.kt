package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Share
import com.example.data.model.MatchStatus
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BallEvent
import com.example.data.model.CricketMatch
import com.example.data.model.ExtraType
import com.example.data.model.InningsState
import com.example.domain.CricketEngine
import com.example.ui.components.BallPill
import com.example.ui.components.ManhattanBarChart
import com.example.ui.components.MatchSummaryShareDialog
import com.example.ui.components.PartnershipBarsChart
import com.example.ui.components.WagonWheelChart
import com.example.ui.components.WinProbabilityBar
import com.example.ui.components.WormLineChart
import com.example.ui.localization.LocalAppStrings
import com.example.ui.theme.BroadcastGold
import com.example.ui.theme.PitchEmerald
import com.example.ui.viewmodel.UiState

private enum class FeedSubTab {
    COMMENTARY,
    SCORECARD,
    ANALYTICS
}

private enum class CommentaryFilter {
    ALL,
    WICKETS,
    BOUNDARIES,
    MILESTONES,
    EXTRAS
}

@Composable
fun CommentaryScreen(
    match: CricketMatch?,
    ballsState: UiState<List<BallEvent>>,
    onSpeakCommentary: (String) -> Unit,
    onEditDelivery: ((ballSequence: Long, input: com.example.data.model.DeliveryInput) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var selectedSubTab by remember { mutableIntStateOf(0) }
    var filter by remember { mutableStateOf(CommentaryFilter.ALL) }
    var scorecardInnings by remember { mutableIntStateOf(1) }
    var showShareDialog by remember { mutableStateOf(false) }
    var ballPendingEdit by remember { mutableStateOf<BallEvent?>(null) }

    if (match == null) {
        Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Forum, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                Text(strings.noMatchSelected, style = MaterialTheme.typography.headlineSmall)
                Text(strings.noMatchSelectedFeedBody, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
        return
    }

    val snap = match.snapshot
    val activeInn = snap.activeInnings

    fun shareScorecard() {
        showShareDialog = true
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Sub-tab segmented switcher
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            FeedSubTab.entries.forEachIndexed { idx, tab ->
                val tabLabel = when (tab) {
                    FeedSubTab.COMMENTARY -> strings.subTabCommentary
                    FeedSubTab.SCORECARD -> strings.subTabScorecard
                    FeedSubTab.ANALYTICS -> strings.subTabAnalytics
                }
                SegmentedButton(
                    selected = selectedSubTab == idx,
                    onClick = { selectedSubTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = FeedSubTab.entries.size),
                    label = { Text(tabLabel, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        when (selectedSubTab) {
            0 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CommentaryFilter.entries.forEach { f ->
                        val filterLabel = when (f) {
                            CommentaryFilter.ALL -> strings.filterAll
                            CommentaryFilter.WICKETS -> strings.filterWickets
                            CommentaryFilter.BOUNDARIES -> strings.filterBoundaries
                            CommentaryFilter.MILESTONES -> strings.filterMilestones
                            CommentaryFilter.EXTRAS -> strings.filterExtras
                        }
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(filterLabel, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                val rawBalls = (ballsState as? UiState.Success)?.data ?: emptyList()
                val filteredBalls = remember(rawBalls, filter) {
                    when (filter) {
                        CommentaryFilter.ALL -> rawBalls
                        CommentaryFilter.WICKETS -> rawBalls.filter { it.wicket }
                        CommentaryFilter.BOUNDARIES -> rawBalls.filter { it.runsBat == 4L || it.runsBat == 6L }
                        CommentaryFilter.MILESTONES -> rawBalls.filter { it.milestoneTag.isNotBlank() }
                        CommentaryFilter.EXTRAS -> rawBalls.filter { it.extraTypeEnum != ExtraType.NONE }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredBalls.isEmpty()) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = strings.noDeliveriesYet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredBalls, key = { it.id.ifBlank { "seq_${it.sequence}" } }) { ball ->
                            val canEdit = match.statusEnum != MatchStatus.COMPLETED && onEditDelivery != null
                            CommentaryCard(
                                ball = ball,
                                onSpeak = { onSpeakCommentary(ball.commentary) },
                                onEdit = if (canEdit) ({ ballPendingEdit = ball }) else null
                            )
                        }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }

            1 -> {
                val inn = if (scorecardInnings == 2 && snap.innings2 != null) snap.innings2 else snap.innings1
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (snap.innings2 != null) {
                                    FilterChip(
                                        selected = scorecardInnings == 1,
                                        onClick = { scorecardInnings = 1 },
                                        label = { Text("${snap.innings1.battingCode} (${snap.innings1.runs}/${snap.innings1.wickets})") }
                                    )
                                    FilterChip(
                                        selected = scorecardInnings == 2,
                                        onClick = { scorecardInnings = 2 },
                                        label = { Text("${snap.innings2.battingCode} (${snap.innings2.runs}/${snap.innings2.wickets})") }
                                    )
                                } else {
                                    Text("${match.formatEnum.label} SCORECARD", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            FilledTonalButton(
                                onClick = ::shareScorecard,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("scorecard_share_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.share, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    item {
                        MatchInfoStrip(
                            venue = match.venue,
                            pitch = snap.pitchCondition,
                            umpires = snap.umpires,
                            drsBatting = "${inn.battingCode}: ${inn.drsRemainingBatting}",
                            drsBowling = "${inn.bowlingCode}: ${inn.drsRemainingBowling}"
                        )
                    }
                    item { ScorecardCard(inn) }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }

            2 -> {
                val winProb = remember(match, activeInn.runs, activeInn.wickets, activeInn.legalBalls) {
                    CricketEngine.winProbabilityBatting(match, activeInn)
                }
                val projections = remember(match, activeInn.runs, activeInn.legalBalls) {
                    CricketEngine.projectedScoreMatrix(match, activeInn)
                }
                val mvpList = remember(match) {
                    CricketEngine.computeMvpLeaderboard(match)
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Win Probability
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(strings.liveWinProbability, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                WinProbabilityBar(
                                    battingCode = activeInn.battingCode,
                                    bowlingCode = activeInn.bowlingCode,
                                    battingProbability = winProb
                                )
                            }
                        }
                    }

                    // Projected Score Matrix
                    if (projections.isNotEmpty() && match.currentInnings.toInt() == 1) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(strings.projectedScoreMatrix, style = MaterialTheme.typography.labelLarge, color = BroadcastGold)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        projections.forEach { (rateLabel, score) ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Text("$score", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                                                    Text(rateLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Wagon Wheel
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("${strings.wagonWheel.uppercase()} • ${activeInn.battingCode}", style = MaterialTheme.typography.labelLarge, color = PitchEmerald)
                                WagonWheelChart(shots = activeInn.shotRecords)
                            }
                        }
                    }

                    // Partnerships
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("${strings.partnerships} • ${activeInn.battingCode}", style = MaterialTheme.typography.labelLarge, color = BroadcastGold)
                                PartnershipBarsChart(
                                    partnerships = activeInn.partnershipHistory,
                                    currentRuns = activeInn.partnershipRuns,
                                    currentBalls = activeInn.partnershipBalls,
                                    currentBatters = "${activeInn.strikerName} & ${activeInn.nonStrikerName}"
                                )
                            }
                        }
                    }

                    // Manhattan Chart
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(strings.manhattanTitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                ManhattanBarChart(overs = activeInn.overSummaries)
                            }
                        }
                    }

                    // Worm Line Chart
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(strings.wormTitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                                WormLineChart(
                                    innings1Overs = snap.innings1.overSummaries,
                                    innings2Overs = snap.innings2?.overSummaries,
                                    team1Label = snap.innings1.battingCode,
                                    team2Label = snap.innings2?.battingCode
                                )
                            }
                        }
                    }

                    // MVP / Player of the Match Leaderboard
                    if (mvpList.isNotEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = BroadcastGold, modifier = Modifier.size(20.dp))
                                        Text(strings.mvpLeaderboard, style = MaterialTheme.typography.labelLarge, color = BroadcastGold)
                                    }
                                    mvpList.forEachIndexed { idx, player ->
                                        Surface(
                                            color = if (idx == 0) BroadcastGold.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "#${idx + 1}",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = if (idx == 0) BroadcastGold else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Column {
                                                        Text(
                                                            text = "${player.name} (${player.teamCode})",
                                                            style = MaterialTheme.typography.titleSmall,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = player.summary,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = "${"%.0f".format(player.points)} pts",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (idx == 0) BroadcastGold else MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }

    if (showShareDialog) {
        MatchSummaryShareDialog(
            match = match,
            onDismiss = { showShareDialog = false }
        )
    }

    val editing = ballPendingEdit
    if (editing != null && onEditDelivery != null) {
        com.example.ui.components.EditDeliveryDialog(
            ball = editing,
            onSave = { input -> onEditDelivery(editing.sequence, input) },
            onDismiss = { ballPendingEdit = null }
        )
    }
}

@Composable
private fun MatchInfoStrip(
    venue: String,
    pitch: String,
    umpires: String,
    drsBatting: String,
    drsBowling: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(venue, style = MaterialTheme.typography.titleSmall)
            Text(
                text = buildString {
                    if (pitch.isNotBlank()) append("Pitch: $pitch")
                    if (umpires.isNotBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append("Umpires: $umpires")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "DRS Remaining — $drsBatting  |  $drsBowling",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun CommentaryCard(
    ball: BallEvent,
    onSpeak: () -> Unit,
    onEdit: (() -> Unit)? = null
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = ball.overDisplay,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                BallPill(ball.displayLabel)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${ball.bowlerName} to ${ball.batterName}",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${ball.teamScoreAfter}/${ball.teamWicketsAfter}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (ball.milestoneTag.isNotBlank()) {
                    Surface(
                        color = BroadcastGold.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = ball.milestoneTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = BroadcastGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = ball.commentary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onSpeak) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Read commentary aloud",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (onEdit != null) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_ball_${ball.sequence}")
                    ) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Rounded.Edit,
                            contentDescription = "Edit this delivery",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScorecardCard(inn: InningsState) {
    val strings = LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Text(inn.battingTeam.uppercase(), style = MaterialTheme.typography.headlineMedium)
                Text("${inn.runs}/${inn.wickets} (${inn.oversText})", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(strings.batters, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(2.2f))
                Text("R", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
                Text("B", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
                Text("4s", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(30.dp), textAlign = TextAlign.End)
                Text("6s", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(30.dp), textAlign = TextAlign.End)
                Text("SR", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(46.dp), textAlign = TextAlign.End)
            }
            inn.batters.forEach { b ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(2.2f)) {
                            Text(
                                text = b.name + if (!b.isOut && (b.name == inn.strikerName || b.name == inn.nonStrikerName)) " *" else "",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(b.dismissalText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${b.runs}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
                        Text("${b.balls}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
                        Text("${b.fours}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(30.dp), textAlign = TextAlign.End)
                        Text("${b.sixes}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(30.dp), textAlign = TextAlign.End)
                        Text("%.0f".format(b.strikeRate), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(46.dp), textAlign = TextAlign.End)
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = "${strings.extras}: ${inn.extrasTotal} (wd ${inn.wides}, nb ${inn.noBalls}, b ${inn.byes}, lb ${inn.legByes}, pen ${inn.penalties})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (inn.fallOfWickets.isNotEmpty()) {
                Text(strings.fallOfWickets, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                Text(
                    text = inn.fallOfWickets.joinToString("  •  ") { "${it.wicketNumber}-${it.score} (${it.batterName}, ${it.overText})" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(strings.bowling, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(strings.bowler, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(2.1f))
                Text("O", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(36.dp), textAlign = TextAlign.End)
                Text("M", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(26.dp), textAlign = TextAlign.End)
                Text("R", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
                Text("W", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp), textAlign = TextAlign.End)
                Text("EC", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(44.dp), textAlign = TextAlign.End)
            }
            inn.bowlers.forEach { bw ->
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(bw.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(2.1f))
                    Text(bw.oversText, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(36.dp), textAlign = TextAlign.End)
                    Text("${bw.maidens}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(26.dp), textAlign = TextAlign.End)
                    Text("${bw.runsConceded}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(34.dp), textAlign = TextAlign.End)
                    Text("${bw.wickets}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error, modifier = Modifier.width(28.dp), textAlign = TextAlign.End)
                    Text("%.1f".format(bw.economy), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.width(44.dp), textAlign = TextAlign.End)
                }
            }
        }
    }
}
