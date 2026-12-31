package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.BrainPuzzleRepository
import com.example.data.ChallengeDoc
import com.example.data.LocalPrefsStore
import com.example.data.authStateFlow
import com.example.data.completeEmailLinkSignIn
import com.example.data.findActivity
import com.example.data.signOutGoogle
import com.example.game.PuzzleMode
import com.example.ui.BottomTab
import com.example.ui.CloudBrainPuzzleViewModel
import com.example.ui.GuestBrainPuzzleViewModel
import com.example.ui.SoundHapticHelper
import com.example.ui.SubScreen
import com.example.ui.UnifiedSessionState
import com.example.ui.screens.AboutGameScreen
import com.example.ui.screens.AchievementsScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.AwardsScreen
import com.example.ui.screens.DailyWeeklyScreen
import com.example.ui.screens.GameplayScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.MainHomeScreen
import com.example.ui.screens.MeProfileScreen
import com.example.ui.screens.PrivacyRightsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SupportScreen
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueBright
import com.example.ui.theme.BrainPuzzleTheme
import com.example.ui.theme.CardSurface
import com.example.ui.theme.InkSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BrainPuzzleTheme {
                BrainPuzzleAppRoot()
            }
        }
    }
}

@Composable
private fun BrainPuzzleAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localPrefs = remember(context) { LocalPrefsStore(context) }
    val guestPrefs by localPrefs.guestProgressFlow.collectAsStateWithLifecycle(
        initialValue = com.example.data.GuestProgress()
    )
    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var guestSessionStarted by remember { mutableStateOf(false) }
    var guestInitialSubScreen by remember { mutableStateOf<SubScreen>(SubScreen.None) }

    LaunchedEffect(guestPrefs.guestActive) {
        if (guestPrefs.guestActive) {
            guestSessionStarted = true
        }
    }

    // Complete passwordless Email Sign-In Link automatically if opened via deep link
    LaunchedEffect(Unit) {
        val incomingLink = context.findActivity()?.intent?.data?.toString()
        if (!incomingLink.isNullOrBlank() && Firebase.auth.isSignInWithEmailLink(incomingLink)) {
            val savedEmail = localPrefs.getPendingEmailForLink()
            if (!savedEmail.isNullOrBlank()) {
                completeEmailLinkSignIn(
                    email = savedEmail,
                    emailLink = incomingLink,
                    localPrefs = localPrefs,
                    scope = scope,
                    onAuthSuccess = {},
                    onAuthError = {}
                )
            }
        }
    }

    val user = currentUser
    when {
        user != null -> {
            // Authenticated Firebase Session: keyed by UID so switching accounts tears down listeners cleanly
            key(user.uid) {
                AuthenticatedSessionHost(currentUserId = user.uid)
            }
        }

        guestSessionStarted -> {
            // Guest Session: local DataStore progress + read-only public leaderboard without login
            GuestSessionHost(
                initialSubScreen = guestInitialSubScreen,
                onExitGuestToAuth = {
                    scope.launch {
                        localPrefs.setGuestActive(false)
                        guestInitialSubScreen = SubScreen.None
                        guestSessionStarted = false
                    }
                }
            )
        }

        else -> {
            AuthScreen(
                onAuthSuccess = { /* authStateFlow updates automatically */ },
                onContinueAsGuest = {
                    scope.launch {
                        localPrefs.setGuestActive(true)
                        guestInitialSubScreen = SubScreen.None
                        guestSessionStarted = true
                    }
                },
                onViewLeaderboard = {
                    scope.launch {
                        localPrefs.setGuestActive(true)
                        guestInitialSubScreen = SubScreen.Leaderboard
                        guestSessionStarted = true
                    }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedSessionHost(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val soundHaptics = remember(context) { SoundHapticHelper(context) }

    val viewModel: CloudBrainPuzzleViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CloudBrainPuzzleViewModel(
                    repository = BrainPuzzleRepository(db),
                    localPrefs = LocalPrefsStore(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BrainPuzzleShell(
        state = state,
        soundHaptics = soundHaptics,
        onContinueGame = { viewModel.continueOrStartLevel() },
        onPlayClassic = { viewModel.startClassicLevel(it) },
        onPlayDaily = { key, display -> viewModel.startDailyChallenge(key, display) },
        onPlayWeekly = { viewModel.startWeeklyChallenge(it) },
        onClosePuzzle = { viewModel.closePuzzle() },
        onArrowTap = { arrowId -> viewModel.onArrowTapped(arrowId) },
        onUseHint = { viewModel.useHint() },
        onToggleGridGuide = { viewModel.toggleGridGuide() },
        onRestartPuzzle = { viewModel.restartCurrentPuzzle() },
        onContinueAfterOutOfHearts = { viewModel.continueAfterOutOfHearts() },
        onUpdateSettings = { s, v, a -> viewModel.updateSettings(s, v, a) },
        onRemoveAds = { viewModel.activateRemoveAds() },
        onUpdateDisplayName = { viewModel.updateDisplayName(it) },
        onRequestSignIn = { /* Already signed in */ },
        onSignOut = {
            signOutGoogle(credentialManager = credentialManager, scope = scope)
        },
        onClearBanner = { viewModel.clearBanner() },
        onAdminUpdateUser = { uid, lvl, score, banned -> viewModel.adminUpdateUser(uid, lvl, score, banned) },
        onAdminDeleteUser = { uid -> viewModel.adminDeleteUser(uid) },
        onAdminUpdateGuest = { gid, lvl, score, banned -> viewModel.adminUpdateGuest(gid, lvl, score, banned) },
        onAdminDeleteGuest = { gid -> viewModel.adminDeleteGuest(gid) },
        onAdminSaveChallenge = { id, title, type, dateKey, diff, size, seed, reward, active ->
            viewModel.adminSaveChallenge(id, title, type, dateKey, diff, size, seed, reward, active)
        },
        onAdminDeleteChallenge = { cid -> viewModel.adminDeleteChallenge(cid) },
        onAdminSaveAppConfig = { ads, hints, diff, weeklyOn, weeklyLbReset, title, body, active, maint ->
            viewModel.adminSaveAppConfig(ads, hints, diff, weeklyOn, weeklyLbReset, title, body, active, maint)
        },
        onAdminToggleAdsEnabled = { enabled ->
            viewModel.adminSetAdsEnabled(enabled)
        },
        onAdminToggleHintsEnabled = { enabled ->
            viewModel.adminSetHintsEnabled(enabled)
        },
        onAdminToggleWeeklyChallenges = { enabled ->
            viewModel.adminSetWeeklyChallengesEnabled(enabled)
        },
        onAdminToggleWeeklyLeaderboardReset = { enabled ->
            viewModel.adminSetWeeklyLeaderboardResetEnabled(enabled)
        },
        onAdminResetLeaderboardNow = {
            viewModel.adminResetLeaderboardNow()
        }
    )
}

@Composable
private fun GuestSessionHost(
    initialSubScreen: SubScreen = SubScreen.None,
    onExitGuestToAuth: () -> Unit
) {
    val context = LocalContext.current
    val soundHaptics = remember(context) { SoundHapticHelper(context) }

    val viewModel: GuestBrainPuzzleViewModel = viewModel(
        key = "guest_local_session",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                GuestBrainPuzzleViewModel(
                    localPrefs = LocalPrefsStore(app),
                    repository = BrainPuzzleRepository(db)
                )
            }
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BrainPuzzleShell(
        state = state,
        soundHaptics = soundHaptics,
        initialSubScreen = initialSubScreen,
        onContinueGame = { viewModel.continueOrStartLevel() },
        onPlayClassic = { viewModel.startClassicLevel(it) },
        onPlayDaily = { key, display -> viewModel.startDailyChallenge(key, display) },
        onPlayWeekly = { viewModel.startWeeklyChallenge(it) },
        onClosePuzzle = { viewModel.closePuzzle() },
        onArrowTap = { arrowId -> viewModel.onArrowTapped(arrowId) },
        onUseHint = { viewModel.useHint() },
        onToggleGridGuide = { viewModel.toggleGridGuide() },
        onRestartPuzzle = { viewModel.restartCurrentPuzzle() },
        onContinueAfterOutOfHearts = { viewModel.continueAfterOutOfHearts() },
        onUpdateSettings = { s, v, a -> viewModel.updateSettings(s, v, a) },
        onRemoveAds = { viewModel.activateRemoveAds() },
        onUpdateDisplayName = { viewModel.updateDisplayName(it) },
        onRequestSignIn = onExitGuestToAuth,
        onSignOut = onExitGuestToAuth,
        onClearBanner = { viewModel.clearBanner() },
        onAdminUpdateUser = { _, _, _, _ -> },
        onAdminDeleteUser = {},
        onAdminUpdateGuest = { _, _, _, _ -> },
        onAdminDeleteGuest = {},
        onAdminSaveChallenge = { _, _, _, _, _, _, _, _, _ -> },
        onAdminDeleteChallenge = {},
        onAdminSaveAppConfig = { _, _, _, _, _, _, _, _, _ -> },
        onAdminToggleAdsEnabled = {},
        onAdminToggleHintsEnabled = {},
        onAdminToggleWeeklyChallenges = {},
        onAdminToggleWeeklyLeaderboardReset = {},
        onAdminResetLeaderboardNow = {}
    )
}

@Composable
private fun BrainPuzzleShell(
    state: UnifiedSessionState,
    soundHaptics: SoundHapticHelper,
    initialSubScreen: SubScreen = SubScreen.None,
    onContinueGame: () -> Unit,
    onPlayClassic: (Int) -> Unit,
    onPlayDaily: (String, String) -> Unit,
    onPlayWeekly: (ChallengeDoc) -> Unit,
    onClosePuzzle: () -> Unit,
    onArrowTap: (Int) -> Boolean,
    onUseHint: () -> Unit,
    onToggleGridGuide: () -> Unit,
    onRestartPuzzle: () -> Unit,
    onContinueAfterOutOfHearts: () -> Unit,
    onUpdateSettings: (Boolean?, Boolean?, Boolean?) -> Unit,
    onRemoveAds: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onRequestSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onClearBanner: () -> Unit,
    onAdminUpdateUser: (String, Int, Long, Boolean) -> Unit,
    onAdminDeleteUser: (String) -> Unit,
    onAdminUpdateGuest: (String, Int, Long, Boolean) -> Unit,
    onAdminDeleteGuest: (String) -> Unit,
    onAdminSaveChallenge: (String?, String, String, String, String, Int, Long, Int, Boolean) -> Unit,
    onAdminDeleteChallenge: (String) -> Unit,
    onAdminSaveAppConfig: (Boolean, Boolean, String, Boolean, Boolean, String, String, Boolean, Boolean) -> Unit,
    onAdminToggleAdsEnabled: (Boolean) -> Unit,
    onAdminToggleHintsEnabled: (Boolean) -> Unit,
    onAdminToggleWeeklyChallenges: (Boolean) -> Unit,
    onAdminToggleWeeklyLeaderboardReset: (Boolean) -> Unit,
    onAdminResetLeaderboardNow: () -> Unit
) {
    val context = LocalContext.current
    var currentTab by remember { mutableStateOf(BottomTab.MAIN) }
    var subScreen by remember(initialSubScreen) { mutableStateOf(initialSubScreen) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Respect Auto-Lock toggle: keep screen awake while playing when Auto-Lock is OFF
    DisposableEffect(state.settings.autoLockEnabled) {
        val window = context.findActivity()?.window
        if (!state.settings.autoLockEnabled) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearBanner()
        }
    }

    val activePuzzle = state.activePuzzle
    val isInGameplay = activePuzzle != null && subScreen == SubScreen.Gameplay

    // BackHandler for all secondary/sub-screens
    BackHandler(enabled = subScreen != SubScreen.None) {
        if (subScreen == SubScreen.Gameplay) {
            onClosePuzzle()
        }
        subScreen = SubScreen.None
    }

    // Victory haptic/sound feedback trigger
    LaunchedEffect(activePuzzle?.isVictory) {
        if (activePuzzle?.isVictory == true) {
            soundHaptics.playVictory(state.settings.soundsEnabled, state.settings.vibrationEnabled)
        }
    }

    if (isInGameplay && activePuzzle != null) {
        val nextLevelNumber = when (val mode = activePuzzle.board.mode) {
            is PuzzleMode.ClassicLevel -> maxOf(state.currentLevel, mode.levelNumber + 1)
            else -> state.currentLevel
        }
        GameplayScreen(
            puzzleState = activePuzzle,
            hintsRemaining = state.hintsRemaining,
            hintsEnabled = state.appConfig.hintsEnabled,
            showAds = state.showAds,
            nextLevelNumber = nextLevelNumber,
            onBack = {
                onClosePuzzle()
                subScreen = SubScreen.None
            },
            onOpenSettings = {
                subScreen = SubScreen.Settings
            },
            onArrowTap = { arrowId ->
                val cleared = onArrowTap(arrowId)
                if (cleared) {
                    soundHaptics.playSlideOut(state.settings.soundsEnabled, state.settings.vibrationEnabled)
                } else {
                    soundHaptics.playBlocked(state.settings.soundsEnabled, state.settings.vibrationEnabled)
                }
            },
            onHintClick = onUseHint,
            onToggleGridGuide = onToggleGridGuide,
            onRestart = onRestartPuzzle,
            onContinueAfterOutOfHearts = onContinueAfterOutOfHearts,
            onNextLevel = {
                onPlayClassic(nextLevelNumber)
            }
        )
        return
    }

    val showBottomBar = subScreen !is SubScreen.Support && subScreen !is SubScreen.AdminPanel

    Scaffold(
        containerColor = Color.White,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = CardSurface,
                    tonalElevation = 2.dp
                ) {
                    NavigationBarItem(
                        selected = currentTab == BottomTab.MAIN && subScreen == SubScreen.None,
                        onClick = {
                            currentTab = BottomTab.MAIN
                            subScreen = SubScreen.None
                        },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == BottomTab.MAIN) Icons.Rounded.Home else Icons.Outlined.Home,
                                contentDescription = "Main"
                            )
                        },
                        label = {
                            Text(
                                text = "Main",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = BrandBlue,
                            selectedTextColor = BrandBlue,
                            unselectedIconColor = InkSecondary,
                            unselectedTextColor = InkSecondary,
                            indicatorColor = Color.Transparent
                        ),
                        modifier = Modifier.testTag("nav_tab_main")
                    )
                    NavigationBarItem(
                        selected = currentTab == BottomTab.DAILY && subScreen == SubScreen.None,
                        onClick = {
                            currentTab = BottomTab.DAILY
                            subScreen = SubScreen.None
                        },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == BottomTab.DAILY) Icons.Rounded.CalendarMonth else Icons.Outlined.CalendarToday,
                                contentDescription = "Daily"
                            )
                        },
                        label = {
                            Text(
                                text = "Daily",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = BrandBlue,
                            selectedTextColor = BrandBlue,
                            unselectedIconColor = InkSecondary,
                            unselectedTextColor = InkSecondary,
                            indicatorColor = Color.Transparent
                        ),
                        modifier = Modifier.testTag("nav_tab_daily")
                    )
                    NavigationBarItem(
                        selected = currentTab == BottomTab.ME && subScreen == SubScreen.None,
                        onClick = {
                            currentTab = BottomTab.ME
                            subScreen = SubScreen.None
                        },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == BottomTab.ME) Icons.Rounded.Person else Icons.Outlined.Person,
                                contentDescription = "Me"
                            )
                        },
                        label = {
                            Text(
                                text = "Me",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = BrandBlue,
                            selectedTextColor = BrandBlue,
                            unselectedIconColor = InkSecondary,
                            unselectedTextColor = InkSecondary,
                            indicatorColor = Color.Transparent
                        ),
                        modifier = Modifier.testTag("nav_tab_me")
                    )
                }
            }
        }
    ) { innerPadding ->
        val isFullBleedTop = (subScreen == SubScreen.None && currentTab == BottomTab.DAILY) ||
            subScreen == SubScreen.Support
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(if (!isFullBleedTop) Modifier.statusBarsPadding() else Modifier)
                .then(if (!showBottomBar && subScreen != SubScreen.Support) Modifier.navigationBarsPadding() else Modifier)
        ) {
            when (subScreen) {
                SubScreen.None -> {
                    when (currentTab) {
                        BottomTab.MAIN -> MainHomeScreen(
                            state = state,
                            onPlayDaily = { dateKey, displayDate ->
                                onPlayDaily(dateKey, displayDate)
                                subScreen = SubScreen.Gameplay
                            },
                            onPlayChallenge = { challenge ->
                                onPlayWeekly(challenge)
                                subScreen = SubScreen.Gameplay
                            },
                            onOpenChallengesTab = {
                                currentTab = BottomTab.DAILY
                                subScreen = SubScreen.None
                            },
                            onContinueGame = {
                                onContinueGame()
                                subScreen = SubScreen.Gameplay
                            },
                            onPlayNewGame = {
                                onPlayClassic(state.currentLevel)
                                subScreen = SubScreen.Gameplay
                            },
                            onOpenLeaderboard = {
                                subScreen = SubScreen.Leaderboard
                            }
                        )

                        BottomTab.DAILY -> DailyWeeklyScreen(
                            state = state,
                            onPlayDaily = { dateKey, displayDate ->
                                onPlayDaily(dateKey, displayDate)
                                subScreen = SubScreen.Gameplay
                            },
                            onPlayWeekly = { challenge ->
                                onPlayWeekly(challenge)
                                subScreen = SubScreen.Gameplay
                            },
                            onRequestSignIn = onRequestSignIn
                        )

                        BottomTab.ME -> MeProfileScreen(
                            state = state,
                            onOpenAwards = { subScreen = SubScreen.Awards },
                            onOpenAchievements = { subScreen = SubScreen.Achievements },
                            onOpenLeaderboard = { subScreen = SubScreen.Leaderboard },
                            onOpenSettings = { subScreen = SubScreen.Settings },
                            onOpenSupport = { subScreen = SubScreen.Support },
                            onOpenAbout = { subScreen = SubScreen.About },
                            onOpenPrivacy = { subScreen = SubScreen.Privacy },
                            onRemoveAds = onRemoveAds,
                            onOpenAdminPanel = { subScreen = SubScreen.AdminPanel },
                            onUpdateDisplayName = onUpdateDisplayName,
                            onRequestSignIn = onRequestSignIn,
                            onSignOut = onSignOut
                        )
                    }
                }

                SubScreen.Leaderboard -> LeaderboardScreen(
                    state = state,
                    onBack = { subScreen = SubScreen.None },
                    onRequestSignIn = onRequestSignIn
                )

                SubScreen.Awards -> AwardsScreen(
                    state = state,
                    onBack = { subScreen = SubScreen.None }
                )

                SubScreen.Achievements -> AchievementsScreen(
                    state = state,
                    onBack = { subScreen = SubScreen.None }
                )

                SubScreen.Settings -> SettingsScreen(
                    state = state,
                    onBack = {
                        subScreen = if (state.activePuzzle != null) SubScreen.Gameplay else SubScreen.None
                    },
                    onToggleSounds = { onUpdateSettings(it, null, null) },
                    onToggleVibration = { onUpdateSettings(null, it, null) },
                    onToggleAutoLock = { onUpdateSettings(null, null, it) }
                )

                SubScreen.Support -> SupportScreen(
                    onBack = { subScreen = SubScreen.None }
                )

                SubScreen.About -> AboutGameScreen(
                    onBack = { subScreen = SubScreen.None }
                )

                SubScreen.Privacy -> PrivacyRightsScreen(
                    onBack = { subScreen = SubScreen.None }
                )

                SubScreen.AdminPanel -> AdminPanelScreen(
                    state = state,
                    onBack = { subScreen = SubScreen.None },
                    onUpdateUser = onAdminUpdateUser,
                    onDeleteUser = onAdminDeleteUser,
                    onUpdateGuest = onAdminUpdateGuest,
                    onDeleteGuest = onAdminDeleteGuest,
                    onSaveChallenge = onAdminSaveChallenge,
                    onDeleteChallenge = onAdminDeleteChallenge,
                    onSaveAppConfig = onAdminSaveAppConfig,
                    onToggleAdsEnabled = onAdminToggleAdsEnabled,
                    onToggleHintsEnabled = onAdminToggleHintsEnabled,
                    onToggleWeeklyChallenges = onAdminToggleWeeklyChallenges,
                    onToggleWeeklyLeaderboardReset = onAdminToggleWeeklyLeaderboardReset,
                    onResetLeaderboardNow = onAdminResetLeaderboardNow
                )

                SubScreen.Gameplay -> {
                    // Handled above when activePuzzle != null
                }
            }
        }
    }
}
