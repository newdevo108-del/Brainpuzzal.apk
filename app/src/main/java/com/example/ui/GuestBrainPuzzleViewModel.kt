package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppConfigDoc
import com.example.data.BrainPuzzleRepository
import com.example.data.ChallengeDoc
import com.example.data.GameCatalog
import com.example.data.LeaderboardEntry
import com.example.data.LocalPrefsStore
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
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Guest Mode ViewModel backed locally by DataStore Preferences, plus read-only public
 * leaderboard observation and non-PII /guest_players sync so Admins see Guest players live.
 */
class GuestBrainPuzzleViewModel(
    private val localPrefs: LocalPrefsStore,
    private val repository: BrainPuzzleRepository
) : ViewModel() {

    private val _activePuzzle = MutableStateFlow<ActivePuzzleState?>(null)
    private val _pausedClassicPuzzle = MutableStateFlow<ActivePuzzleState?>(null)
    private val _statusBanner = MutableStateFlow<String?>(null)

    private val publicLeaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observePublicLeaderboard()
            .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w("GuestBrainPuzzleVM", "Public leaderboard observation error", firestoreError ?: error)
                emit(UiState.Success(emptyList()))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val publicConfigFlow: StateFlow<AppConfigDoc> =
        repository.observePublicAppConfig()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppConfigDoc())

    private val publicChallengesFlow: StateFlow<List<ChallengeDoc>> =
        repository.observePublicActiveChallenges()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private data class PublicSyncState(
        val leaderboard: UiState<List<LeaderboardEntry>>,
        val config: AppConfigDoc,
        val challenges: List<ChallengeDoc>
    )

    private val publicSyncFlow = combine(
        publicLeaderboardState,
        publicConfigFlow,
        publicChallengesFlow
    ) { lb, cfg, chals -> PublicSyncState(lb, cfg, chals) }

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
        localPrefs.guestProgressFlow,
        localPrefs.settingsFlow,
        publicSyncFlow,
        overlayCombined
    ) { guest, settings, pub, overlay ->
        val resolvedId = guest.guestId.ifBlank { "guest_local" }
        val resolvedName = guest.displayName.ifBlank { "Guest" }
        val lbState = pub.leaderboard

        val mergedLeaderboard: UiState<List<LeaderboardEntry>> = when (lbState) {
            is UiState.Success -> {
                val guestEntry = LeaderboardEntry(
                    id = resolvedId,
                    userId = resolvedId,
                    displayName = resolvedName,
                    avatarColorIndex = guest.avatarColorIndex,
                    currentLevel = guest.currentLevel,
                    totalScore = guest.totalScore,
                    puzzlesSolved = guest.puzzlesSolved,
                    visible = true,
                    updatedAt = com.google.firebase.Timestamp.now()
                )
                val combined = GameCatalog.applyWeeklyReset(
                    entries = lbState.data + guestEntry,
                    weeklyResetEnabled = pub.config.weeklyLeaderboardResetEnabled
                )
                UiState.Success(combined)
            }
            else -> lbState
        }

        val mergedChallenges = GameCatalog.mergeWithSingleDefaultWeekly(
            pub.challenges,
            weeklyEnabled = pub.config.weeklyChallengesEnabled
        )

        UnifiedSessionState(
            isGuest = true,
            isAdmin = false,
            userId = resolvedId,
            displayName = resolvedName,
            email = null,
            phoneNumber = null,
            avatarColorIndex = guest.avatarColorIndex,
            currentLevel = guest.currentLevel,
            totalScore = guest.totalScore,
            puzzlesSolved = guest.puzzlesSolved,
            hintsRemaining = guest.hintsRemaining,
            completedDailyDates = guest.completedDailyDates,
            completedWeeklyIds = guest.completedWeeklyIds,
            unlockedAchievements = guest.unlockedAchievements,
            banned = false,
            adsRemoved = guest.adsRemoved,
            settings = settings,
            appConfig = pub.config,
            leaderboard = mergedLeaderboard,
            activeChallenges = mergedChallenges,
            activePuzzle = overlay.activePuzzle,
            pausedClassicPuzzle = overlay.pausedClassicPuzzle,
            statusBanner = overlay.banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UnifiedSessionState(isGuest = true, displayName = "Guest")
    )

    init {
        viewModelScope.launch {
            val ensured = localPrefs.ensureGuestIdentity()
            repository.syncGuestPlayer(ensured)
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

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
        _activePuzzle.value = ActivePuzzleState(board = board, remainingArrows = board.arrows)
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
        _activePuzzle.value = ActivePuzzleState(board = board, remainingArrows = board.arrows)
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
        _activePuzzle.value = ActivePuzzleState(board = board, remainingArrows = board.arrows)
    }

    private fun preserveActiveClassicIfNeeded() {
        val current = _activePuzzle.value
        if (current != null && current.board.mode is PuzzleMode.ClassicLevel && !current.isVictory) {
            _pausedClassicPuzzle.value = current
        }
    }

    fun closePuzzle() {
        // Save unfinished Classic puzzles for "Continue"; never attach Daily/Weekly challenges to Continue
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
        _activePuzzle.update { it?.copy(heartsRemaining = 1, isOutOfHearts = false, blockedAttempt = null) }
    }

    fun toggleGridGuide() {
        _activePuzzle.update { it?.copy(gridGuideEnabled = !it.gridGuideEnabled) }
    }

    fun useHint() {
        if (!uiState.value.appConfig.hintsEnabled) return
        val state = _activePuzzle.value ?: return
        if (state.isVictory || state.isOutOfHearts) return
        val hintId = ArrowPuzzleEngine.findHintArrowId(
            state.remainingArrows, state.board.rows, state.board.cols
        ) ?: return
        viewModelScope.launch {
            val snap = localPrefs.ensureGuestIdentity()
            val nextHints = if (snap.hintsRemaining <= 0) 3 else snap.hintsRemaining - 1
            localPrefs.saveGuestProgress(snap.copy(hintsRemaining = nextHints))
        }
        _activePuzzle.update { it?.copy(hintedArrowId = hintId) }
    }

    fun onArrowTapped(arrowId: Int): Boolean {
        val current = _activePuzzle.value ?: return false
        if (current.isVictory || current.isOutOfHearts) return false
        val tapped = current.remainingArrows.firstOrNull { it.id == arrowId } ?: return false

        val clear = ArrowPuzzleEngine.isPathClear(
            tapped, current.remainingArrows, current.board.rows, current.board.cols
        )
        if (clear) {
            val nextRemaining = current.remainingArrows.filterNot { it.id == arrowId }
            val won = nextRemaining.isEmpty()
            val earned = if (won) computeEarnedPoints(current.board, current.heartsRemaining) else 0
            _activePuzzle.value = current.copy(
                remainingArrows = nextRemaining,
                flyingArrows = current.flyingArrows.filterNot { it.id == arrowId } + tapped,
                blockedAttempt = null,
                hintedArrowId = if (current.hintedArrowId == arrowId) null else current.hintedArrowId,
                movesCount = current.movesCount + 1,
                isVictory = won,
                earnedPoints = earned
            )
            viewModelScope.launch {
                delay(460L)
                _activePuzzle.update { s ->
                    s?.copy(flyingArrows = s.flyingArrows.filterNot { it.id == arrowId })
                }
            }
            if (won) persistGuestVictory(current.board, earned)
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

    private fun persistGuestVictory(board: PuzzleBoard, earned: Int) {
        viewModelScope.launch {
            val snap = localPrefs.ensureGuestIdentity()
            val nextLevel = when (val mode = board.mode) {
                is PuzzleMode.ClassicLevel -> maxOf(snap.currentLevel, mode.levelNumber + 1)
                else -> snap.currentLevel
            }
            val nextScore = snap.totalScore + earned
            val nextSolved = snap.puzzlesSolved + 1
            val dailyDate = (board.mode as? PuzzleMode.DailyChallenge)?.dateKey
            val weeklyId = (board.mode as? PuzzleMode.WeeklyChallenge)?.challengeId
            val dailyList = if (dailyDate != null) (snap.completedDailyDates + dailyDate).distinct() else snap.completedDailyDates
            val weeklyList = if (weeklyId != null) (snap.completedWeeklyIds + weeklyId).distinct() else snap.completedWeeklyIds
            val ach = BrainPuzzleRepository.computeUnlockedAchievements(
                nextLevel, nextSolved, dailyList.size, weeklyList.size, nextScore,
                snap.unlockedAchievements
            )
            val updated = snap.copy(
                guestActive = true,
                currentLevel = nextLevel,
                totalScore = nextScore,
                puzzlesSolved = nextSolved,
                hintsRemaining = (snap.hintsRemaining + 1).coerceAtMost(20),
                completedDailyDates = dailyList,
                completedWeeklyIds = weeklyList,
                unlockedAchievements = ach
            )
            localPrefs.saveGuestProgress(updated)
            repository.syncGuestPlayer(updated)
        }
    }

    fun updateDisplayName(newName: String) {
        viewModelScope.launch {
            val updated = localPrefs.updateGuestDisplayName(newName)
            repository.syncGuestPlayer(updated)
            _statusBanner.value = "Guest name updated to ${updated.displayName}"
        }
    }

    fun updateSettings(sounds: Boolean? = null, vibration: Boolean? = null, autoLock: Boolean? = null) {
        viewModelScope.launch {
            localPrefs.updateSettings(sounds, vibration, autoLock)
        }
    }

    fun activateRemoveAds() {
        viewModelScope.launch {
            val snap = localPrefs.ensureGuestIdentity()
            localPrefs.saveGuestProgress(snap.copy(adsRemoved = true))
            _statusBanner.value = "Ad-free mode activated on this device!"
        }
    }
}
