package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CricketMatch
import com.example.data.model.MatchFormat
import com.example.data.model.MatchStatus
import com.example.domain.DlsAndSeries
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.LocalAppStrings
import java.util.Locale
import kotlin.math.abs

private enum class DlsScenario {
    SECOND_INN_RAIN,
    MID_CHASE_STOP,
    FIRST_INN_SHORT
}

@Composable
fun SeriesStandingsDialog(
    matches: List<CricketMatch>,
    onDismiss: () -> Unit
) {
    val seriesNames = remember(matches) { DlsAndSeries.availableSeriesNames(matches) }
    var selectedSeries by remember(seriesNames) { mutableStateOf(seriesNames.firstOrNull().orEmpty()) }
    val standings = remember(matches, selectedSeries) {
        if (selectedSeries.isNotBlank()) DlsAndSeries.computeSeriesStandings(matches, selectedSeries) else null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Points Table", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("standings_close_btn")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close points table")
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (seriesNames.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "No tournament series yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Create a Tournament from the Matches screen to manage teams, squads, fixtures, points, and Net Run Rate.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        seriesNames.forEach { name ->
                            FilterChip(
                                selected = name == selectedSeries,
                                onClick = { selectedSeries = name },
                                label = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("series_chip_${name.lowercase().replace(' ', '_')}")
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    if (standings != null) {
                        Text(
                            "${standings.completedMatches} of ${standings.totalMatches} completed  •  2 pts win, 1 pt tie/NR",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        PointsTableContent(standings = standings)
                    }
                }

                Spacer(Modifier.height(14.dp))
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
internal fun PointsTableContent(standings: DlsAndSeries.SeriesStandings) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Team", Modifier.weight(1.7f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("P", Modifier.width(24.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("W", Modifier.width(24.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("L", Modifier.width(24.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Pts", Modifier.width(30.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("NRR", Modifier.width(54.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            standings.rows.forEachIndexed { idx, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${idx + 1}. ${row.teamCode}",
                        Modifier.weight(1.7f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("${row.played}", Modifier.width(24.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.bodySmall)
                    Text("${row.won}", Modifier.width(24.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.bodySmall)
                    Text("${row.lost}", Modifier.width(24.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.bodySmall)
                    Text("${row.points}", Modifier.width(30.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    val nrrStr = String.format(Locale.US, "%+.3f", row.netRunRate)
                    Text(
                        nrrStr,
                        Modifier.width(54.dp),
                        textAlign = TextAlign.End,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (row.netRunRate >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
fun DlsCalculatorDialog(
    activeMatch: CricketMatch?,
    onApplyToMatch: ((revisedOvers: Int, revisedTarget: Int) -> Unit)?,
    onDismiss: () -> Unit
) {
    val isBn = LocalAppStrings.current.language == AppLanguage.BENGALI
    val isLiveChase = activeMatch?.snapshot?.activeInningsNumber == 2 && activeMatch.statusEnum == MatchStatus.LIVE
    val isLivePrefilled = activeMatch != null && activeMatch.statusEnum != MatchStatus.COMPLETED

    val defaultFormat = if (activeMatch?.formatEnum == MatchFormat.ODI) MatchFormat.ODI else MatchFormat.T20I
    val defaultOvers = activeMatch?.totalOvers?.toInt()?.coerceIn(1, 50)
        ?: if (defaultFormat == MatchFormat.ODI) 50 else 20
    val defaultT1Score = when {
        activeMatch == null -> if (defaultFormat == MatchFormat.ODI) 260 else 165
        activeMatch.snapshot.activeInningsNumber == 2 -> activeMatch.snapshot.innings1.runs
        else -> activeMatch.snapshot.innings1.runs.coerceAtLeast(1)
    }
    val defaultWkts = if (isLiveChase) activeMatch.snapshot.activeInnings.wickets.coerceIn(0, 9) else 0
    val defaultT2Overs = when {
        activeMatch != null && activeMatch.snapshot.dlsRevisedOvers > 0 -> activeMatch.snapshot.dlsRevisedOvers.coerceIn(1, defaultOvers)
        else -> (defaultOvers - (if (defaultFormat == MatchFormat.ODI) 10 else 4)).coerceAtLeast(5)
    }

    var scenario by remember {
        mutableStateOf(if (isLiveChase) DlsScenario.MID_CHASE_STOP else DlsScenario.SECOND_INN_RAIN)
    }
    var format by remember { mutableStateOf(defaultFormat) }
    var initOvers by remember { mutableIntStateOf(defaultOvers) }
    var t1ScoreText by remember { mutableStateOf(defaultT1Score.toString()) }
    var t1OversLost by remember { mutableStateOf("2") }
    var t2RevisedText by remember { mutableStateOf(defaultT2Overs.toString()) }
    var t2Wickets by remember { mutableIntStateOf(defaultWkts) }

    val t1Score = t1ScoreText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val t1LostDec = if (scenario == DlsScenario.FIRST_INN_SHORT) {
        DlsAndSeries.cricketOversToDecimal(t1OversLost.toDoubleOrNull() ?: 0.0).coerceIn(0.0, (initOvers - 1).coerceAtLeast(0).toDouble())
    } else 0.0
    val t2RevisedDec = DlsAndSeries.cricketOversToDecimal(t2RevisedText.toDoubleOrNull() ?: initOvers.toDouble())
        .coerceIn(1.0, initOvers.toDouble())
    val effectiveWkts = if (scenario == DlsScenario.MID_CHASE_STOP) t2Wickets.coerceIn(0, 9) else 0

    val result = remember(format, initOvers, t1Score, t1LostDec, t2RevisedDec, effectiveWkts) {
        DlsAndSeries.computeDls(
            format = format,
            initialOvers = initOvers,
            team1Score = t1Score,
            team2RevisedOvers = t2RevisedDec,
            team2WicketsLost = effectiveWkts,
            team1OversLost = t1LostDec
        )
    }

    val liveChaseRuns = if (isLiveChase) activeMatch.snapshot.activeInnings.runs else null
    val parDiff = if (liveChaseRuns != null) liveChaseRuns - result.parScore else null

    val team1Label = activeMatch?.snapshot?.innings1?.battingCode?.ifBlank { "Team 1" } ?: "Team 1"
    val team2Label = activeMatch?.snapshot?.innings2?.battingCode
        ?: activeMatch?.snapshot?.innings1?.bowlingCode?.ifBlank { "Team 2" }
        ?: "Team 2"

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
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                if (isBn) "ডিএলএস বৃষ্টি টার্গেট" else "DLS Rain Target",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (isLivePrefilled) {
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(99.dp)
                            ) {
                                Text(
                                    if (isBn) "লাইভ ম্যাচ থেকে তথ্য নেওয়া হয়েছে" else "LIVE MATCH PRE-FILLED",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        } else {
                            Text(
                                if (isBn) "বৃষ্টিতে ওভার কমলে ৩টি সহজ ধাপে নতুন টার্গেট বের করুন"
                                else "Follow 3 simple steps to calculate the rain-adjusted target.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("dls_close_btn")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close DLS calculator")
                    }
                }

                // Scenario selector pills
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (isBn) "কখন বৃষ্টি হয়েছে?" else "When did rain interrupt?",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = scenario == DlsScenario.SECOND_INN_RAIN,
                            onClick = { scenario = DlsScenario.SECOND_INN_RAIN },
                            label = {
                                Text(
                                    if (isBn) "২য় ইনিংসের আগে" else "2nd Inn Rain",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("dls_scenario_second")
                        )
                        FilterChip(
                            selected = scenario == DlsScenario.MID_CHASE_STOP,
                            onClick = { scenario = DlsScenario.MID_CHASE_STOP },
                            label = {
                                Text(
                                    if (isBn) "রান তাড়ার মাঝে" else "Mid-Chase Stop",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("dls_scenario_midchase")
                        )
                        FilterChip(
                            selected = scenario == DlsScenario.FIRST_INN_SHORT,
                            onClick = { scenario = DlsScenario.FIRST_INN_SHORT },
                            label = {
                                Text(
                                    if (isBn) "১ম ইনিংসে ওভার কাটা" else "1st Inn Shortened",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("dls_scenario_first")
                        )
                    }
                }

                // Step 1: Match & 1st Innings
                DlsStepCard(
                    stepNumber = "1",
                    title = if (isBn) "ম্যাচ ও ১ম ইনিংস" else "Match & 1st Innings",
                    subtitle = if (isBn) "বৃষ্টির আগের নির্ধারিত ওভার এবং ১ম দলের মোট রান লিখুন"
                    else "Enter the original overs and Team 1's total runs."
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(MatchFormat.T20I, MatchFormat.ODI).forEach { fmt ->
                            FilterChip(
                                selected = format == fmt,
                                onClick = {
                                    format = fmt
                                    val def = if (fmt == MatchFormat.ODI) 50 else 20
                                    initOvers = def
                                    val cur = t2RevisedText.toDoubleOrNull() ?: def.toDouble()
                                    if (cur > def) t2RevisedText = def.toString()
                                },
                                label = { Text(fmt.label) }
                            )
                        }
                    }

                    DlsStepperRow(
                        label = if (isBn) "নির্ধারিত ওভার (বৃষ্টির আগে)" else "Scheduled Overs (before rain)",
                        helper = if (isBn) "ম্যাচটি মূলত কত ওভারের ছিল" else "Full match length per side",
                        valueText = "$initOvers",
                        onMinus = {
                            if (initOvers > 5) {
                                initOvers -= 1
                                val cur = t2RevisedText.toDoubleOrNull() ?: initOvers.toDouble()
                                if (cur > initOvers) t2RevisedText = initOvers.toString()
                            }
                        },
                        onPlus = {
                            if (initOvers < 50) initOvers += 1
                        },
                        tagPrefix = "dls_init_overs"
                    )

                    OutlinedTextField(
                        value = t1ScoreText,
                        onValueChange = { t1ScoreText = it.filter(Char::isDigit).take(4) },
                        label = {
                            Text(if (isBn) "$team1Label-এর মোট রান (১ম ইনিংস)" else "$team1Label Total Runs (1st Innings)")
                        },
                        supportingText = {
                            Text(if (isBn) "প্রথমে ব্যাট করা দলের ফাইনাল বা বর্তমান রান" else "Final (or current) score of batting-first team")
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("dls_t1_score_input")
                    )
                }

                // Step 2: Rain Interruption
                DlsStepCard(
                    stepNumber = "2",
                    title = if (isBn) "বৃষ্টির বিরতি ও ওভার" else "Rain Interruption",
                    subtitle = when (scenario) {
                        DlsScenario.SECOND_INN_RAIN ->
                            if (isBn) "২য় দল মোট কত ওভার খেলার সুযোগ পাবে তা ঠিক করুন"
                            else "Set how many total overs Team 2 will get to chase."
                        DlsScenario.MID_CHASE_STOP ->
                            if (isBn) "খেলা থামার সময় কত উইকেট পড়েছে এবং ২য় দল মোট কত ওভার পাবে"
                            else "Set Team 2's revised total overs and wickets already lost."
                        DlsScenario.FIRST_INN_SHORT ->
                            if (isBn) "১ম ইনিংসে কত ওভার কাটা গেছে এবং ২য় দল কত ওভার পাবে"
                            else "Enter overs lost during 1st innings and Team 2's total overs."
                    }
                ) {
                    DlsStepperRow(
                        label = if (isBn) "$team2Label-এর নতুন মোট ওভার" else "$team2Label Total Overs (after rain)",
                        helper = if (isBn) "সর্বোচ্চ $initOvers ওভার" else "Max $initOvers overs",
                        valueText = t2RevisedText.ifBlank { "1" },
                        onMinus = {
                            val cur = t2RevisedText.toDoubleOrNull() ?: initOvers.toDouble()
                            val next = (cur - 1.0).coerceAtLeast(1.0)
                            t2RevisedText = if (next % 1.0 == 0.0) next.toInt().toString() else String.format(Locale.US, "%.1f", next)
                        },
                        onPlus = {
                            val cur = t2RevisedText.toDoubleOrNull() ?: initOvers.toDouble()
                            val next = (cur + 1.0).coerceAtMost(initOvers.toDouble())
                            t2RevisedText = if (next % 1.0 == 0.0) next.toInt().toString() else String.format(Locale.US, "%.1f", next)
                        },
                        tagPrefix = "dls_t2_overs"
                    )

                    OutlinedTextField(
                        value = t2RevisedText,
                        onValueChange = {
                            t2RevisedText = it.filter { c -> c.isDigit() || c == '.' }.take(4)
                        },
                        label = {
                            Text(if (isBn) "দশমিক ওভার লিখুন (যেমন 14.3)" else "Exact Overs (e.g. 14.3)")
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("dls_t2_overs_input")
                    )

                    if (scenario == DlsScenario.MID_CHASE_STOP) {
                        DlsStepperRow(
                            label = if (isBn) "ইতিমধ্যে পড়া উইকেট ($team2Label)" else "Wickets Lost Before Rain ($team2Label)",
                            helper = if (isBn) "উইকেট বেশি পড়লে পার স্কোর বেড়ে যায়" else "More wickets lost raises the DLS par score",
                            valueText = "$t2Wickets",
                            onMinus = { if (t2Wickets > 0) t2Wickets -= 1 },
                            onPlus = { if (t2Wickets < 9) t2Wickets += 1 },
                            tagPrefix = "dls_t2_wkts"
                        )
                    }

                    if (scenario == DlsScenario.FIRST_INN_SHORT) {
                        OutlinedTextField(
                            value = t1OversLost,
                            onValueChange = { t1OversLost = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                            label = {
                                Text(if (isBn) "১ম ইনিংসে নষ্ট হওয়া ওভার" else "Overs Lost in 1st Innings")
                            },
                            supportingText = {
                                Text(if (isBn) "বৃষ্টির কারণে ১ম দল যত ওভার কম খেলেছে" else "How many overs Team 1 lost due to rain")
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("dls_t1_lost_input")
                        )
                    }
                }

                // Step 3: Clear Result Summary Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("3", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                            }
                            Text(
                                if (isBn) "চূড়ান্ত ডিএলএস ফলাফল" else "DLS RESULT SUMMARY",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    if (isBn) "নতুন জয়ের টার্গেট" else "Revised Target",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                                Text(
                                    "${result.revisedTarget}",
                                    style = MaterialTheme.typography.displayMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.testTag("dls_revised_target_value")
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    if (isBn) "পার স্কোর (টাই)" else "Par Score (Tie)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                                Text(
                                    "${result.parScore}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        // Plain-language explanation sentence
                        val oversStr = if (t2RevisedDec % 1.0 == 0.0) t2RevisedDec.toInt().toString()
                        else String.format(Locale.US, "%.1f", t2RevisedDec)
                        val summarySentence = if (isBn) {
                            "জিততে $team2Label-কে $oversStr ওভারে ${result.revisedTarget} রান করতে হবে। এই মুহূর্তে ${result.parScore} রান হলে ম্যাচ টাই হবে।"
                        } else {
                            "$team2Label needs ${result.revisedTarget} runs in $oversStr overs to win. ${result.parScore} runs is a tie (Par score)."
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    summarySentence,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (parDiff != null && liveChaseRuns != null) {
                                    val statusText = when {
                                        parDiff > 0 -> if (isBn) "$team2Label এখন ($liveChaseRuns) পার স্কোর থেকে $parDiff রানে এগিয়ে।" else "$team2Label ($liveChaseRuns) is $parDiff runs ahead of Par."
                                        parDiff < 0 -> if (isBn) "$team2Label এখন ($liveChaseRuns) পার স্কোর থেকে ${abs(parDiff)} রানে পিছিয়ে।" else "$team2Label ($liveChaseRuns) is ${abs(parDiff)} runs behind Par."
                                        else -> if (isBn) "$team2Label এখন পার স্কোরে সমান সমান ($liveChaseRuns)!" else "$team2Label is level with Par ($liveChaseRuns)!"
                                    }
                                    Text(
                                        statusText,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (parDiff >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        // Visual Resource % Comparison Bars
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                if (isBn) "ব্যাটিং রিসোর্স তুলনা (G50: ${result.g50Used})"
                                else "Resource Comparison (G50: ${result.g50Used})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            DlsResourceBar(label = team1Label, pct = result.resourceTeam1Pct, isPrimary = true)
                            DlsResourceBar(label = team2Label, pct = result.resourceTeam2Pct, isPrimary = false)
                        }
                    }
                }

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isBn) "বন্ধ করুন" else "Close")
                    }
                    if (isLivePrefilled && onApplyToMatch != null) {
                        Button(
                            onClick = {
                                val wholeOv = t2RevisedDec.toInt().coerceIn(1, 50)
                                onApplyToMatch(wholeOv, result.revisedTarget)
                                onDismiss()
                            },
                            modifier = Modifier.weight(1.45f).testTag("dls_apply_btn")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBn) "ম্যাচে প্রয়োগ করুন" else "Apply Revised Target", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DlsStepCard(
    stepNumber: String,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stepNumber,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Column {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

@Composable
private fun DlsStepperRow(
    label: String,
    helper: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    tagPrefix: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(helper, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onMinus)
                    .testTag("${tagPrefix}_minus")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label", modifier = Modifier.size(18.dp))
                }
            }
            Text(
                valueText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(42.dp)
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onPlus)
                    .testTag("${tagPrefix}_plus")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase $label", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun DlsResourceBar(label: String, pct: Double, isPrimary: Boolean) {
    val clamped = (pct / 100.0).coerceIn(0.02, 1.0).toFloat()
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            Text(String.format(Locale.US, "%.1f%%", pct), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                        if (isPrimary) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.tertiary
                    )
            )
        }
    }
}
