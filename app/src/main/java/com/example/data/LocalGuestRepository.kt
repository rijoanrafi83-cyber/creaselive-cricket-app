package com.example.data

import android.content.Context
import com.example.data.model.BallEvent
import com.example.data.model.BattingStyle
import com.example.data.model.BowlingStyle
import com.example.data.model.CricketMatch
import com.example.data.model.CricketTournament
import com.example.data.model.MatchFormat
import com.example.data.model.MatchSnapshot
import com.example.data.model.MatchSnapshotCodec
import com.example.data.model.MatchStatus
import com.example.data.model.PlayerRole
import com.example.data.model.TossDecision
import com.example.data.model.TournamentCodec
import com.example.data.model.UserProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Date
import java.util.UUID

/**
 * Fully offline/local repository for Guest Mode.
 * Stores matches, ball-by-ball commentary, and personal profile in app-private JSON
 * without requiring Google Sign-In or touching Firestore.
 */
class LocalGuestRepository(context: Context) : CricketDataSource {

    override val isGuest: Boolean = true

    private val appContext = context.applicationContext
    private val storeFile = File(appContext.filesDir, "creaselive_guest_store.json")
    private val tempFile = File(appContext.filesDir, "creaselive_guest_store.json.tmp")
    private val backupFile = File(appContext.filesDir, "creaselive_guest_store.json.bak")
    private val lock = Any()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val loadComplete = CompletableDeferred<Unit>()

    private val profileFlow = MutableStateFlow<UserProfile?>(null)
    private val matchesFlow = MutableStateFlow<List<CricketMatch>>(emptyList())
    private val tournamentsFlow = MutableStateFlow<List<CricketTournament>>(emptyList())
    private val ballsMapFlow = MutableStateFlow<Map<String, List<BallEvent>>>(emptyMap())
    private val updatedAtMap = mutableMapOf<String, Long>()

    init {
        ioScope.launch {
            try {
                loadFromDisk()
            } finally {
                loadComplete.complete(Unit)
            }
        }
    }

    suspend fun awaitLoaded() {
        loadComplete.await()
    }

    fun hasGuestData(): Boolean = matchesFlow.value.isNotEmpty() || (profileFlow.value?.matchesPlayed ?: 0L) > 0L

    suspend fun hasGuestDataAsync(): Boolean {
        loadComplete.await()
        return hasGuestData()
    }

    fun snapshotGuestMatchesAndBalls(): Pair<List<CricketMatch>, Map<String, List<BallEvent>>> =
        synchronized(lock) { matchesFlow.value to ballsMapFlow.value }

    fun snapshotGuestProfile(): UserProfile? = synchronized(lock) { profileFlow.value }

    fun clearGuestMatchesAfterSync(syncedMatchIds: Set<String>, clearProfileStats: Boolean = false) {
        synchronized(lock) {
            if (syncedMatchIds.isNotEmpty()) {
                matchesFlow.value = matchesFlow.value.filterNot { it.id in syncedMatchIds }
                ballsMapFlow.value = ballsMapFlow.value - syncedMatchIds
                syncedMatchIds.forEach { updatedAtMap.remove(it) }
            }
            if (clearProfileStats) {
                profileFlow.value = profileFlow.value?.copy(
                    matchesPlayed = 0L,
                    careerRuns = 0L,
                    careerBallsFaced = 0L,
                    highestScore = 0L,
                    careerOuts = 0L,
                    careerFours = 0L,
                    careerSixes = 0L,
                    fifties = 0L,
                    hundreds = 0L,
                    careerWickets = 0L,
                    careerBallsBowled = 0L,
                    careerRunsConceded = 0L,
                    fiveWicketHauls = 0L
                )
            }
            saveToDisk()
        }
    }

    override fun observeProfile(userId: String): Flow<UserProfile?> = profileFlow

    override suspend fun ensureProfileExists(userId: String, defaultDisplayName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            loadComplete.await()
            synchronized(lock) {
                if (profileFlow.value == null) {
                    profileFlow.value = UserProfile(
                        id = GUEST_USER_ID,
                        userId = GUEST_USER_ID,
                        displayName = defaultDisplayName.ifBlank { "Guest Player" },
                        playerRole = PlayerRole.ALL_ROUNDER.name,
                        battingStyle = BattingStyle.RIGHT_HAND.name,
                        bowlingStyle = BowlingStyle.MEDIUM.name
                    )
                    saveToDisk()
                }
            }
            Result.success(Unit)
        }

    override suspend fun updateProfileDetails(
        displayName: String,
        role: PlayerRole,
        battingStyle: BattingStyle,
        bowlingStyle: BowlingStyle,
        favoriteTeam: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        loadComplete.await()
        val cleanName = displayName.trim().take(80)
        if (cleanName.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Display name cannot be empty."))
        synchronized(lock) {
            val current = profileFlow.value ?: UserProfile(id = GUEST_USER_ID, userId = GUEST_USER_ID)
            profileFlow.value = current.copy(
                displayName = cleanName,
                playerRole = role.name,
                battingStyle = battingStyle.name,
                bowlingStyle = bowlingStyle.name,
                favoriteTeam = favoriteTeam.trim().take(60)
            )
            saveToDisk()
        }
        Result.success(Unit)
    }

    override suspend fun logPersonalPerformance(
        current: UserProfile,
        runs: Int,
        ballsFaced: Int,
        isOut: Boolean,
        fours: Int,
        sixes: Int,
        wickets: Int,
        ballsBowled: Int,
        runsConceded: Int
    ): Result<Unit> = withContext(Dispatchers.IO) {
        loadComplete.await()
        val r = runs.coerceIn(0, 1000)
        val bf = ballsFaced.coerceIn(0, 5000)
        val w = wickets.coerceIn(0, 20)
        val bb = ballsBowled.coerceIn(0, 5000)
        val rc = runsConceded.coerceIn(0, 2000)
        synchronized(lock) {
            val latest = profileFlow.value ?: current
            val newHighest = maxOf(latest.highestScore, r.toLong()).coerceAtMost(2000L)
            profileFlow.value = latest.copy(
                matchesPlayed = latest.matchesPlayed + 1L,
                careerRuns = latest.careerRuns + r.toLong(),
                careerBallsFaced = latest.careerBallsFaced + bf.toLong(),
                highestScore = newHighest,
                careerOuts = latest.careerOuts + if (isOut) 1L else 0L,
                careerFours = latest.careerFours + fours.coerceAtLeast(0).toLong(),
                careerSixes = latest.careerSixes + sixes.coerceAtLeast(0).toLong(),
                fifties = latest.fifties + if (r in 50..99) 1L else 0L,
                hundreds = latest.hundreds + if (r >= 100) 1L else 0L,
                careerWickets = latest.careerWickets + w.toLong(),
                careerBallsBowled = latest.careerBallsBowled + bb.toLong(),
                careerRunsConceded = latest.careerRunsConceded + rc.toLong(),
                fiveWicketHauls = latest.fiveWicketHauls + if (w >= 5) 1L else 0L
            )
            saveToDisk()
        }
        Result.success(Unit)
    }

    override fun observeMatches(userId: String): Flow<List<CricketMatch>> = matchesFlow

    override fun observeBalls(userId: String, matchId: String): Flow<List<BallEvent>> =
        ballsMapFlow.map { map -> map[matchId].orEmpty() }

    override suspend fun createMatch(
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
        streamUrl: String
    ): Result<String> = withContext(Dispatchers.IO) {
        loadComplete.await()
        val matchId = "gm_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val now = System.currentTimeMillis()
        val match = CricketMatch(
            id = matchId,
            userId = GUEST_USER_ID,
            title = title.trim().ifBlank { "$teamACode vs $teamBCode" }.take(120),
            format = format.name,
            venue = venue.trim().ifBlank { "International Ground" }.take(120),
            teamA = teamA.trim().take(60),
            teamACode = teamACode.trim().uppercase().take(6).ifBlank { "TMA" },
            teamB = teamB.trim().take(60),
            teamBCode = teamBCode.trim().uppercase().take(6).ifBlank { "TMB" },
            totalOvers = totalOvers.coerceIn(0, 200).toLong(),
            maxOversPerBowler = maxOversPerBowler.coerceIn(0, 100).toLong(),
            tossWinner = tossWinner.trim().take(60),
            tossDecision = tossDecision.name,
            status = MatchStatus.LIVE.name,
            currentInnings = 1L,
            innings1Team = initialSnapshot.innings1.battingTeam.take(60),
            innings2Team = initialSnapshot.innings1.bowlingTeam.take(60),
            target = 0L,
            resultText = "1st Innings in progress",
            streamUrl = streamUrl.trim().take(500),
            snapshotJson = MatchSnapshotCodec.encode(initialSnapshot),
            createdAt = Timestamp(Date(now)),
            updatedAt = Timestamp(Date(now))
        )
        synchronized(lock) {
            updatedAtMap[matchId] = now
            matchesFlow.value = listOf(match) + matchesFlow.value
            ballsMapFlow.value = ballsMapFlow.value + (matchId to emptyList())
            saveToDisk()
        }
        Result.success(matchId)
    }

    override suspend fun saveScoreAndBall(
        matchId: String,
        snapshot: MatchSnapshot,
        status: MatchStatus,
        target: Int,
        resultText: String,
        ballEvent: BallEvent?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        loadComplete.await()
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val i1 = snapshot.innings1
            val i2 = snapshot.innings2
            val updatedList = matchesFlow.value.map { m ->
                if (m.id == matchId) {
                    m.copy(
                        status = status.name,
                        currentInnings = snapshot.activeInningsNumber.toLong(),
                        innings1Score = i1.runs.toLong(),
                        innings1Wickets = i1.wickets.toLong(),
                        innings1Balls = i1.legalBalls.toLong(),
                        innings1Team = i1.battingTeam.take(60),
                        innings2Score = (i2?.runs ?: 0).toLong(),
                        innings2Wickets = (i2?.wickets ?: 0).toLong(),
                        innings2Balls = (i2?.legalBalls ?: 0).toLong(),
                        innings2Team = (i2?.battingTeam ?: i1.bowlingTeam).take(60),
                        target = target.toLong(),
                        resultText = resultText.take(200),
                        snapshotJson = MatchSnapshotCodec.encode(snapshot),
                        updatedAt = Timestamp(Date(now))
                    )
                } else m
            }.sortedByDescending { updatedAtMap[it.id] ?: 0L }
            updatedAtMap[matchId] = now
            matchesFlow.value = updatedList.sortedByDescending { updatedAtMap[it.id] ?: 0L }

            if (ballEvent != null) {
                val existingList = ballsMapFlow.value[matchId].orEmpty()
                if (existingList.any { it.sequence == ballEvent.sequence }) {
                    return@withContext Result.failure(
                        IllegalStateException("Delivery #${ballEvent.sequence} was already recorded.")
                    )
                }
                val ballId = "b_${ballEvent.sequence.toString().padStart(6, '0')}"
                val stamped = ballEvent.copy(id = ballId, userId = GUEST_USER_ID, createdAt = Timestamp(Date(now)))
                val next = (listOf(stamped) + existingList).sortedByDescending { it.sequence }
                ballsMapFlow.value = ballsMapFlow.value + (matchId to next)
            }
            saveToDisk()
        }
        Result.success(Unit)
    }

    override suspend fun undoScoreAndDeleteBall(
        matchId: String,
        restoredSnapshot: MatchSnapshot,
        ballSequenceToDelete: Long,
        status: MatchStatus,
        target: Int,
        resultText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        loadComplete.await()
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val i1 = restoredSnapshot.innings1
            val i2 = restoredSnapshot.innings2
            updatedAtMap[matchId] = now
            matchesFlow.value = matchesFlow.value.map { m ->
                if (m.id == matchId) {
                    m.copy(
                        status = status.name,
                        currentInnings = restoredSnapshot.activeInningsNumber.toLong(),
                        innings1Score = i1.runs.toLong(),
                        innings1Wickets = i1.wickets.toLong(),
                        innings1Balls = i1.legalBalls.toLong(),
                        innings2Score = (i2?.runs ?: 0).toLong(),
                        innings2Wickets = (i2?.wickets ?: 0).toLong(),
                        innings2Balls = (i2?.legalBalls ?: 0).toLong(),
                        target = target.toLong(),
                        resultText = resultText.take(200),
                        snapshotJson = MatchSnapshotCodec.encode(restoredSnapshot),
                        updatedAt = Timestamp(Date(now))
                    )
                } else m
            }.sortedByDescending { updatedAtMap[it.id] ?: 0L }
            val filtered = ballsMapFlow.value[matchId].orEmpty().filterNot { it.sequence == ballSequenceToDelete }
            ballsMapFlow.value = ballsMapFlow.value + (matchId to filtered)
            saveToDisk()
        }
        Result.success(Unit)
    }

    override suspend fun replaceMatchAndBalls(
        matchId: String,
        snapshot: MatchSnapshot,
        status: MatchStatus,
        target: Int,
        resultText: String,
        updatedBalls: List<BallEvent>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        loadComplete.await()
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val i1 = snapshot.innings1
            val i2 = snapshot.innings2
            updatedAtMap[matchId] = now
            matchesFlow.value = matchesFlow.value.map { m ->
                if (m.id == matchId) {
                    m.copy(
                        status = status.name,
                        currentInnings = snapshot.activeInningsNumber.toLong(),
                        innings1Score = i1.runs.toLong(),
                        innings1Wickets = i1.wickets.toLong(),
                        innings1Balls = i1.legalBalls.toLong(),
                        innings1Team = i1.battingTeam.take(60),
                        innings2Score = (i2?.runs ?: 0).toLong(),
                        innings2Wickets = (i2?.wickets ?: 0).toLong(),
                        innings2Balls = (i2?.legalBalls ?: 0).toLong(),
                        innings2Team = (i2?.battingTeam ?: i1.bowlingTeam).take(60),
                        target = target.toLong(),
                        resultText = resultText.take(200),
                        snapshotJson = MatchSnapshotCodec.encode(snapshot),
                        updatedAt = Timestamp(Date(now))
                    )
                } else m
            }.sortedByDescending { updatedAtMap[it.id] ?: 0L }
            val sortedDesc = updatedBalls
                .map { it.copy(userId = GUEST_USER_ID) }
                .sortedByDescending { it.sequence }
            ballsMapFlow.value = ballsMapFlow.value + (matchId to sortedDesc)
            saveToDisk()
        }
        Result.success(Unit)
    }

    override suspend fun fetchBallsForMatch(matchId: String): List<BallEvent> = withContext(Dispatchers.IO) {
        loadComplete.await()
        ballsMapFlow.value[matchId].orEmpty().sortedBy { it.sequence }
    }

    override suspend fun importBackupData(
        matches: List<CricketMatch>,
        ballsByMatchId: Map<String, List<BallEvent>>,
        profile: UserProfile?
    ): Result<Int> = withContext(Dispatchers.IO) {
        loadComplete.await()
        val now = System.currentTimeMillis()
        var count = 0
        synchronized(lock) {
            val byId = matchesFlow.value.associateBy { it.id }.toMutableMap()
            val ballsMut = ballsMapFlow.value.toMutableMap()
            matches.forEachIndexed { idx, m ->
                val safeId = m.id.ifBlank { "bk_${now}_$idx" }
                updatedAtMap[safeId] = now + idx
                byId[safeId] = m.copy(id = safeId, userId = GUEST_USER_ID, updatedAt = Timestamp(Date(now + idx)))
                ballsByMatchId[m.id]?.let { list ->
                    ballsMut[safeId] = list.map { it.copy(userId = GUEST_USER_ID) }.sortedByDescending { it.sequence }
                }
                count++
            }
            matchesFlow.value = byId.values.sortedByDescending { updatedAtMap[it.id] ?: 0L }
            ballsMapFlow.value = ballsMut
            if (profile != null) {
                profileFlow.value = profile.copy(id = GUEST_USER_ID, userId = GUEST_USER_ID)
            }
            saveToDisk()
        }
        Result.success(count)
    }

    override suspend fun updateStreamUrl(matchId: String, streamUrl: String): Result<Unit> = withContext(Dispatchers.IO) {
        loadComplete.await()
        val now = System.currentTimeMillis()
        synchronized(lock) {
            updatedAtMap[matchId] = now
            matchesFlow.value = matchesFlow.value.map { m ->
                if (m.id == matchId) m.copy(streamUrl = streamUrl.trim().take(500), updatedAt = Timestamp(Date(now))) else m
            }
            saveToDisk()
        }
        Result.success(Unit)
    }

    override suspend fun deleteMatch(matchId: String): Result<Unit> = withContext(Dispatchers.IO) {
        loadComplete.await()
        synchronized(lock) {
            updatedAtMap.remove(matchId)
            matchesFlow.value = matchesFlow.value.filterNot { it.id == matchId }
            ballsMapFlow.value = ballsMapFlow.value - matchId
            saveToDisk()
        }
        Result.success(Unit)
    }

    override fun observeTournaments(userId: String): Flow<List<CricketTournament>> = tournamentsFlow

    override suspend fun saveTournament(tournament: CricketTournament): Result<String> = withContext(Dispatchers.IO) {
        loadComplete.await()
        val now = System.currentTimeMillis()
        val safeId = tournament.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(100)
            .ifBlank { "tn_${UUID.randomUUID().toString().replace("-", "").take(14)}" }
        val clean = tournament.copy(
            id = safeId,
            userId = GUEST_USER_ID,
            name = tournament.name.trim().ifBlank { "Tournament" }.take(80),
            venue = tournament.venue.trim().ifBlank { "Stadium" }.take(120),
            updatedAtMillis = now
        )
        synchronized(lock) {
            tournamentsFlow.value = (listOf(clean) + tournamentsFlow.value.filterNot { it.id == safeId })
                .sortedByDescending { it.updatedAtMillis }
            saveToDisk()
        }
        Result.success(safeId)
    }

    override suspend fun deleteTournament(tournamentId: String): Result<Unit> = withContext(Dispatchers.IO) {
        loadComplete.await()
        synchronized(lock) {
            tournamentsFlow.value = tournamentsFlow.value.filterNot { it.id == tournamentId }
            saveToDisk()
        }
        Result.success(Unit)
    }

    private fun saveToDisk() {
        try {
            val root = JSONObject()
            profileFlow.value?.let { p ->
                root.put("profile", JSONObject().apply {
                    put("displayName", p.displayName)
                    put("playerRole", p.playerRole)
                    put("battingStyle", p.battingStyle)
                    put("bowlingStyle", p.bowlingStyle)
                    put("favoriteTeam", p.favoriteTeam)
                    put("matchesPlayed", p.matchesPlayed)
                    put("careerRuns", p.careerRuns)
                    put("careerBallsFaced", p.careerBallsFaced)
                    put("highestScore", p.highestScore)
                    put("careerOuts", p.careerOuts)
                    put("careerFours", p.careerFours)
                    put("careerSixes", p.careerSixes)
                    put("fifties", p.fifties)
                    put("hundreds", p.hundreds)
                    put("careerWickets", p.careerWickets)
                    put("careerBallsBowled", p.careerBallsBowled)
                    put("careerRunsConceded", p.careerRunsConceded)
                    put("fiveWicketHauls", p.fiveWicketHauls)
                })
            }
            val matchesArr = JSONArray()
            matchesFlow.value.forEach { m ->
                matchesArr.put(JSONObject().apply {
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
                    put("updatedAtMs", updatedAtMap[m.id] ?: System.currentTimeMillis())
                })
            }
            root.put("matches", matchesArr)

            val ballsObj = JSONObject()
            ballsMapFlow.value.forEach { (matchId, list) ->
                val arr = JSONArray()
                list.forEach { b ->
                    arr.put(JSONObject().apply {
                        put("id", b.id)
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
                ballsObj.put(matchId, arr)
            }
            root.put("balls", ballsObj)
            root.put("tournamentsJson", TournamentCodec.encodeTournamentList(tournamentsFlow.value))
            val bytes = root.toString().toByteArray(Charsets.UTF_8)
            FileOutputStream(tempFile).use { fos ->
                fos.write(bytes)
                fos.flush()
                fos.fd.sync()
            }
            if (storeFile.exists()) {
                runCatching {
                    if (backupFile.exists()) backupFile.delete()
                    storeFile.copyTo(backupFile, overwrite = true)
                }
            }
            if (!tempFile.renameTo(storeFile)) {
                tempFile.copyTo(storeFile, overwrite = true)
                tempFile.delete()
            }
        } catch (_: Exception) {
            runCatching { if (tempFile.exists()) tempFile.delete() }
            // Keep running cleanly in memory if disk write fails
        }
    }

    private fun loadFromDisk() {
        val candidates = listOfNotNull(
            storeFile.takeIf { it.exists() },
            backupFile.takeIf { it.exists() }
        )
        for (candidate in candidates) {
            if (tryLoadFromFile(candidate)) return
        }
    }

    private fun tryLoadFromFile(file: File): Boolean {
        return try {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            var loadedProfile: UserProfile? = null
            root.optJSONObject("profile")?.let { p ->
                loadedProfile = UserProfile(
                    id = GUEST_USER_ID,
                    userId = GUEST_USER_ID,
                    displayName = p.optString("displayName", "Guest Player"),
                    playerRole = p.optString("playerRole", PlayerRole.ALL_ROUNDER.name),
                    battingStyle = p.optString("battingStyle", BattingStyle.RIGHT_HAND.name),
                    bowlingStyle = p.optString("bowlingStyle", BowlingStyle.MEDIUM.name),
                    favoriteTeam = p.optString("favoriteTeam", ""),
                    matchesPlayed = p.optLong("matchesPlayed", 0L),
                    careerRuns = p.optLong("careerRuns", 0L),
                    careerBallsFaced = p.optLong("careerBallsFaced", 0L),
                    highestScore = p.optLong("highestScore", 0L),
                    careerOuts = p.optLong("careerOuts", 0L),
                    careerFours = p.optLong("careerFours", 0L),
                    careerSixes = p.optLong("careerSixes", 0L),
                    fifties = p.optLong("fifties", 0L),
                    hundreds = p.optLong("hundreds", 0L),
                    careerWickets = p.optLong("careerWickets", 0L),
                    careerBallsBowled = p.optLong("careerBallsBowled", 0L),
                    careerRunsConceded = p.optLong("careerRunsConceded", 0L),
                    fiveWicketHauls = p.optLong("fiveWicketHauls", 0L)
                )
            }

            val loadedUpdatedAt = mutableMapOf<String, Long>()
            val loadedMatches = mutableListOf<CricketMatch>()
            root.optJSONArray("matches")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    val upd = o.optLong("updatedAtMs", System.currentTimeMillis())
                    loadedUpdatedAt[id] = upd
                    loadedMatches.add(
                        CricketMatch(
                            id = id,
                            userId = GUEST_USER_ID,
                            title = o.optString("title"),
                            format = o.optString("format", MatchFormat.T20I.name),
                            venue = o.optString("venue"),
                            teamA = o.optString("teamA"),
                            teamACode = o.optString("teamACode"),
                            teamB = o.optString("teamB"),
                            teamBCode = o.optString("teamBCode"),
                            totalOvers = o.optLong("totalOvers", 20L),
                            maxOversPerBowler = o.optLong("maxOversPerBowler", 4L),
                            tossWinner = o.optString("tossWinner"),
                            tossDecision = o.optString("tossDecision", TossDecision.BAT.name),
                            status = o.optString("status", MatchStatus.LIVE.name),
                            currentInnings = o.optLong("currentInnings", 1L),
                            innings1Score = o.optLong("innings1Score", 0L),
                            innings1Wickets = o.optLong("innings1Wickets", 0L),
                            innings1Balls = o.optLong("innings1Balls", 0L),
                            innings1Team = o.optString("innings1Team"),
                            innings2Score = o.optLong("innings2Score", 0L),
                            innings2Wickets = o.optLong("innings2Wickets", 0L),
                            innings2Balls = o.optLong("innings2Balls", 0L),
                            innings2Team = o.optString("innings2Team"),
                            target = o.optLong("target", 0L),
                            resultText = o.optString("resultText"),
                            streamUrl = o.optString("streamUrl"),
                            snapshotJson = o.optString("snapshotJson", "{}"),
                            updatedAt = Timestamp(Date(upd))
                        )
                    )
                }
            }

            val loadedBalls = mutableMapOf<String, List<BallEvent>>()
            root.optJSONObject("balls")?.let { bo ->
                val keys = bo.keys()
                while (keys.hasNext()) {
                    val matchId = keys.next()
                    val arr = bo.optJSONArray(matchId) ?: continue
                    val list = mutableListOf<BallEvent>()
                    for (j in 0 until arr.length()) {
                        val b = arr.optJSONObject(j) ?: continue
                        list.add(
                            BallEvent(
                                id = b.optString("id"),
                                userId = GUEST_USER_ID,
                                sequence = b.optLong("sequence"),
                                innings = b.optLong("innings", 1L),
                                overNumber = b.optLong("overNumber"),
                                ballInOver = b.optLong("ballInOver"),
                                displayLabel = b.optString("displayLabel", "0"),
                                batterName = b.optString("batterName"),
                                bowlerName = b.optString("bowlerName"),
                                runsBat = b.optLong("runsBat"),
                                extraRuns = b.optLong("extraRuns"),
                                extraType = b.optString("extraType", "NONE"),
                                wicket = b.optBoolean("wicket"),
                                wicketType = b.optString("wicketType"),
                                dismissedBatter = b.optString("dismissedBatter"),
                                milestoneTag = b.optString("milestoneTag"),
                                commentary = b.optString("commentary"),
                                teamScoreAfter = b.optLong("teamScoreAfter"),
                                teamWicketsAfter = b.optLong("teamWicketsAfter")
                            )
                        )
                    }
                    loadedBalls[matchId] = list.sortedByDescending { it.sequence }
                }
            }
            val loadedTournaments = TournamentCodec.decodeTournamentList(root.optString("tournamentsJson", ""))
            synchronized(lock) {
                if (loadedProfile != null) profileFlow.value = loadedProfile
                updatedAtMap.clear()
                updatedAtMap.putAll(loadedUpdatedAt)
                matchesFlow.value = loadedMatches.sortedByDescending { updatedAtMap[it.id] ?: 0L }
                ballsMapFlow.value = loadedBalls
                tournamentsFlow.value = loadedTournaments.sortedByDescending { it.updatedAtMillis }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        const val GUEST_USER_ID = "local_guest_user"
    }
}
