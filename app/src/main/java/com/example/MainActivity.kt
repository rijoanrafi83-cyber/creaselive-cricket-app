package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SportsCricket
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppPreferences
import com.example.data.CommentarySpeaker
import com.example.data.CricketNotifier
import com.example.data.CricketRepository
import com.example.data.LocalGuestRepository
import com.example.data.UserPreferencesRepository
import com.example.data.configureAppCheck
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOutUser
import com.example.ui.components.InternationalRulesDialog
import com.example.ui.components.NewMatchDialog
import com.example.ui.localization.AppLanguage
import com.example.ui.localization.LocalAppStrings
import com.example.ui.localization.stringsFor
import com.example.ui.screens.CommentaryScreen
import com.example.ui.screens.LiveScoreScreen
import com.example.ui.screens.MatchesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StreamScreen
import com.example.ui.theme.BroadcastGold
import com.example.ui.theme.CreaseLiveTheme
import com.example.ui.theme.SeamCrimson
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.CricketViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefsRepo = remember(context) { UserPreferencesRepository(context) }
            val prefs by prefsRepo.preferences.collectAsStateWithLifecycle(initialValue = AppPreferences())
            val localizedStrings = remember(prefs.appLanguage) { stringsFor(prefs.appLanguage) }
            val layoutDirection = if (prefs.appLanguage == AppLanguage.URDU) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(
                LocalAppStrings provides localizedStrings,
                LocalLayoutDirection provides layoutDirection
            ) {
                CreaseLiveTheme(themePreference = prefs.themePreference) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        AppContent(prefsRepo = prefsRepo, prefs = prefs)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppContent(
    prefsRepo: UserPreferencesRepository,
    prefs: AppPreferences
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val guestRepo = remember(context) { LocalGuestRepository(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showSyncOfferDialog by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val inGuestMode = user == null && prefs.guestMode

    if (user == null && !prefs.isLoaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator()
        }
    } else if (user == null && !inGuestMode) {
        AuthScreen(
            selectedLanguage = prefs.appLanguage,
            onSelectLanguage = { lang ->
                scope.launch { prefsRepo.setAppLanguage(lang, alsoSyncCommentary = true) }
            },
            onAuthSuccess = {
                val signedIn = Firebase.auth.currentUser
                currentUser = signedIn
                scope.launch {
                    prefsRepo.setGuestMode(false)
                    if (signedIn != null && guestRepo.hasGuestDataAsync()) {
                        showSyncOfferDialog = true
                    }
                }
            },
            onContinueAsGuest = {
                scope.launch { prefsRepo.setGuestMode(true) }
            }
        )
    } else {
        val sessionKey = user?.uid ?: LocalGuestRepository.GUEST_USER_ID
        val sessionDisplayName = user?.displayName
            ?: if (prefs.appLanguage == AppLanguage.BENGALI) "গেস্ট প্লেয়ার" else "Guest Player"
        key(sessionKey) {
            AuthenticatedAppShell(
                currentUserId = sessionKey,
                userEmail = user?.email,
                defaultDisplayName = sessionDisplayName,
                isGuest = user == null,
                guestRepo = guestRepo,
                prefsRepo = prefsRepo,
                onSignedInFromGuest = {
                    currentUser = Firebase.auth.currentUser
                    scope.launch {
                        prefsRepo.setGuestMode(false)
                        if (guestRepo.hasGuestDataAsync()) {
                            showSyncOfferDialog = true
                        }
                    }
                },
                onExitGuestToAuth = {
                    scope.launch { prefsRepo.setGuestMode(false) }
                }
            )
        }
    }

    if (showSyncOfferDialog && currentUser != null) {
        val strings = LocalAppStrings.current
        AlertDialog(
            onDismissRequest = { showSyncOfferDialog = false },
            title = { Text(strings.guestSyncOfferTitle, style = MaterialTheme.typography.headlineSmall) },
            text = { Text(strings.guestSyncOfferBody) },
            dismissButton = {
                TextButton(onClick = { showSyncOfferDialog = false }) { Text(strings.skip) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSyncOfferDialog = false
                        val dbId = context.getString(R.string.firestore_database_id)
                        val cloudRepo = CricketRepository(FirebaseFirestore.getInstance(dbId))
                        val (gMatches, gBalls) = guestRepo.snapshotGuestMatchesAndBalls()
                        val gProfile = guestRepo.snapshotGuestProfile()
                        scope.launch {
                            val res = cloudRepo.importGuestMatches(gMatches, gBalls, gProfile)
                            res.onSuccess { summary ->
                                guestRepo.clearGuestMatchesAfterSync(
                                    syncedMatchIds = summary.syncedMatchIds,
                                    clearProfileStats = summary.profileSynced
                                )
                                val msg = if (summary.failedCount > 0) {
                                    "Synced ${summary.syncedMatchIds.size} matches (${summary.failedCount} failed — retry later)."
                                } else {
                                    "Guest data synced to cloud!"
                                }
                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                            }.onFailure { e ->
                                android.widget.Toast.makeText(
                                    context,
                                    e.localizedMessage ?: "Cloud sync failed. Your local guest data is safe.",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                ) {
                    Text(strings.syncToCloud)
                }
            }
        )
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    userEmail: String?,
    defaultDisplayName: String,
    isGuest: Boolean,
    guestRepo: LocalGuestRepository,
    prefsRepo: UserPreferencesRepository,
    onSignedInFromGuest: () -> Unit,
    onExitGuestToAuth: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: CricketViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val dataSource = if (isGuest) {
                    guestRepo
                } else {
                    val dbId = app.getString(R.string.firestore_database_id)
                    CricketRepository(FirebaseFirestore.getInstance(dbId))
                }
                CricketViewModel(
                    repository = dataSource,
                    preferencesRepository = prefsRepo,
                    notifier = CricketNotifier(app),
                    speaker = CommentarySpeaker(app),
                    currentUserId = currentUserId,
                    defaultDisplayName = defaultDisplayName
                )
            }
        }
    )

    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val selectedMatchId by viewModel.selectedMatchId.collectAsStateWithLifecycle()
    val matchesState by viewModel.matchesState.collectAsStateWithLifecycle()
    val tournamentsState by viewModel.tournamentsState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val ballsState by viewModel.activeMatchBallsState.collectAsStateWithLifecycle()
    val prefs by viewModel.appPreferences.collectAsStateWithLifecycle()
    val bannerAlert by viewModel.latestBannerAlert.collectAsStateWithLifecycle()

    val activeMatch = remember(matchesState, selectedMatchId) {
        val list = (matchesState as? UiState.Success)?.data ?: emptyList()
        list.firstOrNull { it.id == selectedMatchId } ?: list.firstOrNull()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.undoSnackbarEvents.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val res = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = "UNDO",
                duration = androidx.compose.material3.SnackbarDuration.Short
            )
            if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                viewModel.undoLastBall()
            }
        }
    }

    LaunchedEffect(bannerAlert) {
        if (bannerAlert != null) {
            delay(4200)
            viewModel.dismissBannerAlert()
        }
    }

    val triggerInAppGoogleSignIn: () -> Unit = {
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onSignedInFromGuest,
            onAuthError = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            scope = scope
        )
    }

    var showNewMatchDialog by remember { mutableStateOf(false) }
    var showRulesDialog by remember { mutableStateOf(false) }

    fun tabLabel(tab: AppTab): String = when (tab) {
        AppTab.MATCHES -> strings.tabMatches
        AppTab.SCORE -> strings.tabScore
        AppTab.COMMENTARY -> strings.tabFeed
        AppTab.STREAM -> strings.tabStream
        AppTab.PROFILE -> strings.tabProfile
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val label = tabLabel(tab)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val label = tabLabel(tab)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (activeTab) {
                        AppTab.MATCHES -> MatchesScreen(
                            matchesState = matchesState,
                            tournamentsState = tournamentsState,
                            selectedMatchId = selectedMatchId,
                            isGuestMode = isGuest,
                            onSignInWithGoogle = triggerInAppGoogleSignIn,
                            onSelectMatch = { id -> viewModel.selectMatch(id, navigateToScore = true) },
                            onNewMatchClick = { showNewMatchDialog = true },
                            onDeleteMatch = viewModel::deleteMatch,
                            onOpenRules = { showRulesDialog = true },
                            onCreateTournament = viewModel::createTournament,
                            onSaveTournament = viewModel::saveTournament,
                            onDeleteTournament = viewModel::deleteTournament,
                            onStartFixtureMatch = viewModel::startTournamentFixtureMatch
                        )

                        AppTab.SCORE -> LiveScoreScreen(
                            match = activeMatch,
                            ttsEnabled = prefs.ttsCommentary,
                            hapticsEnabled = prefs.hapticsEnabled,
                            commentaryLanguage = prefs.commentaryLanguage,
                            onSelectCommentaryLanguage = viewModel::setCommentaryLanguage,
                            onToggleTts = { viewModel.setTtsCommentary(!prefs.ttsCommentary) },
                            onRecordDelivery = viewModel::recordDelivery,
                            onRecordDrsReview = viewModel::recordDrsReview,
                            onUndo = viewModel::undoLastBall,
                            onSwapStrike = viewModel::swapStrike,
                            onSelectBowler = viewModel::selectBowler,
                            onReplaceBatter = viewModel::replaceBatter,
                            onDeclareOrEndInnings = viewModel::declareOrEndInnings,
                            onStartSecondInnings = viewModel::startSecondInnings,
                            onStartSuperOver = viewModel::startSuperOver,
                            onUpdateSquads = viewModel::updateSquads,
                            onApplyDlsTarget = viewModel::applyDlsTarget,
                            onNewMatchClick = { showNewMatchDialog = true }
                        )

                        AppTab.COMMENTARY -> CommentaryScreen(
                            match = activeMatch,
                            ballsState = ballsState,
                            onSpeakCommentary = viewModel::speakCommentaryText,
                            onEditDelivery = viewModel::editPastDelivery
                        )

                        AppTab.STREAM -> StreamScreen(
                            match = activeMatch,
                            ballsState = ballsState,
                            ttsEnabled = prefs.ttsCommentary,
                            onToggleTts = { viewModel.setTtsCommentary(!prefs.ttsCommentary) },
                            onUpdateStreamUrl = viewModel::updateStreamUrl
                        )

                        AppTab.PROFILE -> ProfileScreen(
                            email = userEmail,
                            isGuestMode = isGuest,
                            profileState = profileState,
                            preferences = prefs,
                            onUpdateProfile = viewModel::updateProfile,
                            onLogStat = viewModel::logPersonalStat,
                            onSetTheme = viewModel::setTheme,
                            onSetAppLanguage = { lang -> viewModel.setAppLanguage(lang, alsoSyncCommentary = false) },
                            onSetCommentaryLanguage = viewModel::setCommentaryLanguage,
                            onSetNotifyWickets = viewModel::setNotifyWickets,
                            onSetNotifyMilestones = viewModel::setNotifyMilestones,
                            onSetNotifyBoundaries = viewModel::setNotifyBoundaries,
                            onSetNotifyOvers = viewModel::setNotifyOvers,
                            onSetHaptics = viewModel::setHapticsEnabled,
                            onSendTestAlert = viewModel::sendTestNotification,
                            onOpenRules = { showRulesDialog = true },
                            onSignInWithGoogle = triggerInAppGoogleSignIn,
                            onSignOut = {
                                if (isGuest) {
                                    onExitGuestToAuth()
                                } else {
                                    signOutUser(credentialManager, scope)
                                }
                            },
                            onExportBackup = viewModel::exportBackupJson,
                            onImportBackup = viewModel::importBackupJson
                        )
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = bannerAlert != null,
                        enter = slideInVertically { -it } + fadeIn(),
                        exit = slideOutVertically { -it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(16.dp)
                    ) {
                        bannerAlert?.let { alert ->
                            Surface(
                                color = if (alert.isWicket) SeamCrimson else BroadcastGold,
                                shape = RoundedCornerShape(16.dp),
                                shadowElevation = 8.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val fg = if (alert.isWicket) Color.White else Color(0xFF1F1300)
                                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                                    androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                                        Text(alert.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = fg)
                                        Text(alert.body, style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.9f))
                                    }
                                    IconButton(onClick = viewModel::dismissBannerAlert) {
                                        Icon(Icons.Rounded.Close, contentDescription = strings.close, tint = fg)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewMatchDialog) {
        NewMatchDialog(
            onDismiss = { showNewMatchDialog = false },
            onCreate = { title, format, venue, tA, cA, tB, cB, overs, maxB, tossW, tossD, o1, o2, bw, url, sqA, sqB, pitch, umpires, seriesName, colorA, colorB ->
                showNewMatchDialog = false
                viewModel.createNewMatch(
                    title = title,
                    format = format,
                    venue = venue,
                    teamA = tA,
                    teamACode = cA,
                    teamB = tB,
                    teamBCode = cB,
                    totalOvers = overs,
                    maxOversPerBowler = maxB,
                    tossWinner = tossW,
                    tossDecision = tossD,
                    opener1 = o1,
                    opener2 = o2,
                    openingBowler = bw,
                    streamUrl = url,
                    teamASquad = sqA,
                    teamBSquad = sqB,
                    pitchCondition = pitch,
                    umpires = umpires,
                    seriesName = seriesName,
                    teamAColorHex = colorA,
                    teamBColorHex = colorB
                )
            }
        )
    }

    if (showRulesDialog) {
        InternationalRulesDialog(onDismiss = { showRulesDialog = false })
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.MATCHES -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    AppTab.SCORE -> if (selected) Icons.Rounded.SportsCricket else Icons.Outlined.SportsCricket
    AppTab.COMMENTARY -> if (selected) Icons.Rounded.Forum else Icons.Outlined.Forum
    AppTab.STREAM -> if (selected) Icons.Rounded.Tv else Icons.Outlined.Tv
    AppTab.PROFILE -> if (selected) Icons.Rounded.Person else Icons.Outlined.Person
}
