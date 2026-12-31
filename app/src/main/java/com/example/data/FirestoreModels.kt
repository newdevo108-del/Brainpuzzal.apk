package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val email: String? = null,
    val phoneNumber: String? = null,
    val currentLevel: Int = 1,
    val totalScore: Long = 0L,
    val puzzlesSolved: Int = 0,
    val hintsRemaining: Int = 5,
    val avatarColorIndex: Int = 0,
    val completedDailyDates: List<String> = emptyList(),
    val completedWeeklyIds: List<String> = emptyList(),
    val unlockedAchievements: List<String> = emptyList(),
    val banned: Boolean = false,
    val adsRemoved: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GuestPlayerDoc(
    @DocumentId val id: String = "",
    val guestId: String = "",
    val displayName: String = "Guest",
    val avatarColorIndex: Int = 0,
    val currentLevel: Int = 1,
    val totalScore: Long = 0L,
    val puzzlesSolved: Int = 0,
    val banned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val avatarColorIndex: Int = 0,
    val currentLevel: Int = 1,
    val totalScore: Long = 0L,
    val puzzlesSolved: Int = 0,
    val visible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChallengeDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val challengeType: String = "WEEKLY",
    val dateKey: String = "",
    val difficulty: String = "HARD",
    val gridSize: Int = 7,
    val seed: Long = 1001L,
    val rewardPoints: Int = 500,
    val active: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppConfigDoc(
    @DocumentId val id: String = "",
    val adsEnabled: Boolean = true,
    val hintsEnabled: Boolean = true,
    val gameDifficulty: String = "AUTO",
    val weeklyChallengesEnabled: Boolean = true,
    val weeklyLeaderboardResetEnabled: Boolean = false,
    val announcementTitle: String = "",
    val announcementBody: String = "",
    val announcementActive: Boolean = false,
    val maintenanceMode: Boolean = false,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class PlayerSettings(
    val soundsEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val autoLockEnabled: Boolean = true
)

data class GuestProgress(
    val guestActive: Boolean = false,
    val guestId: String = "",
    val displayName: String = "",
    val avatarColorIndex: Int = 0,
    val currentLevel: Int = 1,
    val totalScore: Long = 0L,
    val puzzlesSolved: Int = 0,
    val hintsRemaining: Int = 5,
    val completedDailyDates: List<String> = emptyList(),
    val completedWeeklyIds: List<String> = emptyList(),
    val unlockedAchievements: List<String> = emptyList(),
    val adsRemoved: Boolean = false
)

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val targetLabel: String,
    val isUnlocked: (level: Int, solved: Int, dailyCount: Int, weeklyCount: Int, score: Long) -> Boolean
)

data class FaqItem(
    val id: String,
    val category: String,
    val question: String,
    val answer: String
)

object GameCatalog {
    const val BOOTSTRAPPED_ADMIN_EMAIL = "sk853649@gmail.com"

    val defaultWeeklyChallenges: List<ChallengeDoc> = listOf(
        ChallengeDoc(
            id = "weekly_2026_w52",
            title = "Weekly Arrow Challenge",
            challengeType = "WEEKLY",
            dateKey = "2026-W52",
            difficulty = "HARD",
            gridSize = 10,
            seed = 2026521L,
            rewardPoints = 500,
            active = true
        )
    )

    /**
     * Ensures exactly 1 default Weekly Challenge is shown when Firestore has no Weekly Challenge yet.
     * As soon as the Admin creates/edits Weekly Challenge(s) in Firestore, only the Firestore list is used.
     */
    fun mergeWithSingleDefaultWeekly(
        firestoreChallenges: List<ChallengeDoc>,
        weeklyEnabled: Boolean = true
    ): List<ChallengeDoc> {
        val combined = if (!weeklyEnabled) {
            firestoreChallenges.filter { it.challengeType != "WEEKLY" }
        } else {
            val hasFirestoreWeekly = firestoreChallenges.any { it.challengeType == "WEEKLY" }
            if (hasFirestoreWeekly) {
                firestoreChallenges
            } else {
                defaultWeeklyChallenges + firestoreChallenges
            }
        }
        return combined
            .distinctBy { it.id.ifBlank { "${it.challengeType}_${it.dateKey}" } }
            .sortedWith(
                compareByDescending<ChallengeDoc> { it.challengeType == "WEEKLY" }
                    .thenByDescending { it.dateKey }
            )
    }

    /**
     * Returns epoch millis for the start of the current ISO week (Monday 00:00:00.000 UTC).
     */
    fun currentWeekStartUtcMs(nowMs: Long = System.currentTimeMillis()): Long {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            firstDayOfWeek = java.util.Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = nowMs
            set(java.util.Calendar.DAY_OF_WEEK, java.util.Calendar.MONDAY)
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis > nowMs) {
            cal.add(java.util.Calendar.DAY_OF_MONTH, -7)
        }
        return cal.timeInMillis
    }

    /**
     * Applies non-destructive weekly leaderboard zeroing when [weeklyResetEnabled] is true.
     * Entries updated before [weekStartUtcMs] display with totalScore = 0 and puzzlesSolved = 0.
     * Private users/{uid}.totalScore is never modified.
     */
    fun applyWeeklyReset(
        entries: List<LeaderboardEntry>,
        weeklyResetEnabled: Boolean,
        weekStartUtcMs: Long = currentWeekStartUtcMs()
    ): List<LeaderboardEntry> {
        val transformed = if (!weeklyResetEnabled) {
            entries
        } else {
            entries.map { entry ->
                val updatedMs = entry.updatedAt?.toDate()?.time ?: 0L
                if (updatedMs < weekStartUtcMs) {
                    entry.copy(totalScore = 0L, puzzlesSolved = 0)
                } else {
                    entry
                }
            }
        }
        return transformed.sortedWith(
            compareByDescending<LeaderboardEntry> { it.totalScore }
                .thenByDescending { it.currentLevel }
                .thenBy { it.displayName }
        )
    }

    val achievements: List<AchievementDef> = listOf(
        AchievementDef(
            id = "first_clear",
            title = "First Arrow Out",
            description = "Complete your very first Brain Puzzle level.",
            targetLabel = "Solve 1 puzzle",
            isUnlocked = { _, solved, _, _, _ -> solved >= 1 }
        ),
        AchievementDef(
            id = "rising_thinker",
            title = "Rising Strategist",
            description = "Reach Level 5 in Classic mode.",
            targetLabel = "Reach Level 5",
            isUnlocked = { level, _, _, _, _ -> level >= 5 }
        ),
        AchievementDef(
            id = "puzzle_adept",
            title = "Puzzle Adept",
            description = "Solve 15 arrow puzzles across any mode.",
            targetLabel = "15 puzzles solved",
            isUnlocked = { _, solved, _, _, _ -> solved >= 15 }
        ),
        AchievementDef(
            id = "daily_starter",
            title = "Daily Challenger",
            description = "Complete your first Daily Challenge from the calendar.",
            targetLabel = "1 Daily Challenge",
            isUnlocked = { _, _, daily, _, _ -> daily >= 1 }
        ),
        AchievementDef(
            id = "daily_streak_7",
            title = "Week of Clarity",
            description = "Complete 7 Daily Challenges in total.",
            targetLabel = "7 Daily Challenges",
            isUnlocked = { _, _, daily, _, _ -> daily >= 7 }
        ),
        AchievementDef(
            id = "weekly_champion",
            title = "Weekly Champion",
            description = "Conquer a Weekly Challenge event.",
            targetLabel = "1 Weekly Challenge",
            isUnlocked = { _, _, _, weekly, _ -> weekly >= 1 }
        ),
        AchievementDef(
            id = "score_1000",
            title = "High Scorer",
            description = "Accumulate 1,000 total score points.",
            targetLabel = "1,000 points",
            isUnlocked = { _, _, _, _, score -> score >= 1000L }
        ),
        AchievementDef(
            id = "grandmaster_5000",
            title = "Arrow Grandmaster",
            description = "Accumulate 5,000 total score points on the global board.",
            targetLabel = "5,000 points",
            isUnlocked = { _, _, _, _, score -> score >= 5000L }
        )
    )

    val faqs: List<FaqItem> = listOf(
        FaqItem(
            id = "what_is",
            category = "About The Game",
            question = "What is Brain Puzzle?",
            answer = "Brain Puzzle is a minimalist spatial logic game where you clear interlocking directional arrows off the grid. Every puzzle is mathematically verified to be 100% solvable without guesswork."
        ),
        FaqItem(
            id = "how_to_play",
            category = "FAQ",
            question = "How do I play?",
            answer = "Tap any arrow whose head has a completely clear path to the edge of the board. When clear, it slides smoothly off the grid. If another arrow blocks its exit ray, it bounces back and costs one heart."
        ),
        FaqItem(
            id = "how_hint",
            category = "FAQ",
            question = "How do I get a hint?",
            answer = "Tap the glowing lightbulb button at the bottom of the puzzle screen. Brain Puzzle highlights a guaranteed movable arrow in gold so you can keep your momentum going."
        ),
        FaqItem(
            id = "how_zoom",
            category = "FAQ",
            question = "How do I zoom in?",
            answer = "Pinch directly on the puzzle board with two fingers to zoom in or out, drag to pan across large Master grids, or tap the convenient +/- zoom controls above the boosters."
        ),
        FaqItem(
            id = "remove_ads",
            category = "FAQ",
            question = "How do I remove ads?",
            answer = "Open the Me tab and tap Remove Ads to activate an uninterrupted puzzle experience. Admins can also control global ad availability directly from the Admin Control Panel."
        ),
        FaqItem(
            id = "grid_booster",
            category = "FAQ",
            question = "What is the grid booster?",
            answer = "Tap the purple ruler icon during gameplay to toggle the Grid Alignment Guide. It projects faint directional guide lines across the board so you can trace long Master-level arrow rays accurately."
        ),
        FaqItem(
            id = "leaderboard_sync",
            category = "FAQ",
            question = "How does the Leaderboard work?",
            answer = "Sign in with Google to save your progress to the cloud, unlock Weekly Challenges, and automatically rank your total score from highest to lowest against all registered Brain Puzzle players."
        ),
        FaqItem(
            id = "guest_upgrade",
            category = "FAQ",
            question = "Can I play as a Guest and sign in later?",
            answer = "Yes! Choose Continue as Guest on the welcome screen to play locally. Whenever you sign in with Google from the Me tab or Leaderboard, your local levels, score, and completed dates merge automatically."
        )
    )
}
