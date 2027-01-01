package com.example.domain

import com.example.data.model.BallEvent
import com.example.data.model.BatterStat
import com.example.data.model.BowlerStat
import com.example.data.model.CricketMatch
import com.example.data.model.DeliveryInput
import com.example.data.model.DrsOutcome
import com.example.data.model.ExtraType
import com.example.data.model.FallOfWicket
import com.example.data.model.HeadToHeadMeeting
import com.example.data.model.HeadToHeadOutcome
import com.example.data.model.HeadToHeadStats
import com.example.data.model.HeadToHeadTeamStats
import com.example.data.model.InningsState
import com.example.data.model.MatchFormat
import com.example.data.model.MatchSnapshot
import com.example.data.model.MatchSnapshotCodec
import com.example.data.model.MatchStatus
import com.example.data.model.MilestoneAlert
import com.example.data.model.MvpPlayer
import com.example.data.model.OverSummary
import com.example.data.model.PartnershipRecord
import com.example.data.model.ScoringResult
import com.example.data.model.ShotRecord
import com.example.data.model.TossDecision
import com.example.data.model.UserProfile
import com.example.data.model.WicketType
import com.example.ui.localization.AppLanguage
import java.util.Locale
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Pure Kotlin international cricket scoring engine implementing MCC Laws:
 * - T20I, ODI, Test, and Custom formats
 * - Powerplay phase tracking & DRS review management
 * - Wides, No-Balls, Byes, Leg-Byes, Penalty Runs (+5), Short Runs (-1)
 * - Free Hit enforcement on No-Ball in white-ball formats
 * - All 10 official dismissal modes (bowler credit vs non-credit)
 * - Exact over run totals, maiden & hat-trick detection, partnership history
 * - Shot Zone / Wagon Wheel tracking, Win Probability model, and MVP leaderboard
 * - Formatted shareable match scorecard & player stat cards
 */
object CricketEngine {

    /**
     * Single source of truth for legal dismissal types under MCC Laws,
     * shared by both the scoring engine and WicketDialog UI.
     */
    fun allowedWicketTypes(extraType: ExtraType, isFreeHit: Boolean): List<WicketType> = when (extraType) {
        ExtraType.PENALTY -> emptyList()
        ExtraType.WIDE -> {
            val base = listOf(
                WicketType.RUN_OUT,
                WicketType.STUMPED,
                WicketType.HIT_WICKET,
                WicketType.OBSTRUCTING_FIELD
            )
            if (isFreeHit) base.filter { it.allowedOnFreeHit } else base
        }
        ExtraType.NO_BALL -> WicketType.entries.filter { it.allowedOnFreeHit }
        else -> if (isFreeHit) WicketType.entries.filter { it.allowedOnFreeHit } else WicketType.entries
    }

    fun createInitialSnapshot(
        teamA: String,
        teamACode: String,
        teamB: String,
        teamBCode: String,
        tossWinner: String,
        tossDecision: TossDecision,
        format: MatchFormat = MatchFormat.T20I,
        opener1: String,
        opener2: String,
        openingBowler: String,
        teamASquad: List<String> = emptyList(),
        teamBSquad: List<String> = emptyList(),
        pitchCondition: String = "Balanced Night Track",
        umpires: String = "",
        isSuperOver: Boolean = false,
        seriesName: String = "",
        teamAColorHex: String = "",
        teamBColorHex: String = ""
    ): MatchSnapshot {
        val safeTeamA = teamA.trim()
        val safeTeamB = teamB.trim()
        val safeTossWinner = tossWinner.trim()
        val teamABatsFirst = (safeTossWinner.equals(safeTeamA, ignoreCase = true) && tossDecision == TossDecision.BAT) ||
            (safeTossWinner.equals(safeTeamB, ignoreCase = true) && tossDecision == TossDecision.BOWL)
        val battingTeam = if (teamABatsFirst) safeTeamA else safeTeamB
        val battingCode = if (teamABatsFirst) teamACode else teamBCode
        val bowlingTeam = if (teamABatsFirst) safeTeamB else safeTeamA
        val bowlingCode = if (teamABatsFirst) teamBCode else teamACode

        val safeOpener1 = opener1.trim().ifBlank { "$battingCode Opener 1" }
        val safeOpener2 = opener2.trim().ifBlank { "$battingCode Opener 2" }
        val safeBowler = openingBowler.trim().ifBlank { "$bowlingCode Bowler 1" }

        val inn1 = InningsState(
            inningsNumber = 1,
            battingTeam = battingTeam,
            bowlingTeam = bowlingTeam,
            battingCode = battingCode,
            bowlingCode = bowlingCode,
            strikerName = safeOpener1,
            nonStrikerName = safeOpener2,
            currentBowlerName = safeBowler,
            drsRemainingBatting = format.defaultDrsReviews,
            drsRemainingBowling = format.defaultDrsReviews,
            batters = listOf(BatterStat(safeOpener1), BatterStat(safeOpener2)),
            bowlers = listOf(BowlerStat(safeBowler))
        )
        return MatchSnapshot(
            innings1 = inn1,
            activeInningsNumber = 1,
            nextSequence = 1L,
            teamASquad = teamASquad,
            teamBSquad = teamBSquad,
            pitchCondition = pitchCondition.ifBlank { "Balanced Night Track" },
            umpires = umpires.trim(),
            isSuperOver = isSuperOver,
            seriesName = seriesName.trim().take(60),
            teamAColorHex = DlsAndSeries.sanitizeHex(teamAColorHex),
            teamBColorHex = DlsAndSeries.sanitizeHex(teamBColorHex)
        )
    }

    fun buildSuperOverTitle(baseTitle: String): String {
        val trimmed = baseTitle.trim().ifBlank { "Match" }
        val numberedMatch = Regex("""^(.*?)\s*•\s*Super Over(?:\s+(\d+))?$""", RegexOption.IGNORE_CASE).matchEntire(trimmed)
        val result = if (numberedMatch != null) {
            val core = numberedMatch.groupValues[1].trim().ifBlank { "Match" }
            val nextNum = (numberedMatch.groupValues[2].toIntOrNull() ?: 1) + 1
            "$core • Super Over $nextNum"
        } else {
            "$trimmed • Super Over"
        }
        return if (result.length <= 120) result else result.take(120).trimEnd()
    }

    fun startSecondInnings(
        match: CricketMatch,
        opener1: String,
        opener2: String,
        openingBowler: String
    ): Pair<MatchSnapshot, Int> {
        val current = match.snapshot
        val inn1 = current.innings1.copy(isCompleted = true)
        val target = inn1.runs + 1
        val safeO1 = opener1.trim().ifBlank { "${inn1.bowlingCode} Opener 1" }
        val safeO2 = opener2.trim().ifBlank { "${inn1.bowlingCode} Opener 2" }
        val safeB = openingBowler.trim().ifBlank { "${inn1.battingCode} Bowler 1" }
        val drs = match.formatEnum.defaultDrsReviews
        val inn2 = InningsState(
            inningsNumber = 2,
            battingTeam = inn1.bowlingTeam,
            bowlingTeam = inn1.battingTeam,
            battingCode = inn1.bowlingCode,
            bowlingCode = inn1.battingCode,
            strikerName = safeO1,
            nonStrikerName = safeO2,
            currentBowlerName = safeB,
            drsRemainingBatting = drs,
            drsRemainingBowling = drs,
            batters = listOf(BatterStat(safeO1), BatterStat(safeO2)),
            bowlers = listOf(BowlerStat(safeB))
        )
        val updatedTeamASquad = if (inn1.battingTeam.equals(match.teamA, ignoreCase = true)) {
            appendPlayerIfMissing(current.teamASquad, safeB)
        } else {
            appendPlayerIfMissing(appendPlayerIfMissing(current.teamASquad, safeO1), safeO2)
        }
        val updatedTeamBSquad = if (inn1.battingTeam.equals(match.teamA, ignoreCase = true)) {
            appendPlayerIfMissing(appendPlayerIfMissing(current.teamBSquad, safeO1), safeO2)
        } else {
            appendPlayerIfMissing(current.teamBSquad, safeB)
        }
        return MatchSnapshot(
            innings1 = inn1,
            innings2 = inn2,
            activeInningsNumber = 2,
            nextSequence = current.nextSequence,
            needNewBowler = false,
            teamASquad = updatedTeamASquad,
            teamBSquad = updatedTeamBSquad,
            pitchCondition = current.pitchCondition,
            umpires = current.umpires,
            previousSnapshotsJson = emptyList(),
            isSuperOver = current.isSuperOver
        ) to target
    }

    fun applyDelivery(
        match: CricketMatch,
        userId: String,
        input: DeliveryInput,
        commentaryLanguage: AppLanguage = AppLanguage.ENGLISH
    ): ScoringResult {
        val snapshot = match.snapshot
        val undoFrame = MatchSnapshotCodec.encode(snapshot, includeUndoHistory = false)
        val format = match.formatEnum
        val totalOvers = match.effectiveTotalOvers
        val isWhiteBall = format != MatchFormat.TEST
        val inn = snapshot.activeInnings

        val alerts = mutableListOf<MilestoneAlert>()
        val isLegalDelivery = input.extraType != ExtraType.WIDE &&
            input.extraType != ExtraType.NO_BALL &&
            input.extraType != ExtraType.PENALTY

        val isFreeHitNow = inn.freeHitActive
        val allowedWickets = allowedWicketTypes(input.extraType, isFreeHitNow)
        val effectiveWicket = input.isWicket && input.wicketType in allowedWickets

        // MCC Law 18: Short run only applies to running runs (1..3), never to a boundary 4 or 6.
        val rawBatRuns = if (input.extraType == ExtraType.NONE || input.extraType == ExtraType.NO_BALL) {
            val deduction = if (input.shortRun && input.runsBat in 1..3) 1 else 0
            (input.runsBat - deduction).coerceAtLeast(0)
        } else 0

        val effectiveExtraRuns = when (input.extraType) {
            ExtraType.BYE, ExtraType.LEG_BYE -> input.extraRuns.coerceAtLeast(1)
            ExtraType.WIDE, ExtraType.NO_BALL -> input.extraRuns.coerceAtLeast(0)
            ExtraType.PENALTY -> 5
            ExtraType.NONE -> 0
        }

        val extraAdded = when (input.extraType) {
            ExtraType.NONE -> 0
            ExtraType.WIDE -> 1 + effectiveExtraRuns
            ExtraType.NO_BALL -> 1 + effectiveExtraRuns
            ExtraType.BYE -> effectiveExtraRuns
            ExtraType.LEG_BYE -> effectiveExtraRuns
            ExtraType.PENALTY -> 5
        }

        val totalRunsAdded = rawBatRuns + extraAdded
        // On a No-Ball: bowler concedes 1 NB penalty + any runs scored off the bat (including 4 or 6!).
        // Byes/leg-byes taken on a No-Ball are team extras, not charged to bowler.
        val bowlerRunsCharged = when (input.extraType) {
            ExtraType.NONE -> rawBatRuns
            ExtraType.WIDE -> extraAdded
            ExtraType.NO_BALL -> 1 + rawBatRuns
            ExtraType.BYE, ExtraType.LEG_BYE, ExtraType.PENALTY -> 0
        }

        // Update batter stats
        val battersMap = inn.batters.associateBy { it.name }.toMutableMap()
        val strikerStat = battersMap[inn.strikerName] ?: BatterStat(inn.strikerName)
        val batterFacesBall = input.extraType != ExtraType.WIDE && input.extraType != ExtraType.PENALTY
        var updatedStriker = strikerStat.copy(
            runs = strikerStat.runs + rawBatRuns,
            balls = strikerStat.balls + if (batterFacesBall) 1 else 0,
            fours = strikerStat.fours + if (rawBatRuns == 4) 1 else 0,
            sixes = strikerStat.sixes + if (rawBatRuns == 6) 1 else 0
        )

        var milestoneTag = ""
        if (!updatedStriker.hitFiftyAlerted && updatedStriker.runs >= 50 && updatedStriker.runs < 100) {
            updatedStriker = updatedStriker.copy(hitFiftyAlerted = true)
            milestoneTag = "FIFTY"
            alerts += MilestoneAlert(
                title = "HALF-CENTURY! ${updatedStriker.name}",
                body = "${updatedStriker.runs} (${updatedStriker.balls}b) • ${updatedStriker.fours}×4 ${updatedStriker.sixes}×6",
                tag = "50"
            )
        } else if (!updatedStriker.hitHundredAlerted && updatedStriker.runs >= 100 && updatedStriker.runs < 150) {
            updatedStriker = updatedStriker.copy(hitHundredAlerted = true)
            milestoneTag = "CENTURY"
            alerts += MilestoneAlert(
                title = "CENTURY! ${updatedStriker.name}",
                body = "Magnificent 100! ${updatedStriker.runs} (${updatedStriker.balls}b) • ${inn.battingCode} ${inn.runs + totalRunsAdded}/${inn.wickets}",
                tag = "100"
            )
        } else if (!updatedStriker.hit150Alerted && updatedStriker.runs >= 150) {
            updatedStriker = updatedStriker.copy(hit150Alerted = true)
            milestoneTag = "150+"
            alerts += MilestoneAlert(
                title = "150 MILESTONE! ${updatedStriker.name}",
                body = "Colossal knock: ${updatedStriker.runs} (${updatedStriker.balls}b)",
                tag = "150"
            )
        }
        battersMap[updatedStriker.name] = updatedStriker

        // Track Wagon Wheel shot record when shot zone is provided
        val updatedShots = if (input.shotZone != null && rawBatRuns > 0) {
            (inn.shotRecords + ShotRecord(input.shotZone.name, rawBatRuns, strikerStat.name)).takeLast(80)
        } else {
            inn.shotRecords
        }

        // Update bowler stats
        val bowlersMap = inn.bowlers.associateBy { it.name }.toMutableMap()
        val bowlerStat = bowlersMap[inn.currentBowlerName] ?: BowlerStat(inn.currentBowlerName)
        val bowlerGetsWicket = effectiveWicket && input.wicketType.bowlerCredit
        var updatedBowler = bowlerStat.copy(
            legalBalls = bowlerStat.legalBalls + if (isLegalDelivery) 1 else 0,
            runsConceded = bowlerStat.runsConceded + bowlerRunsCharged,
            wickets = bowlerStat.wickets + if (bowlerGetsWicket) 1 else 0,
            wides = bowlerStat.wides + if (input.extraType == ExtraType.WIDE) 1 else 0,
            noBalls = bowlerStat.noBalls + if (input.extraType == ExtraType.NO_BALL) 1 else 0
        )

        val maxWickets = snapshot.maxWickets
        val newTeamRuns = inn.runs + totalRunsAdded
        val newTeamWickets = (inn.wickets + if (effectiveWicket) 1 else 0).coerceAtMost(maxWickets)
        val newLegalBalls = inn.legalBalls + if (isLegalDelivery) 1 else 0
        val overNumBefore = inn.legalBalls / 6
        val ballInOverDisplay = if (isLegalDelivery) (inn.legalBalls % 6) + 1 else (inn.legalBalls % 6)
        val overDisplayAfter = "${newLegalBalls / 6}.${newLegalBalls % 6}"

        val nextConsecutiveWickets = when {
            bowlerGetsWicket -> bowlerStat.consecutiveWicketBalls + 1
            isLegalDelivery -> 0
            else -> bowlerStat.consecutiveWicketBalls
        }
        updatedBowler = updatedBowler.copy(consecutiveWicketBalls = nextConsecutiveWickets)
        if (nextConsecutiveWickets == 3 && bowlerGetsWicket) {
            milestoneTag = "HAT-TRICK"
            alerts += MilestoneAlert(
                title = "HAT-TRICK! ${updatedBowler.name}",
                body = "Three wickets in three consecutive legal balls by ${updatedBowler.name}!",
                tag = "HAT-TRICK",
                isWicket = true
            )
        }

        if (!updatedBowler.hitThreeFerAlerted && updatedBowler.wickets >= 3 && updatedBowler.wickets < 5) {
            updatedBowler = updatedBowler.copy(hitThreeFerAlerted = true)
            if (milestoneTag.isBlank()) milestoneTag = "3-FER"
            alerts += MilestoneAlert(
                title = "3-WICKET HAUL • ${updatedBowler.name}",
                body = "${updatedBowler.wickets}/${updatedBowler.runsConceded} (${updatedBowler.oversText} ov)",
                tag = "3W"
            )
        } else if (!updatedBowler.hitFiveFerAlerted && updatedBowler.wickets >= 5) {
            updatedBowler = updatedBowler.copy(hitFiveFerAlerted = true)
            milestoneTag = "5-FER"
            alerts += MilestoneAlert(
                title = "5-WICKET HAUL! ${updatedBowler.name}",
                body = "Fifer achieved: ${updatedBowler.wickets}/${updatedBowler.runsConceded} (${updatedBowler.oversText} ov)",
                tag = "5W"
            )
        }

        // Dismissal & partnership history handling
        var dismissedName = ""
        var dismissalText = ""
        var updatedStrikerName = inn.strikerName
        var updatedNonStrikerName = inn.nonStrikerName
        var updatedFallOfWickets = inn.fallOfWickets
        var partnershipRuns = inn.partnershipRuns + totalRunsAdded
        var partnershipBalls = inn.partnershipBalls + if (isLegalDelivery) 1 else 0
        var updatedPartnershipHistory = inn.partnershipHistory

        if (effectiveWicket) {
            dismissedName = input.dismissedBatterName.ifBlank { inn.strikerName }
            dismissalText = formatDismissal(input.wicketType, inn.currentBowlerName, input.fielderName)
            val dismissedStat = battersMap[dismissedName] ?: BatterStat(dismissedName)
            battersMap[dismissedName] = dismissedStat.copy(isOut = true, dismissalText = dismissalText)
            updatedFallOfWickets = updatedFallOfWickets + FallOfWicket(
                wicketNumber = newTeamWickets,
                score = newTeamRuns,
                overText = overDisplayAfter,
                batterName = dismissedName,
                dismissalText = dismissalText
            )
            updatedPartnershipHistory = updatedPartnershipHistory + PartnershipRecord(
                wicketNumber = newTeamWickets,
                batter1 = inn.strikerName,
                batter2 = inn.nonStrikerName,
                runs = partnershipRuns,
                balls = partnershipBalls
            )
            alerts += MilestoneAlert(
                title = "WICKET! ${inn.battingCode} $newTeamRuns/$newTeamWickets ($overDisplayAfter)",
                body = "$dismissedName $dismissalText — ${dismissedStat.runs}(${dismissedStat.balls})",
                tag = "WICKET",
                isWicket = true
            )
            if (newTeamWickets < maxWickets) {
                val incoming = input.newBatterName.trim().ifBlank { "${inn.battingCode} Batter #${newTeamWickets + 2}" }
                if (!battersMap.containsKey(incoming)) {
                    battersMap[incoming] = BatterStat(incoming)
                }
                if (dismissedName == updatedNonStrikerName) {
                    updatedNonStrikerName = incoming
                } else {
                    updatedStrikerName = incoming
                }
            }
            partnershipRuns = 0
            partnershipBalls = 0
        }

        if (!effectiveWicket && (rawBatRuns == 4 || rawBatRuns == 6)) {
            alerts += MilestoneAlert(
                title = if (rawBatRuns == 6) "SIX! Massive strike" else "FOUR! Crisp boundary",
                body = "${updatedStriker.name} (${updatedStriker.runs}*) vs ${updatedBowler.name} • ${inn.battingCode} $newTeamRuns/$newTeamWickets",
                tag = if (rawBatRuns == 6) "6" else "4",
                isBoundary = true
            )
        }

        // Strike rotation for odd runs
        val runsForRotation = when (input.extraType) {
            ExtraType.NONE -> rawBatRuns
            ExtraType.WIDE -> input.extraRuns
            ExtraType.NO_BALL -> rawBatRuns + input.extraRuns
            ExtraType.BYE, ExtraType.LEG_BYE -> extraAdded
            ExtraType.PENALTY -> 0
        }
        if (runsForRotation % 2 == 1) {
            val tmp = updatedStrikerName
            updatedStrikerName = updatedNonStrikerName
            updatedNonStrikerName = tmp
        }

        // Team milestone checks
        var lastTeamMilestone = inn.lastTeamMilestone
        val nextMilestone = ((lastTeamMilestone / 50) + 1) * 50
        if (newTeamRuns >= nextMilestone) {
            lastTeamMilestone = (newTeamRuns / 50) * 50
            if (milestoneTag.isBlank()) milestoneTag = "TEAM $lastTeamMilestone"
            alerts += MilestoneAlert(
                title = "${inn.battingTeam} $lastTeamMilestone up!",
                body = "${inn.battingCode} $newTeamRuns/$newTeamWickets in $overDisplayAfter overs (CRR ${"%.2f".format(Locale.US, if (newLegalBalls > 0) newTeamRuns * 6.0 / newLegalBalls else 0.0)})",
                tag = "$lastTeamMilestone"
            )
        }

        // Exact over run tracking (fixes Manhattan chart bug on WD+W / NB+W / short runs!)
        val label = buildDisplayLabel(input, rawBatRuns, effectiveExtraRuns, effectiveWicket)
        val newOverLabels = inn.currentOverLabels + label
        val overRunsConceded = inn.currentOverRunsConceded + bowlerRunsCharged
        val overTotalRuns = inn.currentOverTotalRuns + totalRunsAdded
        val overWickets = inn.currentOverWickets + if (effectiveWicket) 1 else 0
        val overHadExtra = inn.currentOverHadWideOrNb ||
            input.extraType == ExtraType.WIDE ||
            input.extraType == ExtraType.NO_BALL

        val isOverComplete = isLegalDelivery && newLegalBalls % 6 == 0
        var finalOverLabels = newOverLabels
        var finalOverRuns = overRunsConceded
        var finalOverTotalRuns = overTotalRuns
        var finalOverWickets = overWickets
        var finalOverHadExtra = overHadExtra
        var updatedOverSummaries = inn.overSummaries
        var previousBowlerName = inn.previousBowlerName
        var needNewBowler = false

        if (isOverComplete) {
            val isMaiden = overRunsConceded == 0 && !overHadExtra
            if (isMaiden) {
                updatedBowler = updatedBowler.copy(maidens = updatedBowler.maidens + 1)
                if (milestoneTag.isBlank()) milestoneTag = "MAIDEN"
                alerts += MilestoneAlert(
                    title = "MAIDEN OVER • ${updatedBowler.name}",
                    body = "Over ${overNumBefore + 1} complete • ${inn.battingCode} $newTeamRuns/$newTeamWickets",
                    tag = "MAIDEN"
                )
            }
            updatedOverSummaries = updatedOverSummaries + OverSummary(
                overNumber = overNumBefore + 1,
                runs = overTotalRuns,
                wickets = overWickets,
                cumulativeRuns = newTeamRuns,
                bowlerName = updatedBowler.name,
                labels = newOverLabels
            )
            val tmp = updatedStrikerName
            updatedStrikerName = updatedNonStrikerName
            updatedNonStrikerName = tmp

            previousBowlerName = updatedBowler.name
            finalOverLabels = emptyList()
            finalOverRuns = 0
            finalOverTotalRuns = 0
            finalOverWickets = 0
            finalOverHadExtra = false
            needNewBowler = true
        }

        bowlersMap[updatedBowler.name] = updatedBowler

        val nextFreeHit = when {
            isWhiteBall && input.extraType == ExtraType.NO_BALL -> true
            input.extraType == ExtraType.WIDE && isFreeHitNow -> true
            input.extraType == ExtraType.PENALTY && isFreeHitNow -> true
            else -> false
        }

        val updatedInnings = inn.copy(
            runs = newTeamRuns,
            wickets = newTeamWickets,
            legalBalls = newLegalBalls,
            wides = inn.wides + if (input.extraType == ExtraType.WIDE) extraAdded else 0,
            noBalls = inn.noBalls + if (input.extraType == ExtraType.NO_BALL) extraAdded else 0,
            byes = inn.byes + if (input.extraType == ExtraType.BYE) extraAdded else 0,
            legByes = inn.legByes + if (input.extraType == ExtraType.LEG_BYE) extraAdded else 0,
            penalties = inn.penalties + if (input.extraType == ExtraType.PENALTY) extraAdded else 0,
            strikerName = updatedStrikerName,
            nonStrikerName = updatedNonStrikerName,
            previousBowlerName = previousBowlerName,
            freeHitActive = nextFreeHit,
            currentOverLabels = finalOverLabels,
            currentOverRunsConceded = finalOverRuns,
            currentOverTotalRuns = finalOverTotalRuns,
            currentOverWickets = finalOverWickets,
            currentOverHadWideOrNb = finalOverHadExtra,
            partnershipRuns = partnershipRuns,
            partnershipBalls = partnershipBalls,
            lastTeamMilestone = lastTeamMilestone,
            batters = battersMap.values.toList(),
            bowlers = bowlersMap.values.toList(),
            fallOfWickets = updatedFallOfWickets,
            overSummaries = updatedOverSummaries,
            shotRecords = updatedShots,
            partnershipHistory = updatedPartnershipHistory
        )

        val oversExhausted = totalOvers > 0 && newLegalBalls >= totalOvers * 6
        val allOut = newTeamWickets >= maxWickets
        val target = match.target.toInt()
        val chasing = snapshot.activeInningsNumber == 2 && target > 0
        val targetChased = chasing && newTeamRuns >= target

        var newStatus = MatchStatus.LIVE
        var newTarget = target
        var resultText = ""
        var finalizedInnings = updatedInnings

        if (snapshot.activeInningsNumber == 1 && (oversExhausted || allOut)) {
            finalizedInnings = updatedInnings.copy(isCompleted = true)
            newStatus = MatchStatus.INNINGS_BREAK
            newTarget = newTeamRuns + 1
            resultText = "Innings Break • ${updatedInnings.bowlingTeam} need $newTarget to win"
            needNewBowler = false
            alerts += MilestoneAlert(
                title = "INNINGS BREAK • ${updatedInnings.battingCode} $newTeamRuns/$newTeamWickets",
                body = "${updatedInnings.bowlingTeam} require $newTarget runs" + if (totalOvers > 0) " in $totalOvers overs." else ".",
                tag = "BREAK"
            )
        } else if (chasing && (targetChased || oversExhausted || allOut)) {
            finalizedInnings = updatedInnings.copy(isCompleted = true)
            newStatus = MatchStatus.COMPLETED
            needNewBowler = false
            resultText = when {
                targetChased -> "${updatedInnings.battingTeam} won by ${maxWickets - newTeamWickets} wicket${if (maxWickets - newTeamWickets == 1) "" else "s"}"
                newTeamRuns == target - 1 -> "Match Tied!"
                else -> "${updatedInnings.bowlingTeam} won by ${(target - 1) - newTeamRuns} runs"
            }
            alerts += MilestoneAlert(
                title = "MATCH RESULT • $resultText",
                body = "${snapshot.innings1.battingCode} ${snapshot.innings1.runs}/${snapshot.innings1.wickets} vs ${updatedInnings.battingCode} $newTeamRuns/$newTeamWickets",
                tag = "RESULT"
            )
        } else if (chasing) {
            val need = (target - newTeamRuns).coerceAtLeast(0)
            val ballsLeft = (totalOvers * 6 - newLegalBalls).coerceAtLeast(0)
            resultText = if (totalOvers > 0) {
                "${updatedInnings.battingCode} need $need off $ballsLeft balls"
            } else {
                "${updatedInnings.battingCode} need $need runs to win"
            }
        } else {
            val nextOverOneBased = (newLegalBalls / 6) + 1
            val phase = powerplayPhase(format, nextOverOneBased)
            resultText = when {
                snapshot.isSuperOver -> "Super Over • 1st Innings"
                phase.isNotBlank() -> "1st Innings • $phase"
                else -> "1st Innings in progress"
            }
        }

        val commentary = generateCommentary(
            overNum = overNumBefore,
            ballInOver = ballInOverDisplay,
            batter = strikerStat.name,
            dismissedBatter = dismissedName.ifBlank { strikerStat.name },
            bowler = bowlerStat.name,
            runsBat = rawBatRuns,
            effectiveExtraRuns = effectiveExtraRuns,
            input = input,
            effectiveWicket = effectiveWicket,
            isFreeHit = isFreeHitNow,
            isOverComplete = isOverComplete,
            teamName = inn.battingTeam,
            teamScore = newTeamRuns,
            teamWickets = newTeamWickets,
            target = target,
            isChasing = chasing,
            language = commentaryLanguage
        )

        val ballEvent = BallEvent(
            userId = userId,
            sequence = snapshot.nextSequence,
            innings = snapshot.activeInningsNumber.toLong(),
            overNumber = overNumBefore.toLong(),
            ballInOver = ballInOverDisplay.toLong(),
            displayLabel = label,
            batterName = strikerStat.name,
            bowlerName = bowlerStat.name,
            runsBat = rawBatRuns.toLong(),
            extraRuns = extraAdded.toLong(),
            extraType = input.extraType.name,
            wicket = effectiveWicket,
            wicketType = if (effectiveWicket) input.wicketType.name else "",
            dismissedBatter = dismissedName,
            milestoneTag = milestoneTag,
            commentary = commentary.take(500),
            teamScoreAfter = newTeamRuns.toLong(),
            teamWicketsAfter = newTeamWickets.toLong()
        )

        val newBatterTrimmed = if (effectiveWicket && newTeamWickets < maxWickets) input.newBatterName.trim() else ""
        val battingIsTeamA = inn.battingTeam.equals(match.teamA, ignoreCase = true)
        val nextTeamASquad = if (newBatterTrimmed.isNotBlank() && battingIsTeamA) {
            appendPlayerIfMissing(snapshot.teamASquad, newBatterTrimmed)
        } else snapshot.teamASquad
        val nextTeamBSquad = if (newBatterTrimmed.isNotBlank() && !battingIsTeamA) {
            appendPlayerIfMissing(snapshot.teamBSquad, newBatterTrimmed)
        } else snapshot.teamBSquad

        val updatedSnapshot = if (snapshot.activeInningsNumber == 2) {
            snapshot.copy(
                innings2 = finalizedInnings,
                nextSequence = snapshot.nextSequence + 1L,
                needNewBowler = needNewBowler,
                teamASquad = nextTeamASquad,
                teamBSquad = nextTeamBSquad,
                previousSnapshotsJson = (snapshot.previousSnapshotsJson + undoFrame).takeLast(6)
            )
        } else {
            snapshot.copy(
                innings1 = finalizedInnings,
                nextSequence = snapshot.nextSequence + 1L,
                needNewBowler = needNewBowler,
                teamASquad = nextTeamASquad,
                teamBSquad = nextTeamBSquad,
                previousSnapshotsJson = (snapshot.previousSnapshotsJson + undoFrame).takeLast(6)
            )
        }

        return ScoringResult(
            updatedSnapshot = updatedSnapshot,
            ballEvent = ballEvent,
            newStatus = newStatus,
            target = newTarget,
            resultText = resultText,
            alerts = alerts
        )
    }

    fun recordDrsReview(
        snapshot: MatchSnapshot,
        byBattingTeam: Boolean,
        outcome: DrsOutcome
    ): MatchSnapshot {
        val inn = snapshot.activeInnings
        val updated = if (outcome == DrsOutcome.LOST) {
            if (byBattingTeam) inn.copy(drsRemainingBatting = (inn.drsRemainingBatting - 1).coerceAtLeast(0))
            else inn.copy(drsRemainingBowling = (inn.drsRemainingBowling - 1).coerceAtLeast(0))
        } else inn
        return if (snapshot.activeInningsNumber == 2) snapshot.copy(innings2 = updated) else snapshot.copy(innings1 = updated)
    }

    fun undoLastBall(snapshot: MatchSnapshot): MatchSnapshot? {
        val lastJson = snapshot.previousSnapshotsJson.lastOrNull() ?: return null
        val restored = MatchSnapshotCodec.decodeOrNull(lastJson) ?: return null
        return restored.copy(previousSnapshotsJson = snapshot.previousSnapshotsJson.dropLast(1))
    }

    fun swapStrike(snapshot: MatchSnapshot): MatchSnapshot {
        val inn = snapshot.activeInnings
        val swapped = inn.copy(
            strikerName = inn.nonStrikerName,
            nonStrikerName = inn.strikerName
        )
        return if (snapshot.activeInningsNumber == 2) snapshot.copy(innings2 = swapped) else snapshot.copy(innings1 = swapped)
    }

    fun selectBowler(snapshot: MatchSnapshot, bowlerName: String, teamAName: String? = null): MatchSnapshot {
        val safeName = bowlerName.trim()
        if (safeName.isBlank()) return snapshot
        val inn = snapshot.activeInnings
        val bowlers = if (inn.bowlers.any { it.name.equals(safeName, ignoreCase = true) }) {
            inn.bowlers
        } else {
            inn.bowlers + BowlerStat(safeName)
        }
        val matchedName = bowlers.first { it.name.equals(safeName, ignoreCase = true) }.name
        val updated = inn.copy(currentBowlerName = matchedName, bowlers = bowlers)
        val bowlingIsTeamA = teamAName != null && inn.bowlingTeam.equals(teamAName.trim(), ignoreCase = true)
        val nextSqA = if (teamAName != null && bowlingIsTeamA) appendPlayerIfMissing(snapshot.teamASquad, matchedName) else snapshot.teamASquad
        val nextSqB = if (teamAName != null && !bowlingIsTeamA) appendPlayerIfMissing(snapshot.teamBSquad, matchedName) else snapshot.teamBSquad
        return if (snapshot.activeInningsNumber == 2) {
            snapshot.copy(innings2 = updated, needNewBowler = false, teamASquad = nextSqA, teamBSquad = nextSqB)
        } else {
            snapshot.copy(innings1 = updated, needNewBowler = false, teamASquad = nextSqA, teamBSquad = nextSqB)
        }
    }

    fun replaceBatter(snapshot: MatchSnapshot, isStriker: Boolean, newBatterName: String, teamAName: String? = null): MatchSnapshot {
        val safe = newBatterName.trim()
        if (safe.isBlank()) return snapshot
        val inn = snapshot.activeInnings
        val batters = if (inn.batters.any { it.name.equals(safe, ignoreCase = true) }) {
            inn.batters
        } else {
            inn.batters + BatterStat(safe)
        }
        val matched = batters.first { it.name.equals(safe, ignoreCase = true) }.name
        val updated = if (isStriker) inn.copy(strikerName = matched, batters = batters)
        else inn.copy(nonStrikerName = matched, batters = batters)
        val battingIsTeamA = teamAName != null && inn.battingTeam.equals(teamAName.trim(), ignoreCase = true)
        val nextSqA = if (teamAName != null && battingIsTeamA) appendPlayerIfMissing(snapshot.teamASquad, matched) else snapshot.teamASquad
        val nextSqB = if (teamAName != null && !battingIsTeamA) appendPlayerIfMissing(snapshot.teamBSquad, matched) else snapshot.teamBSquad
        return if (snapshot.activeInningsNumber == 2) {
            snapshot.copy(innings2 = updated, teamASquad = nextSqA, teamBSquad = nextSqB)
        } else {
            snapshot.copy(innings1 = updated, teamASquad = nextSqA, teamBSquad = nextSqB)
        }
    }

    fun normalizeSquad(players: List<String>): List<String> {
        val seen = mutableSetOf<String>()
        return buildList {
            players.forEach { raw ->
                val cleaned = raw.trim().take(60)
                if (cleaned.isNotEmpty() && seen.add(cleaned.lowercase(Locale.US))) {
                    add(cleaned)
                }
            }
        }
    }

    fun appendPlayerIfMissing(squad: List<String>, rawName: String): List<String> {
        val cleaned = rawName.trim().take(60)
        if (cleaned.isEmpty()) return squad
        return if (squad.any { it.equals(cleaned, ignoreCase = true) }) squad else squad + cleaned
    }

    fun updateSquads(
        match: CricketMatch,
        teamASquad: List<String>,
        teamBSquad: List<String>,
        teamARenames: Map<String, String> = emptyMap(),
        teamBRenames: Map<String, String> = emptyMap()
    ): MatchSnapshot {
        val snap = match.snapshot
        var inn1 = snap.innings1
        var inn2 = snap.innings2

        // Apply per-side renames precisely so identical names on opposing teams aren't clobbered
        val inn1BatIsA = inn1.battingTeam.equals(match.teamA, ignoreCase = true)
        inn1 = applySideRenames(inn1, if (inn1BatIsA) teamARenames else teamBRenames, if (inn1BatIsA) teamBRenames else teamARenames)
        if (inn2 != null) {
            val inn2BatIsA = inn2.battingTeam.equals(match.teamA, ignoreCase = true)
            inn2 = applySideRenames(inn2, if (inn2BatIsA) teamARenames else teamBRenames, if (inn2BatIsA) teamBRenames else teamARenames)
        }

        return snap.copy(
            innings1 = inn1,
            innings2 = inn2,
            teamASquad = normalizeSquad(teamASquad),
            teamBSquad = normalizeSquad(teamBSquad)
        )
    }

    private fun applySideRenames(
        inn: InningsState,
        battingRenames: Map<String, String>,
        bowlingRenames: Map<String, String>
    ): InningsState {
        var current = inn
        battingRenames.forEach { (oldRaw, newRaw) ->
            val oldName = oldRaw.trim()
            val newName = newRaw.trim().take(60)
            if (oldName.isNotEmpty() && newName.isNotEmpty() && !oldName.equals(newName, ignoreCase = true)) {
                current = current.copy(
                    strikerName = if (current.strikerName.equals(oldName, ignoreCase = true)) newName else current.strikerName,
                    nonStrikerName = if (current.nonStrikerName.equals(oldName, ignoreCase = true)) newName else current.nonStrikerName,
                    batters = current.batters.map { b ->
                        if (b.name.equals(oldName, ignoreCase = true)) b.copy(name = newName) else b
                    },
                    fallOfWickets = current.fallOfWickets.map { f ->
                        if (f.batterName.equals(oldName, ignoreCase = true)) f.copy(batterName = newName) else f
                    },
                    shotRecords = current.shotRecords.map { s ->
                        if (s.batterName.equals(oldName, ignoreCase = true)) s.copy(batterName = newName) else s
                    },
                    partnershipHistory = current.partnershipHistory.map { p ->
                        p.copy(
                            batter1 = if (p.batter1.equals(oldName, ignoreCase = true)) newName else p.batter1,
                            batter2 = if (p.batter2.equals(oldName, ignoreCase = true)) newName else p.batter2
                        )
                    }
                )
            }
        }
        bowlingRenames.forEach { (oldRaw, newRaw) ->
            val oldName = oldRaw.trim()
            val newName = newRaw.trim().take(60)
            if (oldName.isNotEmpty() && newName.isNotEmpty() && !oldName.equals(newName, ignoreCase = true)) {
                val escaped = Regex.escape(oldName)
                val bowlerRegex = Regex("""(?<=\b(?:b|c & b)\s)$escaped(?=\s|$)""", RegexOption.IGNORE_CASE)
                current = current.copy(
                    currentBowlerName = if (current.currentBowlerName.equals(oldName, ignoreCase = true)) newName else current.currentBowlerName,
                    previousBowlerName = if (current.previousBowlerName.equals(oldName, ignoreCase = true)) newName else current.previousBowlerName,
                    bowlers = current.bowlers.map { bw ->
                        if (bw.name.equals(oldName, ignoreCase = true)) bw.copy(name = newName) else bw
                    },
                    overSummaries = current.overSummaries.map { ov ->
                        if (ov.bowlerName.equals(oldName, ignoreCase = true)) ov.copy(bowlerName = newName) else ov
                    },
                    batters = current.batters.map { b ->
                        val updatedDismissal = b.dismissalText.replace(bowlerRegex, Regex.escapeReplacement(newName))
                        if (updatedDismissal != b.dismissalText) b.copy(dismissalText = updatedDismissal) else b
                    },
                    fallOfWickets = current.fallOfWickets.map { f ->
                        val updatedDismissal = f.dismissalText.replace(bowlerRegex, Regex.escapeReplacement(newName))
                        if (updatedDismissal != f.dismissalText) f.copy(dismissalText = updatedDismissal) else f
                    }
                )
            }
        }
        return current
    }

    fun declareOrEndInnings(match: CricketMatch): Triple<MatchSnapshot, MatchStatus, Pair<Int, String>> {
        val snapshot = match.snapshot
        val inn = snapshot.activeInnings.copy(isCompleted = true, isDeclared = true)
        return if (snapshot.activeInningsNumber == 1) {
            val target = inn.runs + 1
            Triple(
                snapshot.copy(innings1 = inn, needNewBowler = false),
                MatchStatus.INNINGS_BREAK,
                target to "Innings Closed • ${inn.bowlingTeam} need $target to win"
            )
        } else {
            val target = match.target.toInt()
            val maxWickets = snapshot.maxWickets
            val result = when {
                inn.runs >= target && target > 0 -> {
                    val wktsLeft = (maxWickets - inn.wickets).coerceAtLeast(0)
                    "${inn.battingTeam} won by $wktsLeft wicket${if (wktsLeft == 1) "" else "s"}"
                }
                target > 0 && inn.runs == target - 1 -> "Match Tied!"
                target > 0 -> "${inn.bowlingTeam} won by ${(target - 1) - inn.runs} runs"
                else -> "Match Completed"
            }
            Triple(
                snapshot.copy(innings2 = inn, needNewBowler = false),
                MatchStatus.COMPLETED,
                target to result
            )
        }
    }

    fun powerplayPhase(format: MatchFormat, currentOverOneBased: Int): String = when (format) {
        MatchFormat.T20I -> if (currentOverOneBased <= 6) "Powerplay P1" else ""
        MatchFormat.ODI -> when {
            currentOverOneBased <= 10 -> "Powerplay P1"
            currentOverOneBased <= 40 -> "Powerplay P2"
            currentOverOneBased <= 50 -> "Powerplay P3"
            else -> ""
        }
        MatchFormat.TEST -> if (currentOverOneBased > 80) "New Ball Available" else "Red-Ball Session"
        MatchFormat.CUSTOM -> ""
    }

    fun requiredRunRate(match: CricketMatch, inn: InningsState): Double? {
        val totOv = match.effectiveTotalOvers
        if (match.currentInnings.toInt() != 2 || match.target <= 0 || totOv <= 0) return null
        val runsNeeded = (match.target.toInt() - inn.runs).coerceAtLeast(0)
        val ballsLeft = (totOv * 6 - inn.legalBalls).coerceAtLeast(0)
        if (ballsLeft <= 0) return null
        return (runsNeeded.toDouble() * 6.0) / ballsLeft.toDouble()
    }

    fun projectedScore(match: CricketMatch, inn: InningsState): Int? {
        val totOv = match.effectiveTotalOvers
        if (totOv <= 0 || inn.legalBalls == 0) return null
        val totalBalls = totOv * 6
        return ((inn.runs.toDouble() / inn.legalBalls.toDouble()) * totalBalls.toDouble()).roundToInt()
    }

    /**
     * Smooth live win-probability estimate (returns 0f..1f for batting team in current innings).
     */
    fun winProbabilityBatting(match: CricketMatch, inn: InningsState): Float {
        if (match.statusEnum == MatchStatus.COMPLETED && match.currentInnings.toInt() == 2) {
            return if (inn.runs >= match.target.toInt() && match.target > 0) 1f
            else if (match.target > 0 && inn.runs == match.target.toInt() - 1) 0.5f
            else 0f
        }
        val wicketsInHand = (10 - inn.wickets).coerceAtLeast(0)
        val crr = inn.currentRunRate
        val totOv = match.effectiveTotalOvers
        return if (match.currentInnings.toInt() == 2 && match.target > 0 && totOv > 0) {
            val need = (match.target.toInt() - inn.runs).coerceAtLeast(0)
            if (need <= 0) return 1f
            val ballsLeft = (totOv * 6 - inn.legalBalls).coerceAtLeast(0)
            if (ballsLeft <= 0 || wicketsInHand <= 0) return 0f
            val rrr = (need * 6.0) / ballsLeft.toDouble()
            val rateMargin = (crr - rrr).coerceIn(-12.0, 12.0)
            val wicketFactor = (wicketsInHand - 5) * 0.28
            val z = (rateMargin * 0.35 + wicketFactor).coerceIn(-6.0, 6.0)
            (1.0 / (1.0 + exp(-z))).toFloat().coerceIn(0.03f, 0.97f)
        } else {
            val parRate = when (match.formatEnum) {
                MatchFormat.T20I -> 8.2
                MatchFormat.ODI -> 5.8
                MatchFormat.TEST -> 3.4
                MatchFormat.CUSTOM -> 7.5
            }
            val z = ((crr - parRate) * 0.28 + (wicketsInHand - 6) * 0.22).coerceIn(-5.0, 5.0)
            (1.0 / (1.0 + exp(-z))).toFloat().coerceIn(0.08f, 0.92f)
        }
    }

    /**
     * Projected final scores matrix for 1st innings planning.
     */
    fun projectedScoreMatrix(match: CricketMatch, inn: InningsState): List<Pair<String, Int>> {
        val totOv = match.effectiveTotalOvers
        if (totOv <= 0) return emptyList()
        val totalBalls = totOv * 6
        val ballsLeft = (totalBalls - inn.legalBalls).coerceAtLeast(0)
        val oversLeft = ballsLeft / 6.0
        val currentProj = projectedScore(match, inn) ?: inn.runs
        return listOf(
            "CRR" to currentProj,
            "8 rpo" to (inn.runs + (oversLeft * 8.0).roundToInt()),
            "10 rpo" to (inn.runs + (oversLeft * 10.0).roundToInt()),
            "12 rpo" to (inn.runs + (oversLeft * 12.0).roundToInt())
        )
    }

    /**
     * Live MVP / Player of the Match impact leaderboard across both innings.
     */
    fun computeMvpLeaderboard(match: CricketMatch): List<MvpPlayer> {
        val snap = match.snapshot
        val map = mutableMapOf<String, Triple<String, Double, MutableList<String>>>()

        fun addPoints(name: String, teamCode: String, pts: Double, note: String) {
            val cur = map.getOrPut(name) { Triple(teamCode, 0.0, mutableListOf()) }
            cur.third.add(note)
            map[name] = Triple(cur.first, cur.second + pts, cur.third)
        }

        listOfNotNull(snap.innings1, snap.innings2).forEach { inn ->
            inn.batters.filter { it.balls > 0 || it.runs > 0 }.forEach { b ->
                var pts = b.runs.toDouble() + b.fours * 1.0 + b.sixes * 2.0
                if (b.runs >= 100) pts += 16.0 else if (b.runs >= 50) pts += 8.0
                if (b.balls >= 10 && b.strikeRate >= 150.0) pts += 6.0
                addPoints(b.name, inn.battingCode, pts, "${b.runs}(${b.balls})")
            }
            inn.bowlers.filter { it.legalBalls > 0 || it.wickets > 0 }.forEach { bw ->
                var pts = bw.wickets * 25.0 + bw.maidens * 12.0
                if (bw.wickets >= 5) pts += 16.0 else if (bw.wickets >= 3) pts += 8.0
                if (bw.legalBalls >= 12 && bw.economy <= 6.0) pts += 6.0
                addPoints(bw.name, inn.bowlingCode, pts, "${bw.wickets}/${bw.runsConceded}")
            }
        }

        return map.entries
            .map { (name, data) ->
                MvpPlayer(
                    name = name,
                    teamCode = data.first,
                    points = data.second,
                    summary = data.third.joinToString(" • ")
                )
            }
            .sortedByDescending { it.points }
            .take(5)
    }

    /**
     * Computes real head-to-head statistics between two playing teams from saved matches.
     * Matches teams case-insensitively by full name or short code in either home/away order.
     */
    fun computeHeadToHead(
        matches: List<CricketMatch>,
        teamA: String,
        teamACode: String,
        teamB: String,
        teamBCode: String,
        formatFilter: MatchFormat? = null
    ): HeadToHeadStats {
        val normAName = teamA.trim().lowercase(Locale.ROOT)
        val normACode = teamACode.trim().lowercase(Locale.ROOT)
        val normBName = teamB.trim().lowercase(Locale.ROOT)
        val normBCode = teamBCode.trim().lowercase(Locale.ROOT)

        fun matchesSide(candidateName: String, candidateCode: String, targetName: String, targetCode: String): Boolean {
            val cName = candidateName.trim().lowercase(Locale.ROOT)
            val cCode = candidateCode.trim().lowercase(Locale.ROOT)
            if (targetName.isNotEmpty() && cName.isNotEmpty() && cName == targetName) return true
            if (targetCode.isNotEmpty() && cCode.isNotEmpty() && cCode == targetCode) return true
            if (targetCode.isNotEmpty() && cName.isNotEmpty() && cName == targetCode) return true
            if (targetName.isNotEmpty() && cCode.isNotEmpty() && cCode == targetName) return true
            return false
        }

        val matching = matches.filter { m ->
            if (formatFilter != null && m.formatEnum != formatFilter) return@filter false
            val direct = matchesSide(m.teamA, m.teamACode, normAName, normACode) &&
                matchesSide(m.teamB, m.teamBCode, normBName, normBCode)
            val reversed = matchesSide(m.teamA, m.teamACode, normBName, normBCode) &&
                matchesSide(m.teamB, m.teamBCode, normAName, normACode)
            direct || reversed
        }

        var winsA = 0
        var winsB = 0
        var ties = 0
        var completedCount = 0
        var liveCount = 0

        var aInnings = 0
        var aRuns = 0
        var aBalls = 0
        var aHigh: Int? = null
        var aLow: Int? = null
        var aLowFallback: Int? = null
        var aFours = 0
        var aSixes = 0
        var aWktsTaken = 0

        var bInnings = 0
        var bRuns = 0
        var bBalls = 0
        var bHigh: Int? = null
        var bLow: Int? = null
        var bLowFallback: Int? = null
        var bFours = 0
        var bSixes = 0
        var bWktsTaken = 0

        val meetings = mutableListOf<HeadToHeadMeeting>()

        fun sideOf(name: String, code: String): HeadToHeadOutcome? = when {
            matchesSide(name, code, normAName, normACode) -> HeadToHeadOutcome.TEAM_A
            matchesSide(name, code, normBName, normBCode) -> HeadToHeadOutcome.TEAM_B
            else -> null
        }

        fun winnerFromText(raw: String, m: CricketMatch): HeadToHeadOutcome? {
            val clean = raw.trim().lowercase(Locale.ROOT)
            if (clean.contains("tied") || clean.contains("tie!")) return HeadToHeadOutcome.TIE
            val candidates = listOf(
                Triple(m.teamA.trim().lowercase(Locale.ROOT), m.teamACode.trim().lowercase(Locale.ROOT), sideOf(m.teamA, m.teamACode)),
                Triple(m.teamB.trim().lowercase(Locale.ROOT), m.teamBCode.trim().lowercase(Locale.ROOT), sideOf(m.teamB, m.teamBCode))
            )
            for ((name, code, side) in candidates) {
                if (side == null) continue
                if (name.isNotEmpty() && clean.startsWith("$name won")) return side
                if (code.isNotEmpty() && clean.startsWith("$code won")) return side
            }
            return null
        }

        matching.forEach { m ->
            val snap = m.snapshot
            val i1 = snap.innings1
            val i2 = snap.innings2

            listOfNotNull(i1, i2).forEach { inn ->
                val hasActivity = inn.legalBalls > 0 || inn.runs > 0 || inn.wickets > 0 || inn.isCompleted || inn.isDeclared
                if (!hasActivity) return@forEach
                val batSide = sideOf(inn.battingTeam, inn.battingCode) ?: return@forEach
                val isFullInnings = inn.isCompleted || inn.isDeclared || inn.wickets >= snap.maxWickets ||
                    (m.totalOvers > 0 && inn.legalBalls >= m.totalOvers.toInt() * 6)
                val fours = inn.batters.sumOf { it.fours }
                val sixes = inn.batters.sumOf { it.sixes }

                if (batSide == HeadToHeadOutcome.TEAM_A) {
                    aInnings++
                    aRuns += inn.runs
                    aBalls += inn.legalBalls
                    aHigh = maxOf(aHigh ?: inn.runs, inn.runs)
                    if (isFullInnings) aLow = minOf(aLow ?: inn.runs, inn.runs)
                    else aLowFallback = minOf(aLowFallback ?: inn.runs, inn.runs)
                    aFours += fours
                    aSixes += sixes
                    bWktsTaken += inn.wickets
                } else {
                    bInnings++
                    bRuns += inn.runs
                    bBalls += inn.legalBalls
                    bHigh = maxOf(bHigh ?: inn.runs, inn.runs)
                    if (isFullInnings) bLow = minOf(bLow ?: inn.runs, inn.runs)
                    else bLowFallback = minOf(bLowFallback ?: inn.runs, inn.runs)
                    bFours += fours
                    bSixes += sixes
                    aWktsTaken += inn.wickets
                }
            }

            val outcome = if (m.statusEnum == MatchStatus.COMPLETED) {
                completedCount++
                val byText = winnerFromText(m.resultText, m)
                val resolved = byText ?: if (i2 != null && (i2.legalBalls > 0 || i2.runs > 0 || i1.runs > 0)) {
                    val s1 = sideOf(i1.battingTeam, i1.battingCode)
                    val s2 = sideOf(i2.battingTeam, i2.battingCode)
                    when {
                        i1.runs > i2.runs && s1 != null -> s1
                        i2.runs > i1.runs && s2 != null -> s2
                        else -> HeadToHeadOutcome.TIE
                    }
                } else {
                    HeadToHeadOutcome.TIE
                }
                when (resolved) {
                    HeadToHeadOutcome.TEAM_A -> winsA++
                    HeadToHeadOutcome.TEAM_B -> winsB++
                    HeadToHeadOutcome.TIE -> ties++
                    HeadToHeadOutcome.LIVE -> Unit
                }
                resolved
            } else {
                liveCount++
                HeadToHeadOutcome.LIVE
            }

            val scoreSummary = buildString {
                append("${i1.battingCode.ifBlank { i1.battingTeam }} ${i1.runs}/${i1.wickets}")
                if (i2 != null && (i2.legalBalls > 0 || i2.runs > 0 || i2.wickets > 0)) {
                    append("  vs  ${i2.battingCode.ifBlank { i2.battingTeam }} ${i2.runs}/${i2.wickets}")
                } else {
                    append("  •  ${i1.oversText} ov")
                }
            }

            meetings.add(
                HeadToHeadMeeting(
                    matchId = m.id,
                    title = m.title,
                    formatLabel = m.formatEnum.label,
                    venue = m.venue,
                    scoreSummary = scoreSummary,
                    resultText = m.resultText,
                    outcome = outcome
                )
            )
        }

        val sortedMeetings = meetings.take(5)
        return HeadToHeadStats(
            teamA = HeadToHeadTeamStats(
                name = teamA.trim().ifBlank { teamACode.trim() },
                code = teamACode.trim().ifBlank { teamA.trim().take(3).uppercase(Locale.ROOT) },
                wins = winsA,
                inningsBatted = aInnings,
                totalRuns = aRuns,
                totalLegalBalls = aBalls,
                highestTotal = aHigh,
                lowestTotal = aLow ?: aLowFallback,
                totalFours = aFours,
                totalSixes = aSixes,
                totalWicketsTaken = aWktsTaken
            ),
            teamB = HeadToHeadTeamStats(
                name = teamB.trim().ifBlank { teamBCode.trim() },
                code = teamBCode.trim().ifBlank { teamB.trim().take(3).uppercase(Locale.ROOT) },
                wins = winsB,
                inningsBatted = bInnings,
                totalRuns = bRuns,
                totalLegalBalls = bBalls,
                highestTotal = bHigh,
                lowestTotal = bLow ?: bLowFallback,
                totalFours = bFours,
                totalSixes = bSixes,
                totalWicketsTaken = bWktsTaken
            ),
            totalMeetings = matching.size,
            completedMeetings = completedCount,
            liveMeetings = liveCount,
            ties = ties,
            recentMeetings = sortedMeetings
        )
    }

    fun formatShareSummary(match: CricketMatch): String {
        val snap = match.snapshot
        val i1 = snap.innings1
        val i2 = snap.innings2
        return buildString {
            appendLine("🏏 ${match.title} (${match.formatEnum.label})")
            appendLine("📍 ${match.venue}")
            appendLine()
            appendLine("${i1.battingTeam}: ${i1.runs}/${i1.wickets} (${i1.oversText} ov)")
            if (i2 != null) {
                appendLine("${i2.battingTeam}: ${i2.runs}/${i2.wickets} (${i2.oversText} ov)")
            }
            appendLine()
            appendLine("Status: ${match.resultText}")
            val mvp = computeMvpLeaderboard(match).firstOrNull()
            if (mvp != null) {
                appendLine("⭐ Top Impact: ${mvp.name} (${mvp.teamCode}) — ${mvp.summary}")
            }
            append("Scored live on CreaseLive")
        }
    }

    fun formatPlayerShareCard(profile: UserProfile): String = buildString {
        appendLine("🏏 ${profile.displayName} — Career Cricket Card")
        appendLine("Role: ${com.example.data.model.PlayerRole.safeValueOf(profile.playerRole).label}")
        appendLine("Matches: ${profile.matchesPlayed}")
        val avgText = profile.battingAverage?.let { "%.1f".format(Locale.US, it) } ?: "—"
        appendLine("Batting: ${profile.careerRuns} runs | HS ${profile.highestScore} | Avg $avgText | SR ${"%.1f".format(Locale.US, profile.battingStrikeRate)}")
        appendLine("50s/100s: ${profile.fifties}/${profile.hundreds} | 4s/6s: ${profile.careerFours}/${profile.careerSixes}")
        appendLine("Bowling: ${profile.careerWickets} wkts | Econ ${"%.2f".format(Locale.US, profile.bowlingEconomy)} | Avg ${"%.1f".format(Locale.US, profile.bowlingAverage)}")
        append("Tracked on CreaseLive")
    }

    private fun buildDisplayLabel(input: DeliveryInput, rawBatRuns: Int, effectiveExtraRuns: Int, wicket: Boolean): String =
        when {
            wicket && input.extraType == ExtraType.WIDE -> "WD+W"
            wicket && input.extraType == ExtraType.NO_BALL -> "NB+W"
            wicket -> "W"
            input.extraType == ExtraType.WIDE -> if (effectiveExtraRuns > 0) "${1 + effectiveExtraRuns}WD" else "WD"
            input.extraType == ExtraType.NO_BALL -> {
                val sum = rawBatRuns + effectiveExtraRuns
                if (sum > 0) "${1 + sum}NB" else "NB"
            }
            input.extraType == ExtraType.BYE -> "${effectiveExtraRuns}B"
            input.extraType == ExtraType.LEG_BYE -> "${effectiveExtraRuns}LB"
            input.extraType == ExtraType.PENALTY -> "+5P"
            else -> rawBatRuns.toString()
        }

    private fun formatDismissal(type: WicketType, bowler: String, fielder: String): String {
        val f = fielder.trim()
        return when (type) {
            WicketType.BOWLED -> "b $bowler"
            WicketType.CAUGHT -> if (f.isNotBlank()) "c $f b $bowler" else "c & b $bowler"
            WicketType.LBW -> "lbw b $bowler"
            WicketType.RUN_OUT -> if (f.isNotBlank()) "run out ($f)" else "run out"
            WicketType.STUMPED -> if (f.isNotBlank()) "st $f b $bowler" else "st b $bowler"
            WicketType.HIT_WICKET -> "hit wicket b $bowler"
            WicketType.CAUGHT_AND_BOWLED -> "c & b $bowler"
            WicketType.TIMED_OUT -> "timed out"
            WicketType.OBSTRUCTING_FIELD -> "obstructing the field"
            WicketType.HIT_BALL_TWICE -> "hit the ball twice"
        }
    }

    private fun formatNaturalDismissal(
        type: WicketType,
        dismissedName: String,
        bowler: String,
        fielder: String,
        language: AppLanguage,
        variant: Int
    ): String {
        val f = fielder.trim()
        return when (language) {
            AppLanguage.BENGALI -> when (type) {
                WicketType.BOWLED -> listOf(
                    "ক্লিন বোল্ড! $bowler এর দারুণ এক ডেলিভারিতে সরাসরি স্টাম্প ছিটকে গেল, সাজঘরে ফিরছেন $dismissedName।",
                    "বোল্ড বাই $bowler! নিখুঁত লাইন ও লেন্থের বল, কিছু করার ছিল না $dismissedName এর!",
                    "উইকেট! সোজা স্টাম্প উড়িয়ে দিলেন $bowler, ফিরে যেতে হচ্ছে $dismissedName কে।"
                )[variant % 3]
                WicketType.CAUGHT -> if (f.isNotBlank() && !f.equals(bowler, ignoreCase = true)) {
                    listOf(
                        "আউট! $bowler এর বলে দারুণ একটা ক্যাচ ধরলেন $f! ফিরে যেতে হচ্ছে $dismissedName কে।",
                        "উইকেট! দুর্দান্ত ক্যাচ নিলেন $f, দারুণ সাফল্য পেলেন বোলার $bowler! সাজঘরে ফিরছেন $dismissedName।",
                        "ক্যাচ আউট! $bowler এর বলে হাওয়ায় ভাসিয়ে দিয়েছিলেন, সহজ সুযোগ হাতছাড়া করলেন না $f!"
                    )[variant % 3]
                } else {
                    "আউট! দারুণ ফলো-থ্রুতে নিজেই চমৎকার একটা ক্যাচ ধরলেন $bowler! ফিরছেন $dismissedName।"
                }
                WicketType.CAUGHT_AND_BOWLED ->
                    "আউট! নিজেই দুর্দান্ত রিফ্লেক্স ক্যাচ ধরলেন $bowler! সাজঘরে ফিরে যাচ্ছেন $dismissedName।"
                WicketType.LBW -> listOf(
                    "আউট! এলবিডব্লিউ! $bowler এর নিখুঁত বল সরাসরি প্যাডে লেগেছে, আম্পায়ারের আঙুল উঠে গেছে! ফিরে যাচ্ছেন $dismissedName।",
                    "উইকেট! একদম স্টাম্পের সামনে ধরা পড়লেন $dismissedName, এলবিডব্লিউর দারুণ সাফল্য পেলেন $bowler!"
                )[variant % 2]
                WicketType.RUN_OUT -> if (f.isNotBlank()) {
                    "রান আউট! $f এর নিখুঁত থ্রোতে স্টাম্প ভেঙে গেছে! ক্রিজের বাইরে ধরা পড়লেন $dismissedName।"
                } else {
                    "রান আউট! উইকেটের মাঝে ভুল বোঝাবুঝি, ক্রিজের বাইরে ফিরে যেতে হচ্ছে $dismissedName কে!"
                }
                WicketType.STUMPED -> if (f.isNotBlank()) {
                    "আউট! বিদ্যুৎগতির স্টাম্পিং! $bowler এর বলে ক্রিজ ছাড়তেই স্টাম্প উড়িয়ে দিলেন $f! ফিরে যাচ্ছেন $dismissedName।"
                } else {
                    "আউট! $bowler এর বলে দারুণ স্টাম্পিং! ক্রিজের বাইরে থাকায় ফিরে যেতে হচ্ছে $dismissedName কে।"
                }
                WicketType.HIT_WICKET ->
                    "অবিশ্বাস্য! হিট উইকেট! $bowler এর বলে শট খেলতে গিয়ে নিজের স্টাম্পেই আঘাত করলেন $dismissedName।"
                WicketType.TIMED_OUT ->
                    "আউট! নির্ধারিত সময়ের মধ্যে ক্রিজে না আসায় টাইমড আউট হলেন $dismissedName।"
                WicketType.OBSTRUCTING_FIELD ->
                    "আউট! ফিল্ডিংয়ে বাধা দেওয়ার কারণে আউট ঘোষিত হলেন $dismissedName।"
                WicketType.HIT_BALL_TWICE ->
                    "আউট! নিয়ম অনুযায়ী দু'বার বলে আঘাত করায় আউট হলেন $dismissedName।"
            }

            AppLanguage.HINDI -> when (type) {
                WicketType.BOWLED -> listOf(
                    "क्लीन बोल्ड! $bowler की शानदार गेंद सीधे स्टंप्स पर जा लगी, $dismissedName को वापस लौटना होगा।",
                    "विकेट! $bowler ने गिल्लियाँ बिखेर दीं, बोल्ड आउट होकर पवेलियन लौटे $dismissedName!"
                )[variant % 2]
                WicketType.CAUGHT -> if (f.isNotBlank() && !f.equals(bowler, ignoreCase = true)) {
                    listOf(
                        "आउट! $bowler की गेंद पर $f ने शानदार कैच लपका! पवेलियन लौट रहे हैं $dismissedName।",
                        "विकेट! बड़ा झटका! $f के कमाल के कैच से $bowler को मिली बड़ी सफलता, आउट हुए $dismissedName।"
                    )[variant % 2]
                } else {
                    "आउट! शानदार फॉलो-थ्रू में $bowler ने खुद ही बेहतरीन कैच लपक लिया! आउट हुए $dismissedName।"
                }
                WicketType.CAUGHT_AND_BOWLED ->
                    "आउट! कॉट एंड बोल्ड! $bowler ने खुद ही लाजवाब कैच पकड़ा, $dismissedName वापस लौट रहे हैं।"
                WicketType.LBW ->
                    "आउट! एलबीडब्ल्यू! $bowler की सटीक गेंद सीधे पैड पर लगी, अंपायर ने उंगली उठा दी! आउट हुए $dismissedName।"
                WicketType.RUN_OUT -> if (f.isNotBlank()) {
                    "रन आउट! $f के सटीक थ्रो ने स्टंप्स उड़ा दिए! क्रीज़ से बाहर पकड़े गए $dismissedName।"
                } else {
                    "रन आउट! तालमेल की कमी और $dismissedName को वापस जाना होगा।"
                }
                WicketType.STUMPED -> if (f.isNotBlank()) {
                    "आउट! बिजली जैसी तेज़ स्टंपिंग! $bowler की गेंद पर $f ने गिल्लियाँ बिखेर दीं, $dismissedName आउट।"
                } else {
                    "आउट! $bowler की गेंद पर शानदार स्टंपिंग, $dismissedName को पवेलियन लौटना होगा।"
                }
                WicketType.HIT_WICKET ->
                    "आउट! हिट विकेट! $bowler की गेंद पर $dismissedName का बल्ला खुद के स्टंप्स से जा लगा।"
                WicketType.TIMED_OUT -> "आउट! तय समय पर क्रीज़ पर न पहुँचने से $dismissedName टाइम आउट हुए।"
                WicketType.OBSTRUCTING_FIELD -> "आउट! फील्डिंग में बाधा डालने के कारण $dismissedName आउट।"
                WicketType.HIT_BALL_TWICE -> "आउट! गेंद को दो बार मारने के नियम से $dismissedName आउट।"
            }

            AppLanguage.URDU -> when (type) {
                WicketType.BOWLED -> listOf(
                    "کلین بولڈ! $bowler کی شاندار گیند نے اسٹمپس اکھاڑ دیے، $dismissedName کو واپس جانا ہوگا۔",
                    "وکٹ! $bowler کی خوبصورت گیند، بولڈ ہو کر پویلین لوٹ گئے $dismissedName!"
                )[variant % 2]
                WicketType.CAUGHT -> if (f.isNotBlank() && !f.equals(bowler, ignoreCase = true)) {
                    listOf(
                        "آؤٹ! $bowler کی گیند پر $f نے شاندار کیچ پکڑ لیا! واپس جانا ہوگا $dismissedName کو۔",
                        "وکٹ! زبردست کیچ لیا $f نے، بولر $bowler کو بڑی کامیابی ملی، آؤٹ ہوئے $dismissedName۔"
                    )[variant % 2]
                } else {
                    "آؤٹ! زبردست فالو تھرو میں $bowler نے خود ہی بہترین کیچ پکڑ لیا! آؤٹ ہوئے $dismissedName۔"
                }
                WicketType.CAUGHT_AND_BOWLED ->
                    "آؤٹ! کاٹ اینڈ بولڈ! $bowler نے خود ہی کمال کا کیچ پکڑا، واپس لوٹ رہے ہیں $dismissedName۔"
                WicketType.LBW ->
                    "آؤٹ! ایل بی ڈبلیو! $bowler کی بہترین گیند سیدھی پیڈ پر لگی، امپائر کی انگلی اٹھ گئی! آؤٹ ہوئے $dismissedName۔"
                WicketType.RUN_OUT -> if (f.isNotBlank()) {
                    "رن آؤٹ! $f کے عمدہ تھرو نے وکٹیں اڑا دیں! کریز سے باہر رہ گئے $dismissedName۔"
                } else {
                    "رن آؤٹ! غلط فہمی کی وجہ سے وکٹ گنوا بیٹھے $dismissedName!"
                }
                WicketType.STUMPED -> if (f.isNotBlank()) {
                    "آؤٹ! برق رفتار اسٹمپنگ! $bowler کی گیند پر $f نے بیلز اڑا دیں، $dismissedName آؤٹ۔"
                } else {
                    "آؤٹ! $bowler کی گیند پر شاندار اسٹمپنگ، واپس جانا ہوگا $dismissedName کو۔"
                }
                WicketType.HIT_WICKET ->
                    "آؤٹ! ہٹ وکٹ! $bowler کی گیند پر $dismissedName کی اپنی ہی وکٹیں گر گئیں۔"
                WicketType.TIMED_OUT -> "آؤٹ! مقررہ وقت پر نہ آنے سے $dismissedName ٹائم آؤٹ ہوئے۔"
                WicketType.OBSTRUCTING_FIELD -> "آؤٹ! فیلڈنگ میں رکاوٹ ڈالنے پر $dismissedName آؤٹ قرار دیے گئے۔"
                WicketType.HIT_BALL_TWICE -> "آؤٹ! گیند کو دو بار ہٹ کرنے پر $dismissedName آؤٹ۔"
            }

            AppLanguage.ENGLISH -> when (type) {
                WicketType.BOWLED -> listOf(
                    "Clean bowled! $bowler sends the stumps flying and $dismissedName has to walk back!",
                    "Bowled him! What a delivery from $bowler, $dismissedName is dismissed!",
                    "WICKET! Knocked over! $dismissedName is bowled by $bowler!"
                )[variant % 3]
                WicketType.CAUGHT -> if (f.isNotBlank() && !f.equals(bowler, ignoreCase = true)) {
                    listOf(
                        "OUT! What a brilliant catch by $f off the bowling of $bowler! $dismissedName has to go.",
                        "WICKET! Taken! $f hangs on to a terrific catch off $bowler, and $dismissedName walks back!",
                        "Gone! Caught by $f, and $bowler gets the big breakthrough as $dismissedName departs!"
                    )[variant % 3]
                } else {
                    "OUT! Caught and bowled! Sharp reflex grab by $bowler off his own bowling to dismiss $dismissedName!"
                }
                WicketType.CAUGHT_AND_BOWLED ->
                    "OUT! Caught and bowled! Terrific catch by $bowler off his own bowling to send $dismissedName back!"
                WicketType.LBW -> listOf(
                    "OUT! Trapped right in front! $bowler wins the LBW appeal and $dismissedName has to go!",
                    "WICKET! Loud appeal and the finger goes up — $dismissedName is LBW to $bowler!"
                )[variant % 2]
                WicketType.RUN_OUT -> if (f.isNotBlank()) {
                    "RUN OUT! Brilliant fielding and throw by $f! $dismissedName is caught short of the crease."
                } else {
                    "RUN OUT! Huge mix-up in the middle and $dismissedName is well short of the crease!"
                }
                WicketType.STUMPED -> if (f.isNotBlank()) {
                    "OUT! Lightning-fast glovework! $f whips off the bails off $bowler and $dismissedName is stumped!"
                } else {
                    "OUT! Beaten outside the crease and stumped off $bowler! $dismissedName walks back."
                }
                WicketType.HIT_WICKET ->
                    "OUT! Oh, unlucky! $dismissedName knocks his own stumps over off $bowler — hit wicket!"
                WicketType.TIMED_OUT ->
                    "OUT! $dismissedName is timed out for arriving late to the crease."
                WicketType.OBSTRUCTING_FIELD ->
                    "OUT! $dismissedName is given out for obstructing the field."
                WicketType.HIT_BALL_TWICE ->
                    "OUT! $dismissedName is given out for hitting the ball twice."
            }
        }
    }

    private fun generateCommentary(
        overNum: Int,
        ballInOver: Int,
        batter: String,
        dismissedBatter: String,
        bowler: String,
        runsBat: Int,
        effectiveExtraRuns: Int,
        input: DeliveryInput,
        effectiveWicket: Boolean,
        isFreeHit: Boolean,
        isOverComplete: Boolean,
        teamName: String,
        teamScore: Int,
        teamWickets: Int,
        target: Int,
        isChasing: Boolean,
        language: AppLanguage
    ): String {
        val shotHint = if (input.shotZone != null && runsBat > 0) " toward ${input.shotZone.label}" else ""
        val overNum1 = overNum + 1
        val needed = (target - teamScore).coerceAtLeast(0)
        val nbTotalAdded = 1 + runsBat + effectiveExtraRuns
        val variant = (overNum * 7 + ballInOver + teamScore).coerceAtLeast(0)
        val shortRunToZero = input.shortRun &&
            (input.extraType == ExtraType.NONE || input.extraType == ExtraType.NO_BALL) &&
            input.runsBat in 1..3 &&
            runsBat == 0
        val naturalWicketLine = if (effectiveWicket) {
            formatNaturalDismissal(
                type = input.wicketType,
                dismissedName = dismissedBatter,
                bowler = bowler,
                fielder = input.fielderName,
                language = language,
                variant = variant
            )
        } else ""

        return when (language) {
            AppLanguage.BENGALI -> {
                val prefix = if (isFreeHit) "ফ্রি হিট! " else ""
                val shortHint = if (input.shortRun && input.runsBat in 1..3 && !shortRunToZero) " তবে আম্পায়ার ১টি শর্ট রান দিয়েছেন।" else ""
                val chaseNote = if (isChasing && needed > 0) " জিততে আর $needed রান প্রয়োজন।" else ""
                val bnScorePhrase = when (teamWickets) {
                    0 -> "বিনা উইকেটে $teamScore রান"
                    10 -> "অলআউট হয়ে $teamScore রান"
                    else -> "$teamWickets উইকেটে $teamScore রান"
                }
                val overSummary = if (isOverComplete) " $overNum1 ওভার শেষে $teamName এর সংগ্রহ $bnScorePhrase।" else ""
                val core = when {
                    effectiveWicket && input.extraType == ExtraType.NO_BALL ->
                        "নো-বলেও উইকেট! $naturalWicketLine পরের বল কিন্তু ফ্রি হিট থাকবে!"
                    effectiveWicket && input.extraType == ExtraType.WIDE ->
                        "ওয়াইড বলেও উইকেট! $naturalWicketLine"
                    effectiveWicket -> naturalWicketLine
                    input.extraType == ExtraType.WIDE -> {
                        val r = effectiveExtraRuns
                        if (r > 0) "ওয়াইড বল, সাথে দৌড়ে আরও $r রান! মোট ${1 + r} রান অতিরিক্ত যোগ হলো।"
                        else listOf(
                            "ওয়াইড বল। লাইনের বাইরে করলেন $bowler, আম্পায়ার দু'হাত মেলে দিলেন।",
                            "বাইরে বল করে ফেললেন $bowler, ওয়াইডের সিগন্যাল দিলেন আম্পায়ার।"
                        )[variant % 2]
                    }
                    input.extraType == ExtraType.NO_BALL -> {
                        val extraNote = if (effectiveExtraRuns > 0) " আর অতিরিক্ত $effectiveExtraRuns রান" else ""
                        when {
                            runsBat >= 6 -> "ওহ! নো-বলেই বিশাল ছক্কা হাঁকালেন $batter!$extraNote মোট $nbTotalAdded রান! পরের বল ফ্রি হিট!"
                            runsBat == 4 -> "নো-বলে দারুণ চার মারলেন $batter!$extraNote মোট $nbTotalAdded রান! পরের বল ফ্রি হিট!"
                            runsBat > 0 || effectiveExtraRuns > 0 -> "নো-বল! দাগ পার করেছেন $bowler। ব্যাট থেকে $runsBat রান$extraNote, মোট $nbTotalAdded রান! পরের বল ফ্রি হিট!"
                            else -> "নো-বল! ওভারস্টেপ করেছেন $bowler। পরের বল ফ্রি হিট!"
                        }
                    }
                    input.extraType == ExtraType.BYE -> "বাই রান! উইকেটকিপারকে ফাঁকি দিয়ে $effectiveExtraRuns রান দৌড়ে নিলেন ব্যাটাররা।"
                    input.extraType == ExtraType.LEG_BYE -> "লেগ-বাই! প্যাডে লেগে বল ফাঁকা জায়গায় চলে যাওয়ায় $effectiveExtraRuns রান পেয়ে গেল দল।"
                    input.extraType == ExtraType.PENALTY -> "পেনাল্টি রান! ক্রিকেটের নিয়ম অনুযায়ী ব্যাটিং দলের খাতায় ৫ রান যোগ হলো।"
                    runsBat == 6 -> listOf(
                        "ছক্কা! বিশাল এক ছক্কা হাঁকালেন $batter! বল গিয়ে পড়ল গ্যালারিতে!",
                        "ওহ হো, কী অসাধারণ ছক্কা! $batter এর ব্যাট থেকে দুর্দান্ত শট, অসহায় $bowler!",
                        "ছক্কা! ক্রিজ ছেড়ে বেরিয়ে এসে সোজা মাঠের বাইরে পাঠিয়ে দিলেন $batter!"
                    )[variant % 3]
                    runsBat == 4 -> listOf(
                        "চার! চমৎকার ড্রাইভ করলেন $batter, বল ছুটে গেল বাউন্ডারির বাইরে!",
                        "দারুণ চার! গ্যাপ খুঁজে নিয়ে খুব সুন্দরভাবে বাউন্ডারি আদায় করে নিলেন $batter।",
                        "চার! কব্জির মোচড়ে দারুণ এক বাউন্ডারি হাঁকালেন $batter।"
                    )[variant % 3]
                    shortRunToZero -> "কোনো রান হয়নি। আম্পায়ার ১টি শর্ট রান সিগন্যাল করায় রানটি বাতিল হয়ে গেল।"
                    runsBat == 0 -> listOf(
                        "ভালো বল করলেন $bowler, রক্ষণাত্মকভাবে খেলে দিলেন $batter। কোনো রান নয়।",
                        "কোনো রান হয়নি। অফ স্টাম্পের বাইরে ভালো ডেলিভারি, সাবধানে ছেড়ে দিলেন $batter।",
                        "সোজা ফিল্ডারের হাতে বল, এবারও রানের কোনো সুযোগ পেলেন না $batter।"
                    )[variant % 3]
                    runsBat == 1 -> listOf(
                        "হালকা হাতে ঠেলে দিয়ে ১ রান নিলেন $batter, স্ট্রাইক বদলে গেল।",
                        "সুন্দরভাবে গ্যাপে খেলে সিঙ্গেল নিয়ে নিলেন $batter।"
                    )[variant % 2]
                    runsBat == 2 -> "চমৎকার শট! ফাঁকা জায়গায় পাঠিয়ে দ্রুত ২ রান তুলে নিলেন ব্যাটাররা।"
                    else -> "দারুণ দৌড়! উইকেটের মাঝে চমৎকার বোঝাপড়ায় $runsBat রান যোগ হলো।"
                }
                "$prefix$core$shortHint$chaseNote$overSummary"
            }

            AppLanguage.HINDI -> {
                val prefix = if (isFreeHit) "फ्री हिट! " else ""
                val shortHint = if (input.shortRun && input.runsBat in 1..3 && !shortRunToZero) " हालांकि अंपायर ने 1 शॉर्ट रन दिया।" else ""
                val chaseNote = if (isChasing && needed > 0) " जीत के लिए अभी $needed रन और चाहिए।" else ""
                val hiScorePhrase = when (teamWickets) {
                    0 -> "बिना किसी नुकसान के $teamScore रन"
                    10 -> "ऑल आउट, $teamScore रन"
                    else -> "$teamWickets विकेट पर $teamScore रन"
                }
                val overSummary = if (isOverComplete) " $overNum1 ओवर समाप्त: $teamName का स्कोर $hiScorePhrase।" else ""
                val core = when {
                    effectiveWicket && input.extraType == ExtraType.NO_BALL ->
                        "नो-बॉल पर विकेट! $naturalWicketLine अगली गेंद फिर भी फ्री हिट रहेगी!"
                    effectiveWicket && input.extraType == ExtraType.WIDE ->
                        "वाइड गेंद पर विकेट! $naturalWicketLine"
                    effectiveWicket -> naturalWicketLine
                    input.extraType == ExtraType.WIDE -> if (effectiveExtraRuns > 0) "वाइड गेंद और दौड़कर $effectiveExtraRuns रन भी! कुल ${1 + effectiveExtraRuns} अतिरिक्त रन।" else "वाइड बॉल! $bowler लाइन से थोड़ा भटक गए।"
                    input.extraType == ExtraType.NO_BALL -> {
                        val extraNote = if (effectiveExtraRuns > 0) " और $effectiveExtraRuns अतिरिक्त" else ""
                        when {
                            runsBat >= 6 -> "नो-बॉल पर ज़बरदस्त छक्का!$extraNote कुल $nbTotalAdded रन! अगली गेंद फ्री हिट!"
                            runsBat == 4 -> "नो-बॉल पर शानदार चौका!$extraNote कुल $nbTotalAdded रन! अगली गेंद फ्री हिट!"
                            runsBat > 0 || effectiveExtraRuns > 0 -> "नो-बॉल! $bowler का पैर क्रीज़ से बाहर, बल्ले से $runsBat रन$extraNote, कुल $nbTotalAdded रन! अगली गेंद फ्री हिट!"
                            else -> "नो-बॉल! क्रीज़ पार कर गए $bowler। अगली गेंद फ्री हिट!"
                        }
                    }
                    input.extraType == ExtraType.BYE -> "बाई के रूप में $effectiveExtraRuns रन चुरा लिए बल्लेबाज़ों ने।"
                    input.extraType == ExtraType.LEG_BYE -> "लेग-बाई! पैड से लगकर गेंद खाली जगह में गई और $effectiveExtraRuns रन मिले।"
                    input.extraType == ExtraType.PENALTY -> "पेनल्टी! नियमों के मुताबिक बल्लेबाज़ी टीम को 5 रन मिले।"
                    runsBat == 6 -> listOf(
                        "छक्का! $batter का लाजवाब शॉट, गेंद सीधे दर्शकों के बीच जा गिरी!",
                        "गगनचुंबी छक्का! $batter ने $bowler की गेंद को स्टैंड्स में भेज दिया!"
                    )[variant % 2]
                    runsBat == 4 -> listOf(
                        "चौका! $batter ने गैप में कमाल का ड्राइव खेला और गेंद सीमा रेखा के पार!",
                        "शानदार चौका! बेहतरीन टाइमिंग के साथ बाउंड्री बटोरी $batter ने।"
                    )[variant % 2]
                    shortRunToZero -> "कोई रन नहीं। अंपायर ने 1 शॉर्ट रन सिग्नल किया इसलिए रन रद्द हो गया।"
                    runsBat == 0 -> listOf(
                        "अच्छी गेंद $bowler की, $batter ने संभलकर डिफेंस किया। कोई रन नहीं।",
                        "सीधे फील्डर के पास गेंद, इस बार रन का कोई मौका नहीं।"
                    )[variant % 2]
                    runsBat == 1 -> "समझदारी से गैप में खेलकर $batter ने एक रन लिया और स्ट्राइक बदली।"
                    else -> "शानदार रनिंग! विकटों के बीच अच्छी समझ से $runsBat रन जुटाए।"
                }
                "$prefix$core$shortHint$chaseNote$overSummary"
            }

            AppLanguage.URDU -> {
                val prefix = if (isFreeHit) "فری ہٹ! " else ""
                val shortHint = if (input.shortRun && input.runsBat in 1..3 && !shortRunToZero) " تاہم امپائر نے 1 شارٹ رن دیا۔" else ""
                val chaseNote = if (isChasing && needed > 0) " جیت کے لیے مزید $needed رنز درکار ہیں۔" else ""
                val urScorePhrase = when (teamWickets) {
                    0 -> "بغیر کسی نقصان کے $teamScore رنز"
                    10 -> "آل آؤٹ، $teamScore رنز"
                    else -> "$teamWickets وکٹ پر $teamScore رنز"
                }
                val overSummary = if (isOverComplete) " $overNum1 اوور مکمل: $teamName کا اسکور $urScorePhrase۔" else ""
                val core = when {
                    effectiveWicket && input.extraType == ExtraType.NO_BALL ->
                        "نو بال پر وکٹ! $naturalWicketLine اگلی گیند پھر بھی فری ہٹ رہے گی!"
                    effectiveWicket && input.extraType == ExtraType.WIDE ->
                        "وائیڈ گیند پر وکٹ! $naturalWicketLine"
                    effectiveWicket -> naturalWicketLine
                    input.extraType == ExtraType.WIDE -> if (effectiveExtraRuns > 0) "وائیڈ بال اور ساتھ میں مزید $effectiveExtraRuns رنز! کل ${1 + effectiveExtraRuns} اضافی رنز۔" else "وائیڈ بال! $bowler لائن سے تھوڑا ہٹ گئے۔"
                    input.extraType == ExtraType.NO_BALL -> {
                        val extraNote = if (effectiveExtraRuns > 0) " اور $effectiveExtraRuns اضافی" else ""
                        when {
                            runsBat >= 6 -> "نو بال پر زبردست چھکا!$extraNote کل $nbTotalAdded رنز! اگلی گیند فری ہٹ!"
                            runsBat == 4 -> "نو بال پر شاندار چوکا!$extraNote کل $nbTotalAdded رنز! اگلی گیند فری ہٹ!"
                            runsBat > 0 || effectiveExtraRuns > 0 -> "نو بال! $bowler کا پاؤں کریز سے باہر، بیٹ سے $runsBat رنز$extraNote، کل $nbTotalAdded رنز! اگلی گیند فری ہٹ!"
                            else -> "نو بال! کریز سے آگے نکل گئے $bowler۔ اگلی گیند فری ہٹ!"
                        }
                    }
                    input.extraType == ExtraType.BYE -> "بائی رن! کیپر کے پیچھے سے $effectiveExtraRuns رن تیزی سے مکمل کیے۔"
                    input.extraType == ExtraType.LEG_BYE -> "لیگ بائی! پیڈ سے لگ کر گیند خالی جگہ گئی اور $effectiveExtraRuns رن ملے۔"
                    input.extraType == ExtraType.PENALTY -> "پینلٹی! قوانین کے مطابق 5 رنز شامل ہو گئے۔"
                    runsBat == 6 -> listOf(
                        "چھکا! $batter کا زبردست شاٹ، گیند سیدھی کراؤڈ میں جا گری!",
                        "کیا خوبصورت چھکا لگایا $batter نے، $bowler بے بس نظر آئے!"
                    )[variant % 2]
                    runsBat == 4 -> listOf(
                        "چوکا! $batter کی کلاسک باؤنڈری، شاندار ٹائمنگ!",
                        "خوبصورت شاٹ! گیپ میں کھیل کر چار رنز حاصل کیے $batter نے۔"
                    )[variant % 2]
                    shortRunToZero -> "کوئی رن نہیں۔ امپائر نے 1 شارٹ رن سگنل کیا جس کی وجہ سے رن منسوخ ہو گیا۔"
                    runsBat == 0 -> listOf(
                        "بہترین گیند $bowler کی، $batter نے اعتماد سے دفاع کیا۔ کوئی رن نہیں۔",
                        "سیدھی فیلڈر کے ہاتھ میں گیند، رن کا کوئی موقع نہیں۔"
                    )[variant % 2]
                    runsBat == 1 -> "سنگل! $batter نے نرمی سے کھیل کر اسٹرائیک روٹیٹ کی۔"
                    else -> "عمدہ رننگ! $runsBat رنز اسکور بورڈ میں شامل ہو گئے۔"
                }
                "$prefix$core$shortHint$chaseNote$overSummary"
            }

            AppLanguage.ENGLISH -> {
                val prefix = if (isFreeHit) "Free hit! " else ""
                val shortHint = if (input.shortRun && input.runsBat in 1..3 && !shortRunToZero) " Wait — 1 short run signalled!" else ""
                val enScorePhrase = when (teamWickets) {
                    0 -> "$teamScore for no loss"
                    10 -> "$teamScore all out"
                    else -> "$teamScore for $teamWickets"
                }
                val overSummary = if (isOverComplete) " End of over $overNum1: $teamName are $enScorePhrase." else ""
                val chaseNote = if (isChasing && needed > 0) " $needed more needed to win." else ""
                val core = when {
                    effectiveWicket && input.extraType == ExtraType.NO_BALL ->
                        "Drama on a No-Ball! $naturalWicketLine Still a Free Hit coming up!"
                    effectiveWicket && input.extraType == ExtraType.WIDE ->
                        "Wicket on a Wide! $naturalWicketLine"
                    effectiveWicket -> naturalWicketLine
                    input.extraType == ExtraType.WIDE -> {
                        val r = effectiveExtraRuns
                        if (r > 0) "Wide plus $r extra run${if (r == 1) "" else "s"}! $bowler misses his line and ${1 + r} runs are added."
                        else listOf(
                            "Wide ball. $bowler drifts just outside the tramline, umpire spreads both arms.",
                            "Too wide outside off from $bowler, called a wide by the umpire."
                        )[variant % 2]
                    }
                    input.extraType == ExtraType.NO_BALL -> {
                        val extraNote = if (effectiveExtraRuns > 0) " plus $effectiveExtraRuns extra" else ""
                        when {
                            runsBat >= 6 -> "SIX off a No-Ball! Incredible hitting from $batter off $bowler$shotHint$extraNote — $nbTotalAdded total! Free Hit coming up!"
                            runsBat == 4 -> "FOUR off a No-Ball! Punished by $batter$shotHint$extraNote — $nbTotalAdded total! Free Hit coming up!"
                            runsBat > 0 || effectiveExtraRuns > 0 -> "No-Ball! $bowler oversteps! $batter takes $runsBat off the bat$shotHint$extraNote ($nbTotalAdded total). Free Hit coming up!"
                            else -> "No-Ball! $bowler oversteps the popping crease. Free Hit coming up!"
                        }
                    }
                    input.extraType == ExtraType.BYE ->
                        "$effectiveExtraRuns bye${if (effectiveExtraRuns == 1) "" else "s"}. Beaten past the edge and the keeper lets it slip — alert running."
                    input.extraType == ExtraType.LEG_BYE ->
                        "$effectiveExtraRuns leg bye${if (effectiveExtraRuns == 1) "" else "s"}. Clips the pad into space and they hurry across."
                    input.extraType == ExtraType.PENALTY ->
                        "Penalty! Five runs awarded to the batting side under MCC Law 41."
                    runsBat == 6 -> listOf(
                        "SIX! $batter launches $bowler high$shotHint! Clean strike deep into the stands!",
                        "SIX! Monstrous hit from $batter$shotHint! Dispatched with pure timing.",
                        "SIX! Steps down the track and lofts $bowler straight over the rope!"
                    )[variant % 3]
                    runsBat == 4 -> listOf(
                        "FOUR! Cracked$shotHint! $batter leans into the drive and races it to the rope.",
                        "FOUR! Short and punished — $batter rocks back and threads the gap$shotHint.",
                        "FOUR! Lovely wristwork from $batter, guiding $bowler to the boundary$shotHint."
                    )[variant % 3]
                    shortRunToZero -> "No run — 1 short run signalled by the umpire, so the run is cancelled."
                    runsBat == 0 -> listOf(
                        "Good tight line from $bowler, and $batter defends solidly back down the pitch. No run.",
                        "Good length outside off, left alone watchfully by $batter. No run.",
                        "Driven straight to the fielder, no gap available there."
                    )[variant % 3]
                    runsBat == 1 -> listOf(
                        "Single taken. $batter works it into the gap$shotHint and rotates the strike smartly.",
                        "Pushed gently into space for an easy single by $batter$shotHint."
                    )[variant % 2]
                    runsBat == 2 -> "Two runs! Well placed into the outfield$shotHint, crisp running between the wickets."
                    else -> "$runsBat runs! Great awareness$shotHint keeping the scoreboard ticking."
                }
                "$prefix$core$shortHint$chaseNote$overSummary"
            }
        }
    }
}
