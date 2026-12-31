package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stadium
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CricketMatch
import com.example.data.model.HeadToHeadMeeting
import com.example.data.model.HeadToHeadOutcome
import com.example.data.model.HeadToHeadStats
import com.example.data.model.InningsState
import com.example.data.model.MatchFormat
import com.example.data.model.MatchStatus
import com.example.data.model.TossDecision
import com.example.domain.CricketEngine
import java.util.Locale

@Composable
fun MatchPreviewDialog(
    match: CricketMatch,
    allMatches: List<CricketMatch>,
    onDismiss: () -> Unit,
    onOpenMatch: () -> Unit,
    onShare: () -> Unit
) {
    val snap = remember(match.snapshotJson) { match.snapshot }
    val inn1 = snap.innings1
    val inn2 = snap.innings2
    val activeInn = snap.activeInnings

    var formatFilter by remember(match.id) { mutableStateOf<MatchFormat?>(null) }

    val h2h = remember(allMatches, match.teamA, match.teamACode, match.teamB, match.teamBCode, formatFilter) {
        CricketEngine.computeHeadToHead(
            matches = allMatches,
            teamA = match.teamA,
            teamACode = match.teamACode,
            teamB = match.teamB,
            teamBCode = match.teamBCode,
            formatFilter = formatFilter
        )
    }

    val teamACode = match.teamACode.ifBlank { match.teamA.take(3).uppercase(Locale.ROOT) }
    val teamBCode = match.teamBCode.ifBlank { match.teamB.take(3).uppercase(Locale.ROOT) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 760.dp)
                .testTag("match_preview_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Match Preview",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$teamACode vs $teamBCode • Head-to-Head",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_match_preview")) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close match preview"
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Scrollable Content
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Match Overview Card
                    PreviewOverviewCard(
                        match = match,
                        inn1 = inn1,
                        inn2 = inn2,
                        activeInn = activeInn,
                        pitchCondition = snap.pitchCondition,
                        umpires = snap.umpires,
                        isSuperOver = snap.isSuperOver
                    )

                    // Current Match Comparison (only once deliveries/runs exist)
                    if (inn1.legalBalls > 0 || inn1.runs > 0) {
                        CurrentMatchComparisonCard(
                            inn1 = inn1,
                            inn2 = inn2
                        )
                    }

                    // Head-to-Head Comparison Stats Panel
                    HeadToHeadPanel(
                        teamACode = teamACode,
                        teamBCode = teamBCode,
                        stats = h2h,
                        selectedFormat = formatFilter,
                        onSelectFormat = { formatFilter = it }
                    )
                }

                // Footer Actions
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("preview_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                    Button(
                        onClick = onOpenMatch,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("preview_open_match_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (match.statusEnum == MatchStatus.COMPLETED) "View Scorecard" else "Open Live Score")
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewOverviewCard(
    match: CricketMatch,
    inn1: InningsState,
    inn2: InningsState?,
    activeInn: InningsState,
    pitchCondition: String,
    umpires: String,
    isSuperOver: Boolean
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                if (isSuperOver) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "SUPER OVER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = match.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                            if (pitchCondition.isNotBlank()) append(" • $pitchCondition")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (match.tossWinner.isNotBlank() || umpires.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Gavel,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = buildString {
                                if (match.tossWinner.isNotBlank()) {
                                    val dec = TossDecision.safeValueOf(match.tossDecision).label
                                    append("Toss: ${match.tossWinner} ($dec)")
                                }
                                if (match.tossWinner.isNotBlank() && umpires.isNotBlank()) append(" • ")
                                if (umpires.isNotBlank()) append("Umpires: $umpires")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = inn1.battingTeam,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${inn1.runs}/${inn1.wickets} (${inn1.oversText})",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "VS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(
                        text = inn2?.battingTeam ?: inn1.bowlingTeam,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (inn2 != null) "${inn2.runs}/${inn2.wickets} (${inn2.oversText})" else "Yet to bat",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (inn2 != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

            if (match.resultText.isNotBlank()) {
                Text(
                    text = match.resultText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun CurrentMatchComparisonCard(
    inn1: InningsState,
    inn2: InningsState?
) {
    val leftCode = inn1.battingCode.ifBlank { inn1.battingTeam.take(3).uppercase(Locale.ROOT) }
    val rightCode = (inn2?.battingCode ?: inn1.bowlingCode).ifBlank { (inn2?.battingTeam ?: inn1.bowlingTeam).take(3).uppercase(Locale.ROOT) }
    val inn1Fours = inn1.batters.sumOf { it.fours }
    val inn1Sixes = inn1.batters.sumOf { it.sixes }
    val inn2Fours = inn2?.batters?.sumOf { it.fours } ?: 0
    val inn2Sixes = inn2?.batters?.sumOf { it.sixes } ?: 0

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "This Match",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$leftCode  vs  $rightCode",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ComparisonStatRow(
                label = "Run Rate",
                left = String.format(Locale.US, "%.2f", inn1.currentRunRate),
                right = if (inn2 != null && inn2.legalBalls > 0) String.format(Locale.US, "%.2f", inn2.currentRunRate) else "—",
                leftWins = inn2 != null && inn2.legalBalls > 0 && inn1.currentRunRate > inn2.currentRunRate,
                rightWins = inn2 != null && inn2.legalBalls > 0 && inn2.currentRunRate > inn1.currentRunRate
            )
            ComparisonStatRow(
                label = "4s / 6s",
                left = "$inn1Fours / $inn1Sixes",
                right = if (inn2 != null) "$inn2Fours / $inn2Sixes" else "—",
                leftWins = inn2 != null && (inn1Fours + inn1Sixes) > (inn2Fours + inn2Sixes),
                rightWins = inn2 != null && (inn2Fours + inn2Sixes) > (inn1Fours + inn1Sixes)
            )
            ComparisonStatRow(
                label = "Extras",
                left = inn1.extrasTotal.toString(),
                right = inn2?.extrasTotal?.toString() ?: "—",
                leftWins = false,
                rightWins = false
            )
            ComparisonStatRow(
                label = "DRS Left",
                left = inn1.drsRemainingBatting.toString(),
                right = (inn2?.drsRemainingBatting ?: inn1.drsRemainingBowling).toString(),
                leftWins = false,
                rightWins = false
            )
        }
    }
}

@Composable
private fun HeadToHeadPanel(
    teamACode: String,
    teamBCode: String,
    stats: HeadToHeadStats,
    selectedFormat: MatchFormat?,
    onSelectFormat: (MatchFormat?) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("head_to_head_panel")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.BarChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Head-to-Head",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        text = "${stats.totalMeetings} played",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Format Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val options: List<Pair<MatchFormat?, String>> = listOf(
                    null to "All",
                    MatchFormat.T20I to "T20I",
                    MatchFormat.ODI to "ODI",
                    MatchFormat.TEST to "Test"
                )
                options.forEach { (fmt, lbl) ->
                    FilterChip(
                        selected = selectedFormat == fmt,
                        onClick = { onSelectFormat(fmt) },
                        label = { Text(lbl) },
                        modifier = Modifier.testTag("h2h_filter_${fmt?.name ?: "ALL"}")
                    )
                }
            }

            if (stats.totalMeetings == 0) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (selectedFormat == null) {
                                "No recorded meetings between $teamACode and $teamBCode"
                            } else {
                                "No ${selectedFormat.label} meetings between $teamACode and $teamBCode"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Completed matches you score will build their live head-to-head comparison.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // Win / Tie / Win KPI Summary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KpiColumn(
                        label = stats.teamA.code,
                        value = stats.teamA.wins.toString(),
                        sub = if (stats.teamA.wins == 1) "win" else "wins",
                        valueColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiColumn(
                        label = "TIED",
                        value = stats.ties.toString(),
                        sub = if (stats.liveMeetings > 0) "${stats.liveMeetings} live" else "draws/ties",
                        valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    KpiColumn(
                        label = stats.teamB.code,
                        value = stats.teamB.wins.toString(),
                        sub = if (stats.teamB.wins == 1) "win" else "wins",
                        valueColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Split Bar
                if (stats.completedMeetings > 0) {
                    val total = stats.completedMeetings.toFloat()
                    val aWeight = (stats.teamA.wins / total).coerceAtLeast(0f)
                    val tieWeight = (stats.ties / total).coerceAtLeast(0f)
                    val bWeight = (stats.teamB.wins / total).coerceAtLeast(0f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    ) {
                        if (aWeight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(aWeight)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                        if (tieWeight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(tieWeight)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.outline)
                            )
                        }
                        if (bWeight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(bWeight)
                                    .fillMaxHeight()
                                    .background(MaterialTheme.colorScheme.tertiary)
                            )
                        }
                    }
                } else {
                    Text(
                        text = "First meeting currently in progress — win tally updates when completed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Metric Comparison Rows
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ComparisonStatRow(
                        label = "Highest Total",
                        left = stats.teamA.highestTotal?.toString() ?: "—",
                        right = stats.teamB.highestTotal?.toString() ?: "—",
                        leftWins = stats.teamA.highestTotal != null && (stats.teamB.highestTotal == null || stats.teamA.highestTotal > stats.teamB.highestTotal),
                        rightWins = stats.teamB.highestTotal != null && (stats.teamA.highestTotal == null || stats.teamB.highestTotal > stats.teamA.highestTotal)
                    )
                    ComparisonStatRow(
                        label = "Lowest Total",
                        left = stats.teamA.lowestTotal?.toString() ?: "—",
                        right = stats.teamB.lowestTotal?.toString() ?: "—",
                        leftWins = false,
                        rightWins = false
                    )
                    ComparisonStatRow(
                        label = "Avg Score",
                        left = stats.teamA.averageScore?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                        right = stats.teamB.averageScore?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                        leftWins = (stats.teamA.averageScore ?: -1.0) > (stats.teamB.averageScore ?: -1.0) && stats.teamB.averageScore != null,
                        rightWins = (stats.teamB.averageScore ?: -1.0) > (stats.teamA.averageScore ?: -1.0) && stats.teamA.averageScore != null
                    )
                    ComparisonStatRow(
                        label = "Run Rate",
                        left = stats.teamA.runRate?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                        right = stats.teamB.runRate?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                        leftWins = (stats.teamA.runRate ?: -1.0) > (stats.teamB.runRate ?: -1.0) && stats.teamB.runRate != null,
                        rightWins = (stats.teamB.runRate ?: -1.0) > (stats.teamA.runRate ?: -1.0) && stats.teamA.runRate != null
                    )
                    ComparisonStatRow(
                        label = "Fours / Sixes",
                        left = "${stats.teamA.totalFours} / ${stats.teamA.totalSixes}",
                        right = "${stats.teamB.totalFours} / ${stats.teamB.totalSixes}",
                        leftWins = (stats.teamA.totalFours + stats.teamA.totalSixes) > (stats.teamB.totalFours + stats.teamB.totalSixes),
                        rightWins = (stats.teamB.totalFours + stats.teamB.totalSixes) > (stats.teamA.totalFours + stats.teamA.totalSixes)
                    )
                    ComparisonStatRow(
                        label = "Wickets Taken",
                        left = stats.teamA.totalWicketsTaken.toString(),
                        right = stats.teamB.totalWicketsTaken.toString(),
                        leftWins = stats.teamA.totalWicketsTaken > stats.teamB.totalWicketsTaken,
                        rightWins = stats.teamB.totalWicketsTaken > stats.teamA.totalWicketsTaken
                    )
                }

                // Recent Meetings
                if (stats.recentMeetings.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Recent Meetings",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        stats.recentMeetings.forEach { meeting ->
                            RecentMeetingRow(
                                meeting = meeting,
                                teamACode = stats.teamA.code,
                                teamBCode = stats.teamB.code
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiColumn(
    label: String,
    value: String,
    sub: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ComparisonStatRow(
    label: String,
    left: String,
    right: String,
    leftWins: Boolean,
    rightWins: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = left,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (leftWins) FontWeight.Bold else FontWeight.Medium,
            color = if (leftWins) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Start
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1.2f),
            textAlign = TextAlign.Center
        )
        Text(
            text = right,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (rightWins) FontWeight.Bold else FontWeight.Medium,
            color = if (rightWins) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun RecentMeetingRow(
    meeting: HeadToHeadMeeting,
    teamACode: String,
    teamBCode: String
) {
    val (badgeLabel, badgeBg, badgeFg) = when (meeting.outcome) {
        HeadToHeadOutcome.TEAM_A -> Triple("$teamACode WIN", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
        HeadToHeadOutcome.TEAM_B -> Triple("$teamBCode WIN", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        HeadToHeadOutcome.TIE -> Triple("TIE", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        HeadToHeadOutcome.LIVE -> Triple("LIVE", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = meeting.formatLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = meeting.venue.ifBlank { meeting.title },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(color = badgeBg, shape = RoundedCornerShape(99.dp)) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = meeting.scoreSummary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (meeting.resultText.isNotBlank()) {
                Text(
                    text = meeting.resultText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
