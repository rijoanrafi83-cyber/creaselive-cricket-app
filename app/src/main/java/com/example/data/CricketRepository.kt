package com.example.data

import android.content.Context
import com.example.R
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CricketRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : CricketDataSource {
    override val isGuest: Boolean = false

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun matchesCol(uid: String) = userDoc(uid).collection("matches")
    private fun tournamentsCol(uid: String) = userDoc(uid).collection("tournaments")
    private fun ballsCol(uid: String, matchId: String) = matchesCol(uid).document(matchId).collection("balls")

    override fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun ensureProfileExists(userId: String, defaultDisplayName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Authenticated user mismatch." }
            val existing = userDoc(uid).get().await()
            if (!existing.exists()) {
                val safeName = defaultDisplayName.trim().ifBlank { "Cricket Player" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "playerRole" to PlayerRole.ALL_ROUNDER.name,
                    "battingStyle" to BattingStyle.RIGHT_HAND.name,
                    "bowlingStyle" to BowlingStyle.MEDIUM.name,
                    "favoriteTeam" to "",
                    "matchesPlayed" to 0L,
                    "careerRuns" to 0L,
                    "careerBallsFaced" to 0L,
                    "highestScore" to 0L,
                    "careerOuts" to 0L,
                    "careerFours" to 0L,
                    "careerSixes" to 0L,
                    "fifties" to 0L,
                    "hundreds" to 0L,
                    "careerWickets" to 0L,
                    "careerBallsBowled" to 0L,
                    "careerRunsConceded" to 0L,
                    "fiveWicketHauls" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userDoc(uid).set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateProfileDetails(
        displayName: String,
        role: PlayerRole,
        battingStyle: BattingStyle,
        bowlingStyle: BowlingStyle,
        favoriteTeam: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unknown"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
            userDoc(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "playerRole" to role.name,
                    "battingStyle" to battingStyle.name,
                    "bowlingStyle" to bowlingStyle.name,
                    "favoriteTeam" to favoriteTeam.trim().take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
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
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unknown"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val r = runs.coerceIn(0, 1000)
            val bf = ballsFaced.coerceIn(0, 5000)
            val w = wickets.coerceIn(0, 20)
            val bb = ballsBowled.coerceIn(0, 5000)
            val rc = runsConceded.coerceIn(0, 2000)

            val ref = userDoc(uid)
            val addFifty = if (r in 50..99) 1L else 0L
            val addHundred = if (r >= 100) 1L else 0L
            val addFifer = if (w >= 5) 1L else 0L
            val addOut = if (isOut) 1L else 0L
            val addFours = fours.coerceAtLeast(0).toLong()
            val addSixes = sixes.coerceAtLeast(0).toLong()

            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val curMatches = snap.getLong("matchesPlayed") ?: 0L
                val curRuns = snap.getLong("careerRuns") ?: 0L
                val curBallsFaced = snap.getLong("careerBallsFaced") ?: 0L
                val curHighest = snap.getLong("highestScore") ?: 0L
                val curOuts = snap.getLong("careerOuts") ?: 0L
                val curFours = snap.getLong("careerFours") ?: 0L
                val curSixes = snap.getLong("careerSixes") ?: 0L
                val curFifties = snap.getLong("fifties") ?: 0L
                val curHundreds = snap.getLong("hundreds") ?: 0L
                val curWickets = snap.getLong("careerWickets") ?: 0L
                val curBallsBowled = snap.getLong("careerBallsBowled") ?: 0L
                val curRunsConceded = snap.getLong("careerRunsConceded") ?: 0L
                val curFiveWkt = snap.getLong("fiveWicketHauls") ?: 0L

                val newHighest = maxOf(curHighest, r.toLong()).coerceAtMost(2000L)
                tx.update(
                    ref,
                    mapOf(
                        "matchesPlayed" to curMatches + 1L,
                        "careerRuns" to curRuns + r.toLong(),
                        "careerBallsFaced" to curBallsFaced + bf.toLong(),
                        "highestScore" to newHighest,
                        "careerOuts" to curOuts + addOut,
                        "careerFours" to curFours + addFours,
                        "careerSixes" to curSixes + addSixes,
                        "fifties" to curFifties + addFifty,
                        "hundreds" to curHundreds + addHundred,
                        "careerWickets" to curWickets + w.toLong(),
                        "careerBallsBowled" to curBallsBowled + bb.toLong(),
                        "careerRunsConceded" to curRunsConceded + rc.toLong(),
                        "fiveWicketHauls" to curFiveWkt + addFifer,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override fun observeMatches(userId: String): Flow<List<CricketMatch>> = flow {
        val path = "users/$userId/matches"
        emitAll(
            matchesCol(userId)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CricketMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeBalls(userId: String, matchId: String): Flow<List<BallEvent>> = flow {
        val path = "users/$userId/matches/$matchId/balls"
        emitAll(
            ballsCol(userId, matchId)
                .orderBy("sequence", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(BallEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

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
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unknown"}/matches"
        return try {
            val uid = requireUserId()
            val matchId = "m_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            path = "users/$uid/matches/$matchId"

            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "$teamACode vs $teamBCode" }.take(120),
                "format" to format.name,
                "venue" to venue.trim().ifBlank { "International Ground" }.take(120),
                "teamA" to teamA.trim().take(60),
                "teamACode" to teamACode.trim().uppercase().take(6).ifBlank { "TMA" },
                "teamB" to teamB.trim().take(60),
                "teamBCode" to teamBCode.trim().uppercase().take(6).ifBlank { "TMB" },
                "totalOvers" to totalOvers.coerceIn(0, 200).toLong(),
                "maxOversPerBowler" to maxOversPerBowler.coerceIn(0, 100).toLong(),
                "tossWinner" to tossWinner.trim().take(60),
                "tossDecision" to tossDecision.name,
                "status" to MatchStatus.LIVE.name,
                "currentInnings" to 1L,
                "innings1Score" to 0L,
                "innings1Wickets" to 0L,
                "innings1Balls" to 0L,
                "innings1Team" to initialSnapshot.innings1.battingTeam.take(60),
                "innings2Score" to 0L,
                "innings2Wickets" to 0L,
                "innings2Balls" to 0L,
                "innings2Team" to initialSnapshot.innings1.bowlingTeam.take(60),
                "target" to 0L,
                "resultText" to "1st Innings in progress",
                "streamUrl" to streamUrl.trim().take(500),
                "snapshotJson" to MatchSnapshotCodec.encode(initialSnapshot),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            matchesCol(uid).document(matchId).set(payload).await()
            Result.success(matchId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveScoreAndBall(
        matchId: String,
        snapshot: MatchSnapshot,
        status: MatchStatus,
        target: Int,
        resultText: String,
        ballEvent: BallEvent?
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unknown"}/matches/$matchId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/matches/$matchId"
            val i1 = snapshot.innings1
            val i2 = snapshot.innings2
            val batch = db.batch()
            val matchRef = matchesCol(uid).document(matchId)
            batch.update(
                matchRef,
                mapOf(
                    "status" to status.name,
                    "currentInnings" to snapshot.activeInningsNumber.toLong(),
                    "innings1Score" to i1.runs.toLong(),
                    "innings1Wickets" to i1.wickets.toLong(),
                    "innings1Balls" to i1.legalBalls.toLong(),
                    "innings1Team" to i1.battingTeam.take(60),
                    "innings2Score" to (i2?.runs ?: 0).toLong(),
                    "innings2Wickets" to (i2?.wickets ?: 0).toLong(),
                    "innings2Balls" to (i2?.legalBalls ?: 0).toLong(),
                    "innings2Team" to (i2?.battingTeam ?: i1.bowlingTeam).take(60),
                    "target" to target.toLong(),
                    "resultText" to resultText.take(200),
                    "snapshotJson" to MatchSnapshotCodec.encode(snapshot),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (ballEvent != null) {
                val ballId = "b_${ballEvent.sequence.toString().padStart(6, '0')}"
                val ballRef = ballsCol(uid, matchId).document(ballId)
                batch.set(
                    ballRef,
                    mapOf(
                        "userId" to uid,
                        "sequence" to ballEvent.sequence,
                        "innings" to ballEvent.innings,
                        "overNumber" to ballEvent.overNumber,
                        "ballInOver" to ballEvent.ballInOver,
                        "displayLabel" to ballEvent.displayLabel.take(16),
                        "batterName" to ballEvent.batterName.take(80),
                        "bowlerName" to ballEvent.bowlerName.take(80),
                        "runsBat" to ballEvent.runsBat,
                        "extraRuns" to ballEvent.extraRuns,
                        "extraType" to ballEvent.extraType,
                        "wicket" to ballEvent.wicket,
                        "wicketType" to ballEvent.wicketType.take(40),
                        "dismissedBatter" to ballEvent.dismissedBatter.take(80),
                        "milestoneTag" to ballEvent.milestoneTag.take(60),
                        "commentary" to ballEvent.commentary.take(500),
                        "teamScoreAfter" to ballEvent.teamScoreAfter,
                        "teamWicketsAfter" to ballEvent.teamWicketsAfter,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun undoScoreAndDeleteBall(
        matchId: String,
        restoredSnapshot: MatchSnapshot,
        ballSequenceToDelete: Long,
        status: MatchStatus,
        target: Int,
        resultText: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unknown"}/matches/$matchId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/matches/$matchId"
            val i1 = restoredSnapshot.innings1
            val i2 = restoredSnapshot.innings2
            val batch = db.batch()
            batch.update(
                matchesCol(uid).document(matchId),
                mapOf(
                    "status" to status.name,
                    "currentInnings" to restoredSnapshot.activeInningsNumber.toLong(),
                    "innings1Score" to i1.runs.toLong(),
                    "innings1Wickets" to i1.wickets.toLong(),
                    "innings1Balls" to i1.legalBalls.toLong(),
                    "innings2Score" to (i2?.runs ?: 0).toLong(),
                    "innings2Wickets" to (i2?.wickets ?: 0).toLong(),
                    "innings2Balls" to (i2?.legalBalls ?: 0).toLong(),
                    "target" to target.toLong(),
                    "resultText" to resultText.take(200),
                    "snapshotJson" to MatchSnapshotCodec.encode(restoredSnapshot),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val ballId = "b_${ballSequenceToDelete.toString().padStart(6, '0')}"
            batch.delete(ballsCol(uid, matchId).document(ballId))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun replaceMatchAndBalls(
        matchId: String,
        snapshot: MatchSnapshot,
        status: MatchStatus,
        target: Int,
        resultText: String,
        updatedBalls: List<BallEvent>
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unknown"}/matches/$matchId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/matches/$matchId"
            val i1 = snapshot.innings1
            val i2 = snapshot.innings2

            // Delete existing balls for replayed sequences and recreate (rules forbid ball update)
            val existingDocs = ballsCol(uid, matchId).get().await().documents
            val bySeq = updatedBalls.associateBy { it.sequence }
            val toDelete = existingDocs.filter { doc ->
                val seq = doc.getLong("sequence") ?: return@filter false
                seq in bySeq
            }
            toDelete.chunked(400).forEach { chunk ->
                val b = db.batch()
                chunk.forEach { b.delete(it.reference) }
                b.commit().await()
            }
            // Recreate updated balls before possibly flipping match status to COMPLETED
            updatedBalls.chunked(400).forEach { chunk ->
                val b = db.batch()
                chunk.forEach { ev ->
                    val ballId = "b_${ev.sequence.toString().padStart(6, '0')}"
                    b.set(
                        ballsCol(uid, matchId).document(ballId),
                        mapOf(
                            "userId" to uid,
                            "sequence" to ev.sequence,
                            "innings" to ev.innings,
                            "overNumber" to ev.overNumber,
                            "ballInOver" to ev.ballInOver,
                            "displayLabel" to ev.displayLabel.take(16),
                            "batterName" to ev.batterName.take(80),
                            "bowlerName" to ev.bowlerName.take(80),
                            "runsBat" to ev.runsBat,
                            "extraRuns" to ev.extraRuns,
                            "extraType" to ev.extraType,
                            "wicket" to ev.wicket,
                            "wicketType" to ev.wicketType.take(40),
                            "dismissedBatter" to ev.dismissedBatter.take(80),
                            "milestoneTag" to ev.milestoneTag.take(60),
                            "commentary" to ev.commentary.take(500),
                            "teamScoreAfter" to ev.teamScoreAfter,
                            "teamWicketsAfter" to ev.teamWicketsAfter,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                b.commit().await()
            }
            matchesCol(uid).document(matchId).update(
                mapOf(
                    "status" to status.name,
                    "currentInnings" to snapshot.activeInningsNumber.toLong(),
                    "innings1Score" to i1.runs.toLong(),
                    "innings1Wickets" to i1.wickets.toLong(),
                    "innings1Balls" to i1.legalBalls.toLong(),
                    "innings1Team" to i1.battingTeam.take(60),
                    "innings2Score" to (i2?.runs ?: 0).toLong(),
                    "innings2Wickets" to (i2?.wickets ?: 0).toLong(),
                    "innings2Balls" to (i2?.legalBalls ?: 0).toLong(),
                    "innings2Team" to (i2?.battingTeam ?: i1.bowlingTeam).take(60),
                    "target" to target.toLong(),
                    "resultText" to resultText.take(200),
                    "snapshotJson" to MatchSnapshotCodec.encode(snapshot),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun fetchBallsForMatch(matchId: String): List<BallEvent> {
        return try {
            val uid = requireUserId()
            ballsCol(uid, matchId)
                .orderBy("sequence", Query.Direction.ASCENDING)
                .get()
                .await()
                .toObjects(BallEvent::class.java)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    override suspend fun importBackupData(
        matches: List<CricketMatch>,
        ballsByMatchId: Map<String, List<BallEvent>>,
        profile: UserProfile?
    ): Result<Int> {
        return importGuestMatches(matches, ballsByMatchId, profile)
            .map { it.syncedMatchIds.size }
    }

    override suspend fun updateStreamUrl(matchId: String, streamUrl: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unknown"}/matches/$matchId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/matches/$matchId"
            matchesCol(uid).document(matchId).update(
                mapOf(
                    "streamUrl" to streamUrl.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteMatch(matchId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unknown"}/matches/$matchId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/matches/$matchId"
            // Delete parent match doc first so rules allow ball cleanup even for COMPLETED matches
            matchesCol(uid).document(matchId).delete().await()
            while (true) {
                val childBalls = ballsCol(uid, matchId).limit(400).get().await()
                if (childBalls.isEmpty) break
                val batch = db.batch()
                childBalls.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override fun observeTournaments(userId: String): Flow<List<CricketTournament>> = flow {
        val path = "users/$userId/tournaments"
        emitAll(
            tournamentsCol(userId)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { qs ->
                    qs.documents.mapNotNull { doc ->
                        val name = doc.getString("name")?.trim().orEmpty()
                        if (name.isBlank()) return@mapNotNull null
                        TournamentCodec.decode(
                            id = doc.id,
                            userId = doc.getString("userId").orEmpty(),
                            name = name,
                            format = doc.getString("format") ?: MatchFormat.T20I.name,
                            totalOvers = doc.getLong("totalOvers") ?: 20L,
                            maxOversPerBowler = doc.getLong("maxOversPerBowler") ?: 4L,
                            venue = doc.getString("venue") ?: "Stadium",
                            tournamentJson = doc.getString("tournamentJson") ?: "{}",
                            updatedAtMillis = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.toDate()?.time ?: System.currentTimeMillis()
                        )
                    }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    override suspend fun saveTournament(tournament: CricketTournament): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unknown"}/tournaments"
        return try {
            val uid = requireUserId()
            val safeId = tournament.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(100)
                .ifBlank { "tn_${UUID.randomUUID().toString().replace("-", "").take(14)}" }
            path = "users/$uid/tournaments/$safeId"
            val ref = tournamentsCol(uid).document(safeId)
            val safeFormat = if (tournament.format in listOf("T20I", "ODI", "TEST", "CUSTOM")) tournament.format else "T20I"
            val clean = tournament.copy(
                id = safeId,
                userId = uid,
                name = tournament.name.trim().ifBlank { "Tournament" }.take(80),
                format = safeFormat,
                totalOvers = tournament.totalOvers.coerceIn(0L, 200L),
                maxOversPerBowler = tournament.maxOversPerBowler.coerceIn(0L, 100L),
                venue = tournament.venue.trim().ifBlank { "Stadium" }.take(120)
            )
            val payloadJson = TournamentCodec.encodePayload(clean)
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "name" to clean.name,
                        "format" to clean.format,
                        "totalOvers" to clean.totalOvers,
                        "maxOversPerBowler" to clean.maxOversPerBowler,
                        "venue" to clean.venue,
                        "tournamentJson" to payloadJson,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "name" to clean.name,
                        "format" to clean.format,
                        "totalOvers" to clean.totalOvers,
                        "maxOversPerBowler" to clean.maxOversPerBowler,
                        "venue" to clean.venue,
                        "tournamentJson" to payloadJson,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(safeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteTournament(tournamentId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unknown"}/tournaments/$tournamentId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/tournaments/$tournamentId"
            tournamentsCol(uid).document(tournamentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    data class GuestSyncResult(
        val syncedMatchIds: Set<String>,
        val profileSynced: Boolean,
        val failedCount: Int
    )

    suspend fun importGuestMatches(
        guestMatches: List<CricketMatch>,
        guestBalls: Map<String, List<BallEvent>>,
        guestProfile: UserProfile? = null
    ): Result<GuestSyncResult> {
        val syncedIds = mutableSetOf<String>()
        var profileSynced = false
        var failedCount = 0
        var lastError: Exception? = null
        return try {
            val uid = requireUserId()
            for (m in guestMatches) {
                try {
                    val safeMatchId = m.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank {
                        "gm_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                    }
                    val matchRef = matchesCol(uid).document(safeMatchId)
                    val existingDoc = matchRef.get().await()
                    val allBalls = guestBalls[m.id].orEmpty().sortedBy { it.sequence }
                    val needsStatusFinalize = m.status == MatchStatus.COMPLETED.name && allBalls.isNotEmpty()
                    val initialStatus = if (needsStatusFinalize) MatchStatus.LIVE.name else m.status

                    if (!existingDoc.exists()) {
                        val safeSnapshotJson = MatchSnapshotCodec.encode(m.snapshot)
                        val payload = mapOf(
                            "userId" to uid,
                            "title" to m.title.take(120),
                            "format" to m.format,
                            "venue" to m.venue.take(120),
                            "teamA" to m.teamA.take(60),
                            "teamACode" to m.teamACode.take(6),
                            "teamB" to m.teamB.take(60),
                            "teamBCode" to m.teamBCode.take(6),
                            "totalOvers" to m.totalOvers,
                            "maxOversPerBowler" to m.maxOversPerBowler,
                            "tossWinner" to m.tossWinner.take(60),
                            "tossDecision" to m.tossDecision,
                            "status" to initialStatus,
                            "currentInnings" to m.currentInnings,
                            "innings1Score" to m.innings1Score,
                            "innings1Wickets" to m.innings1Wickets,
                            "innings1Balls" to m.innings1Balls,
                            "innings1Team" to m.innings1Team.take(60),
                            "innings2Score" to m.innings2Score,
                            "innings2Wickets" to m.innings2Wickets,
                            "innings2Balls" to m.innings2Balls,
                            "innings2Team" to m.innings2Team.take(60),
                            "target" to m.target,
                            "resultText" to m.resultText.take(200),
                            "streamUrl" to m.streamUrl.take(500),
                            "snapshotJson" to safeSnapshotJson,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        matchRef.set(payload).await()
                    }

                    val currentStatus = if (existingDoc.exists()) existingDoc.getString("status") else initialStatus
                    if (allBalls.isNotEmpty() && currentStatus != MatchStatus.COMPLETED.name) {
                        val existingBallIds = ballsCol(uid, safeMatchId).get().await().documents.map { it.id }.toSet()
                        val missingBalls = allBalls.filter { b ->
                            "b_${b.sequence.toString().padStart(6, '0')}" !in existingBallIds
                        }
                        missingBalls.chunked(450).forEach { chunk ->
                            val batch = db.batch()
                            chunk.forEach { b ->
                                val ballId = "b_${b.sequence.toString().padStart(6, '0')}"
                                batch.set(
                                    ballsCol(uid, safeMatchId).document(ballId),
                                    mapOf(
                                        "userId" to uid,
                                        "sequence" to b.sequence,
                                        "innings" to b.innings,
                                        "overNumber" to b.overNumber,
                                        "ballInOver" to b.ballInOver,
                                        "displayLabel" to b.displayLabel.take(16),
                                        "batterName" to b.batterName.take(80),
                                        "bowlerName" to b.bowlerName.take(80),
                                        "runsBat" to b.runsBat,
                                        "extraRuns" to b.extraRuns,
                                        "extraType" to b.extraType,
                                        "wicket" to b.wicket,
                                        "wicketType" to b.wicketType.take(40),
                                        "dismissedBatter" to b.dismissedBatter.take(80),
                                        "milestoneTag" to b.milestoneTag.take(60),
                                        "commentary" to b.commentary.take(500),
                                        "teamScoreAfter" to b.teamScoreAfter,
                                        "teamWicketsAfter" to b.teamWicketsAfter,
                                        "createdAt" to FieldValue.serverTimestamp()
                                    )
                                )
                            }
                            batch.commit().await()
                        }
                    }

                    if (needsStatusFinalize && currentStatus != MatchStatus.COMPLETED.name) {
                        matchRef.update(
                            mapOf(
                                "status" to MatchStatus.COMPLETED.name,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    syncedIds.add(m.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failedCount++
                    lastError = e
                }
            }

            if (guestProfile != null && guestProfile.matchesPlayed > 0L) {
                try {
                    ensureProfileExists(uid, guestProfile.displayName)
                    val ref = userDoc(uid)
                    db.runTransaction { tx ->
                        val snap = tx.get(ref)
                        tx.update(
                            ref,
                            mapOf(
                                "matchesPlayed" to (snap.getLong("matchesPlayed") ?: 0L) + guestProfile.matchesPlayed,
                                "careerRuns" to (snap.getLong("careerRuns") ?: 0L) + guestProfile.careerRuns,
                                "careerBallsFaced" to (snap.getLong("careerBallsFaced") ?: 0L) + guestProfile.careerBallsFaced,
                                "highestScore" to maxOf(snap.getLong("highestScore") ?: 0L, guestProfile.highestScore).coerceAtMost(2000L),
                                "careerOuts" to (snap.getLong("careerOuts") ?: 0L) + guestProfile.careerOuts,
                                "careerFours" to (snap.getLong("careerFours") ?: 0L) + guestProfile.careerFours,
                                "careerSixes" to (snap.getLong("careerSixes") ?: 0L) + guestProfile.careerSixes,
                                "fifties" to (snap.getLong("fifties") ?: 0L) + guestProfile.fifties,
                                "hundreds" to (snap.getLong("hundreds") ?: 0L) + guestProfile.hundreds,
                                "careerWickets" to (snap.getLong("careerWickets") ?: 0L) + guestProfile.careerWickets,
                                "careerBallsBowled" to (snap.getLong("careerBallsBowled") ?: 0L) + guestProfile.careerBallsBowled,
                                "careerRunsConceded" to (snap.getLong("careerRunsConceded") ?: 0L) + guestProfile.careerRunsConceded,
                                "fiveWicketHauls" to (snap.getLong("fiveWicketHauls") ?: 0L) + guestProfile.fiveWicketHauls,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }.await()
                    profileSynced = true
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failedCount++
                    lastError = e
                }
            }

            if (failedCount > 0 && syncedIds.isEmpty() && !profileSynced) {
                Result.failure(lastError ?: IllegalStateException("Guest sync failed."))
            } else {
                Result.success(GuestSyncResult(syncedIds, profileSynced, failedCount))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid ?: "unknown"}/matches")
            Result.failure(e)
        }
    }
}
