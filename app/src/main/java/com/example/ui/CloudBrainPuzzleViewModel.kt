package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppConfigDoc
import com.example.data.BrainPuzzleRepository
import com.example.data.ChallengeDoc
import com.example.data.GameCatalog
import com.example.data.GuestPlayerDoc
import com.example.data.LeaderboardEntry
import com.example.data.LocalPrefsStore
import com.example.data.UserProfile
import com.example.game.ArrowPuzzleEngine
import com.example.game.DifficultyTier
import com.example.game.PuzzleBoard
import com.example.game.PuzzleMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class CloudBrainPuzzleViewModel(
    private val repository: BrainPuzzleRepository,
    private val localPrefs: LocalPrefsStore,
    private val currentUserId: String
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(false)
    private val _activePuzzle = MutableStateFlow<ActivePuzzleState?>(null)
    private val _pausedClassicPuzzle = MutableStateFlow<ActivePuzzleState?>(null)
    private val _statusBanner = MutableStateFlow<String?>(null)

    private val profileFlow: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            unwrapAndLog("observeUserProfile", error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeLeaderboard(currentUserId)
            .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
            .catch { error ->
                val msg = unwrapAndLog("observeLeaderboard", error)
                emit(UiState.Error(msg))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val challengesFlow: StateFlow<List<ChallengeDoc>> =
        repository.observeActiveChallenges(currentUserId)
            .catch { error ->
                unwrapAndLog("observeActiveChallenges", error)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val appConfigFlow: StateFlow<AppConfigDoc> =
        repository.observeAppConfig(currentUserId)
            .catch { error ->
                unwrapAndLog("observeAppConfig", error)
                emit(AppConfigDoc())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppConfigDoc())

    private val adminUsersState: StateFlow<UiState<List<UserProfile>>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(UiState.Success(emptyList()))
            else repository.observeAllUsersAdmin(currentUserId)
                .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
                .catch { error ->
                    val msg = unwrapAndLog("observeAllUsersAdmin", error)
                    emit(UiState.Error(msg))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val adminGuestPlayersState: StateFlow<UiState<List<GuestPlayerDoc>>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(UiState.Success(emptyList()))
            else repository.observeAllGuestPlayersAdmin(currentUserId)
                .map<List<GuestPlayerDoc>, UiState<List<GuestPlayerDoc>>> { UiState.Success(it) }
                .catch { error ->
                    val msg = unwrapAndLog("observeAllGuestPlayersAdmin", error)
                    emit(UiState.Error(msg))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val adminChallengesState: StateFlow<UiState<List<ChallengeDoc>>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) flowOf(UiState.Success(emptyList()))
            else repository.observeAllChallengesAdmin(currentUserId)
                .map<List<ChallengeDoc>, UiState<List<ChallengeDoc>>> { UiState.Success(it) }
                .catch { error ->
                    val msg = unwrapAndLog("observeAllChallengesAdmin", error)
                    emit(UiState.Error(msg))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private data class CoreFlows(
        val profile: UserProfile?,
        val leaderboard: UiState<List<LeaderboardEntry>>,
        val challenges: List<ChallengeDoc>,
        val config: AppConfigDoc,
        val isAdmin: Boolean
    )

    private data class AdminFlows(
        val users: UiState<List<UserProfile>>,
        val guests: UiState<List<GuestPlayerDoc>>,
        val challenges: UiState<List<ChallengeDoc>>
    )

    private val coreCombined = combine(
        profileFlow,
        leaderboardState,
        challengesFlow,
        appConfigFlow,
        _isAdmin
    ) { profile, lb, challenges, config, admin ->
        CoreFlows(profile, lb, challenges, config, admin)
    }

    private val adminCombined = combine(
        adminUsersState,
        adminGuestPlayersState,
        adminChallengesState
    ) { users, guests, chals ->
        AdminFlows(users, guests, chals)
    }

    private data class OverlayFlows(
        val activePuzzle: ActivePuzzleState?,
        val pausedClassicPuzzle: ActivePuzzleState?,
        val banner: String?
    )

    private val overlayCombined = combine(
        _activePuzzle,
        _pausedClassicPuzzle,
        _statusBanner
    ) { active, pausedClassic, banner ->
        OverlayFlows(active, pausedClassic, banner)
    }

    val uiState: StateFlow<UnifiedSessionState> = combine(
        coreCombined,
        localPrefs.settingsFlow,
        adminCombined,
        overlayCombined
    ) { core, settings, admin, overlay ->
        val p = core.profile
        val mergedChallenges = GameCatalog.mergeWithSingleDefaultWeekly(
            core.challenges,
            weeklyEnabled = core.config.weeklyChallengesEnabled
        )
        val mergedAdminChallenges = when (val c = admin.challenges) {
            is UiState.Success -> UiState.Success(
                GameCatalog.mergeWithSingleDefaultWeekly(c.data, weeklyEnabled = true)
            )
            else -> c
        }
        val adjustedLeaderboard = when (val lb = core.leaderboard) {
            is UiState.Success -> UiState.Success(
                GameCatalog.applyWeeklyReset(
                    entries = lb.data,
                    weeklyResetEnabled = core.config.weeklyLeaderboardResetEnabled
                )
            )
            else -> lb
        }
        UnifiedSessionState(
            isGuest = false,
            isAdmin = core.isAdmin,
            userId = currentUserId,
            displayName = p?.displayName ?: "Player",
            email = p?.email,
            phoneNumber = p?.phoneNumber,
            avatarColorIndex = p?.avatarColorIndex ?: 0,
            currentLevel = (p?.currentLevel ?: 1).coerceAtLeast(1),
            totalScore = p?.totalScore ?: 0L,
            puzzlesSolved = p?.puzzlesSolved ?: 0,
            hintsRemaining = p?.hintsRemaining ?: 5,
            completedDailyDates = p?.completedDailyDates ?: emptyList(),
            completedWeeklyIds = p?.completedWeeklyIds ?: emptyList(),
            unlockedAchievements = p?.unlockedAchievements ?: emptyList(),
            banned = p?.banned ?: false,
            adsRemoved = p?.adsRemoved ?: false,
            settings = settings,
            appConfig = core.config,
            leaderboard = adjustedLeaderboard,
            activeChallenges = mergedChallenges,
            adminUsers = admin.users,
            adminGuestPlayers = admin.guests,
            adminChallenges = mergedAdminChallenges,
            activePuzzle = overlay.activePuzzle,
            pausedClassicPuzzle = overlay.pausedClassicPuzzle,
            statusBanner = overlay.banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = UnifiedSessionState(userId = currentUserId)
    )

    init {
        viewModelScope.launch {
            val guestSnapshot = localPrefs.getGuestSnapshot()
            val shouldMerge = guestSnapshot.guestActive || guestSnapshot.puzzlesSolved > 0
            val initResult = repository.ensureUserInitialized(if (shouldMerge) guestSnapshot else null)
            if (initResult.isSuccess && shouldMerge) {
                localPrefs.clearGuestProgressAfterUpgrade()
                if (guestSnapshot.puzzlesSolved > 0) {
                    showBanner("Guest progress synced to your Google account!")
                }
            }
            _isAdmin.value = repository.checkIsAdmin(currentUserId)
        }
    }

    private fun unwrapAndLog(source: String, error: Throwable): String {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Stream error in $source", root)
        return root.message ?: "Unable to sync with Firestore"
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    private fun showBanner(message: String) {
        _statusBanner.value = message
    }

    // --- GAMEPLAY CONTROLS ---

    fun continueOrStartLevel() {
        val pausedClassic = _pausedClassicPuzzle.value
        if (pausedClassic != null && !pausedClassic.isVictory) {
            _activePuzzle.value = pausedClassic
            return
        }
        val existing = _activePuzzle.value
        if (existing != null && existing.board.mode is PuzzleMode.ClassicLevel && !existing.isVictory) {
            return
        }
        startClassicLevel(uiState.value.currentLevel)
    }

    fun startClassicLevel(level: Int = uiState.value.currentLevel) {
        val difficultyOverride = DifficultyTier.fromAdminControl(uiState.value.appConfig.gameDifficulty)
        val board = ArrowPuzzleEngine.generateClassicLevel(level, difficultyOverride)
        _pausedClassicPuzzle.value = null
        openBoard(board)
    }

    fun startDailyChallenge(dateKey: String, displayDate: String) {
        preserveActiveClassicIfNeeded()
        val custom = uiState.value.activeChallenges.firstOrNull {
            it.challengeType == "DAILY" && it.dateKey == dateKey
        }
        val difficultyOverride = DifficultyTier.fromAdminControl(uiState.value.appConfig.gameDifficulty)
        val board = ArrowPuzzleEngine.generateDailyChallenge(
            dateKey = dateKey,
            displayDate = displayDate,
            customGridSize = custom?.gridSize,
            customSeed = custom?.seed,
            customDifficulty = custom?.let { DifficultyTier.fromRaw(it.difficulty) },
            rewardPoints = custom?.rewardPoints ?: 250,
            levelNumber = uiState.value.currentLevel,
            difficultyOverride = difficultyOverride
        )
        openBoard(board)
    }

    fun startWeeklyChallenge(challenge: ChallengeDoc) {
        preserveActiveClassicIfNeeded()
        val board = ArrowPuzzleEngine.generateWeeklyChallenge(
            challengeId = challenge.id.ifBlank { challenge.dateKey },
            title = challenge.title,
            gridSize = challenge.gridSize,
            seed = challenge.seed,
            difficulty = DifficultyTier.fromRaw(challenge.difficulty),
            rewardPoints = challenge.rewardPoints
        )
        openBoard(board)
    }

    private fun preserveActiveClassicIfNeeded() {
        val current = _activePuzzle.value
        if (current != null && current.board.mode is PuzzleMode.ClassicLevel && !current.isVictory) {
            _pausedClassicPuzzle.value = current
        }
    }

    private fun openBoard(board: PuzzleBoard) {
        _activePuzzle.value = ActivePuzzleState(
            board = board,
            remainingArrows = board.arrows
        )
    }

    fun closePuzzle() {
        val current = _activePuzzle.value ?: return
        if (current.board.mode is PuzzleMode.ClassicLevel) {
            _pausedClassicPuzzle.value = if (current.isVictory) null else current
        }
        _activePuzzle.value = null
    }

    fun restartCurrentPuzzle() {
        val current = _activePuzzle.value ?: return
        _activePuzzle.value = ActivePuzzleState(
            board = current.board,
            remainingArrows = current.board.arrows,
            gridGuideEnabled = current.gridGuideEnabled
        )
    }

    fun continueAfterOutOfHearts() {
        if (!uiState.value.showAds) return
        _activePuzzle.update { state ->
            state?.copy(heartsRemaining = 1, isOutOfHearts = false, blockedAttempt = null)
        }
    }

    fun toggleGridGuide() {
        _activePuzzle.update { state ->
            state?.copy(gridGuideEnabled = !state.gridGuideEnabled)
        }
    }

    fun useHint() {
        if (!uiState.value.appConfig.hintsEnabled) return
        val state = _activePuzzle.value ?: return
        if (state.isVictory || state.isOutOfHearts) return
        val hintId = ArrowPuzzleEngine.findHintArrowId(
            state.remainingArrows,
            state.board.rows,
            state.board.cols
        ) ?: return

        val currentHints = uiState.value.hintsRemaining
        if (currentHints <= 0) {
            // Reward hint refill for smooth uninterrupted play
            viewModelScope.launch {
                repository.updateHintsRemaining(currentUserId, 3)
            }
            showBanner("Bonus +3 hints added!")
        } else {
            viewModelScope.launch {
                repository.updateHintsRemaining(currentUserId, currentHints - 1)
            }
        }
        _activePuzzle.update { it?.copy(hintedArrowId = hintId) }
    }

    /**
     * Processes a tap on arrow [arrowId]. Returns true if clear (slide out), false if blocked.
     */
    fun onArrowTapped(arrowId: Int): Boolean {
        val current = _activePuzzle.value ?: return false
        if (current.isVictory || current.isOutOfHearts) return false
        val tapped = current.remainingArrows.firstOrNull { it.id == arrowId } ?: return false

        val clear = ArrowPuzzleEngine.isPathClear(
            tapped,
            current.remainingArrows,
            current.board.rows,
            current.board.cols
        )

        if (clear) {
            val nextRemaining = current.remainingArrows.filterNot { it.id == arrowId }
            val nextMoves = current.movesCount + 1
            val won = nextRemaining.isEmpty()
            val earned = if (won) computeEarnedPoints(current.board, current.heartsRemaining) else 0

            _activePuzzle.value = current.copy(
                remainingArrows = nextRemaining,
                flyingArrows = current.flyingArrows.filterNot { it.id == arrowId } + tapped,
                blockedAttempt = null,
                hintedArrowId = if (current.hintedArrowId == arrowId) null else current.hintedArrowId,
                movesCount = nextMoves,
                isVictory = won,
                earnedPoints = earned
            )

            viewModelScope.launch {
                delay(460L)
                _activePuzzle.update { s ->
                    s?.copy(flyingArrows = s.flyingArrows.filterNot { it.id == arrowId })
                }
            }

            if (won) {
                persistVictory(current.board, earned)
            }
            return true
        } else {
            val blockingCell = ArrowPuzzleEngine.findBlockingCell(
                tapped,
                current.remainingArrows,
                current.board.rows,
                current.board.cols
            )
            val nextHearts = ArrowPuzzleEngine.nextHeartsAfterCrash(
                currentHearts = current.heartsRemaining,
                arrowId = arrowId,
                previousMistakeArrowIds = current.mistakeArrowIds
            )
            val nextTrigger = current.redFlashTrigger + 1
            _activePuzzle.value = current.copy(
                blockedAttempt = BlockedAttemptState(
                    arrowId = arrowId,
                    blockingCell = blockingCell,
                    triggerCount = nextTrigger
                ),
                mistakeArrowIds = current.mistakeArrowIds + arrowId,
                redFlashTrigger = nextTrigger,
                heartsRemaining = nextHearts,
                isOutOfHearts = nextHearts == 0
            )
            viewModelScope.launch {
                delay(420L)
                _activePuzzle.update { s ->
                    if (s?.blockedAttempt?.triggerCount == nextTrigger) {
                        s.copy(blockedAttempt = null)
                    } else s
                }
            }
            return false
        }
    }

    private fun computeEarnedPoints(board: PuzzleBoard, heartsLeft: Int): Int {
        val base = when (val mode = board.mode) {
            is PuzzleMode.ClassicLevel -> board.difficulty.basePoints + (mode.levelNumber * 5).coerceAtMost(200)
            is PuzzleMode.DailyChallenge -> mode.rewardPoints
            is PuzzleMode.WeeklyChallenge -> mode.rewardPoints
        }
        return base + (heartsLeft * 25)
    }

    private fun persistVictory(board: PuzzleBoard, pointsEarned: Int) {
        val profile = profileFlow.value ?: return
        viewModelScope.launch {
            val nextLevel = when (val mode = board.mode) {
                is PuzzleMode.ClassicLevel -> maxOf(profile.currentLevel, mode.levelNumber + 1)
                else -> profile.currentLevel
            }
            val dailyDate = (board.mode as? PuzzleMode.DailyChallenge)?.dateKey
            val weeklyId = (board.mode as? PuzzleMode.WeeklyChallenge)?.challengeId
            val bonusHint = if (profile.hintsRemaining < 20) profile.hintsRemaining + 1 else profile.hintsRemaining

            repository.recordPuzzleCompletion(
                current = profile,
                newLevel = nextLevel,
                pointsEarned = pointsEarned,
                completedDailyDate = dailyDate,
                completedWeeklyId = weeklyId,
                hintsAfter = bonusHint,
                weeklyLeaderboardResetEnabled = appConfigFlow.value.weeklyLeaderboardResetEnabled
            )
        }
    }

    // --- SETTINGS & PROFILE ---

    fun updateSettings(
        sounds: Boolean? = null,
        vibration: Boolean? = null,
        autoLock: Boolean? = null
    ) {
        viewModelScope.launch {
            localPrefs.updateSettings(sounds, vibration, autoLock)
        }
    }

    fun activateRemoveAds() {
        viewModelScope.launch {
            val res = repository.setAdsRemoved(currentUserId, true)
            if (res.isSuccess) showBanner("Ads removed! Enjoy ad-free puzzling.")
            else showBanner(res.exceptionOrNull()?.localizedMessage ?: "Failed to update ad preference")
        }
    }

    fun updateDisplayName(newName: String) {
        val profile = profileFlow.value ?: return
        viewModelScope.launch {
            val res = repository.updateDisplayName(profile, newName)
            if (res.isSuccess) showBanner("Player name updated")
            else showBanner(res.exceptionOrNull()?.localizedMessage ?: "Failed to update name")
        }
    }

    // --- ADMIN PANEL ACTIONS ---

    fun adminUpdateUser(targetUserId: String, level: Int, score: Long, banned: Boolean) {
        viewModelScope.launch {
            val res = repository.adminUpdateUserStats(targetUserId, level, score, banned)
            showBanner(
                if (res.isSuccess) "Player record updated"
                else res.exceptionOrNull()?.localizedMessage ?: "Admin update failed"
            )
        }
    }

    fun adminDeleteUser(targetUserId: String) {
        viewModelScope.launch {
            val res = repository.adminDeleteUser(targetUserId)
            showBanner(
                if (res.isSuccess) "User account removed from Firestore"
                else res.exceptionOrNull()?.localizedMessage ?: "Delete failed"
            )
        }
    }

    fun adminUpdateGuest(guestId: String, level: Int, score: Long, banned: Boolean) {
        viewModelScope.launch {
            val res = repository.adminUpdateGuestPlayer(guestId, level, score, banned)
            showBanner(
                if (res.isSuccess) "Guest player updated"
                else res.exceptionOrNull()?.localizedMessage ?: "Guest update failed"
            )
        }
    }

    fun adminDeleteGuest(guestId: String) {
        viewModelScope.launch {
            val res = repository.adminDeleteGuestPlayer(guestId)
            showBanner(
                if (res.isSuccess) "Guest record removed from Firestore"
                else res.exceptionOrNull()?.localizedMessage ?: "Guest delete failed"
            )
        }
    }

    fun adminSaveChallenge(
        existingId: String?,
        title: String,
        challengeType: String,
        dateKey: String,
        difficulty: String,
        gridSize: Int,
        seed: Long,
        rewardPoints: Int,
        active: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.adminSaveChallenge(
                existingId, title, challengeType, dateKey, difficulty, gridSize, seed, rewardPoints, active
            )
            showBanner(
                if (res.isSuccess) "Challenge saved live to Firestore!"
                else res.exceptionOrNull()?.localizedMessage ?: "Could not save challenge"
            )
        }
    }

    fun adminDeleteChallenge(challengeId: String) {
        viewModelScope.launch {
            val res = repository.adminDeleteChallenge(challengeId)
            showBanner(
                if (res.isSuccess) "Challenge deleted"
                else res.exceptionOrNull()?.localizedMessage ?: "Could not delete challenge"
            )
        }
    }

    fun adminSetAdsEnabled(enabled: Boolean) {
        val current = uiState.value.appConfig
        viewModelScope.launch {
            val res = repository.adminUpdateAppConfig(
                adsEnabled = enabled,
                hintsEnabled = current.hintsEnabled,
                gameDifficulty = current.gameDifficulty,
                weeklyChallengesEnabled = current.weeklyChallengesEnabled,
                weeklyLeaderboardResetEnabled = current.weeklyLeaderboardResetEnabled,
                announcementTitle = current.announcementTitle,
                announcementBody = current.announcementBody,
                announcementActive = current.announcementActive,
                maintenanceMode = current.maintenanceMode
            )
            showBanner(
                if (res.isSuccess) {
                    if (enabled) "AdMob turned ON · Continue button enabled."
                    else "AdMob turned OFF · Continue button hidden."
                } else res.exceptionOrNull()?.localizedMessage ?: "Failed to toggle AdMob"
            )
        }
    }

    fun adminSetHintsEnabled(enabled: Boolean) {
        val current = uiState.value.appConfig
        viewModelScope.launch {
            val res = repository.adminUpdateAppConfig(
                adsEnabled = current.adsEnabled,
                hintsEnabled = enabled,
                gameDifficulty = current.gameDifficulty,
                weeklyChallengesEnabled = current.weeklyChallengesEnabled,
                weeklyLeaderboardResetEnabled = current.weeklyLeaderboardResetEnabled,
                announcementTitle = current.announcementTitle,
                announcementBody = current.announcementBody,
                announcementActive = current.announcementActive,
                maintenanceMode = current.maintenanceMode
            )
            showBanner(
                if (res.isSuccess) {
                    if (enabled) "Hints button turned ON for all players!"
                    else "Hints button turned OFF for all players."
                } else res.exceptionOrNull()?.localizedMessage ?: "Failed to toggle Hints button"
            )
        }
    }

    fun adminSetWeeklyChallengesEnabled(enabled: Boolean) {
        val current = uiState.value.appConfig
        viewModelScope.launch {
            val res = repository.adminUpdateAppConfig(
                adsEnabled = current.adsEnabled,
                hintsEnabled = current.hintsEnabled,
                gameDifficulty = current.gameDifficulty,
                weeklyChallengesEnabled = enabled,
                weeklyLeaderboardResetEnabled = current.weeklyLeaderboardResetEnabled,
                announcementTitle = current.announcementTitle,
                announcementBody = current.announcementBody,
                announcementActive = current.announcementActive,
                maintenanceMode = current.maintenanceMode
            )
            showBanner(
                if (res.isSuccess) {
                    if (enabled) "Weekly Challenge turned ON for all players!"
                    else "Weekly Challenge turned OFF for all players."
                } else res.exceptionOrNull()?.localizedMessage ?: "Failed to toggle Weekly Challenge"
            )
        }
    }

    fun adminSetWeeklyLeaderboardResetEnabled(enabled: Boolean) {
        val current = uiState.value.appConfig
        viewModelScope.launch {
            val res = repository.adminUpdateAppConfig(
                adsEnabled = current.adsEnabled,
                hintsEnabled = current.hintsEnabled,
                gameDifficulty = current.gameDifficulty,
                weeklyChallengesEnabled = current.weeklyChallengesEnabled,
                weeklyLeaderboardResetEnabled = enabled,
                announcementTitle = current.announcementTitle,
                announcementBody = current.announcementBody,
                announcementActive = current.announcementActive,
                maintenanceMode = current.maintenanceMode
            )
            showBanner(
                if (res.isSuccess) {
                    if (enabled) "Weekly Leaderboard Reset ON · Scores reset to 0 every Monday."
                    else "Weekly Leaderboard Reset OFF · Scores stay saved."
                } else res.exceptionOrNull()?.localizedMessage ?: "Failed to toggle Weekly Leaderboard Reset"
            )
        }
    }

    fun adminResetLeaderboardNow() {
        viewModelScope.launch {
            val res = repository.adminResetLeaderboardToZero()
            showBanner(
                if (res.isSuccess) {
                    val count = res.getOrDefault(0)
                    "Leaderboard reset to 0 for $count player${if (count == 1) "" else "s"}!"
                } else res.exceptionOrNull()?.localizedMessage ?: "Failed to reset leaderboard"
            )
        }
    }

    fun adminSaveAppConfig(
        adsEnabled: Boolean,
        hintsEnabled: Boolean,
        gameDifficulty: String,
        weeklyChallengesEnabled: Boolean,
        weeklyLeaderboardResetEnabled: Boolean,
        announcementTitle: String,
        announcementBody: String,
        announcementActive: Boolean,
        maintenanceMode: Boolean
    ) {
        viewModelScope.launch {
            val res = repository.adminUpdateAppConfig(
                adsEnabled = adsEnabled,
                hintsEnabled = hintsEnabled,
                gameDifficulty = gameDifficulty,
                weeklyChallengesEnabled = weeklyChallengesEnabled,
                weeklyLeaderboardResetEnabled = weeklyLeaderboardResetEnabled,
                announcementTitle = announcementTitle,
                announcementBody = announcementBody,
                announcementActive = announcementActive,
                maintenanceMode = maintenanceMode
            )
            showBanner(
                if (res.isSuccess) "Game control & app settings updated live!"
                else res.exceptionOrNull()?.localizedMessage ?: "Failed to save settings"
            )
        }
    }

    private companion object {
        const val TAG = "CloudBrainPuzzleVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
