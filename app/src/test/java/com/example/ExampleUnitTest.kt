package com.example

import com.example.data.ChallengeDoc
import com.example.data.GameCatalog
import com.example.game.ArrowPuzzleEngine
import com.example.game.DifficultyTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun generatedBoardsAreSolvableAcrossAllDifficulties() {
    val tiers = listOf(
      DifficultyTier.LOW,
      DifficultyTier.MEDIUM,
      DifficultyTier.HARD,
      DifficultyTier.EXPERT,
      DifficultyTier.MASTER
    )

    for (tier in tiers) {
      val board = ArrowPuzzleEngine.generateClassicLevel(levelNumber = 75, difficultyOverride = tier)
      assertTrue("Board should contain arrows for $tier", board.arrows.isNotEmpty())

      val remaining = board.arrows.toMutableList()
      var safety = remaining.size + 10
      while (remaining.isNotEmpty() && safety-- > 0) {
        val clearArrow = remaining.firstOrNull { arrow ->
          ArrowPuzzleEngine.isPathClear(arrow, remaining, board.rows, board.cols)
        }
        assertTrue("Expected a solvable move on $tier board (${remaining.size} left)", clearArrow != null)
        remaining.remove(clearArrow)
      }
      assertEquals("All arrows should be cleared on $tier board", 0, remaining.size)
    }
  }

  @Test
  fun repeatedCrashWithSameArrowDoesNotDeductHeart() {
    val crashedSet = mutableSetOf<Int>()

    // First crash of arrow 10 -> 3 hearts becomes 2
    val afterFirstCrash = ArrowPuzzleEngine.nextHeartsAfterCrash(
      currentHearts = 3,
      arrowId = 10,
      previousMistakeArrowIds = crashedSet
    )
    assertEquals(2, afterFirstCrash)
    crashedSet.add(10)

    // Second crash of the same arrow 10 -> stays 2 hearts
    val afterSecondCrashSameArrow = ArrowPuzzleEngine.nextHeartsAfterCrash(
      currentHearts = afterFirstCrash,
      arrowId = 10,
      previousMistakeArrowIds = crashedSet
    )
    assertEquals(2, afterSecondCrashSameArrow)

    // First crash of a different arrow 11 -> 2 hearts becomes 1
    val afterDifferentArrowCrash = ArrowPuzzleEngine.nextHeartsAfterCrash(
      currentHearts = afterSecondCrashSameArrow,
      arrowId = 11,
      previousMistakeArrowIds = crashedSet
    )
    assertEquals(1, afterDifferentArrowCrash)
  }

  @Test
  fun difficultyProgressionScalesFromLowToHardToMaster() {
    val startNs = System.nanoTime()
    val low = ArrowPuzzleEngine.generateClassicLevel(levelNumber = 10, difficultyOverride = DifficultyTier.LOW)
    val hard = ArrowPuzzleEngine.generateClassicLevel(levelNumber = 10, difficultyOverride = DifficultyTier.HARD)
    val master = ArrowPuzzleEngine.generateClassicLevel(levelNumber = 10, difficultyOverride = DifficultyTier.MASTER)
    val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

    val lowWaves = ArrowPuzzleEngine.computeWaveDepth(low.arrows, low.rows, low.cols)
    val hardWaves = ArrowPuzzleEngine.computeWaveDepth(hard.arrows, hard.rows, hard.cols)
    val masterWaves = ArrowPuzzleEngine.computeWaveDepth(master.arrows, master.rows, master.cols)
    val masterMultiCell = master.arrows.count { it.cells.size >= 2 }
    val masterSingleCell = master.arrows.count { it.cells.size == 1 }
    val masterAvgLen = master.arrows.sumOf { it.cells.size }.toDouble() / master.arrows.size

    println(
      "DIFFICULTY_CHECK low=${low.rows}x${low.cols} arrows=${low.arrows.size} waves=$lowWaves | " +
        "hard=${hard.rows}x${hard.cols} arrows=${hard.arrows.size} waves=$hardWaves | " +
        "master=${master.rows}x${master.cols} arrows=${master.arrows.size} waves=$masterWaves " +
        "multi=$masterMultiCell single=$masterSingleCell avgLen=$masterAvgLen genMs=$elapsedMs"
    )

    assertTrue("Hard grid (${hard.rows}) should be larger than Low (${low.rows})", hard.rows > low.rows)
    assertTrue("Master grid (${master.rows}x${master.cols}) should be larger than Hard (${hard.rows}x${hard.cols})", master.rows > hard.rows && master.cols > hard.cols)
    assertTrue("Hard waves ($hardWaves) should be >= Low waves ($lowWaves)", hardWaves >= lowWaves)
    assertTrue("Master waves ($masterWaves) should be >= Hard waves ($hardWaves)", masterWaves >= hardWaves)
    assertTrue("Master should be a dense labyrinth (>=70 arrows), got ${master.arrows.size}", master.arrows.size >= 70)
    assertTrue("Master should consist mostly of long corridors (multi=$masterMultiCell, single=$masterSingleCell)", masterMultiCell > masterSingleCell * 3)
    assertTrue("Master arrows should be deeply interlocked (waves=$masterWaves)", masterWaves >= 5)
  }

  @Test
  fun everyMultiCellArrowHasStraightAlignedHead() {
    val tiers = listOf(
      DifficultyTier.LOW,
      DifficultyTier.MEDIUM,
      DifficultyTier.HARD,
      DifficultyTier.EXPERT,
      DifficultyTier.MASTER
    )
    for (tier in tiers) {
      for (level in 1..5) {
        val board = ArrowPuzzleEngine.generateClassicLevel(levelNumber = level, difficultyOverride = tier)
        for (arrow in board.arrows) {
          if (arrow.cells.size >= 2) {
            val prev = arrow.cells[arrow.cells.lastIndex - 1]
            val head = arrow.cells.last()
            assertEquals(
              "Crooked dRow on $tier L$level arrow ${arrow.id}",
              head.row - prev.row,
              arrow.direction.dRow
            )
            assertEquals(
              "Crooked dCol on $tier L$level arrow ${arrow.id}",
              head.col - prev.col,
              arrow.direction.dCol
            )
          }
        }
      }
    }
  }

  @Test
  fun weeklyChallengeDefaultsToOneAndMatchesMainGameDimensions() {
    assertEquals(1, GameCatalog.defaultWeeklyChallenges.size)

    val mergedEmpty = GameCatalog.mergeWithSingleDefaultWeekly(emptyList())
    assertEquals(1, mergedEmpty.count { it.challengeType == "WEEKLY" })

    val dailyOnly = listOf(
      ChallengeDoc(
        id = "daily_2026_12_24",
        title = "Daily Puzzle",
        challengeType = "DAILY",
        dateKey = "2026-12-24",
        difficulty = "HARD",
        gridSize = 10,
        seed = 123L,
        rewardPoints = 250,
        active = true
      )
    )
    val mergedWithDailyOnly = GameCatalog.mergeWithSingleDefaultWeekly(dailyOnly)
    assertEquals(1, mergedWithDailyOnly.count { it.challengeType == "WEEKLY" })
    assertEquals(1, mergedWithDailyOnly.count { it.challengeType == "DAILY" })

    // When Admin switches Weekly Challenge OFF, no weekly challenges (not even default) are returned
    val mergedDisabledEmpty = GameCatalog.mergeWithSingleDefaultWeekly(emptyList(), weeklyEnabled = false)
    assertEquals(0, mergedDisabledEmpty.count { it.challengeType == "WEEKLY" })
    val mergedDisabledDailyOnly = GameCatalog.mergeWithSingleDefaultWeekly(dailyOnly, weeklyEnabled = false)
    assertEquals(0, mergedDisabledDailyOnly.count { it.challengeType == "WEEKLY" })
    assertEquals(1, mergedDisabledDailyOnly.count { it.challengeType == "DAILY" })

    val customWeeklies = listOf(
      ChallengeDoc(
        id = "weekly_2026_w53",
        title = "Week 53",
        challengeType = "WEEKLY",
        dateKey = "2026-W53",
        difficulty = "EXPERT",
        gridSize = 11,
        seed = 53L,
        rewardPoints = 600,
        active = true
      ),
      ChallengeDoc(
        id = "weekly_2027_w01",
        title = "Week 1",
        challengeType = "WEEKLY",
        dateKey = "2027-W01",
        difficulty = "MASTER",
        gridSize = 12,
        seed = 1L,
        rewardPoints = 800,
        active = true
      )
    )
    val mergedWithCustom = GameCatalog.mergeWithSingleDefaultWeekly(customWeeklies)
    assertEquals(2, mergedWithCustom.count { it.challengeType == "WEEKLY" })
    assertEquals(setOf("weekly_2026_w53", "weekly_2027_w01"), mergedWithCustom.map { it.id }.toSet())

    val tiers = listOf(
      DifficultyTier.LOW,
      DifficultyTier.HARD,
      DifficultyTier.EXPERT,
      DifficultyTier.MASTER
    )
    for (tier in tiers) {
      val mainBoard = ArrowPuzzleEngine.generateClassicLevel(levelNumber = 6, difficultyOverride = tier)
      val weeklyBoard = ArrowPuzzleEngine.generateWeeklyChallenge(
        challengeId = "test_${tier.name}",
        title = "Weekly ${tier.label}",
        gridSize = 10,
        seed = 4242L + tier.ordinal,
        difficulty = tier,
        rewardPoints = 500
      )
      assertEquals("Weekly rows must match main game for $tier", mainBoard.rows, weeklyBoard.rows)
      assertEquals("Weekly cols must match main game for $tier", mainBoard.cols, weeklyBoard.cols)
      assertEquals("Weekly difficulty must match main game for $tier", mainBoard.difficulty, weeklyBoard.difficulty)
      assertTrue("Weekly board should be non-empty for $tier", weeklyBoard.arrows.isNotEmpty())
      for (arrow in weeklyBoard.arrows) {
        if (arrow.cells.size >= 2) {
          val prev = arrow.cells[arrow.cells.lastIndex - 1]
          val head = arrow.cells.last()
          assertEquals(head.row - prev.row, arrow.direction.dRow)
          assertEquals(head.col - prev.col, arrow.direction.dCol)
        }
      }
    }
  }

  @Test
  fun autoDifficultyStartsLowForLevelsOneToTenThenProgresses() {
    // Levels 1–10: strictly LOW
    for (lvl in 1..10) {
      assertEquals(
        "Level $lvl should be LOW in AUTO mode",
        DifficultyTier.LOW,
        ArrowPuzzleEngine.resolveAutoDifficultyForLevel(lvl)
      )
    }

    // Levels 11–20: randomly shuffled between LOW & HARD (both appear, not fixed alternating)
    val seq11to20 = (11..20).map { ArrowPuzzleEngine.resolveAutoDifficultyForLevel(it) }
    assertEquals(setOf(DifficultyTier.LOW, DifficultyTier.HARD), seq11to20.toSet())
    assertTrue("Expected random order on L11–20, got $seq11to20", seq11to20.zipWithNext().any { it.first == it.second } || seq11to20.first() != DifficultyTier.LOW)

    // Levels 21–30: randomly shuffled between LOW, HARD & EXPERT
    val seq21to30 = (21..30).map { ArrowPuzzleEngine.resolveAutoDifficultyForLevel(it) }
    assertEquals(setOf(DifficultyTier.LOW, DifficultyTier.HARD, DifficultyTier.EXPERT), seq21to30.toSet())

    // Levels 31+: randomly shuffled blocks of LOW, HARD, EXPERT & MASTER
    val seq31to46 = (31..46).map { ArrowPuzzleEngine.resolveAutoDifficultyForLevel(it) }
    assertEquals(
      setOf(DifficultyTier.LOW, DifficultyTier.HARD, DifficultyTier.EXPERT, DifficultyTier.MASTER),
      seq31to46.toSet()
    )
    // Consecutive 8-level blocks should not repeat identical order
    assertTrue(
      "Expected different random shuffles across blocks",
      seq31to46.subList(0, 8) != seq31to46.subList(8, 16)
    )

    // Spot-check exact grid sizes across every tier & level band
    assertEquals("6×6", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.LOW, 1))
    assertEquals("6×6", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.LOW, 10))
    assertEquals("16×12", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.LOW, 11))
    assertEquals("16×12", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.LOW, 20))
    assertEquals("24×18", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.LOW, 21))
    assertEquals("24×18", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.LOW, 30))
    assertEquals("40×30", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.LOW, 31))

    assertEquals("16×12", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.HARD, 11))
    assertEquals("16×12", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.HARD, 20))
    assertEquals("24×18", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.HARD, 21))
    assertEquals("24×18", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.HARD, 30))
    assertEquals("40×30", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.HARD, 31))

    assertEquals("24×18", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.EXPERT, 21))
    assertEquals("24×18", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.EXPERT, 30))
    assertEquals("40×30", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.EXPERT, 31))

    assertEquals("40×30", ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.MASTER, 31))

    // Auto board matches resolved tier & expected dims consistently
    for (lvl in listOf(1, 10, 11, 15, 21, 27, 31, 38)) {
      val autoTier = ArrowPuzzleEngine.resolveAutoDifficultyForLevel(lvl)
      val board = ArrowPuzzleEngine.generateClassicLevel(levelNumber = lvl, difficultyOverride = null)
      assertEquals(autoTier, board.difficulty)
      assertEquals(ArrowPuzzleEngine.autoLevelDimensionsLabel(lvl), "${board.rows}×${board.cols}")
    }

    // Verify paired hardness on identical grids (averaged over multiple levels)
    val low16 = ArrowPuzzleEngine.generateClassicLevel(levelNumber = 15, difficultyOverride = DifficultyTier.LOW)
    val hard16 = ArrowPuzzleEngine.generateClassicLevel(levelNumber = 15, difficultyOverride = DifficultyTier.HARD)
    val low16AvgLen = low16.arrows.sumOf { it.cells.size }.toDouble() / low16.arrows.size
    val hard16AvgLen = hard16.arrows.sumOf { it.cells.size }.toDouble() / hard16.arrows.size
    assertTrue("Hard ($hard16AvgLen) should have longer arrows than Low ($low16AvgLen) on 16x12", hard16AvgLen > low16AvgLen)

    val expert40Boards = (31..34).map { ArrowPuzzleEngine.generateClassicLevel(it, DifficultyTier.EXPERT) }
    val master40Boards = (31..34).map { ArrowPuzzleEngine.generateClassicLevel(it, DifficultyTier.MASTER) }
    val expertAvgWaves = expert40Boards.map { ArrowPuzzleEngine.computeWaveDepth(it.arrows, it.rows, it.cols) }.average()
    val masterAvgWaves = master40Boards.map { ArrowPuzzleEngine.computeWaveDepth(it.arrows, it.rows, it.cols) }.average()
    val expertAvgLen = expert40Boards.map { b -> b.arrows.sumOf { it.cells.size }.toDouble() / b.arrows.size }.average()
    val masterAvgLen = master40Boards.map { b -> b.arrows.sumOf { it.cells.size }.toDouble() / b.arrows.size }.average()
    println("EXPERT_VS_MASTER expertWaves=$expertAvgWaves masterWaves=$masterAvgWaves expertLen=$expertAvgLen masterLen=$masterAvgLen")
    assertTrue("Master avg waves ($masterAvgWaves) should be >= Expert avg waves ($expertAvgWaves)", masterAvgWaves >= expertAvgWaves)
    assertTrue("Master avg len ($masterAvgLen) should be > Expert avg len ($expertAvgLen)", masterAvgLen > expertAvgLen)
  }

  @Test
  fun dailyChallengeFollowsLevel31PlusRandomRules() {
    val allowedTiers = setOf(
      DifficultyTier.LOW,
      DifficultyTier.HARD,
      DifficultyTier.EXPERT,
      DifficultyTier.MASTER
    )
    // Across a month of dates, Daily Challenge must randomly cover all 4 tiers
    val seenTiers = (1..31).map { day ->
      val key = "2026-12-${day.toString().padStart(2, '0')}"
      ArrowPuzzleEngine.resolveDailyDifficulty(key)
    }.toSet()
    assertTrue("Daily Challenge tiers must stay within LOW/HARD/EXPERT/MASTER", allowedTiers.containsAll(seenTiers))
    assertEquals("Daily Challenge should randomly include all 4 tiers across a month", allowedTiers, seenTiers)

    // Regardless of player's Classic level, Daily Challenge uses Level 31+ dimensions
    val expectedDailyTier = ArrowPuzzleEngine.resolveDailyDifficulty("2026-12-24")
    val expectedDims = ArrowPuzzleEngine.boardDimensionsLabel(expectedDailyTier, levelNumber = 31)
    for (level in listOf(1, 15, 25, 35)) {
      val dailyBoard = ArrowPuzzleEngine.generateDailyChallenge(
        dateKey = "2026-12-24",
        displayDate = "December 24",
        levelNumber = level,
        difficultyOverride = null
      )
      assertEquals("Daily tier should match random Daily rule for L$level", expectedDailyTier, dailyBoard.difficulty)
      assertEquals("Daily dims should always follow Level 31+ rules for L$level", expectedDims, "${dailyBoard.rows}×${dailyBoard.cols}")
      assertTrue("Daily board should contain arrows for L$level", dailyBoard.arrows.isNotEmpty())
    }

    // Even forced LOW/HARD/EXPERT/MASTER override on Daily uses Level 31+ grid sizes
    val forcedLowDaily = ArrowPuzzleEngine.generateDailyChallenge(
      dateKey = "2026-12-24",
      displayDate = "December 24",
      levelNumber = 2,
      difficultyOverride = DifficultyTier.LOW
    )
    assertEquals(DifficultyTier.LOW, forcedLowDaily.difficulty)
    assertEquals(40, forcedLowDaily.rows)
    assertEquals(30, forcedLowDaily.cols)

    val forcedMasterDaily = ArrowPuzzleEngine.generateDailyChallenge(
      dateKey = "2026-12-24",
      displayDate = "December 24",
      levelNumber = 5,
      difficultyOverride = DifficultyTier.MASTER
    )
    assertEquals(DifficultyTier.MASTER, forcedMasterDaily.difficulty)
    assertEquals(40, forcedMasterDaily.rows)
    assertEquals(30, forcedMasterDaily.cols)
  }

  @Test
  fun weeklyLeaderboardResetToggleWorksCorrectly() {
    val weekStartMs = com.example.data.GameCatalog.currentWeekStartUtcMs(1_766_534_400_000L) // 2025-12-24 UTC
    val lastWeekTs = com.google.firebase.Timestamp(java.util.Date(weekStartMs - 86_400_000L))
    val thisWeekTs = com.google.firebase.Timestamp(java.util.Date(weekStartMs + 3_600_000L))

    val entries = listOf(
      com.example.data.LeaderboardEntry(
        id = "old_leader",
        userId = "old_leader",
        displayName = "Alpha",
        currentLevel = 20,
        totalScore = 5000L,
        puzzlesSolved = 30,
        updatedAt = lastWeekTs
      ),
      com.example.data.LeaderboardEntry(
        id = "new_player",
        userId = "new_player",
        displayName = "Beta",
        currentLevel = 5,
        totalScore = 400L,
        puzzlesSolved = 4,
        updatedAt = thisWeekTs
      ),
      com.example.data.LeaderboardEntry(
        id = "no_timestamp",
        userId = "no_timestamp",
        displayName = "Gamma",
        currentLevel = 12,
        totalScore = 1800L,
        puzzlesSolved = 12,
        updatedAt = null
      )
    )

    // OFF: scores must NOT reset weekly
    val kept = com.example.data.GameCatalog.applyWeeklyReset(
      entries = entries,
      weeklyResetEnabled = false,
      weekStartUtcMs = weekStartMs
    )
    assertEquals(listOf("old_leader", "no_timestamp", "new_player"), kept.map { it.userId })
    assertEquals(5000L, kept[0].totalScore)
    assertEquals(1800L, kept[1].totalScore)
    assertEquals(400L, kept[2].totalScore)

    // ON: entries updated before Monday 00:00 UTC reset to 0 score & 0 solved
    val reset = com.example.data.GameCatalog.applyWeeklyReset(
      entries = entries,
      weeklyResetEnabled = true,
      weekStartUtcMs = weekStartMs
    )
    assertEquals("new_player", reset[0].userId)
    assertEquals(400L, reset[0].totalScore)
    assertEquals(4, reset[0].puzzlesSolved)

    val oldAfter = reset.first { it.userId == "old_leader" }
    assertEquals(0L, oldAfter.totalScore)
    assertEquals(0, oldAfter.puzzlesSolved)
    assertEquals(20, oldAfter.currentLevel)

    val nullAfter = reset.first { it.userId == "no_timestamp" }
    assertEquals(0L, nullAfter.totalScore)
    assertEquals(0, nullAfter.puzzlesSolved)

    // Verify tie-breaking among zeroed players uses currentLevel DESC
    assertEquals(listOf("new_player", "old_leader", "no_timestamp"), reset.map { it.userId })
  }
}
