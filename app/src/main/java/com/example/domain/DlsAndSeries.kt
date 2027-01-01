package com.example.domain

import com.example.data.model.BallEvent
import com.example.data.model.BatterStat
import com.example.data.model.BowlerStat
import com.example.data.model.CricketMatch
import com.example.data.model.DeliveryInput
import com.example.data.model.ExtraType
import com.example.data.model.InningsState
import com.example.data.model.MatchFormat
import com.example.data.model.MatchSnapshot
import com.example.data.model.MatchStatus
import com.example.data.model.TossDecision
import com.example.data.model.WicketType
import com.example.ui.localization.AppLanguage
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin DLS calculator, Tournament/Series Points Table generator,
 * and deterministic past-delivery editor/replayer.
 */
object DlsAndSeries {

    data class DlsResult(
        val parScore: Int,
        val revisedTarget: Int,
        val resourceTeam1Pct: Double,
        val resourceTeam2Pct: Double,
        val g50Used: Int,
        val summary: String
    )

    data class SeriesStandingRow(
        val teamName: String,
        val teamCode: String,
        val played: Int,
        val won: Int,
        val lost: Int,
        val tied: Int,
        val noResult: Int,
        val points: Int,
        val runsScored: Int,
        val oversFaced: Double,
        val runsConceded: Int,
        val oversBowled: Double,
        val netRunRate: Double
    )

    data class SeriesStandings(
        val seriesName: String,
        val totalMatches: Int,
        val completedMatches: Int,
        val rows: List<SeriesStandingRow>
    )

    data class ReplayOutcome(
        val updatedSnapshot: MatchSnapshot,
        val updatedBalls: List<BallEvent>,
        val newStatus: MatchStatus,
        val target: Int,
        val resultText: String
    )

    // Standard DLS resource percentage table checkpoints (overs remaining -> resources for 0..9 wickets lost)
    private val RESOURCE_CHECKPOINTS = listOf(
        50 to doubleArrayOf(100.0, 93.4, 85.1, 74.9, 62.7, 49.0, 34.9, 22.0, 11.9, 4.7),
        45 to doubleArrayOf(95.0, 89.2, 81.8, 72.5, 61.3, 48.4, 34.8, 22.0, 11.9, 4.7),
        40 to doubleArrayOf(89.3, 84.2, 77.8, 69.6, 59.5, 47.6, 34.6, 22.0, 11.9, 4.7),
        35 to doubleArrayOf(82.7, 78.5, 73.0, 66.0, 57.2, 46.4, 34.2, 21.9, 11.9, 4.7),
        30 to doubleArrayOf(75.1, 71.8, 67.3, 61.6, 54.1, 44.7, 33.6, 21.8, 11.9, 4.7),
        25 to doubleArrayOf(66.5, 63.9, 60.5, 56.0, 50.0, 42.2, 32.6, 21.6, 11.9, 4.7),
        20 to doubleArrayOf(56.6, 54.8, 52.4, 49.1, 44.6, 38.6, 30.8, 21.2, 11.9, 4.7),
        18 to doubleArrayOf(52.4, 50.8, 48.8, 45.9, 42.0, 36.8, 29.8, 20.9, 11.8, 4.7),
        15 to doubleArrayOf(45.2, 44.1, 42.6, 40.5, 37.6, 33.5, 27.9, 20.2, 11.8, 4.7),
        12 to doubleArrayOf(37.6, 36.8, 35.8, 34.3, 32.2, 29.2, 25.1, 19.0, 11.6, 4.7),
        10 to doubleArrayOf(32.1, 31.6, 30.8, 29.8, 28.3, 26.1, 22.8, 17.9, 11.4, 4.7),
        8 to doubleArrayOf(26.4, 26.0, 25.5, 24.8, 23.8, 22.3, 20.0, 16.4, 11.0, 4.7),
        6 to doubleArrayOf(20.3, 20.1, 19.8, 19.4, 18.8, 17.9, 16.5, 14.2, 10.2, 4.6),
        5 to doubleArrayOf(17.2, 17.0, 16.8, 16.5, 16.1, 15.4, 14.3, 12.5, 9.4, 4.5),
        4 to doubleArrayOf(13.9, 13.8, 13.7, 13.5, 13.2, 12.7, 11.9, 10.7, 8.4, 4.4),
        3 to doubleArrayOf(10.6, 10.5, 10.4, 10.3, 10.2, 9.9, 9.4, 8.6, 7.1, 4.1),
        2 to doubleArrayOf(7.2, 7.1, 7.1, 7.0, 7.0, 6.8, 6.6, 6.2, 5.4, 3.6),
        1 to doubleArrayOf(3.6, 3.6, 3.6, 3.6, 3.6, 3.5, 3.5, 3.4, 3.1, 2.5),
        0 to doubleArrayOf(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0)
    )

    fun resourceRemainingPct(oversRemaining: Double, wicketsLost: Int): Double {
        val ov = oversRemaining.coerceIn(0.0, 50.0)
        val w = wicketsLost.coerceIn(0, 9)
        if (ov <= 0.0) return 0.0
        if (ov >= 50.0) return RESOURCE_CHECKPOINTS.first().second[w]

        for (i in 0 until RESOURCE_CHECKPOINTS.size - 1) {
            val (hiOv, hiArr) = RESOURCE_CHECKPOINTS[i]
            val (loOv, loArr) = RESOURCE_CHECKPOINTS[i + 1]
            if (ov <= hiOv && ov >= loOv) {
                if (hiOv == loOv) return hiArr[w]
                val t = (ov - loOv) / (hiOv - loOv).toDouble()
                return loArr[w] + (hiArr[w] - loArr[w]) * t
            }
        }
        return 0.0
    }

    /**
     * Converts cricket overs notation (e.g. 14.3 = 14 overs 3 balls) into true decimal overs (14.5).
     */
    fun cricketOversToDecimal(oversInput: Double): Double {
        val clamped = max(0.0, oversInput)
        val whole = floor(clamped)
        val balls = ((clamped - whole) * 10.0).toInt().coerceIn(0, 5)
        return whole + balls / 6.0
    }

    fun computeDls(
        format: MatchFormat,
        initialOvers: Int,
        team1Score: Int,
        team2RevisedOvers: Double,
        team2WicketsLost: Int = 0,
        team1OversLost: Double = 0.0
    ): DlsResult {
        val safeInitOvers = initialOvers.coerceIn(1, 50).toDouble()
        val safeT1Score = team1Score.coerceAtLeast(0)
        val t1Available = (safeInitOvers - team1OversLost.coerceAtLeast(0.0)).coerceIn(0.1, safeInitOvers)
        val t2Available = team2RevisedOvers.coerceIn(0.1, 50.0)

        val r1Full = resourceRemainingPct(safeInitOvers, 0)
        val r1Lost = if (team1OversLost > 0.0) {
            (resourceRemainingPct(safeInitOvers, 0) - resourceRemainingPct(t1Available, 0)).coerceAtLeast(0.0)
        } else 0.0
        val r1 = (r1Full - r1Lost).coerceAtLeast(1.0)
        val r2 = resourceRemainingPct(t2Available, team2WicketsLost)

        val g50 = when (format) {
            MatchFormat.T20I -> 165
            MatchFormat.ODI -> 245
            else -> if (safeInitOvers <= 20) 165 else 245
        }

        val parScore = when {
            r2 < r1 -> floor(safeT1Score * (r2 / r1)).toInt()
            r2 > r1 -> safeT1Score + floor(g50 * ((r2 - r1) / 100.0)).toInt()
            else -> safeT1Score
        }.coerceAtLeast(0)

        val revisedTarget = parScore + 1
        val summary = if (team2WicketsLost > 0) {
            "DLS Par: $parScore ($team2WicketsLost wkt) • Target: $revisedTarget"
        } else {
            "DLS Revised Target: $revisedTarget in ${formatDecimalOvers(t2Available)} ov"
        }
        return DlsResult(
            parScore = parScore,
            revisedTarget = revisedTarget,
            resourceTeam1Pct = r1,
            resourceTeam2Pct = r2,
            g50Used = g50,
            summary = summary
        )
    }

    private fun formatDecimalOvers(decOvers: Double): String {
        val totalBalls = (decOvers * 6.0).toInt().coerceAtLeast(0)
        return "${totalBalls / 6}.${totalBalls % 6}"
    }

    fun availableSeriesNames(matches: List<CricketMatch>): List<String> =
        matches.map { it.snapshot.seriesName.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .sorted()

    fun computeSeriesStandings(matches: List<CricketMatch>, seriesName: String): SeriesStandings {
        val key = seriesName.trim().lowercase()
        val seriesMatches = matches.filter { it.snapshot.seriesName.trim().lowercase() == key }

        data class Acc(
            var name: String,
            var code: String,
            var played: Int = 0,
            var won: Int = 0,
            var lost: Int = 0,
            var tied: Int = 0,
            var noResult: Int = 0,
            var points: Int = 0,
            var runsScored: Int = 0,
            var oversFaced: Double = 0.0,
            var runsConceded: Int = 0,
            var oversBowled: Double = 0.0
        )

        val map = linkedMapOf<String, Acc>()
        fun getAcc(name: String, code: String): Acc {
            val k = name.trim().lowercase()
            return map.getOrPut(k) { Acc(name.trim(), code.trim().ifBlank { name.take(3).uppercase() }) }
        }

        var completedCount = 0
        for (m in seriesMatches) {
            val snap = m.snapshot
            val i1 = snap.innings1
            val i2 = snap.innings2
            val acc1 = getAcc(i1.battingTeam, i1.battingCode)
            val acc2 = getAcc(i1.bowlingTeam, i1.bowlingCode)

            if (m.statusEnum != MatchStatus.COMPLETED || i2 == null) continue
            completedCount++

            val resLower = m.resultText.lowercase()
            val isNoResult = resLower.contains("no result") || resLower.contains("abandoned")
            val isTie = resLower.contains("tied")
            val maxW = snap.maxWickets
            val allocatedOvers = m.totalOvers.toDouble().coerceAtLeast(0.0)

            // ICC NRR rule: if a team is bowled out all-out, use full allocated overs for limited-overs matches
            val i1Overs = if (allocatedOvers > 0 && i1.wickets >= maxW) allocatedOvers else i1.legalBalls / 6.0
            val i2Overs = if (allocatedOvers > 0 && i2.wickets >= maxW) allocatedOvers else i2.legalBalls / 6.0

            acc1.played++
            acc2.played++

            if (isNoResult) {
                acc1.noResult++; acc2.noResult++
                acc1.points += 1; acc2.points += 1
                continue
            }

            acc1.runsScored += i1.runs
            acc1.oversFaced += i1Overs
            acc1.runsConceded += i2.runs
            acc1.oversBowled += i2Overs

            acc2.runsScored += i2.runs
            acc2.oversFaced += i2Overs
            acc2.runsConceded += i1.runs
            acc2.oversBowled += i1Overs

            val target = m.target.toInt().takeIf { it > 0 } ?: (i1.runs + 1)
            when {
                isTie -> {
                    acc1.tied++; acc2.tied++
                    acc1.points += 1; acc2.points += 1
                }
                i2.runs >= target -> {
                    acc2.won++; acc1.lost++
                    acc2.points += 2
                }
                else -> {
                    acc1.won++; acc2.lost++
                    acc1.points += 2
                }
            }
        }

        val rows = map.values.map { a ->
            val forRate = if (a.oversFaced > 0.0) a.runsScored / a.oversFaced else 0.0
            val againstRate = if (a.oversBowled > 0.0) a.runsConceded / a.oversBowled else 0.0
            SeriesStandingRow(
                teamName = a.name,
                teamCode = a.code,
                played = a.played,
                won = a.won,
                lost = a.lost,
                tied = a.tied,
                noResult = a.noResult,
                points = a.points,
                runsScored = a.runsScored,
                oversFaced = a.oversFaced,
                runsConceded = a.runsConceded,
                oversBowled = a.oversBowled,
                netRunRate = forRate - againstRate
            )
        }.sortedWith(
            compareByDescending<SeriesStandingRow> { it.points }
                .thenByDescending { it.won }
                .thenByDescending { it.netRunRate }
                .thenBy { it.teamName }
        )

        return SeriesStandings(
            seriesName = seriesName.trim(),
            totalMatches = seriesMatches.size,
            completedMatches = completedCount,
            rows = rows
        )
    }

    /**
     * Replays all deliveries of a target innings deterministically after editing a single past ball.
     * Preserves squads, team colors, seriesName, pitch, umpires, and DLS fields.
     */
    fun replayMatchAfterBallEdit(
        match: CricketMatch,
        userId: String,
        allBallsAsc: List<BallEvent>,
        editedBallSequence: Long,
        editedInput: DeliveryInput,
        language: AppLanguage = AppLanguage.ENGLISH
    ): ReplayOutcome? {
        val snap = match.snapshot
        val sorted = allBallsAsc.sortedBy { it.sequence }
        val targetBall = sorted.firstOrNull { it.sequence == editedBallSequence } ?: return null
        val targetInnNum = targetBall.innings.toInt().coerceIn(1, 2)

        val inn1Balls = sorted.filter { it.innings.toInt() == 1 }
        val inn2Balls = sorted.filter { it.innings.toInt() == 2 }
        val replayBalls = if (targetInnNum == 1) inn1Balls else inn2Balls
        if (replayBalls.isEmpty()) return null

        val sourceInn = if (targetInnNum == 1) snap.innings1 else (snap.innings2 ?: return null)
        val op1 = sourceInn.batters.getOrNull(0)?.name ?: sourceInn.strikerName
        val op2 = sourceInn.batters.getOrNull(1)?.name ?: sourceInn.nonStrikerName
        val openBowl = replayBalls.firstOrNull()?.bowlerName?.ifBlank { null }
            ?: sourceInn.bowlers.firstOrNull()?.name
            ?: sourceInn.currentBowlerName

        val freshInn = InningsState(
            inningsNumber = targetInnNum,
            battingTeam = sourceInn.battingTeam,
            bowlingTeam = sourceInn.bowlingTeam,
            battingCode = sourceInn.battingCode,
            bowlingCode = sourceInn.bowlingCode,
            strikerName = op1,
            nonStrikerName = op2,
            currentBowlerName = openBowl,
            drsRemainingBatting = match.formatEnum.defaultDrsReviews,
            drsRemainingBowling = match.formatEnum.defaultDrsReviews,
            batters = listOf(BatterStat(op1), BatterStat(op2)),
            bowlers = listOf(BowlerStat(openBowl))
        )

        var workingSnap = if (targetInnNum == 1) {
            snap.copy(innings1 = freshInn, activeInningsNumber = 1, needNewBowler = false, previousSnapshotsJson = emptyList())
        } else {
            snap.copy(innings2 = freshInn, activeInningsNumber = 2, needNewBowler = false, previousSnapshotsJson = emptyList())
        }

        val updatedMap = mutableMapOf<Long, BallEvent>()
        var lastStatus = MatchStatus.LIVE
        var lastTarget = if (targetInnNum == 2) (snap.dlsAppliedTarget.takeIf { it > 0 } ?: (snap.innings1.runs + 1)) else 0
        var lastResult = match.resultText

        // Build bowler & next-batter lookup from original ball sequence so over changes stay aligned
        for ((idx, b) in replayBalls.withIndex()) {
            // Ensure the bowler matches the recorded ball's bowler if a new over began
            if (workingSnap.needNewBowler || workingSnap.activeInnings.currentBowlerName != b.bowlerName) {
                if (b.bowlerName.isNotBlank()) {
                    workingSnap = CricketEngine.selectBowler(workingSnap, b.bowlerName, match.teamA)
                }
            }
            // Ensure striker matches recorded batter when switching manually
            val curInn = workingSnap.activeInnings
            if (b.batterName.isNotBlank() && b.batterName != curInn.strikerName) {
                workingSnap = if (b.batterName == curInn.nonStrikerName) {
                    CricketEngine.swapStrike(workingSnap)
                } else {
                    CricketEngine.replaceBatter(workingSnap, true, b.batterName, match.teamA)
                }
            }

            val input = if (b.sequence == editedBallSequence) {
                editedInput
            } else {
                ballToDeliveryInput(b, replayBalls.getOrNull(idx + 1))
            }
            val workMatch = match.copy(
                status = MatchStatus.LIVE.name,
                currentInnings = targetInnNum.toLong(),
                target = lastTarget.toLong(),
                snapshotJson = com.example.data.model.MatchSnapshotCodec.encode(workingSnap, includeUndoHistory = false)
            )
            val outcome = CricketEngine.applyDelivery(workMatch, userId, input, language)
            val preservedSeqBall = outcome.ballEvent.copy(id = b.id, sequence = b.sequence)
            updatedMap[b.sequence] = preservedSeqBall
            workingSnap = outcome.updatedSnapshot.copy(nextSequence = snap.nextSequence)
            lastStatus = outcome.newStatus
            lastTarget = outcome.target
            lastResult = outcome.resultText
            if (lastStatus != MatchStatus.LIVE) {
                // Stop if innings ends early due to edited wicket/target
                break
            }
        }

        // Preserve untouched innings + restore activeInningsNumber
        val finalSnap = if (targetInnNum == 1) {
            val recomputedInn1 = workingSnap.innings1
            val newTarget = if (snap.innings2 != null) (snap.dlsAppliedTarget.takeIf { it > 0 } ?: (recomputedInn1.runs + 1)) else lastTarget
            val finalStatus = when {
                snap.innings2 != null -> match.statusEnum
                lastStatus == MatchStatus.INNINGS_BREAK -> MatchStatus.INNINGS_BREAK
                else -> MatchStatus.LIVE
            }
            lastStatus = finalStatus
            lastTarget = newTarget
            lastResult = if (snap.innings2 != null) {
                val i2 = snap.innings2
                val need = max(0, newTarget - i2.runs)
                if (finalStatus == MatchStatus.COMPLETED) match.resultText
                else "${i2.battingCode} need $need runs"
            } else lastResult
            snap.copy(
                innings1 = recomputedInn1.copy(isCompleted = snap.innings2 != null || lastStatus == MatchStatus.INNINGS_BREAK),
                activeInningsNumber = snap.activeInningsNumber,
                needNewBowler = if (snap.activeInningsNumber == 1) workingSnap.needNewBowler else snap.needNewBowler,
                previousSnapshotsJson = emptyList()
            )
        } else {
            val recomputedInn2 = workingSnap.innings2
            snap.copy(
                innings2 = recomputedInn2,
                activeInningsNumber = 2,
                needNewBowler = workingSnap.needNewBowler,
                previousSnapshotsJson = emptyList()
            )
        }

        val finalBalls = sorted.map { updatedMap[it.sequence] ?: it }
        return ReplayOutcome(
            updatedSnapshot = finalSnap,
            updatedBalls = finalBalls,
            newStatus = lastStatus,
            target = lastTarget,
            resultText = lastResult
        )
    }

    private fun ballToDeliveryInput(b: BallEvent, nextBall: BallEvent?): DeliveryInput {
        val ext = runCatching { ExtraType.valueOf(b.extraType) }.getOrDefault(ExtraType.NONE)
        val wktType = WicketType.entries.firstOrNull {
            it.name.equals(b.wicketType, ignoreCase = true) || it.label.equals(b.wicketType, ignoreCase = true)
        } ?: WicketType.CAUGHT
        val nextBat = if (b.wicket && nextBall != null && nextBall.innings == b.innings) {
            if (nextBall.batterName != b.batterName) nextBall.batterName else ""
        } else ""
        return DeliveryInput(
            runsBat = b.runsBat.toInt().coerceIn(0, 12),
            extraType = ext,
            extraRuns = b.extraRuns.toInt().coerceIn(0, 12),
            isWicket = b.wicket,
            wicketType = wktType,
            dismissedBatterName = b.dismissedBatter.ifBlank { b.batterName },
            newBatterName = nextBat
        )
    }

    /**
     * Parses a hex color string safely to Android ARGB Long, or returns null if invalid.
     */
    fun parseColorHexOrNull(hex: String): Long? {
        val clean = hex.trim().removePrefix("#")
        if (clean.length != 6 || clean.any { it.lowercaseChar() !in "0123456789abcdef" }) return null
        return ("FF$clean").toLongOrNull(16)
    }

    /**
     * Clamps team color hex to a safe #RRGGBB format or empty string.
     */
    fun sanitizeHex(raw: String): String {
        val clean = raw.trim().removePrefix("#").uppercase()
        if (clean.length != 6 || clean.any { it !in "0123456789ABCDEF" }) return ""
        return "#$clean"
    }
}
