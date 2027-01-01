package com.example.data

import com.example.data.model.BallEvent
import com.example.data.model.BattingStyle
import com.example.data.model.BowlingStyle
import com.example.data.model.CricketMatch
import com.example.data.model.CricketTournament
import com.example.data.model.MatchFormat
import com.example.data.model.MatchSnapshot
import com.example.data.model.MatchStatus
import com.example.data.model.PlayerRole
import com.example.data.model.TossDecision
import com.example.data.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface CricketDataSource {
    val isGuest: Boolean

    fun observeProfile(userId: String): Flow<UserProfile?>
    suspend fun ensureProfileExists(userId: String, defaultDisplayName: String): Result<Unit>
    suspend fun updateProfileDetails(
        displayName: String,
        role: PlayerRole,
        battingStyle: BattingStyle,
        bowlingStyle: BowlingStyle,
        favoriteTeam: String
    ): Result<Unit>
    suspend fun logPersonalPerformance(
        current: UserProfile,
        runs: Int,
        ballsFaced: Int,
        isOut: Boolean,
        fours: Int,
        sixes: Int,
        wickets: Int,
        ballsBowled: Int,
        runsConceded: Int
    ): Result<Unit>

    fun observeMatches(userId: String): Flow<List<CricketMatch>>
    fun observeBalls(userId: String, matchId: String): Flow<List<BallEvent>>

    suspend fun createMatch(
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
        initialSnapshot: MatchSnapshot,
        streamUrl: String = ""
    ): Result<String>

    suspend fun saveScoreAndBall(
        matchId: String,
        snapshot: MatchSnapshot,
        status: MatchStatus,
        target: Int,
        resultText: String,
        ballEvent: BallEvent? = null
    ): Result<Unit>

    suspend fun undoScoreAndDeleteBall(
        matchId: String,
        restoredSnapshot: MatchSnapshot,
        ballSequenceToDelete: Long,
        status: MatchStatus,
        target: Int,
        resultText: String
    ): Result<Unit>

    suspend fun replaceMatchAndBalls(
        matchId: String,
        snapshot: MatchSnapshot,
        status: MatchStatus,
        target: Int,
        resultText: String,
        updatedBalls: List<BallEvent>
    ): Result<Unit>

    suspend fun fetchBallsForMatch(matchId: String): List<BallEvent>

    suspend fun importBackupData(
        matches: List<CricketMatch>,
        ballsByMatchId: Map<String, List<BallEvent>>,
        profile: UserProfile?
    ): Result<Int>

    suspend fun updateStreamUrl(matchId: String, streamUrl: String): Result<Unit>
    suspend fun deleteMatch(matchId: String): Result<Unit>

    fun observeTournaments(userId: String): Flow<List<CricketTournament>>
    suspend fun saveTournament(tournament: CricketTournament): Result<String>
    suspend fun deleteTournament(tournamentId: String): Result<Unit>
}
