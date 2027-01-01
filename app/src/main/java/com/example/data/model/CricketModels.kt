package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

enum class ThemePreference(val label: String) {
    DARK("Floodlight Dark"),
    LIGHT("Daylight Light"),
    SYSTEM("System Default");

    companion object {
        fun safeValueOf(raw: String?): ThemePreference =
            entries.firstOrNull { it.name == raw } ?: DARK
    }
}

enum class MatchFormat(
    val label: String,
    val defaultOvers: Int,
    val defaultMaxPerBowler: Int,
    val defaultDrsReviews: Int,
    val description: String
) {
    T20I("T20I", 20, 4, 2, "20 overs • PP1 (1–6) • 2 DRS • Free Hit"),
    ODI("ODI", 50, 10, 2, "50 overs • PP1/2/3 • 2 DRS • Free Hit"),
    TEST("TEST", 0, 0, 3, "Unlimited overs • 3 DRS • Declaration • Red ball"),
    CUSTOM("CUSTOM", 10, 2, 1, "Custom overs, bowler quota & DRS");

    companion object {
        fun safeValueOf(raw: String?): MatchFormat =
            entries.firstOrNull { it.name == raw } ?: T20I
    }
}

enum class MatchStatus(val label: String) {
    LIVE("LIVE"),
    INNINGS_BREAK("INNINGS BREAK"),
    COMPLETED("COMPLETED");

    companion object {
        fun safeValueOf(raw: String?): MatchStatus =
            entries.firstOrNull { it.name == raw } ?: LIVE
    }
}

enum class TossDecision(val label: String) {
    BAT("Bat First"),
    BOWL("Bowl First");

    companion object {
        fun safeValueOf(raw: String?): TossDecision =
            entries.firstOrNull { it.name == raw } ?: BAT
    }
}

enum class ExtraType(val shortCode: String, val label: String) {
    NONE("", "Legal Ball"),
    WIDE("WD", "Wide"),
    NO_BALL("NB", "No Ball"),
    BYE("B", "Bye"),
    LEG_BYE("LB", "Leg Bye"),
    PENALTY("PEN", "Penalty");

    companion object {
        fun safeValueOf(raw: String?): ExtraType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class WicketType(val label: String, val allowedOnFreeHit: Boolean, val bowlerCredit: Boolean) {
    BOWLED("Bowled", false, true),
    CAUGHT("Caught", false, true),
    LBW("LBW", false, true),
    RUN_OUT("Run Out", true, false),
    STUMPED("Stumped", false, true),
    HIT_WICKET("Hit Wicket", false, true),
    CAUGHT_AND_BOWLED("Caught & Bowled", false, true),
    TIMED_OUT("Timed Out", false, false),
    OBSTRUCTING_FIELD("Obstructing Field", true, false),
    HIT_BALL_TWICE("Hit Ball Twice", true, false);

    companion object {
        fun safeValueOf(raw: String?): WicketType =
            entries.firstOrNull { it.name == raw } ?: CAUGHT
    }
}

enum class ShotZone(val label: String, val shortLabel: String, val angleDeg: Float) {
    FINE_LEG("Fine Leg", "FL", -135f),
    SQUARE_LEG("Square Leg", "SL", -95f),
    MID_WICKET("Mid-Wicket", "MW", -50f),
    LONG_ON("Long On", "LN", -18f),
    LONG_OFF("Long Off", "LO", 18f),
    EXTRA_COVER("Extra Cover", "EC", 55f),
    POINT("Point / Gully", "PT", 100f),
    THIRD_MAN("Third Man", "3M", 140f);

    companion object {
        fun safeValueOf(raw: String?): ShotZone? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class DrsOutcome(val label: String) {
    RETAINED("Umpire's Call / Overturned (Retained)"),
    LOST("Decision Stands (Review Lost)")
}

enum class PlayerRole(val label: String) {
    BATTER("Batter"),
    BOWLER("Bowler"),
    ALL_ROUNDER("All-Rounder"),
    WICKET_KEEPER("Wicket-Keeper");

    companion object {
        fun safeValueOf(raw: String?): PlayerRole =
            entries.firstOrNull { it.name == raw } ?: ALL_ROUNDER
    }
}

enum class BattingStyle(val label: String) {
    RIGHT_HAND("Right-Hand Bat"),
    LEFT_HAND("Left-Hand Bat");

    companion object {
        fun safeValueOf(raw: String?): BattingStyle =
            entries.firstOrNull { it.name == raw } ?: RIGHT_HAND
    }
}

enum class BowlingStyle(val label: String) {
    FAST("Right/Left-Arm Fast"),
    MEDIUM("Medium Pace"),
    SPIN_OFF("Off Spin"),
    SPIN_LEG("Leg / Wrist Spin"),
    NONE("Non-Bowler");

    companion object {
        fun safeValueOf(raw: String?): BowlingStyle =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val playerRole: String = PlayerRole.ALL_ROUNDER.name,
    val battingStyle: String = BattingStyle.RIGHT_HAND.name,
    val bowlingStyle: String = BowlingStyle.MEDIUM.name,
    val favoriteTeam: String = "",
    val matchesPlayed: Long = 0L,
    val careerRuns: Long = 0L,
    val careerBallsFaced: Long = 0L,
    val highestScore: Long = 0L,
    val careerOuts: Long = 0L,
    val careerFours: Long = 0L,
    val careerSixes: Long = 0L,
    val fifties: Long = 0L,
    val hundreds: Long = 0L,
    val careerWickets: Long = 0L,
    val careerBallsBowled: Long = 0L,
    val careerRunsConceded: Long = 0L,
    val fiveWicketHauls: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val battingAverage: Double?
        get() = if (careerOuts > 0) careerRuns.toDouble() / careerOuts.toDouble() else null

    val battingStrikeRate: Double
        get() = if (careerBallsFaced > 0) (careerRuns.toDouble() * 100.0) / careerBallsFaced.toDouble() else 0.0

    val bowlingAverage: Double
        get() = if (careerWickets > 0) careerRunsConceded.toDouble() / careerWickets.toDouble() else 0.0

    val bowlingEconomy: Double
        get() = if (careerBallsBowled > 0) careerRunsConceded.toDouble() / (careerBallsBowled.toDouble() / 6.0) else 0.0

    val oversBowledText: String
        get() = "${careerBallsBowled / 6}.${careerBallsBowled % 6}"
}

data class CareerBadge(
    val title: String,
    val subtitle: String,
    val unlocked: Boolean
) {
    companion object {
        fun compute(profile: UserProfile?): List<CareerBadge> {
            val p = profile ?: UserProfile()
            return listOf(
                CareerBadge("Debutant", "Log 1st match", p.matchesPlayed >= 1),
                CareerBadge("Half-Centurion", "Score a 50+", p.fifties >= 1 || p.highestScore >= 50),
                CareerBadge("Century Club", "Score a 100+", p.hundreds >= 1 || p.highestScore >= 100),
                CareerBadge("Six Machine", "Hit 10+ sixes", p.careerSixes >= 10),
                CareerBadge("Strike Force", "Take 10+ wkts", p.careerWickets >= 10),
                CareerBadge("5-Fer Legend", "5-wicket haul", p.fiveWicketHauls >= 1),
                CareerBadge("500 Club", "500+ career runs", p.careerRuns >= 500),
                CareerBadge("Veteran", "10+ matches", p.matchesPlayed >= 10)
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CricketMatch(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val format: String = MatchFormat.T20I.name,
    val venue: String = "",
    val teamA: String = "",
    val teamACode: String = "",
    val teamB: String = "",
    val teamBCode: String = "",
    val totalOvers: Long = 20L,
    val maxOversPerBowler: Long = 4L,
    val tossWinner: String = "",
    val tossDecision: String = TossDecision.BAT.name,
    val status: String = MatchStatus.LIVE.name,
    val currentInnings: Long = 1L,
    val innings1Score: Long = 0L,
    val innings1Wickets: Long = 0L,
    val innings1Balls: Long = 0L,
    val innings1Team: String = "",
    val innings2Score: Long = 0L,
    val innings2Wickets: Long = 0L,
    val innings2Balls: Long = 0L,
    val innings2Team: String = "",
    val target: Long = 0L,
    val resultText: String = "",
    val streamUrl: String = "",
    val snapshotJson: String = "{}",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val formatEnum: MatchFormat get() = MatchFormat.safeValueOf(format)
    val statusEnum: MatchStatus get() = MatchStatus.safeValueOf(status)
    val snapshot: MatchSnapshot get() = MatchSnapshotCodec.decode(snapshotJson)
    val effectiveTotalOvers: Int
        get() {
            val dls = snapshot.dlsRevisedOvers
            return if (dls > 0) dls else totalOvers.toInt()
        }

    fun teamColorHexFor(teamNameOrCode: String): String {
        val q = teamNameOrCode.trim().lowercase()
        if (q.isEmpty()) return ""
        val snap = snapshot
        return when {
            q == teamA.trim().lowercase() || q == teamACode.trim().lowercase() -> snap.teamAColorHex
            q == teamB.trim().lowercase() || q == teamBCode.trim().lowercase() -> snap.teamBColorHex
            else -> ""
        }
    }
}

@Keep
@IgnoreExtraProperties
data class BallEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sequence: Long = 0L,
    val innings: Long = 1L,
    val overNumber: Long = 0L,
    val ballInOver: Long = 0L,
    val displayLabel: String = "0",
    val batterName: String = "",
    val bowlerName: String = "",
    val runsBat: Long = 0L,
    val extraRuns: Long = 0L,
    val extraType: String = ExtraType.NONE.name,
    val wicket: Boolean = false,
    val wicketType: String = "",
    val dismissedBatter: String = "",
    val milestoneTag: String = "",
    val commentary: String = "",
    val teamScoreAfter: Long = 0L,
    val teamWicketsAfter: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val extraTypeEnum: ExtraType get() = ExtraType.safeValueOf(extraType)
    val overDisplay: String get() = "$overNumber.$ballInOver"
}

data class BatterStat(
    val name: String,
    val runs: Int = 0,
    val balls: Int = 0,
    val fours: Int = 0,
    val sixes: Int = 0,
    val isOut: Boolean = false,
    val dismissalText: String = "not out",
    val hitFiftyAlerted: Boolean = false,
    val hitHundredAlerted: Boolean = false,
    val hit150Alerted: Boolean = false
) {
    val strikeRate: Double
        get() = if (balls > 0) (runs.toDouble() * 100.0) / balls.toDouble() else 0.0
}

data class BowlerStat(
    val name: String,
    val legalBalls: Int = 0,
    val maidens: Int = 0,
    val runsConceded: Int = 0,
    val wickets: Int = 0,
    val wides: Int = 0,
    val noBalls: Int = 0,
    val hitThreeFerAlerted: Boolean = false,
    val hitFiveFerAlerted: Boolean = false,
    val consecutiveWicketBalls: Int = 0
) {
    val oversText: String get() = "${legalBalls / 6}.${legalBalls % 6}"
    val economy: Double
        get() = if (legalBalls > 0) runsConceded.toDouble() / (legalBalls.toDouble() / 6.0) else 0.0
}

data class FallOfWicket(
    val wicketNumber: Int,
    val score: Int,
    val overText: String,
    val batterName: String,
    val dismissalText: String
)

data class OverSummary(
    val overNumber: Int,
    val runs: Int,
    val wickets: Int,
    val cumulativeRuns: Int,
    val bowlerName: String,
    val labels: List<String>
)

data class ShotRecord(
    val zoneName: String,
    val runs: Int,
    val batterName: String
) {
    val zone: ShotZone get() = ShotZone.safeValueOf(zoneName) ?: ShotZone.EXTRA_COVER
}

data class PartnershipRecord(
    val wicketNumber: Int,
    val batter1: String,
    val batter2: String,
    val runs: Int,
    val balls: Int
)

data class MvpPlayer(
    val name: String,
    val teamCode: String,
    val points: Double,
    val summary: String
)

enum class HeadToHeadOutcome { TEAM_A, TEAM_B, TIE, LIVE }

data class HeadToHeadTeamStats(
    val name: String,
    val code: String,
    val wins: Int = 0,
    val inningsBatted: Int = 0,
    val totalRuns: Int = 0,
    val totalLegalBalls: Int = 0,
    val highestTotal: Int? = null,
    val lowestTotal: Int? = null,
    val totalFours: Int = 0,
    val totalSixes: Int = 0,
    val totalWicketsTaken: Int = 0
) {
    val averageScore: Double?
        get() = if (inningsBatted > 0) totalRuns.toDouble() / inningsBatted.toDouble() else null

    val runRate: Double?
        get() = if (totalLegalBalls > 0) totalRuns.toDouble() / (totalLegalBalls.toDouble() / 6.0) else null
}

data class HeadToHeadMeeting(
    val matchId: String,
    val title: String,
    val formatLabel: String,
    val venue: String,
    val scoreSummary: String,
    val resultText: String,
    val outcome: HeadToHeadOutcome
)

data class HeadToHeadStats(
    val teamA: HeadToHeadTeamStats,
    val teamB: HeadToHeadTeamStats,
    val totalMeetings: Int,
    val completedMeetings: Int,
    val liveMeetings: Int,
    val ties: Int,
    val recentMeetings: List<HeadToHeadMeeting>
)

data class InningsState(
    val inningsNumber: Int,
    val battingTeam: String,
    val bowlingTeam: String,
    val battingCode: String,
    val bowlingCode: String,
    val runs: Int = 0,
    val wickets: Int = 0,
    val legalBalls: Int = 0,
    val wides: Int = 0,
    val noBalls: Int = 0,
    val byes: Int = 0,
    val legByes: Int = 0,
    val penalties: Int = 0,
    val strikerName: String = "Opener 1",
    val nonStrikerName: String = "Opener 2",
    val currentBowlerName: String = "Bowler 1",
    val previousBowlerName: String = "",
    val freeHitActive: Boolean = false,
    val currentOverLabels: List<String> = emptyList(),
    val currentOverRunsConceded: Int = 0,
    val currentOverTotalRuns: Int = 0,
    val currentOverWickets: Int = 0,
    val currentOverHadWideOrNb: Boolean = false,
    val partnershipRuns: Int = 0,
    val partnershipBalls: Int = 0,
    val lastTeamMilestone: Int = 0,
    val drsRemainingBatting: Int = 2,
    val drsRemainingBowling: Int = 2,
    val batters: List<BatterStat> = emptyList(),
    val bowlers: List<BowlerStat> = emptyList(),
    val fallOfWickets: List<FallOfWicket> = emptyList(),
    val overSummaries: List<OverSummary> = emptyList(),
    val shotRecords: List<ShotRecord> = emptyList(),
    val partnershipHistory: List<PartnershipRecord> = emptyList(),
    val isDeclared: Boolean = false,
    val isCompleted: Boolean = false
) {
    val oversText: String get() = "${legalBalls / 6}.${legalBalls % 6}"
    val extrasTotal: Int get() = wides + noBalls + byes + legByes + penalties
    val currentRunRate: Double
        get() = if (legalBalls > 0) runs.toDouble() / (legalBalls.toDouble() / 6.0) else 0.0
    val striker: BatterStat
        get() = batters.firstOrNull { it.name == strikerName } ?: BatterStat(strikerName)
    val nonStriker: BatterStat
        get() = batters.firstOrNull { it.name == nonStrikerName } ?: BatterStat(nonStrikerName)
    val currentBowler: BowlerStat
        get() = bowlers.firstOrNull { it.name == currentBowlerName } ?: BowlerStat(currentBowlerName)
}

data class TeamColorOption(
    val name: String,
    val hex: String
) {
    companion object {
        val PALETTE = listOf(
            TeamColorOption("Emerald", "#10B981"),
            TeamColorOption("Royal Blue", "#2563EB"),
            TeamColorOption("Gold", "#D97706"),
            TeamColorOption("Navy", "#1E40AF"),
            TeamColorOption("Deep Green", "#15803D"),
            TeamColorOption("Crimson", "#DC2626"),
            TeamColorOption("Cyan", "#0891B2"),
            TeamColorOption("Slate", "#475569"),
            TeamColorOption("Purple", "#7C3AED")
        )
    }
}

data class MatchSnapshot(
    val innings1: InningsState,
    val innings2: InningsState? = null,
    val activeInningsNumber: Int = 1,
    val nextSequence: Long = 1L,
    val needNewBowler: Boolean = false,
    val teamASquad: List<String> = emptyList(),
    val teamBSquad: List<String> = emptyList(),
    val pitchCondition: String = "Balanced Night Track",
    val umpires: String = "",
    val previousSnapshotsJson: List<String> = emptyList(),
    val isSuperOver: Boolean = false,
    val seriesName: String = "",
    val teamAColorHex: String = "",
    val teamBColorHex: String = "",
    val dlsAppliedTarget: Int = 0,
    val dlsRevisedOvers: Int = 0,
    val decodeFailed: Boolean = false
) {
    val activeInnings: InningsState
        get() = if (activeInningsNumber == 2 && innings2 != null) innings2 else innings1
    val maxWickets: Int
        get() = if (isSuperOver) 2 else 10
}

data class DeliveryInput(
    val runsBat: Int = 0,
    val extraType: ExtraType = ExtraType.NONE,
    val extraRuns: Int = 0,
    val isWicket: Boolean = false,
    val wicketType: WicketType = WicketType.CAUGHT,
    val dismissedBatterName: String = "",
    val fielderName: String = "",
    val newBatterName: String = "",
    val shortRun: Boolean = false,
    val shotZone: ShotZone? = null
)

data class MilestoneAlert(
    val title: String,
    val body: String,
    val tag: String,
    val isWicket: Boolean = false,
    val isBoundary: Boolean = false
)

data class ScoringResult(
    val updatedSnapshot: MatchSnapshot,
    val ballEvent: BallEvent,
    val newStatus: MatchStatus,
    val target: Int,
    val resultText: String,
    val alerts: List<MilestoneAlert>
)

data class MatchPreset(
    val label: String,
    val format: MatchFormat,
    val teamA: String,
    val teamACode: String,
    val teamB: String,
    val teamBCode: String,
    val venue: String,
    val pitchCondition: String,
    val teamASquad: List<String>,
    val teamBSquad: List<String>
) {
    companion object {
        val ALL = listOf(
            MatchPreset(
                label = "IND vs AUS • T20I",
                format = MatchFormat.T20I,
                teamA = "India",
                teamACode = "IND",
                teamB = "Australia",
                teamBCode = "AUS",
                venue = "Melbourne Cricket Ground",
                pitchCondition = "True Bounce • Fast Outfield",
                teamASquad = listOf("R. Sharma", "V. Kohli", "S. Yadav", "H. Pandya", "R. Pant", "R. Jadeja", "J. Bumrah", "M. Shami", "A. Singh", "K. Yadav"),
                teamBSquad = listOf("T. Head", "M. Marsh", "S. Smith", "G. Maxwell", "J. Inglis", "M. Stoinis", "P. Cummins", "M. Starc", "J. Hazlewood", "A. Zampa")
            ),
            MatchPreset(
                label = "ENG vs SA • ODI",
                format = MatchFormat.ODI,
                teamA = "England",
                teamACode = "ENG",
                teamB = "South Africa",
                teamBCode = "RSA",
                venue = "Lord's, London",
                pitchCondition = "Swing Friendly • Lush Grass",
                teamASquad = listOf("J. Buttler", "P. Salt", "J. Root", "H. Brook", "B. Stokes", "L. Livingstone", "S. Curran", "C. Woakes", "M. Wood", "A. Rashid"),
                teamBSquad = listOf("Q. de Kock", "T. Bavuma", "R. van der Dussen", "A. Markram", "H. Klaasen", "D. Miller", "M. Jansen", "K. Rabada", "A. Nortje", "K. Maharaj")
            ),
            MatchPreset(
                label = "PAK vs NZ • T20I",
                format = MatchFormat.T20I,
                teamA = "Pakistan",
                teamACode = "PAK",
                teamB = "New Zealand",
                teamBCode = "NZ",
                venue = "Gaddafi Stadium, Lahore",
                pitchCondition = "Batting Paradise • Dew Late",
                teamASquad = listOf("B. Azam", "M. Rizwan", "F. Zaman", "S. Ayub", "S. Khan", "I. Ahmed", "S. Afridi", "N. Shah", "H. Rauf", "A. Jamal"),
                teamBSquad = listOf("D. Conway", "F. Allen", "K. Williamson", "D. Mitchell", "G. Phillips", "M. Chapman", "M. Santner", "T. Boult", "T. Southee", "L. Ferguson")
            ),
            MatchPreset(
                label = "AUS vs ENG • Test",
                format = MatchFormat.TEST,
                teamA = "Australia",
                teamACode = "AUS",
                teamB = "England",
                teamBCode = "ENG",
                venue = "SCG, Sydney",
                pitchCondition = "Red Ball • Day 1 Seam",
                teamASquad = listOf("U. Khawaja", "M. Labuschagne", "S. Smith", "T. Head", "M. Marsh", "A. Carey", "P. Cummins", "M. Starc", "N. Lyon", "J. Hazlewood"),
                teamBSquad = listOf("Z. Crawley", "B. Duckett", "O. Pope", "J. Root", "H. Brook", "B. Stokes", "J. Smith", "C. Woakes", "M. Wood", "J. Leach")
            )
        )
    }
}

object MatchSnapshotCodec {
    private const val MAX_SNAPSHOT_CHARS = 300_000
    private const val MAX_UNDO_FRAMES = 6

    fun encode(snapshot: MatchSnapshot, includeUndoHistory: Boolean = true): String {
        val root = JSONObject()
        root.put("activeInningsNumber", snapshot.activeInningsNumber)
        root.put("nextSequence", snapshot.nextSequence)
        root.put("needNewBowler", snapshot.needNewBowler)
        root.put("superOver", snapshot.isSuperOver)
        root.put("pitch", snapshot.pitchCondition)
        root.put("umpires", snapshot.umpires)
        if (snapshot.seriesName.isNotBlank()) root.put("series", snapshot.seriesName)
        if (snapshot.teamAColorHex.isNotBlank()) root.put("colorA", snapshot.teamAColorHex)
        if (snapshot.teamBColorHex.isNotBlank()) root.put("colorB", snapshot.teamBColorHex)
        if (snapshot.dlsAppliedTarget > 0) root.put("dlsTarget", snapshot.dlsAppliedTarget)
        if (snapshot.dlsRevisedOvers > 0) root.put("dlsOvers", snapshot.dlsRevisedOvers)
        root.put("sqA", JSONArray(snapshot.teamASquad))
        root.put("sqB", JSONArray(snapshot.teamBSquad))
        root.put("innings1", encodeInnings(snapshot.innings1))
        if (snapshot.innings2 != null) {
            root.put("innings2", encodeInnings(snapshot.innings2))
        }
        if (includeUndoHistory) {
            val frames = snapshot.previousSnapshotsJson.takeLast(MAX_UNDO_FRAMES).toMutableList()
            while (frames.isNotEmpty()) {
                val hist = JSONArray()
                frames.forEach { hist.put(it) }
                root.put("history", hist)
                if (root.toString().length <= MAX_SNAPSHOT_CHARS) {
                    return root.toString()
                }
                frames.removeAt(0)
            }
            root.put("history", JSONArray())
        }
        return root.toString()
    }

    fun decodeOrNull(jsonStr: String): MatchSnapshot? {
        if (jsonStr.isBlank() || jsonStr == "{}") return null
        val decoded = decode(jsonStr)
        return if (decoded.decodeFailed) null else decoded
    }

    fun decode(jsonStr: String): MatchSnapshot {
        if (jsonStr.isBlank() || jsonStr == "{}") {
            return MatchSnapshot(
                innings1 = InningsState(
                    inningsNumber = 1,
                    battingTeam = "Team A",
                    bowlingTeam = "Team B",
                    battingCode = "TMA",
                    bowlingCode = "TMB"
                )
            )
        }
        return try {
            val root = JSONObject(jsonStr)
            val i1 = decodeInnings(root.optJSONObject("innings1") ?: JSONObject(), 1)
            val i2Obj = root.optJSONObject("innings2")
            val i2 = if (i2Obj != null) decodeInnings(i2Obj, 2) else null
            val sqA = mutableListOf<String>()
            root.optJSONArray("sqA")?.let { for (i in 0 until it.length()) sqA.add(it.optString(i)) }
            val sqB = mutableListOf<String>()
            root.optJSONArray("sqB")?.let { for (i in 0 until it.length()) sqB.add(it.optString(i)) }
            val historyArr = root.optJSONArray("history")
            val history = buildList {
                if (historyArr != null) {
                    for (i in 0 until historyArr.length()) {
                        add(historyArr.optString(i))
                    }
                }
            }
            MatchSnapshot(
                innings1 = i1,
                innings2 = i2,
                activeInningsNumber = root.optInt("activeInningsNumber", 1),
                nextSequence = root.optLong("nextSequence", 1L),
                needNewBowler = root.optBoolean("needNewBowler", false),
                teamASquad = sqA,
                teamBSquad = sqB,
                pitchCondition = root.optString("pitch", "Balanced Night Track"),
                umpires = root.optString("umpires", ""),
                previousSnapshotsJson = history,
                isSuperOver = root.optBoolean("superOver", false),
                seriesName = root.optString("series", ""),
                teamAColorHex = root.optString("colorA", ""),
                teamBColorHex = root.optString("colorB", ""),
                dlsAppliedTarget = root.optInt("dlsTarget", 0),
                dlsRevisedOvers = root.optInt("dlsOvers", 0),
                decodeFailed = false
            )
        } catch (e: Exception) {
            if (com.example.BuildConfig.DEBUG) {
                runCatching { android.util.Log.e("MatchSnapshotCodec", "Failed to decode match snapshot JSON", e) }
            }
            MatchSnapshot(
                innings1 = InningsState(
                    inningsNumber = 1,
                    battingTeam = "Team A",
                    bowlingTeam = "Team B",
                    battingCode = "TMA",
                    bowlingCode = "TMB"
                ),
                decodeFailed = true
            )
        }
    }

    private fun encodeInnings(inn: InningsState): JSONObject = JSONObject().apply {
        put("n", inn.inningsNumber)
        put("bt", inn.battingTeam)
        put("blt", inn.bowlingTeam)
        put("bc", inn.battingCode)
        put("blc", inn.bowlingCode)
        put("r", inn.runs)
        put("w", inn.wickets)
        put("lb", inn.legalBalls)
        put("wd", inn.wides)
        put("nb", inn.noBalls)
        put("by", inn.byes)
        put("lby", inn.legByes)
        put("pen", inn.penalties)
        put("sn", inn.strikerName)
        put("nsn", inn.nonStrikerName)
        put("cbn", inn.currentBowlerName)
        put("pbn", inn.previousBowlerName)
        put("fh", inn.freeHitActive)
        put("col", JSONArray(inn.currentOverLabels))
        put("cor", inn.currentOverRunsConceded)
        put("cot", inn.currentOverTotalRuns)
        put("cow", inn.currentOverWickets)
        put("coex", inn.currentOverHadWideOrNb)
        put("pr", inn.partnershipRuns)
        put("pb", inn.partnershipBalls)
        put("ltm", inn.lastTeamMilestone)
        put("drsb", inn.drsRemainingBatting)
        put("drsw", inn.drsRemainingBowling)
        put("dec", inn.isDeclared)
        put("cmp", inn.isCompleted)
        put("bat", JSONArray().apply {
            inn.batters.forEach { b ->
                put(JSONObject().apply {
                    put("nm", b.name); put("r", b.runs); put("b", b.balls)
                    put("f4", b.fours); put("f6", b.sixes); put("out", b.isOut)
                    put("dt", b.dismissalText); put("a50", b.hitFiftyAlerted)
                    put("a100", b.hitHundredAlerted); put("a150", b.hit150Alerted)
                })
            }
        })
        put("bwl", JSONArray().apply {
            inn.bowlers.forEach { bw ->
                put(JSONObject().apply {
                    put("nm", bw.name); put("lb", bw.legalBalls); put("m", bw.maidens)
                    put("r", bw.runsConceded); put("w", bw.wickets); put("wd", bw.wides)
                    put("nb", bw.noBalls); put("a3", bw.hitThreeFerAlerted)
                    put("a5", bw.hitFiveFerAlerted); put("cwb", bw.consecutiveWicketBalls)
                })
            }
        })
        put("fow", JSONArray().apply {
            inn.fallOfWickets.forEach { f ->
                put(JSONObject().apply {
                    put("wn", f.wicketNumber); put("s", f.score); put("ov", f.overText)
                    put("bn", f.batterName); put("dt", f.dismissalText)
                })
            }
        })
        put("ovs", JSONArray().apply {
            inn.overSummaries.forEach { o ->
                put(JSONObject().apply {
                    put("on", o.overNumber); put("r", o.runs); put("w", o.wickets)
                    put("cr", o.cumulativeRuns); put("bw", o.bowlerName)
                    put("lbl", JSONArray(o.labels))
                })
            }
        })
        put("shots", JSONArray().apply {
            inn.shotRecords.takeLast(80).forEach { s ->
                put(JSONObject().apply {
                    put("z", s.zoneName); put("r", s.runs); put("b", s.batterName)
                })
            }
        })
        put("phs", JSONArray().apply {
            inn.partnershipHistory.forEach { ph ->
                put(JSONObject().apply {
                    put("wn", ph.wicketNumber); put("b1", ph.batter1); put("b2", ph.batter2)
                    put("r", ph.runs); put("b", ph.balls)
                })
            }
        })
    }

    private fun decodeInnings(o: JSONObject, fallbackNum: Int): InningsState {
        val labels = mutableListOf<String>()
        o.optJSONArray("col")?.let { arr -> for (i in 0 until arr.length()) labels.add(arr.optString(i)) }
        val batters = mutableListOf<BatterStat>()
        o.optJSONArray("bat")?.let { arr ->
            for (i in 0 until arr.length()) {
                val b = arr.optJSONObject(i) ?: continue
                batters.add(
                    BatterStat(
                        name = b.optString("nm"),
                        runs = b.optInt("r"),
                        balls = b.optInt("b"),
                        fours = b.optInt("f4"),
                        sixes = b.optInt("f6"),
                        isOut = b.optBoolean("out"),
                        dismissalText = b.optString("dt", "not out"),
                        hitFiftyAlerted = b.optBoolean("a50"),
                        hitHundredAlerted = b.optBoolean("a100"),
                        hit150Alerted = b.optBoolean("a150")
                    )
                )
            }
        }
        val bowlers = mutableListOf<BowlerStat>()
        o.optJSONArray("bwl")?.let { arr ->
            for (i in 0 until arr.length()) {
                val bw = arr.optJSONObject(i) ?: continue
                bowlers.add(
                    BowlerStat(
                        name = bw.optString("nm"),
                        legalBalls = bw.optInt("lb"),
                        maidens = bw.optInt("m"),
                        runsConceded = bw.optInt("r"),
                        wickets = bw.optInt("w"),
                        wides = bw.optInt("wd"),
                        noBalls = bw.optInt("nb"),
                        hitThreeFerAlerted = bw.optBoolean("a3"),
                        hitFiveFerAlerted = bw.optBoolean("a5"),
                        consecutiveWicketBalls = bw.optInt("cwb", 0)
                    )
                )
            }
        }
        val fow = mutableListOf<FallOfWicket>()
        o.optJSONArray("fow")?.let { arr ->
            for (i in 0 until arr.length()) {
                val f = arr.optJSONObject(i) ?: continue
                fow.add(
                    FallOfWicket(
                        wicketNumber = f.optInt("wn"),
                        score = f.optInt("s"),
                        overText = f.optString("ov"),
                        batterName = f.optString("bn"),
                        dismissalText = f.optString("dt")
                    )
                )
            }
        }
        val ovs = mutableListOf<OverSummary>()
        o.optJSONArray("ovs")?.let { arr ->
            for (i in 0 until arr.length()) {
                val ov = arr.optJSONObject(i) ?: continue
                val lbls = mutableListOf<String>()
                ov.optJSONArray("lbl")?.let { la -> for (j in 0 until la.length()) lbls.add(la.optString(j)) }
                ovs.add(
                    OverSummary(
                        overNumber = ov.optInt("on"),
                        runs = ov.optInt("r"),
                        wickets = ov.optInt("w"),
                        cumulativeRuns = ov.optInt("cr"),
                        bowlerName = ov.optString("bw"),
                        labels = lbls
                    )
                )
            }
        }
        val shots = mutableListOf<ShotRecord>()
        o.optJSONArray("shots")?.let { arr ->
            for (i in 0 until arr.length()) {
                val s = arr.optJSONObject(i) ?: continue
                shots.add(ShotRecord(s.optString("z"), s.optInt("r"), s.optString("b")))
            }
        }
        val phs = mutableListOf<PartnershipRecord>()
        o.optJSONArray("phs")?.let { arr ->
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                phs.add(PartnershipRecord(p.optInt("wn"), p.optString("b1"), p.optString("b2"), p.optInt("r"), p.optInt("b")))
            }
        }
        return InningsState(
            inningsNumber = o.optInt("n", fallbackNum),
            battingTeam = o.optString("bt", "Team A"),
            bowlingTeam = o.optString("blt", "Team B"),
            battingCode = o.optString("bc", "TMA"),
            bowlingCode = o.optString("blc", "TMB"),
            runs = o.optInt("r"),
            wickets = o.optInt("w"),
            legalBalls = o.optInt("lb"),
            wides = o.optInt("wd"),
            noBalls = o.optInt("nb"),
            byes = o.optInt("by"),
            legByes = o.optInt("lby"),
            penalties = o.optInt("pen"),
            strikerName = o.optString("sn", "Opener 1"),
            nonStrikerName = o.optString("nsn", "Opener 2"),
            currentBowlerName = o.optString("cbn", "Bowler 1"),
            previousBowlerName = o.optString("pbn", ""),
            freeHitActive = o.optBoolean("fh"),
            currentOverLabels = labels,
            currentOverRunsConceded = o.optInt("cor"),
            currentOverTotalRuns = o.optInt("cot", o.optInt("cor")),
            currentOverWickets = o.optInt("cow"),
            currentOverHadWideOrNb = o.optBoolean("coex"),
            partnershipRuns = o.optInt("pr"),
            partnershipBalls = o.optInt("pb"),
            lastTeamMilestone = o.optInt("ltm"),
            drsRemainingBatting = o.optInt("drsb", 2),
            drsRemainingBowling = o.optInt("drsw", 2),
            batters = batters,
            bowlers = bowlers,
            fallOfWickets = fow,
            overSummaries = ovs,
            shotRecords = shots,
            partnershipHistory = phs,
            isDeclared = o.optBoolean("dec"),
            isCompleted = o.optBoolean("cmp")
        )
    }
}
