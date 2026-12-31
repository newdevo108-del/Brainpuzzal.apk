package com.example.ui

import com.example.data.AppConfigDoc
import com.example.data.ChallengeDoc
import com.example.data.GuestPlayerDoc
import com.example.data.LeaderboardEntry
import com.example.data.PlayerSettings
import com.example.data.UserProfile
import com.example.game.ArrowPiece
import com.example.game.GridCell
import com.example.game.PuzzleBoard

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class BottomTab {
    MAIN,
    DAILY,
    ME
}

sealed interface SubScreen {
    data object None : SubScreen
    data object Gameplay : SubScreen
    data object Leaderboard : SubScreen
    data object Awards : SubScreen
    data object Achievements : SubScreen
    data object Settings : SubScreen
    data object Support : SubScreen
    data object About : SubScreen
    data object Privacy : SubScreen
    data object AdminPanel : SubScreen
}

data class BlockedAttemptState(
    val arrowId: Int,
    val blockingCell: GridCell?,
    val triggerCount: Int
)

data class ActivePuzzleState(
    val board: PuzzleBoard,
    val remainingArrows: List<ArrowPiece>,
    val flyingArrows: List<ArrowPiece> = emptyList(),
    val blockedAttempt: BlockedAttemptState? = null,
    val mistakeArrowIds: Set<Int> = emptySet(),
    val redFlashTrigger: Int = 0,
    val hintedArrowId: Int? = null,
    val movesCount: Int = 0,
    val heartsRemaining: Int = 3,
    val gridGuideEnabled: Boolean = false,
    val isVictory: Boolean = false,
    val isOutOfHearts: Boolean = false,
    val earnedPoints: Int = 0
)

data class UnifiedSessionState(
    val isGuest: Boolean = false,
    val isAdmin: Boolean = false,
    val userId: String = "",
    val displayName: String = "Player",
    val email: String? = null,
    val phoneNumber: String? = null,
    val avatarColorIndex: Int = 0,
    val currentLevel: Int = 1,
    val totalScore: Long = 0L,
    val puzzlesSolved: Int = 0,
    val hintsRemaining: Int = 5,
    val completedDailyDates: List<String> = emptyList(),
    val completedWeeklyIds: List<String> = emptyList(),
    val unlockedAchievements: List<String> = emptyList(),
    val banned: Boolean = false,
    val adsRemoved: Boolean = false,
    val settings: PlayerSettings = PlayerSettings(),
    val appConfig: AppConfigDoc = AppConfigDoc(),
    val leaderboard: UiState<List<LeaderboardEntry>> = UiState.Loading,
    val activeChallenges: List<ChallengeDoc> = emptyList(),
    val adminUsers: UiState<List<UserProfile>> = UiState.Loading,
    val adminGuestPlayers: UiState<List<GuestPlayerDoc>> = UiState.Loading,
    val adminChallenges: UiState<List<ChallengeDoc>> = UiState.Loading,
    val activePuzzle: ActivePuzzleState? = null,
    val pausedClassicPuzzle: ActivePuzzleState? = null,
    val statusBanner: String? = null
) {
    val showAds: Boolean get() = appConfig.adsEnabled && !adsRemoved
    val hasPausedClassicPuzzle: Boolean
        get() = pausedClassicPuzzle != null && !pausedClassicPuzzle.isVictory
}
