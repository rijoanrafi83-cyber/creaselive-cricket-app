package com.example.util

import com.example.data.model.BallEvent
import com.example.data.model.BattingStyle
import com.example.data.model.BowlingStyle
import com.example.data.model.CricketMatch
import com.example.data.model.MatchFormat
import com.example.data.model.MatchSnapshotCodec
import com.example.data.model.MatchStatus
import com.example.data.model.PlayerRole
import com.example.data.model.TossDecision
import com.example.data.model.UserProfile
import org.json.JSONArray
import org.json.JSONObject

/**
 * Portable offline JSON backup serializer & validator shared 1:1 with CreaseLive Web PWA.
 * Format: { version: 1, app: "CreaseLive", exportedAt: "...", profile: {...}, matches: [{ match, balls }] }
 */
object BackupManager {
    const val FORMAT_VERSION = 1
    const val APP_NAME = "CreaseLive"

    data class BackupBundle(
        val version: Int,
        val exportedAt: String,
        val profile: UserProfile?,
        val matches: List<CricketMatch>,
        val ballsByMatchId: Map<String, List<BallEvent>>
    )

    fun encodeBackup(
        profile: UserProfile?,
        matches: List<CricketMatch>,
        ballsByMatchId: Map<String, List<BallEvent>>,
        exportedAtIso: String = java.time.Instant.now().toString()
    ): String {
        val root = JSONObject()
        root.put("version", FORMAT_VERSION)
        root.put("app", APP_NAME)
        root.put("exportedAt", exportedAtIso)

        if (profile != null) {
            root.put("profile", JSONObject().apply {
                put("displayName", profile.displayName)
                put("playerRole", profile.playerRole)
                put("battingStyle", profile.battingStyle)
                put("bowlingStyle", profile.bowlingStyle)
                put("favoriteTeam", profile.favoriteTeam)
                put("matchesPlayed", profile.matchesPlayed)
                put("careerRuns", profile.careerRuns)
                put("careerBallsFaced", profile.careerBallsFaced)
                put("highestScore", profile.highestScore)
                put("careerOuts", profile.careerOuts)
                put("careerFours", profile.careerFours)
                put("careerSixes", profile.careerSixes)
                put("fifties", profile.fifties)
                put("hundreds", profile.hundreds)
                put("careerWickets", profile.careerWickets)
                put("careerBallsBowled", profile.careerBallsBowled)
                put("careerRunsConceded", profile.careerRunsConceded)
                put("fiveWicketHauls", profile.fiveWicketHauls)
            })
        } else {
            root.put("profile", JSONObject.NULL)
        }

        val matchesArr = JSONArray()
        matches.forEach { m ->
            val matchJson = JSONObject().apply {
                put("id", m.id)
                put("title", m.title)
                put("format", m.format)
                put("venue", m.venue)
                put("teamA", m.teamA)
                put("teamACode", m.teamACode)
                put("teamB", m.teamB)
                put("teamBCode", m.teamBCode)
                put("totalOvers", m.totalOvers)
                put("maxOversPerBowler", m.maxOversPerBowler)
                put("tossWinner", m.tossWinner)
                put("tossDecision", m.tossDecision)
                put("status", m.status)
                put("currentInnings", m.currentInnings)
                put("innings1Score", m.innings1Score)
                put("innings1Wickets", m.innings1Wickets)
                put("innings1Balls", m.innings1Balls)
                put("innings1Team", m.innings1Team)
                put("innings2Score", m.innings2Score)
                put("innings2Wickets", m.innings2Wickets)
                put("innings2Balls", m.innings2Balls)
                put("innings2Team", m.innings2Team)
                put("target", m.target)
                put("resultText", m.resultText)
                put("streamUrl", m.streamUrl)
                put("snapshotJson", m.snapshotJson)
            }
            val ballsArr = JSONArray()
            ballsByMatchId[m.id].orEmpty().sortedBy { it.sequence }.forEach { b ->
                ballsArr.put(JSONObject().apply {
                    put("id", b.id.ifBlank { "b_${b.sequence.toString().padStart(6, '0')}" })
                    put("sequence", b.sequence)
                    put("innings", b.innings)
                    put("overNumber", b.overNumber)
                    put("ballInOver", b.ballInOver)
                    put("displayLabel", b.displayLabel)
                    put("batterName", b.batterName)
                    put("bowlerName", b.bowlerName)
                    put("runsBat", b.runsBat)
                    put("extraRuns", b.extraRuns)
                    put("extraType", b.extraType)
                    put("wicket", b.wicket)
                    put("wicketType", b.wicketType)
                    put("dismissedBatter", b.dismissedBatter)
                    put("milestoneTag", b.milestoneTag)
                    put("commentary", b.commentary)
                    put("teamScoreAfter", b.teamScoreAfter)
                    put("teamWicketsAfter", b.teamWicketsAfter)
                })
            }
            matchesArr.put(JSONObject().apply {
                put("match", matchJson)
                put("balls", ballsArr)
            })
        }
        root.put("matches", matchesArr)
        return root.toString(2)
    }

    fun decodeBackup(rawJson: String): Result<BackupBundle> {
        return runCatching {
            require(rawJson.isNotBlank()) { "Backup file is empty." }
            val root = JSONObject(rawJson)
            val app = root.optString("app", "")
            val version = root.optInt("version", 0)
            require(app.equals(APP_NAME, ignoreCase = true) || root.has("matches")) {
                "Not a valid CreaseLive backup file."
            }
            require(version in 1..FORMAT_VERSION) { "Unsupported backup version: $version" }

            val profileObj = root.optJSONObject("profile")
            val profile = profileObj?.let { p ->
                UserProfile(
                    displayName = p.optString("displayName", "Player").take(80).ifBlank { "Player" },
                    playerRole = PlayerRole.safeValueOf(p.optString("playerRole")).name,
                    battingStyle = BattingStyle.safeValueOf(p.optString("battingStyle")).name,
                    bowlingStyle = BowlingStyle.safeValueOf(p.optString("bowlingStyle")).name,
                    favoriteTeam = p.optString("favoriteTeam", "").take(60),
                    matchesPlayed = p.optLong("matchesPlayed", 0L).coerceIn(0L, 100000L),
                    careerRuns = p.optLong("careerRuns", 0L).coerceIn(0L, 10000000L),
                    careerBallsFaced = p.optLong("careerBallsFaced", 0L).coerceIn(0L, 10000000L),
                    highestScore = p.optLong("highestScore", 0L).coerceIn(0L, 2000L),
                    careerOuts = p.optLong("careerOuts", 0L).coerceIn(0L, 100000L),
                    careerFours = p.optLong("careerFours", 0L).coerceIn(0L, 1000000L),
                    careerSixes = p.optLong("careerSixes", 0L).coerceIn(0L, 1000000L),
                    fifties = p.optLong("fifties", 0L).coerceIn(0L, 100000L),
                    hundreds = p.optLong("hundreds", 0L).coerceIn(0L, 100000L),
                    careerWickets = p.optLong("careerWickets", 0L).coerceIn(0L, 100000L),
                    careerBallsBowled = p.optLong("careerBallsBowled", 0L).coerceIn(0L, 10000000L),
                    careerRunsConceded = p.optLong("careerRunsConceded", 0L).coerceIn(0L, 10000000L),
                    fiveWicketHauls = p.optLong("fiveWicketHauls", 0L).coerceIn(0L, 10000L)
                )
            }

            val matches = mutableListOf<CricketMatch>()
            val ballsMap = mutableMapOf<String, List<BallEvent>>()
            val arr = root.optJSONArray("matches") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val entry = arr.optJSONObject(i) ?: continue
                val mo = entry.optJSONObject("match") ?: entry
                val rawId = mo.optString("id", "bk_${i + 1}")
                val safeId = rawId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank { "bk_${i + 1}" }
                val rawSnap = mo.optString("snapshotJson", "{}")
                val decodedSnap = MatchSnapshotCodec.decodeOrNull(rawSnap) ?: continue
                val safeSnapJson = MatchSnapshotCodec.encode(decodedSnap)

                val match = CricketMatch(
                    id = safeId,
                    title = mo.optString("title", "Match").take(120).ifBlank { "Match" },
                    format = MatchFormat.safeValueOf(mo.optString("format")).name,
                    venue = mo.optString("venue", "Cricket Ground").take(120).ifBlank { "Cricket Ground" },
                    teamA = mo.optString("teamA", "Team A").take(60).ifBlank { "Team A" },
                    teamACode = mo.optString("teamACode", "TMA").take(6).ifBlank { "TMA" },
                    teamB = mo.optString("teamB", "Team B").take(60).ifBlank { "Team B" },
                    teamBCode = mo.optString("teamBCode", "TMB").take(6).ifBlank { "TMB" },
                    totalOvers = mo.optLong("totalOvers", 20L).coerceIn(0L, 200L),
                    maxOversPerBowler = mo.optLong("maxOversPerBowler", 4L).coerceIn(0L, 100L),
                    tossWinner = mo.optString("tossWinner", mo.optString("teamA", "Team A")).take(60),
                    tossDecision = if (mo.optString("tossDecision") == TossDecision.BOWL.name) TossDecision.BOWL.name else TossDecision.BAT.name,
                    status = MatchStatus.safeValueOf(mo.optString("status")).name,
                    currentInnings = mo.optLong("currentInnings", 1L).coerceIn(1L, 4L),
                    innings1Score = mo.optLong("innings1Score", 0L).coerceIn(0L, 5000L),
                    innings1Wickets = mo.optLong("innings1Wickets", 0L).coerceIn(0L, 10L),
                    innings1Balls = mo.optLong("innings1Balls", 0L).coerceIn(0L, 6000L),
                    innings1Team = mo.optString("innings1Team", "").take(60),
                    innings2Score = mo.optLong("innings2Score", 0L).coerceIn(0L, 5000L),
                    innings2Wickets = mo.optLong("innings2Wickets", 0L).coerceIn(0L, 10L),
                    innings2Balls = mo.optLong("innings2Balls", 0L).coerceIn(0L, 6000L),
                    innings2Team = mo.optString("innings2Team", "").take(60),
                    target = mo.optLong("target", 0L).coerceIn(0L, 5000L),
                    resultText = mo.optString("resultText", "").take(200),
                    streamUrl = mo.optString("streamUrl", "").take(500),
                    snapshotJson = safeSnapJson
                )
                matches.add(match)

                val bArr = entry.optJSONArray("balls") ?: JSONArray()
                val balls = mutableListOf<BallEvent>()
                for (j in 0 until bArr.length()) {
                    val bo = bArr.optJSONObject(j) ?: continue
                    val seq = bo.optLong("sequence", (j + 1).toLong()).coerceIn(0L, 50000L)
                    val ext = bo.optString("extraType", "NONE")
                    val safeExt = if (ext in setOf("NONE", "WIDE", "NO_BALL", "BYE", "LEG_BYE", "PENALTY")) ext else "NONE"
                    balls.add(
                        BallEvent(
                            id = bo.optString("id", "b_${seq.toString().padStart(6, '0')}"),
                            sequence = seq,
                            innings = bo.optLong("innings", 1L).coerceIn(1L, 4L),
                            overNumber = bo.optLong("overNumber", 0L).coerceIn(0L, 500L),
                            ballInOver = bo.optLong("ballInOver", 0L).coerceIn(0L, 6L),
                            displayLabel = bo.optString("displayLabel", "0").take(16).ifBlank { "0" },
                            batterName = bo.optString("batterName", "").take(80),
                            bowlerName = bo.optString("bowlerName", "").take(80),
                            runsBat = bo.optLong("runsBat", 0L).coerceIn(0L, 12L),
                            extraRuns = bo.optLong("extraRuns", 0L).coerceIn(0L, 12L),
                            extraType = safeExt,
                            wicket = bo.optBoolean("wicket", false),
                            wicketType = bo.optString("wicketType", "").take(40),
                            dismissedBatter = bo.optString("dismissedBatter", "").take(80),
                            milestoneTag = bo.optString("milestoneTag", "").take(60),
                            commentary = bo.optString("commentary", "").take(500),
                            teamScoreAfter = bo.optLong("teamScoreAfter", 0L).coerceIn(0L, 5000L),
                            teamWicketsAfter = bo.optLong("teamWicketsAfter", 0L).coerceIn(0L, 10L)
                        )
                    )
                }
                ballsMap[safeId] = balls.sortedBy { it.sequence }
            }

            BackupBundle(
                version = version,
                exportedAt = root.optString("exportedAt", ""),
                profile = profile,
                matches = matches,
                ballsByMatchId = ballsMap
            )
        }
    }
}
