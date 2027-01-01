package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CricketMatch
import com.example.data.model.DeliveryInput
import com.example.data.model.DrsOutcome
import com.example.data.model.ExtraType
import com.example.data.model.MatchStatus
import com.example.domain.CricketEngine
import com.example.ui.components.CurrentOverStrip
import com.example.ui.components.DrsReviewDialog
import com.example.ui.components.ExtrasDialog
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.ManageSquadsDialog
import com.example.ui.components.MatchSummaryShareDialog
import com.example.ui.components.ReplaceBatterDialog
import com.example.ui.components.ScoreCelebrationBadge
import com.example.ui.components.ScoreboardCelebrationOverlay
import com.example.ui.components.SelectBowlerDialog
import com.example.ui.components.ShotZonePickerDialog
import com.example.ui.components.StartSecondInningsDialog
import com.example.ui.components.SuperOverDialog
import com.example.ui.components.WicketDialog
import com.example.ui.components.WinProbabilityBar
import com.example.ui.components.rememberScoreFxState
import com.example.ui.components.scoreCounterMotion
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.LocalAppStrings
import com.example.ui.theme.BoundaryCyan
import com.example.ui.theme.BroadcastGold
import com.example.ui.theme.PitchEmerald
import com.example.ui.theme.SeamCrimson

@Composable
fun LiveScoreScreen(
    match: CricketMatch?,
    ttsEnabled: Boolean,
    hapticsEnabled: Boolean,
    commentaryLanguage: AppLanguage,
    onSelectCommentaryLanguage: (AppLanguage) -> Unit,
    onToggleTts: () -> Unit,
    onRecordDelivery: (DeliveryInput) -> Unit,
    onRecordDrsReview: (byBattingTeam: Boolean, outcome: DrsOutcome) -> Unit,
    onUndo: () -> Unit,
    onSwapStrike: () -> Unit,
    onSelectBowler: (String) -> Unit,
    onReplaceBatter: (isStriker: Boolean, newName: String) -> Unit,
    onDeclareOrEndInnings: () -> Unit,
    onStartSecondInnings: (String, String, String) -> Unit,
    onStartSuperOver: (sourceMatch: CricketMatch, battingFirstTeam: String, opener1: String, opener2: String, openingBowler: String) -> Unit,
    onUpdateSquads: (teamASquad: List<String>, teamBSquad: List<String>, teamARenames: Map<String, String>, teamBRenames: Map<String, String>) -> Unit,
    onNewMatchClick: () -> Unit,
    onApplyDlsTarget: ((revisedOvers: Int, revisedTarget: Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var showWicketDialog by remember { mutableStateOf(false) }
    var extrasInitialType by remember { mutableStateOf<ExtraType?>(null) }
    var showBowlerDialog by remember { mutableStateOf(false) }
    var replaceTargetIsStriker by remember { mutableStateOf<Boolean?>(null) }
    var showStart2ndInnings by remember { mutableStateOf(false) }
    var showSuperOverDialog by remember { mutableStateOf(false) }
    var showManageSquadsDialog by remember { mutableStateOf(false) }
    var showDrsDialog by remember { mutableStateOf(false) }
    var showDlsDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showConfirmEndInnings by remember { mutableStateOf(false) }
    var shortRunArmed by remember { mutableStateOf(false) }
    var logShotZone by remember { mutableStateOf(false) }
    var pendingRunsForShotZone by remember { mutableStateOf<Int?>(null) }

    if (match == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SportsCricket,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp)
                )
                Text(strings.noActiveMatch, style = MaterialTheme.typography.headlineMedium)
                Text(
                    strings.noActiveMatchBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(onClick = onNewMatchClick, modifier = Modifier.testTag("score_create_match_button")) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.startNewMatch)
                }
            }
        }
        return
    }

    val snap = match.snapshot
    val inn = snap.activeInnings
    val crr = inn.currentRunRate
    val rrr = CricketEngine.requiredRunRate(match, inn)
    val projected = CricketEngine.projectedScore(match, inn)
    val powerplay = CricketEngine.powerplayPhase(match.formatEnum, (inn.legalBalls / 6) + 1)
    val canScore = match.statusEnum == MatchStatus.LIVE
    val battingSquad = if (inn.battingTeam.equals(match.teamA, ignoreCase = true)) snap.teamASquad else snap.teamBSquad
    val bowlingSquad = if (inn.bowlingTeam.equals(match.teamA, ignoreCase = true)) snap.teamASquad else snap.teamBSquad
    val winProb = remember(match.id, inn.runs, inn.wickets, inn.legalBalls, match.target, match.status) {
        CricketEngine.winProbabilityBatting(match, inn)
    }
    val lastBallLabel = inn.currentOverLabels.lastOrNull()
        ?: inn.overSummaries.lastOrNull()?.labels?.lastOrNull()
        ?: ""
    val scoreFx = rememberScoreFxState(
        matchId = match.id,
        runs = inn.runs,
        wickets = inn.wickets,
        sequence = snap.nextSequence,
        lastBallLabel = lastBallLabel
    )

    fun vibrateIfEnabled(strong: Boolean = false) {
        if (hapticsEnabled) {
            haptics.performHapticFeedback(
                if (strong) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
        }
    }

    fun dispatchBatRuns(runs: Int) {
        vibrateIfEnabled(runs >= 4)
        if (logShotZone && runs > 0) {
            pendingRunsForShotZone = runs
        } else {
            onRecordDelivery(DeliveryInput(runsBat = runs, shortRun = shortRunArmed && runs > 0))
            shortRunArmed = false
        }
    }

    fun shareScorecard() {
        showShareDialog = true
    }

    val batColorHex = match.teamColorHexFor(inn.battingTeam)
    val bowlColorHex = match.teamColorHexFor(inn.bowlingTeam)
    val batColor = com.example.domain.DlsAndSeries.parseColorHexOrNull(batColorHex)?.let { Color(it) }
    val bowlColor = com.example.domain.DlsAndSeries.parseColorHexOrNull(bowlColorHex)?.let { Color(it) }

    val scoreboardHeader: @Composable () -> Unit = {
            Card(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.72f)),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surfaceContainer,
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        Color.Transparent
                                    ),
                                    radius = 520f
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (match.statusEnum == MatchStatus.LIVE) {
                                LivePulseBadge("LIVE • ${match.formatEnum.label}")
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(99.dp)
                                ) {
                                    Text(
                                        text = match.statusEnum.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (snap.isSuperOver) {
                                Surface(
                                    color = BroadcastGold.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = strings.dialogs.superOverBadgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BroadcastGold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            } else if (powerplay.isNotBlank() && canScore) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = powerplay,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (match.statusEnum != MatchStatus.COMPLETED) {
                                Surface(
                                    onClick = { showDlsDialog = true },
                                    shape = RoundedCornerShape(99.dp),
                                    color = if (snap.dlsAppliedTarget > 0) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("header_dls_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WaterDrop,
                                            contentDescription = "Open DLS rain target calculator",
                                            tint = if (snap.dlsAppliedTarget > 0) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "DLS",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (snap.dlsAppliedTarget > 0) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = ::shareScorecard,
                                modifier = Modifier.testTag("score_share_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share scorecard",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = onToggleTts,
                                modifier = Modifier.testTag("toggle_tts_button")
                            ) {
                                Icon(
                                    imageVector = if (ttsEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                    contentDescription = if (ttsEnabled) "Mute audio commentary" else "Enable audio commentary",
                                    tint = if (ttsEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (batColor != null) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .background(batColor, androidx.compose.foundation.shape.CircleShape)
                            )
                        }
                        Text(
                            text = "${inn.battingTeam.uppercase()} • ${if (match.currentInnings.toInt() == 2) strings.secondInnings else strings.firstInnings}",
                            style = MaterialTheme.typography.labelMedium,
                            color = batColor ?: MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            AnimatedContent(
                                targetState = "${inn.runs}/${inn.wickets}",
                                transitionSpec = {
                                    (slideInVertically { -it / 3 } + fadeIn()) togetherWith
                                        (slideOutVertically { it / 3 } + fadeOut())
                                },
                                modifier = Modifier.scoreCounterMotion(scoreFx),
                                label = "score_tick"
                            ) { scoreText ->
                                val baseColor = MaterialTheme.colorScheme.onSurface
                                val tintedColor = if (scoreFx.tintAlpha > 0f && scoreFx.accentColor != Color.Transparent) {
                                    lerp(baseColor, scoreFx.accentColor, scoreFx.tintAlpha)
                                } else {
                                    baseColor
                                }
                                Text(
                                    text = scoreText,
                                    style = MaterialTheme.typography.displayLarge,
                                    color = tintedColor
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "(${inn.oversText}${if (match.effectiveTotalOvers > 0) "/${match.effectiveTotalOvers}" else ""} ov" +
                                    (if (snap.isSuperOver) " • ${strings.dialogs.superOverWktLimitHint}" else "") + ")",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "CRR ${"%.2f".format(crr)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (rrr != null) {
                                Text(
                                    text = "RRR ${"%.2f".format(rrr)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (rrr > 12.0) SeamCrimson else BroadcastGold
                                )
                            } else if (projected != null) {
                                Text(
                                    text = "PROJ $projected",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = match.resultText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (inn.legalBalls > 0 || match.target > 0) {
                        Spacer(Modifier.height(10.dp))
                        WinProbabilityBar(
                            battingCode = inn.battingCode,
                            bowlingCode = inn.bowlingCode,
                            battingProbability = winProb,
                            battingColor = batColor,
                            bowlingColor = bowlColor
                        )
                    }

                    AnimatedVisibility(visible = inn.freeHitActive) {
                        Surface(
                            color = BroadcastGold.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = BroadcastGold, modifier = Modifier.size(18.dp))
                                Text(
                                    text = strings.freeHitActive,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BroadcastGold
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            StatMiniChip(strings.partnership, "${inn.partnershipRuns} (${inn.partnershipBalls})")
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        Box(modifier = Modifier.weight(1.25f)) {
                            val penText = if (inn.penalties > 0) " p${inn.penalties}" else ""
                            StatMiniChip(strings.extras, "${inn.extrasTotal} (w${inn.wides} nb${inn.noBalls} b${inn.byes} lb${inn.legByes}$penText)")
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            StatMiniChip(strings.drsLeft, "${inn.battingCode} ${inn.drsRemainingBatting} • ${inn.bowlingCode} ${inn.drsRemainingBowling}")
                        }
                    }
                    if (snap.pitchCondition.isNotBlank() || snap.umpires.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = buildString {
                                if (snap.pitchCondition.isNotBlank()) append("Pitch: ${snap.pitchCondition}")
                                if (snap.umpires.isNotBlank()) {
                                    if (isNotEmpty()) append("  •  ")
                                    append("Umpires: ${snap.umpires}")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    }
                    ScoreboardCelebrationOverlay(
                        fx = scoreFx,
                        modifier = Modifier.matchParentSize()
                    )
                    ScoreCelebrationBadge(
                        fx = scoreFx,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 14.dp)
                    )
                }
            }
    }

    val statusBanners: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Match Completed — 1-Tap Broadcast Summary Image Poster CTA
        if (match.statusEnum == MatchStatus.COMPLETED) {
            val posterTitle = when (strings.language) {
                AppLanguage.BENGALI -> "ম্যাচ শেষ • সামারি ইমেজ শেয়ার করুন"
                AppLanguage.HINDI -> "मैच समाप्त • समरी इमेज शेयर करें"
                AppLanguage.URDU -> "میچ مکمل • سمری امیج شیئر کریں"
                AppLanguage.ENGLISH -> "Match Complete • Share Summary Card"
            }
            val sharePosterBtn = when (strings.language) {
                AppLanguage.BENGALI -> "ইমেজ দেখুন ও শেয়ার"
                AppLanguage.HINDI -> "इमेज देखें व शेयर"
                AppLanguage.URDU -> "امیج دیکھیں اور شیئر"
                AppLanguage.ENGLISH -> "Share Poster"
            }
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(posterTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(match.resultText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { showShareDialog = true }, modifier = Modifier.testTag("completed_share_poster_button")) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(sharePosterBtn, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Tie / Super Over hint banner
        if (match.statusEnum == MatchStatus.COMPLETED && match.resultText.contains("Tied", ignoreCase = true)) {
            Surface(
                color = BroadcastGold.copy(alpha = 0.18f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.tiedTitle, style = MaterialTheme.typography.titleMedium, color = BroadcastGold)
                        Text(strings.tiedBody, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = { showSuperOverDialog = true },
                        modifier = Modifier.testTag("start_super_over_button")
                    ) {
                        Text(strings.superOver)
                    }
                }
            }
        }

        // Innings Break / Completed Action Banner
        if (match.statusEnum == MatchStatus.INNINGS_BREAK) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.inningsBreak, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            "Target ${match.target} ${strings.runsWord} — ${inn.bowlingTeam}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Button(onClick = { showStart2ndInnings = true }, modifier = Modifier.testTag("start_second_innings_button")) {
                        Text(strings.start2ndInn)
                    }
                }
            }
        }

        // Need New Bowler Prompt
        if (snap.needNewBowler && canScore) {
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
                        Text(strings.overComplete, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text(strings.selectBowlerPrompt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    Button(onClick = { showBowlerDialog = true }, modifier = Modifier.testTag("pick_next_bowler_button")) {
                        Text(strings.chooseBowler)
                    }
                }
            }
        }
        }
    }

    val scoringKeypadCard: @Composable () -> Unit = {
            Card(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Scorer Tools — cleanly aligned right above Score Delivery for quick shot direction & modifiers
                    if (canScore) {
                        val scorerToolsTitle = when (strings.language) {
                            AppLanguage.BENGALI -> "স্কোরার টুলস"
                            AppLanguage.HINDI -> "स्कोरर टूल्स"
                            AppLanguage.URDU -> "اسکورر ٹولز"
                            AppLanguage.ENGLISH -> "SCORER TOOLS"
                        }
                        val activeToolBadge = when {
                            shortRunArmed && logShotZone -> "${strings.shortRun} • ${strings.wagonWheel}"
                            shortRunArmed -> "${strings.shortRun} (-1)"
                            logShotZone -> "${strings.wagonWheel} ON"
                            else -> null
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = scorerToolsTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (activeToolBadge != null) {
                                    Text(
                                        text = activeToolBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (shortRunArmed) BroadcastGold else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = shortRunArmed,
                                    onClick = { shortRunArmed = !shortRunArmed },
                                    leadingIcon = { Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(strings.shortRun, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("toggle_short_run_chip")
                                )
                                FilterChip(
                                    selected = logShotZone,
                                    onClick = { logShotZone = !logShotZone },
                                    leadingIcon = { Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(strings.wagonWheel, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("toggle_shot_zone_chip")
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { showDrsDialog = true },
                                    leadingIcon = { Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(strings.drsReview, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("open_drs_chip")
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { showManageSquadsDialog = true },
                                    leadingIcon = { Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(strings.dialogs.manageSquadsButton, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("open_manage_squads_chip")
                                )
                                FilterChip(
                                    selected = snap.dlsAppliedTarget > 0,
                                    onClick = { showDlsDialog = true },
                                    label = { Text("DLS", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("open_dls_chip")
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (canScore) strings.scoreDelivery else "${strings.scoringLocked} (${match.statusEnum.label})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (match.target > 0 && canScore) {
                            Text(
                                text = "TARGET ${match.target}",
                                style = MaterialTheme.typography.labelSmall,
                                color = BroadcastGold
                            )
                        }
                    }

                    // Primary run buttons row
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ScorePadKey("0", strings.dot, canScore && !snap.needNewBowler, MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f).testTag("score_0")) {
                            dispatchBatRuns(0)
                        }
                        ScorePadKey("1", strings.run, canScore && !snap.needNewBowler, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f).testTag("score_1")) {
                            dispatchBatRuns(1)
                        }
                        ScorePadKey("2", strings.runs, canScore && !snap.needNewBowler, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f).testTag("score_2")) {
                            dispatchBatRuns(2)
                        }
                        ScorePadKey("3", strings.runs, canScore && !snap.needNewBowler, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f).testTag("score_3")) {
                            dispatchBatRuns(3)
                        }
                    }

                    // Boundaries + Wicket row
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ScorePadKey("4", strings.four, canScore && !snap.needNewBowler, BoundaryCyan, Color(0xFF042630), Modifier.weight(1f).testTag("score_4")) {
                            dispatchBatRuns(4)
                        }
                        ScorePadKey("6", strings.six, canScore && !snap.needNewBowler, BroadcastGold, Color(0xFF211400), Modifier.weight(1f).testTag("score_6")) {
                            dispatchBatRuns(6)
                        }
                        ScorePadKey("W", strings.wicket, canScore && !snap.needNewBowler, SeamCrimson, Color.White, Modifier.weight(1.2f).testTag("score_wicket")) {
                            vibrateIfEnabled(true); showWicketDialog = true
                        }
                    }

                    // Extras row
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        ExtraKey("WD", canScore && !snap.needNewBowler, Modifier.weight(1f).testTag("extra_wd")) {
                            vibrateIfEnabled(); extrasInitialType = ExtraType.WIDE
                        }
                        ExtraKey("NB", canScore && !snap.needNewBowler, Modifier.weight(1f).testTag("extra_nb")) {
                            vibrateIfEnabled(); extrasInitialType = ExtraType.NO_BALL
                        }
                        ExtraKey("BYE", canScore && !snap.needNewBowler, Modifier.weight(1f).testTag("extra_b")) {
                            vibrateIfEnabled(); extrasInitialType = ExtraType.BYE
                        }
                        ExtraKey("LB", canScore && !snap.needNewBowler, Modifier.weight(1f).testTag("extra_lb")) {
                            vibrateIfEnabled(); extrasInitialType = ExtraType.LEG_BYE
                        }
                        ExtraKey("+5P", canScore && !snap.needNewBowler, Modifier.weight(1f).testTag("extra_pen")) {
                            vibrateIfEnabled(); onRecordDelivery(DeliveryInput(extraType = ExtraType.PENALTY, extraRuns = 5))
                        }
                    }

                    // Match control actions row (allow Undo on INNINGS_BREAK too!)
                    val canUndo = (canScore || match.statusEnum == MatchStatus.INNINGS_BREAK) && snap.previousSnapshotsJson.isNotEmpty()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { vibrateIfEnabled(); onUndo() },
                            enabled = canUndo,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).testTag("undo_ball_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.undo, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { vibrateIfEnabled(); onSwapStrike() },
                            enabled = canScore,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).testTag("swap_strike_button")
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.swap, style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = { showConfirmEndInnings = true },
                            enabled = canScore,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1.1f).testTag("end_innings_button")
                        ) {
                            Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.endInn, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
    }

    val battersBowlerCard: @Composable () -> Unit = {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(strings.batters, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(2f))
                        Text("R(B)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(64.dp), textAlign = TextAlign.End)
                        Text("4s/6s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(50.dp), textAlign = TextAlign.End)
                        Text("SR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(50.dp), textAlign = TextAlign.End)
                    }
                    BatterLine(
                        name = inn.striker.name,
                        runs = inn.striker.runs,
                        balls = inn.striker.balls,
                        fours = inn.striker.fours,
                        sixes = inn.striker.sixes,
                        sr = inn.striker.strikeRate,
                        isStriker = true,
                        showStar = !inn.striker.isOut && match.statusEnum != MatchStatus.COMPLETED,
                        onClick = { if (canScore) replaceTargetIsStriker = true }
                    )
                    BatterLine(
                        name = inn.nonStriker.name,
                        runs = inn.nonStriker.runs,
                        balls = inn.nonStriker.balls,
                        fours = inn.nonStriker.fours,
                        sixes = inn.nonStriker.sixes,
                        sr = inn.nonStriker.strikeRate,
                        isStriker = false,
                        showStar = false,
                        onClick = { if (canScore) replaceTargetIsStriker = false }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val bw = inn.currentBowler
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = canScore) { showBowlerDialog = true }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.8f)) {
                            Text(strings.bowler, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(bw.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("${bw.wickets}-${bw.runsConceded}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(64.dp), textAlign = TextAlign.End)
                        Text("${bw.oversText} ov", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(56.dp), textAlign = TextAlign.End)
                        Text("%.1f".format(bw.economy), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.width(46.dp), textAlign = TextAlign.End)
                    }
                }
            }
    }

    val currentOverCard: @Composable () -> Unit = {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                CurrentOverStrip(
                    overNumber = inn.legalBalls / 6,
                    labels = inn.currentOverLabels,
                    overRuns = inn.currentOverTotalRuns,
                    modifier = Modifier.padding(14.dp)
                )
            }
    }

    val commentaryLanguageCard: @Composable () -> Unit = {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.commentaryLanguageLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = commentaryLanguage == lang,
                            onClick = { onSelectCommentaryLanguage(lang) },
                            label = { Text(lang.nativeLabel, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("score_comm_lang_${lang.code}")
                        )
                    }
                }
            }
        }
    }

    val hasBanner = match.statusEnum == MatchStatus.COMPLETED ||
        match.statusEnum == MatchStatus.INNINGS_BREAK ||
        (snap.needNewBowler && canScore)

    androidx.compose.foundation.layout.BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isBroadcastWide = maxWidth >= 680.dp
        if (isBroadcastWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LazyColumn(
                    modifier = Modifier.weight(1.15f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { scoreboardHeader() }
                    if (hasBanner) item { statusBanners() }
                    item { scoringKeypadCard() }
                    item { Spacer(Modifier.height(64.dp)) }
                }
                LazyColumn(
                    modifier = Modifier.weight(0.85f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { battersBowlerCard() }
                    item { currentOverCard() }
                    if (canScore) item { commentaryLanguageCard() }
                    item { Spacer(Modifier.height(64.dp)) }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { scoreboardHeader() }
                if (hasBanner) item { statusBanners() }
                item { scoringKeypadCard() }
                item { battersBowlerCard() }
                item { currentOverCard() }
                if (canScore) item { commentaryLanguageCard() }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }

    if (pendingRunsForShotZone != null) {
        val r = pendingRunsForShotZone!!
        ShotZonePickerDialog(
            runs = r,
            onDismiss = { pendingRunsForShotZone = null },
            onSelect = { zone ->
                pendingRunsForShotZone = null
                onRecordDelivery(
                    DeliveryInput(
                        runsBat = r,
                        shortRun = shortRunArmed && r > 0,
                        shotZone = zone
                    )
                )
                shortRunArmed = false
            }
        )
    }

    if (showDrsDialog) {
        DrsReviewDialog(
            innings = inn,
            onDismiss = { showDrsDialog = false },
            onConfirm = { byBatting, outcome ->
                showDrsDialog = false
                onRecordDrsReview(byBatting, outcome)
            }
        )
    }

    if (showDlsDialog) {
        com.example.ui.components.DlsCalculatorDialog(
            activeMatch = match,
            onApplyToMatch = onApplyDlsTarget,
            onDismiss = { showDlsDialog = false }
        )
    }

    if (showWicketDialog) {
        WicketDialog(
            innings = inn,
            battingSquad = battingSquad,
            maxWickets = snap.maxWickets,
            onManageSquads = {
                showWicketDialog = false
                showManageSquadsDialog = true
            },
            onDismiss = { showWicketDialog = false },
            onConfirm = { delivery ->
                showWicketDialog = false
                onRecordDelivery(delivery)
            }
        )
    }

    if (extrasInitialType != null) {
        ExtrasDialog(
            initialType = extrasInitialType!!,
            onDismiss = { extrasInitialType = null },
            onConfirm = { delivery ->
                extrasInitialType = null
                onRecordDelivery(delivery)
            }
        )
    }

    if (showBowlerDialog) {
        SelectBowlerDialog(
            innings = inn,
            bowlingSquad = bowlingSquad,
            maxOversPerBowler = match.maxOversPerBowler.toInt(),
            onManageSquads = {
                showBowlerDialog = false
                showManageSquadsDialog = true
            },
            onDismiss = { showBowlerDialog = false },
            onSelect = { name ->
                showBowlerDialog = false
                onSelectBowler(name)
            }
        )
    }

    if (replaceTargetIsStriker != null) {
        val isStr = replaceTargetIsStriker!!
        ReplaceBatterDialog(
            currentName = if (isStr) inn.strikerName else inn.nonStrikerName,
            otherEndName = if (isStr) inn.nonStrikerName else inn.strikerName,
            innings = inn,
            squad = battingSquad,
            onManageSquads = {
                replaceTargetIsStriker = null
                showManageSquadsDialog = true
            },
            onDismiss = { replaceTargetIsStriker = null },
            onConfirm = { newName ->
                replaceTargetIsStriker = null
                onReplaceBatter(isStr, newName)
            }
        )
    }

    if (showManageSquadsDialog) {
        ManageSquadsDialog(
            match = match,
            onDismiss = { showManageSquadsDialog = false },
            onSave = { sqA, sqB, renA, renB ->
                showManageSquadsDialog = false
                onUpdateSquads(sqA, sqB, renA, renB)
            }
        )
    }

    if (showStart2ndInnings) {
        StartSecondInningsDialog(
            chasingTeam = inn.bowlingTeam,
            target = match.target.toInt(),
            chasingSquad = bowlingSquad,
            bowlingSquad = battingSquad,
            onDismiss = { showStart2ndInnings = false },
            onStart = { o1, o2, bw ->
                showStart2ndInnings = false
                onStartSecondInnings(o1, o2, bw)
            }
        )
    }

    if (showSuperOverDialog) {
        SuperOverDialog(
            match = match,
            onDismiss = { showSuperOverDialog = false },
            onStart = { battingFirstTeam, o1, o2, bw ->
                showSuperOverDialog = false
                onStartSuperOver(match, battingFirstTeam, o1, o2, bw)
            }
        )
    }

    if (showConfirmEndInnings) {
        val isSecondInnings = snap.activeInningsNumber == 2
        AlertDialog(
            onDismissRequest = { showConfirmEndInnings = false },
            title = {
                Text(
                    text = if (isSecondInnings) "End Match?" else "End 1st Innings?",
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Text(
                    text = if (isSecondInnings) {
                        "This will finalize the result (${inn.battingCode} ${inn.runs}/${inn.wickets}) and permanently lock scoring and Undo for this match."
                    } else {
                        "This will close ${inn.battingTeam}'s innings at ${inn.runs}/${inn.wickets} (${inn.oversText} ov) and set a target of ${inn.runs + 1}."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            dismissButton = {
                TextButton(onClick = { showConfirmEndInnings = false }) {
                    Text(strings.cancel)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmEndInnings = false
                        onDeclareOrEndInnings()
                    },
                    modifier = Modifier.testTag("confirm_end_innings_button")
                ) {
                    Text(if (isSecondInnings) "End Match" else strings.endInn)
                }
            }
        )
    }

    if (showShareDialog) {
        MatchSummaryShareDialog(
            match = match,
            onDismiss = { showShareDialog = false }
        )
    }
}

@Composable
private fun StatMiniChip(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BatterLine(
    name: String,
    runs: Int,
    balls: Int,
    fours: Int,
    sixes: Int,
    sr: Double,
    isStriker: Boolean,
    showStar: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (isStriker) MaterialTheme.colorScheme.primary.copy(alpha = 0.11f) else Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(2f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isStriker) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(BroadcastGold, androidx.compose.foundation.shape.CircleShape)
                    )
                }
                Text(
                    text = if (showStar) "$name *" else name,
                    style = if (isStriker) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyLarge,
                    color = if (isStriker) BroadcastGold else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "$runs($balls)",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.width(64.dp),
                textAlign = TextAlign.End
            )
            Text(
                text = "$fours/$sixes",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(50.dp),
                textAlign = TextAlign.End
            )
            Text(
                text = "%.0f".format(sr),
                style = MaterialTheme.typography.labelMedium,
                color = if (sr >= 150.0) PitchEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(50.dp),
                textAlign = TextAlign.End
            )
        }
    }
}

@Composable
private fun ScorePadKey(
    mainText: String,
    subText: String,
    enabled: Boolean,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.35f),
        border = BorderStroke(
            1.dp,
            if (enabled) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.03f)
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.height(62.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = mainText,
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 27.sp, lineHeight = 27.sp, fontWeight = FontWeight.ExtraBold),
                color = if (enabled) contentColor else contentColor.copy(alpha = 0.45f)
            )
            Text(
                text = subText,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = if (enabled) contentColor.copy(alpha = 0.85f) else contentColor.copy(alpha = 0.35f)
            )
        }
    }
}

@Composable
private fun ExtraKey(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (enabled) 1f else 0.4f),
        border = BorderStroke(1.dp, BroadcastGold.copy(alpha = if (enabled) 0.36f else 0.12f)),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = if (enabled) 1f else 0.4f)
            )
        }
    }
}
