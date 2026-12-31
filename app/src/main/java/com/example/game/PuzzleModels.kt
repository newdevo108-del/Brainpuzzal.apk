package com.example.game

import androidx.compose.runtime.Immutable

enum class ArrowDirection(val dRow: Int, val dCol: Int) {
    UP(-1, 0),
    DOWN(1, 0),
    LEFT(0, -1),
    RIGHT(0, 1);

    fun opposite(): ArrowDirection = when (this) {
        UP -> DOWN
        DOWN -> UP
        LEFT -> RIGHT
        RIGHT -> LEFT
    }
}

enum class DifficultyTier(val label: String, val basePoints: Int) {
    LOW("Low", 100),
    EASY("Easy", 100),
    MEDIUM("Medium", 180),
    HARD("Hard", 280),
    EXPERT("Expert", 360),
    MASTER("Master", 420);

    companion object {
        fun fromRaw(raw: String?): DifficultyTier =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: HARD

        fun fromAdminControl(raw: String?): DifficultyTier? = when (raw?.uppercase()) {
            "LOW", "EASY" -> LOW
            "HARD" -> HARD
            "EXPERT" -> EXPERT
            "MASTER" -> MASTER
            else -> null
        }
    }
}

@Immutable
data class GridCell(
    val row: Int,
    val col: Int
)

@Immutable
data class ArrowPiece(
    val id: Int,
    val cells: List<GridCell>,
    val direction: ArrowDirection
) {
    val head: GridCell get() = cells.last()
}

@Immutable
data class PuzzleBoard(
    val title: String,
    val subtitle: String,
    val rows: Int,
    val cols: Int,
    val difficulty: DifficultyTier,
    val arrows: List<ArrowPiece>,
    val mode: PuzzleMode
)

sealed interface PuzzleMode {
    data class ClassicLevel(val levelNumber: Int) : PuzzleMode
    data class DailyChallenge(val dateKey: String, val displayDate: String, val rewardPoints: Int = 250) : PuzzleMode
    data class WeeklyChallenge(val challengeId: String, val title: String, val rewardPoints: Int = 500) : PuzzleMode
}
