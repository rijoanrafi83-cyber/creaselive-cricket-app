package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppPreferences
import com.example.data.CommentarySpeaker
import com.example.data.CricketDataSource
import com.example.data.CricketNotifier
import com.example.data.UserPreferencesRepository
import com.example.data.model.BallEvent
import com.example.data.model.BattingStyle
import com.example.data.model.BowlingStyle
import com.example.data.model.CricketMatch
import com.example.data.model.CricketTournament
import com.example.data.model.DeliveryInput
import com.example.data.model.MatchFormat
import com.example.data.model.MatchStatus
import com.example.data.model.MilestoneAlert
import com.example.data.model.PlayerRole
import com.example.data.model.ThemePreference
import com.example.data.model.TossDecision
import com.example.data.model.TournamentCodec
import com.example.data.model.TournamentFixture
import com.example.data.model.TournamentTeam
import com.example.data.model.TournamentType
import com.example.data.model.UserProfile
import com.example.domain.CricketEngine
import com.example.ui.localization.AppLanguage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AppTab(val label: String) {
    MATCHES("Matches"),
    SCORE("Score"),
    COMMENTARY("Feed"),
    STREAM("Stream"),
    PROFILE("Profile")
}

@OptIn(ExperimentalCoroutinesApi::class)
class CricketViewModel(
    private val repository: CricketDataSource,
    private val preferencesRepository: UserPreferencesRepository,
    private val notifier: CricketNotifier,
    private val speaker: CommentarySpeaker,
    private val currentUserId: String,
    private val defaultDisplayName: String
) : ViewModel() {

    val isGuestMode: Boolean get() = repository.isGuest

    private val _activeTab = MutableStateFlow(AppTab.MATCHES)
    val activeTab: StateFlow<AppTab> = _activeTab.asStateFlow()

    private val _selectedMatchId = MutableStateFlow<String?>(null)
    val selectedMatchId: StateFlow<String?> = _selectedMatchId.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessage = _snackbarMessage.asSharedFlow()

    private val _undoSnackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val undoSnackbarEvents = _undoSnackbarEvents.asSharedFlow()

    private val _latestBannerAlert = MutableStateFlow<MilestoneAlert?>(null)
    val latestBannerAlert: StateFlow<MilestoneAlert?> = _latestBannerAlert.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val scoringMutex = Mutex()
    private var lastCommittedOverride: Pair<Long?, CricketMatch>? = null
    private var pendingSelectedMatchId: String? = null

    init {
        speaker.onError = ::emitToast
        speaker.warmUp()
    }

    val appPreferences: StateFlow<AppPreferences> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AppPreferences()
        )

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = unwrapFirestoreError(error) ?: throw error
            Log.w(TAG, "Profile observe error", fsErr)
            emit(UiState.Error(fsErr.message ?: "Unable to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val matchesState: StateFlow<UiState<List<CricketMatch>>> = repository.observeMatches(currentUserId)
        .map<List<CricketMatch>, UiState<List<CricketMatch>>> { matches ->
            val pending = pendingSelectedMatchId
            if (pending != null) {
                if (matches.any { it.id == pending }) {
                    pendingSelectedMatchId = null
                    _selectedMatchId.value = pending
                }
            } else if (_selectedMatchId.value == null && matches.isNotEmpty()) {
                val preferred = matches.firstOrNull { it.statusEnum == MatchStatus.LIVE } ?: matches.first()
                _selectedMatchId.value = preferred.id
            } else if (_selectedMatchId.value != null && matches.none { it.id == _selectedMatchId.value }) {
                _selectedMatchId.value = matches.firstOrNull()?.id
            }
            UiState.Success(matches)
        }
        .catch { error ->
            val fsErr = unwrapFirestoreError(error) ?: throw error
            Log.w(TAG, "Matches observe error", fsErr)
            emit(UiState.Error(fsErr.message ?: "Unable to load matches"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val tournamentsState: StateFlow<UiState<List<CricketTournament>>> = repository.observeTournaments(currentUserId)
        .map<List<CricketTournament>, UiState<List<CricketTournament>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = unwrapFirestoreError(error) ?: throw error
            Log.w(TAG, "Tournaments observe error", fsErr)
            emit(UiState.Success(emptyList()))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeMatchBallsState: StateFlow<UiState<List<BallEvent>>> = _selectedMatchId
        .flatMapLatest { matchId ->
            if (matchId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeBalls(currentUserId, matchId)
                    .map<List<BallEvent>, UiState<List<BallEvent>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsErr = unwrapFirestoreError(error) ?: throw error
                        Log.w(TAG, "Balls observe error", fsErr)
                        emit(UiState.Error(fsErr.message ?: "Unable to load ball commentary"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(emptyList())
        )

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(currentUserId, defaultDisplayName)
        }
    }

    fun selectTab(tab: AppTab) {
        _activeTab.value = tab
    }

    fun selectMatch(matchId: String, navigateToScore: Boolean = false) {
        pendingSelectedMatchId = null
        if (_selectedMatchId.value != matchId) {
            lastCommittedOverride = null
        }
        _selectedMatchId.value = matchId
        if (navigateToScore) {
            _activeTab.value = AppTab.SCORE
        }
    }

    fun dismissBannerAlert() {
        _latestBannerAlert.value = null
    }

    fun currentActiveMatch(): CricketMatch? {
        val state = matchesState.value as? UiState.Success ?: return null
        val id = _selectedMatchId.value
        val flowMatch = state.data.firstOrNull { it.id == id } ?: state.data.firstOrNull() ?: return null
        val overridePair = lastCommittedOverride
        if (overridePair != null && overridePair.second.id == flowMatch.id && flowMatch.updatedAt?.toDate()?.time == overridePair.first) {
            return overridePair.second
        }
        return flowMatch
    }

    private fun recordCommittedOverride(
        baseMatch: CricketMatch,
        snapshot: com.example.data.model.MatchSnapshot,
        status: MatchStatus,
        target: Int,
        resultText: String
    ) {
        val baseTime = baseMatch.updatedAt?.toDate()?.time
        val i1 = snapshot.innings1
        val i2 = snapshot.innings2
        val updated = baseMatch.copy(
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
            snapshotJson = com.example.data.model.MatchSnapshotCodec.encode(snapshot)
        )
        lastCommittedOverride = baseTime to updated
    }

    fun createNewMatch(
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
        opener1: String,
        opener2: String,
        openingBowler: String,
        streamUrl: String,
        teamASquad: List<String> = emptyList(),
        teamBSquad: List<String> = emptyList(),
        pitchCondition: String = "Balanced Night Track",
        umpires: String = "",
        isSuperOver: Boolean = false,
        seriesName: String = "",
        teamAColorHex: String = "",
        teamBColorHex: String = ""
    ) {
        val cleanTeamA = teamA.trim()
        val cleanTeamB = teamB.trim()
        val cleanCodeA = teamACode.trim().uppercase().ifBlank { cleanTeamA.take(3).uppercase() }
        val cleanCodeB = teamBCode.trim().uppercase().ifBlank { cleanTeamB.take(3).uppercase() }
        val cleanTossWinner = tossWinner.trim()
        if (cleanTeamA.isBlank() || cleanTeamB.isBlank()) {
            emitToast("Please enter both team names.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val initialSnapshot = CricketEngine.createInitialSnapshot(
                teamA = cleanTeamA,
                teamACode = cleanCodeA,
                teamB = cleanTeamB,
                teamBCode = cleanCodeB,
                tossWinner = cleanTossWinner,
                tossDecision = tossDecision,
                format = format,
                opener1 = opener1,
                opener2 = opener2,
                openingBowler = openingBowler,
                teamASquad = teamASquad,
                teamBSquad = teamBSquad,
                pitchCondition = pitchCondition,
                umpires = umpires,
                isSuperOver = isSuperOver,
                seriesName = seriesName,
                teamAColorHex = teamAColorHex,
                teamBColorHex = teamBColorHex
            )
            val result = repository.createMatch(
                title = title.trim(),
                format = format,
                venue = venue.trim().ifBlank { "Stadium" },
                teamA = cleanTeamA,
                teamACode = cleanCodeA,
                teamB = cleanTeamB,
                teamBCode = cleanCodeB,
                totalOvers = totalOvers,
                maxOversPerBowler = maxOversPerBowler,
                tossWinner = cleanTossWinner,
                tossDecision = tossDecision,
                initialSnapshot = initialSnapshot,
                streamUrl = streamUrl
            )
            _isBusy.value = false
            result.onSuccess { matchId ->
                lastCommittedOverride = null
                pendingSelectedMatchId = matchId
                _selectedMatchId.value = matchId
                _activeTab.value = AppTab.SCORE
                emitToast(
                    if (isSuperOver) "Super Over started — 1 over, 2 wickets!"
                    else "Match created — ready to score ball-by-ball!"
                )
            }.onFailure { e ->
                emitToast(e.localizedMessage ?: "Failed to create match.")
            }
        }
    }

    fun createTournament(
        name: String,
        format: MatchFormat,
        totalOvers: Int,
        maxOversPerBowler: Int,
        venue: String,
        drsPerTeam: Int,
        doubleRoundRobin: Boolean,
        teams: List<TournamentTeam>,
        tournamentType: TournamentType = TournamentType.LEAGUE,
        shuffleKnockout: Boolean = false
    ) {
        val cleanName = name.trim()
        val validTeams = teams.filter { it.name.isNotBlank() }
        if (cleanName.isBlank()) {
            emitToast("Please enter a tournament name.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val fixtures = if (validTeams.size >= 2) {
                TournamentCodec.generateInitialFixtures(
                    tournamentType = tournamentType,
                    teams = validTeams,
                    doubleRoundRobin = doubleRoundRobin,
                    shuffleKnockout = shuffleKnockout
                )
            } else {
                emptyList()
            }
            val tournament = CricketTournament(
                userId = currentUserId,
                name = cleanName,
                format = format.name,
                totalOvers = if (format == MatchFormat.TEST) 0L else totalOvers.coerceIn(1, 200).toLong(),
                maxOversPerBowler = if (format == MatchFormat.TEST) 0L else maxOversPerBowler.coerceIn(1, 100).toLong(),
                venue = venue.trim().ifBlank { "Stadium" },
                drsPerTeam = drsPerTeam.coerceIn(0, 10),
                doubleRoundRobin = if (tournamentType == TournamentType.LEAGUE) doubleRoundRobin else false,
                tournamentType = tournamentType.name,
                teams = validTeams,
                fixtures = fixtures,
                updatedAtMillis = System.currentTimeMillis()
            )
            val res = repository.saveTournament(tournament)
            _isBusy.value = false
            res.onSuccess {
                val typeTag = if (tournamentType == TournamentType.KNOCKOUT) "knockout matches" else "fixtures"
                val msg = if (fixtures.isNotEmpty()) {
                    "${tournamentType.label} \"$cleanName\" created with ${fixtures.size} $typeTag!"
                } else {
                    "${tournamentType.label} \"$cleanName\" created — add teams & matches anytime."
                }
                emitToast(msg)
            }.onFailure { e ->
                emitToast(e.localizedMessage ?: "Failed to create tournament.")
            }
        }
    }

    fun saveTournament(tournament: CricketTournament) {
        viewModelScope.launch {
            val res = repository.saveTournament(tournament)
            res.onSuccess {
                emitToast("Tournament updated.")
            }.onFailure { e ->
                emitToast(e.localizedMessage ?: "Failed to update tournament.")
            }
        }
    }

    fun deleteTournament(tournamentId: String) {
        viewModelScope.launch {
            val res = repository.deleteTournament(tournamentId)
            res.onSuccess {
                emitToast("Tournament deleted.")
            }.onFailure { e ->
                emitToast(e.localizedMessage ?: "Failed to delete tournament.")
            }
        }
    }

    fun startTournamentFixtureMatch(
        tournament: CricketTournament,
        fixture: TournamentFixture,
        tossWinner: String,
        tossDecision: TossDecision,
        opener1: String,
        opener2: String,
        openingBowler: String,
        pitchCondition: String = "Balanced Night Track",
        umpires: String = ""
    ) {
        val teamA = tournament.teamById(fixture.teamAId) ?: return
        val teamB = tournament.teamById(fixture.teamBId) ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val format = tournament.formatEnum
            val totalOvers = if (format == MatchFormat.TEST) 0 else tournament.totalOvers.toInt().coerceAtLeast(1)
            val maxBowler = if (format == MatchFormat.TEST) 0 else tournament.maxOversPerBowler.toInt().coerceAtLeast(1)
            val initialSnapshot = CricketEngine.createInitialSnapshot(
                teamA = teamA.name,
                teamACode = teamA.code,
                teamB = teamB.name,
                teamBCode = teamB.code,
                tossWinner = tossWinner.ifBlank { teamA.name },
                tossDecision = tossDecision,
                format = format,
                opener1 = opener1,
                opener2 = opener2,
                openingBowler = openingBowler,
                teamASquad = teamA.players,
                teamBSquad = teamB.players,
                pitchCondition = pitchCondition,
                umpires = umpires,
                seriesName = tournament.name,
                teamAColorHex = teamA.colorHex,
                teamBColorHex = teamB.colorHex
            ).let { snap ->
                snap.copy(
                    innings1 = snap.innings1.copy(
                        drsRemainingBatting = tournament.drsPerTeam.coerceIn(0, 10),
                        drsRemainingBowling = tournament.drsPerTeam.coerceIn(0, 10)
                    )
                )
            }
            val title = "${tournament.name} • M${fixture.matchNumber}: ${teamA.code} vs ${teamB.code}".take(120)
            val result = repository.createMatch(
                title = title,
                format = format,
                venue = tournament.venue.ifBlank { "Stadium" },
                teamA = teamA.name,
                teamACode = teamA.code,
                teamB = teamB.name,
                teamBCode = teamB.code,
                totalOvers = totalOvers,
                maxOversPerBowler = maxBowler,
                tossWinner = tossWinner.ifBlank { teamA.name },
                tossDecision = tossDecision,
                initialSnapshot = initialSnapshot,
                streamUrl = ""
            )
            result.onSuccess { matchId ->
                val updatedFixtures = tournament.fixtures.map {
                    if (it.id == fixture.id) it.copy(
                        teamAId = fixture.teamAId.ifBlank { it.teamAId },
                        teamBId = fixture.teamBId.ifBlank { it.teamBId },
                        matchId = matchId
                    ) else it
                }
                repository.saveTournament(tournament.copy(fixtures = updatedFixtures, updatedAtMillis = System.currentTimeMillis()))
                lastCommittedOverride = null
                pendingSelectedMatchId = matchId
                _selectedMatchId.value = matchId
                _activeTab.value = AppTab.SCORE
                emitToast("Match started: ${teamA.code} vs ${teamB.code}")
            }.onFailure { e ->
                emitToast(e.localizedMessage ?: "Failed to start fixture match.")
            }
            _isBusy.value = false
        }
    }

    fun startSuperOver(
        sourceMatch: CricketMatch,
        battingFirstTeam: String,
        opener1: String,
        opener2: String,
        openingBowler: String
    ) {
        val snap = sourceMatch.snapshot
        val cleanBattingFirst = battingFirstTeam.trim().ifBlank {
            snap.innings2?.battingTeam ?: sourceMatch.teamB
        }
        createNewMatch(
            title = CricketEngine.buildSuperOverTitle(sourceMatch.title),
            format = MatchFormat.CUSTOM,
            venue = sourceMatch.venue.ifBlank { "Stadium" },
            teamA = sourceMatch.teamA,
            teamACode = sourceMatch.teamACode,
            teamB = sourceMatch.teamB,
            teamBCode = sourceMatch.teamBCode,
            totalOvers = 1,
            maxOversPerBowler = 1,
            tossWinner = cleanBattingFirst,
            tossDecision = TossDecision.BAT,
            opener1 = opener1,
            opener2 = opener2,
            openingBowler = openingBowler,
            streamUrl = sourceMatch.streamUrl,
            teamASquad = snap.teamASquad,
            teamBSquad = snap.teamBSquad,
            pitchCondition = snap.pitchCondition,
            umpires = snap.umpires,
            isSuperOver = true
        )
    }

    fun recordDrsReview(byBattingTeam: Boolean, outcome: com.example.data.model.DrsOutcome) {
        viewModelScope.launch {
            scoringMutex.withLock {
                val match = currentActiveMatch() ?: return@withLock
                if (match.statusEnum != MatchStatus.LIVE || isCorruptedSnapshot(match)) return@withLock
                val updated = CricketEngine.recordDrsReview(match.snapshot, byBattingTeam, outcome)
                val ok = saveSnapshotLocked(match, updated, match.statusEnum, match.target.toInt(), match.resultText)
                if (ok) {
                    val team = if (byBattingTeam) updated.activeInnings.battingCode else updated.activeInnings.bowlingCode
                    val alert = MilestoneAlert(
                        title = "DRS REVIEW • $team",
                        body = outcome.label,
                        tag = "DRS"
                    )
                    dispatchAlerts(listOf(alert), appPreferences.value)
                }
            }
        }
    }

    fun recordDelivery(input: DeliveryInput) {
        viewModelScope.launch {
            scoringMutex.withLock {
                val match = currentActiveMatch() ?: run {
                    emitToast("Create or select a match first.")
                    return@withLock
                }
                if (match.statusEnum != MatchStatus.LIVE) {
                    emitToast("Match is currently ${match.statusEnum.label}.")
                    return@withLock
                }
                if (isCorruptedSnapshot(match)) return@withLock
                if (match.snapshot.needNewBowler) {
                    emitToast("Please select a bowler for the next over.")
                    return@withLock
                }

                val prefs = appPreferences.value
                val lang = prefs.commentaryLanguage
                val outcome = CricketEngine.applyDelivery(match, currentUserId, input, commentaryLanguage = lang)
                val startedVoice = prefs.ttsCommentary
                if (startedVoice) {
                    // Overlap AI voice synthesis with cloud/local save instead of waiting serially.
                    speaker.speak(outcome.ballEvent.commentary, lang)
                }
                val res = repository.saveScoreAndBall(
                    matchId = match.id,
                    snapshot = outcome.updatedSnapshot,
                    status = outcome.newStatus,
                    target = outcome.target,
                    resultText = outcome.resultText,
                    ballEvent = outcome.ballEvent
                )
                res.onSuccess {
                    recordCommittedOverride(match, outcome.updatedSnapshot, outcome.newStatus, outcome.target, outcome.resultText)
                    dispatchAlerts(outcome.alerts, prefs)
                    if (outcome.newStatus != MatchStatus.COMPLETED) {
                        val lbl = outcome.ballEvent.displayLabel
                        val msg = when {
                            outcome.ballEvent.wicket -> "Wicket recorded ($lbl)"
                            lbl == "4" -> "Four recorded"
                            lbl == "6" -> "Six recorded"
                            else -> "Ball recorded: $lbl"
                        }
                        _undoSnackbarEvents.tryEmit(msg)
                    }
                }.onFailure { e ->
                    if (startedVoice) speaker.stop()
                    emitToast(e.localizedMessage ?: "Failed to save delivery.")
                }
            }
        }
    }

    fun applyDlsTarget(revisedOvers: Int, revisedTarget: Int) {
        viewModelScope.launch {
            scoringMutex.withLock {
                val match = currentActiveMatch() ?: return@withLock
                if (match.statusEnum == MatchStatus.COMPLETED) {
                    emitToast("Completed match results are locked.")
                    return@withLock
                }
                if (isCorruptedSnapshot(match)) return@withLock
                val safeOvers = revisedOvers.coerceIn(1, 50)
                val safeTarget = revisedTarget.coerceAtLeast(1)
                val updatedSnap = match.snapshot.copy(
                    dlsAppliedTarget = safeTarget,
                    dlsRevisedOvers = safeOvers
                )
                val inn = updatedSnap.activeInnings
                val resultText = if (updatedSnap.activeInningsNumber == 2) {
                    val ballsLeft = (safeOvers * 6 - inn.legalBalls).coerceAtLeast(0)
                    val need = (safeTarget - inn.runs).coerceAtLeast(0)
                    "DLS • ${inn.battingCode} need $need off $ballsLeft balls"
                } else {
                    "DLS Target: $safeTarget ($safeOvers ov)"
                }
                val ok = saveSnapshotLocked(match, updatedSnap, match.statusEnum, safeTarget, resultText)
                if (ok) {
                    emitToast("DLS applied: Target $safeTarget in $safeOvers overs")
                }
            }
        }
    }

    fun editPastDelivery(ballSequence: Long, editedInput: DeliveryInput) {
        viewModelScope.launch {
            scoringMutex.withLock {
                val match = currentActiveMatch() ?: return@withLock
                if (match.statusEnum == MatchStatus.COMPLETED) {
                    emitToast("Completed match results are locked.")
                    return@withLock
                }
                if (isCorruptedSnapshot(match)) return@withLock
                val allBallsAsc = (activeMatchBallsState.value as? UiState.Success)?.data
                    ?.sortedBy { it.sequence }
                    .orEmpty()
                if (allBallsAsc.isEmpty()) {
                    emitToast("No ball log loaded to edit.")
                    return@withLock
                }
                _isBusy.value = true
                val outcome = com.example.domain.DlsAndSeries.replayMatchAfterBallEdit(
                    match = match,
                    userId = currentUserId,
                    allBallsAsc = allBallsAsc,
                    editedBallSequence = ballSequence,
                    editedInput = editedInput,
                    language = appPreferences.value.commentaryLanguage
                )
                if (outcome == null) {
                    _isBusy.value = false
                    emitToast("Could not replay that delivery.")
                    return@withLock
                }
                val res = repository.replaceMatchAndBalls(
                    matchId = match.id,
                    snapshot = outcome.updatedSnapshot,
                    status = outcome.newStatus,
                    target = outcome.target,
                    resultText = outcome.resultText,
                    updatedBalls = outcome.updatedBalls
                )
                _isBusy.value = false
                res.onSuccess {
                    recordCommittedOverride(match, outcome.updatedSnapshot, outcome.newStatus, outcome.target, outcome.resultText)
                    emitToast("Delivery updated & innings recalculated.")
                }.onFailure { e ->
                    emitToast(e.localizedMessage ?: "Failed to update delivery.")
                }
            }
        }
    }

    fun exportBackupJson(onResult: (String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val matches = (matchesState.value as? UiState.Success)?.data.orEmpty()
                val profile = (profileState.value as? UiState.Success)?.data
                val ballsByMatch = mutableMapOf<String, List<BallEvent>>()
                for (m in matches) {
                    ballsByMatch[m.id] = repository.fetchBallsForMatch(m.id)
                }
                val json = com.example.util.BackupManager.encodeBackup(profile, matches, ballsByMatch)
                onResult(json)
            } catch (e: Exception) {
                emitToast(e.localizedMessage ?: "Failed to prepare backup.")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val parsed = com.example.util.BackupManager.decodeBackup(rawJson).getOrElse { err ->
                    emitToast(err.localizedMessage ?: "Invalid backup file.")
                    return@launch
                }
                val res = repository.importBackupData(
                    matches = parsed.matches,
                    ballsByMatchId = parsed.ballsByMatchId,
                    profile = parsed.profile
                )
                res.onSuccess { count ->
                    emitToast("Restored $count match${if (count == 1) "" else "es"} from backup.")
                }.onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to restore backup.")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun undoLastBall() {
        viewModelScope.launch {
            scoringMutex.withLock {
                val match = currentActiveMatch() ?: return@withLock
                if (match.statusEnum == MatchStatus.COMPLETED) {
                    emitToast("Completed match results are locked.")
                    return@withLock
                }
                if (isCorruptedSnapshot(match)) return@withLock
                val restored = CricketEngine.undoLastBall(match.snapshot) ?: run {
                    emitToast("Nothing to undo.")
                    return@withLock
                }
                val sequenceToDelete = match.snapshot.nextSequence - 1L
                val inn = restored.activeInnings
                val restoredTarget = if (restored.activeInningsNumber == 2) match.target.toInt() else 0
                val resultText = if (restored.activeInningsNumber == 2 && restoredTarget > 0) {
                    val need = (restoredTarget - inn.runs).coerceAtLeast(0)
                    "${inn.battingCode} need $need runs"
                } else {
                    "1st Innings in progress"
                }
                val res = repository.undoScoreAndDeleteBall(
                    matchId = match.id,
                    restoredSnapshot = restored,
                    ballSequenceToDelete = sequenceToDelete,
                    status = MatchStatus.LIVE,
                    target = restoredTarget,
                    resultText = resultText
                )
                res.onSuccess {
                    recordCommittedOverride(match, restored, MatchStatus.LIVE, restoredTarget, resultText)
                    emitToast("Last ball undone.")
                }.onFailure { e ->
                    emitToast(e.localizedMessage ?: "Undo failed.")
                }
            }
        }
    }

    fun swapStrike() {
        viewModelScope.launch {
            scoringMutex.withLock {
                val match = currentActiveMatch() ?: return@withLock
                if (match.statusEnum != MatchStatus.LIVE || isCorruptedSnapshot(match)) return@withLock
                val updated = CricketEngine.swapStrike(match.snapshot)
                saveSnapshotLocked(match, updated, match.statusEnum, match.target.toInt(), match.resultText)
            }
        }
    }

    fun selectBowler(name: String) {
        viewModelScope.launch {
            scoringMutex.withLock {
                val match = currentActiveMatch() ?: return@withLock
                if (match.statusEnum != MatchStatus.LIVE || isCorruptedSnapshot(match)) return@withLock
                val updated = CricketEngine.selectBowler(match.snapshot, name, match.teamA)
                saveSnapshotLocked(match, updated, match.statusEnum, match.target.toInt(), match.resultText)
            }
        }
    }

    fun replaceBatter(isStriker: Boolean, newName: String) {
        viewModelScope.launch {
            scoringMutex.withLock {
                val match = currentActiveMatch() ?: return@withLock
                if (match.statusEnum != MatchStatus.LIVE || isCorruptedSnapshot(match)) return@withLock
                val updated = CricketEngine.replaceBatter(match.snapshot, isStriker, newName, match.teamA)
                saveSnapshotLocked(match, updated, match.statusEnum, match.target.toInt(), match.resultText)
            }
        }
    }

    fun updateSquads(
        teamASquad: List<String>,
        teamBSquad: List<String>,
        teamARenames: Map<String, String> = emptyMap(),
        teamBRenames: Map<String, String> = emptyMap()
    ) {
        viewModelScope.launch {
            scoringMutex.withLock {
                val match = currentActiveMatch() ?: return@withLock
                if (match.statusEnum == MatchStatus.COMPLETED) {
                    emitToast("Completed match squads are locked.")
                    return@withLock
                }
                if (isCorruptedSnapshot(match)) return@withLock
                val updated = CricketEngine.updateSquads(
                    match = match,
                    teamASquad = teamASquad,
                    teamBSquad = teamBSquad,
                    teamARenames = teamARenames,
                    teamBRenames = teamBRenames
                )
                val ok = saveSnapshotLocked(match, updated, match.statusEnum, match.target.toInt(), match.resultText)
                if (ok) {
                    emitToast("Squads updated.")
                }
            }
        }
    }

    fun declareOrEndInnings() {
        viewModelScope.launch {
            scoringMutex.withLock {
                val match = currentActiveMatch() ?: return@withLock
                if (match.statusEnum != MatchStatus.LIVE || isCorruptedSnapshot(match)) return@withLock
                val (snap, newStatus, targetAndText) = CricketEngine.declareOrEndInnings(match)
                val ok = saveSnapshotLocked(match, snap, newStatus, targetAndText.first, targetAndText.second)
                if (ok) {
                    val alert = MilestoneAlert(
                        title = if (newStatus == MatchStatus.COMPLETED) "MATCH RESULT" else "INNINGS BREAK",
                        body = targetAndText.second,
                        tag = if (newStatus == MatchStatus.COMPLETED) "RESULT" else "BREAK"
                    )
                    dispatchAlerts(listOf(alert), appPreferences.value)
                }
            }
        }
    }

    fun startSecondInnings(opener1: String, opener2: String, openingBowler: String) {
        viewModelScope.launch {
            scoringMutex.withLock {
                val match = currentActiveMatch() ?: return@withLock
                if (match.statusEnum != MatchStatus.INNINGS_BREAK) {
                    emitToast("2nd innings can only start during an innings break.")
                    return@withLock
                }
                if (isCorruptedSnapshot(match)) return@withLock
                val (snap, target) = CricketEngine.startSecondInnings(match, opener1, opener2, openingBowler)
                val needText = "${snap.innings2?.battingCode ?: ""} need $target to win"
                val ok = saveSnapshotLocked(match, snap, MatchStatus.LIVE, target, needText)
                if (ok) {
                    emitToast("2nd innings underway! Target: $target")
                }
            }
        }
    }

    fun updateStreamUrl(url: String) {
        val match = currentActiveMatch() ?: return
        viewModelScope.launch {
            val res = repository.updateStreamUrl(match.id, url)
            res.onSuccess {
                emitToast(if (url.isBlank()) "Stream URL cleared." else "Live stream URL connected.")
            }.onFailure { e ->
                emitToast(e.localizedMessage ?: "Failed to update stream URL.")
            }
        }
    }

    fun deleteMatch(matchId: String) {
        viewModelScope.launch {
            val res = repository.deleteMatch(matchId)
            res.onSuccess {
                if (lastCommittedOverride?.second?.id == matchId) lastCommittedOverride = null
                if (_selectedMatchId.value == matchId) _selectedMatchId.value = null
                emitToast("Match deleted.")
            }.onFailure { e ->
                emitToast(e.localizedMessage ?: "Delete failed.")
            }
        }
    }

    fun updateProfile(
        displayName: String,
        role: PlayerRole,
        battingStyle: BattingStyle,
        bowlingStyle: BowlingStyle,
        favoriteTeam: String
    ) {
        viewModelScope.launch {
            val res = repository.updateProfileDetails(displayName, role, battingStyle, bowlingStyle, favoriteTeam)
            res.onSuccess {
                emitToast("Profile saved.")
            }.onFailure { e ->
                emitToast(e.localizedMessage ?: "Failed to save profile.")
            }
        }
    }

    fun logPersonalStat(
        runs: Int,
        ballsFaced: Int,
        isOut: Boolean,
        fours: Int,
        sixes: Int,
        wickets: Int,
        ballsBowled: Int,
        runsConceded: Int
    ) {
        val current = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val res = repository.logPersonalPerformance(
                current = current,
                runs = runs,
                ballsFaced = ballsFaced,
                isOut = isOut,
                fours = fours,
                sixes = sixes,
                wickets = wickets,
                ballsBowled = ballsBowled,
                runsConceded = runsConceded
            )
            res.onSuccess {
                emitToast("Career stats updated!")
                if (runs >= 100 || runs >= 50 || wickets >= 5) {
                    dispatchAlerts(
                        listOf(
                            MilestoneAlert(
                                title = "Personal Milestone Logged!",
                                body = "Scored $runs($ballsFaced) • Took $wickets wkts for $runsConceded runs",
                                tag = "STATS"
                            )
                        ),
                        appPreferences.value
                    )
                }
            }.onFailure { e ->
                emitToast(e.localizedMessage ?: "Failed to log performance.")
            }
        }
    }

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { preferencesRepository.setTheme(theme) }
    }

    fun setNotifyWickets(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotifyWickets(enabled) }
    }

    fun setNotifyMilestones(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotifyMilestones(enabled) }
    }

    fun setNotifyBoundaries(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotifyBoundaries(enabled) }
    }

    fun setNotifyOvers(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotifyOvers(enabled) }
    }

    fun setTtsCommentary(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setTtsCommentary(enabled)
            if (enabled) speaker.warmUp() else speaker.stop()
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticsEnabled(enabled) }
    }

    fun setAppLanguage(language: AppLanguage, alsoSyncCommentary: Boolean = false) {
        viewModelScope.launch {
            preferencesRepository.setAppLanguage(language, alsoSyncCommentary)
            if (alsoSyncCommentary) {
                speaker.setLanguage(language)
            }
        }
    }

    fun setCommentaryLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesRepository.setCommentaryLanguage(language)
            speaker.setLanguage(language)
        }
    }

    fun sendTestNotification() {
        val posted = notifier.postAlert(
            MilestoneAlert(
                title = "WICKET! Test Alert • IND 142/4 (16.2)",
                body = "Notifications for wickets, 50s, 100s, and hat-tricks are active.",
                tag = "TEST",
                isWicket = true
            )
        )
        emitToast(
            if (posted) "Test wicket notification sent!"
            else "Enable notification permission in Android settings."
        )
    }

    fun speakCommentaryText(text: String) {
        speaker.onError = ::emitToast
        speaker.speak(text, appPreferences.value.commentaryLanguage)
    }

    private suspend fun saveSnapshotLocked(
        match: CricketMatch,
        snapshot: com.example.data.model.MatchSnapshot,
        status: MatchStatus,
        target: Int,
        resultText: String
    ): Boolean {
        val res = repository.saveScoreAndBall(
            matchId = match.id,
            snapshot = snapshot,
            status = status,
            target = target,
            resultText = resultText,
            ballEvent = null
        )
        return if (res.isSuccess) {
            recordCommittedOverride(match, snapshot, status, target, resultText)
            true
        } else {
            emitToast(res.exceptionOrNull()?.localizedMessage ?: "Failed to update match state.")
            false
        }
    }

    private fun dispatchAlerts(alerts: List<MilestoneAlert>, prefs: AppPreferences) {
        if (alerts.isEmpty()) return
        val top = alerts.first()
        _latestBannerAlert.value = top

        alerts.forEach { alert ->
            val shouldNotify = when {
                alert.isWicket -> prefs.notifyWickets
                alert.isBoundary -> prefs.notifyBoundaries
                alert.tag == "MAIDEN" -> prefs.notifyOvers
                else -> prefs.notifyMilestones
            }
            if (shouldNotify) {
                notifier.postAlert(alert)
            }
        }
    }

    private fun isCorruptedSnapshot(match: CricketMatch): Boolean {
        if (match.snapshot.decodeFailed) {
            emitToast("Match data could not be decoded safely. Scoring is paused to prevent data loss.")
            return true
        }
        return false
    }

    private fun emitToast(msg: String) {
        _snackbarMessage.tryEmit(msg)
    }

    private fun unwrapFirestoreError(error: Throwable): Throwable? {
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) return null
        return fsErr ?: error
    }

    override fun onCleared() {
        super.onCleared()
        speaker.shutdown()
    }

    companion object {
        private const val TAG = "CricketVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
