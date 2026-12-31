package com.example.game

import kotlin.math.abs
import kotlin.random.Random

/**
 * Deterministic, mathematically verified arrow tap-away puzzle generator and rules engine.
 * Every generated level is guaranteed 100% solvable via topological peeling verification.
 */
object ArrowPuzzleEngine {

    /**
     * Automatic random level-based difficulty schedule (deterministic per level so
     * Home badge, Admin preview, and generated board always match):
     * - L1–10:  LOW only (6×6 simple)
     * - L11–20: randomly shuffled between LOW & HARD (16×12)
     * - L21–30: randomly shuffled between LOW, HARD & EXPERT (24×18)
     * - L31+:   randomly shuffled blocks of LOW, HARD, EXPERT & MASTER (all 40×30)
     */
    fun resolveAutoDifficultyForLevel(levelNumber: Int): DifficultyTier {
        val safeLevel = levelNumber.coerceAtLeast(1)
        return when {
            safeLevel <= 10 -> DifficultyTier.LOW
            safeLevel <= 20 -> {
                val deck = List(10) { idx ->
                    if (idx % 2 == 0) DifficultyTier.LOW else DifficultyTier.HARD
                }.shuffled(Random(20261120L))
                deck[safeLevel - 11]
            }
            safeLevel <= 30 -> {
                val pool = listOf(DifficultyTier.LOW, DifficultyTier.HARD, DifficultyTier.EXPERT)
                val deck = buildList {
                    repeat(3) { addAll(pool) }
                    add(DifficultyTier.EXPERT)
                }.shuffled(Random(20262130L))
                deck[safeLevel - 21]
            }
            else -> {
                val pool = listOf(
                    DifficultyTier.LOW,
                    DifficultyTier.HARD,
                    DifficultyTier.EXPERT,
                    DifficultyTier.MASTER
                )
                val offset = safeLevel - 31
                val block = offset / 8
                val indexInBlock = offset % 8
                val deck = buildList {
                    repeat(2) { addAll(pool) }
                }.shuffled(Random(20263100L + block.toLong() * 7919L))
                deck[indexInBlock]
            }
        }
    }

    fun boardDimensionsLabel(difficulty: DifficultyTier, levelNumber: Int = 6): String {
        val spec = specForDifficulty(difficulty, levelNumber)
        return "${spec.rows}×${spec.cols}"
    }

    fun autoLevelDimensionsLabel(levelNumber: Int): String {
        val tier = resolveAutoDifficultyForLevel(levelNumber)
        val spec = specForDifficulty(tier, levelNumber)
        return "${spec.rows}×${spec.cols}"
    }

    private fun specForDifficulty(
        difficulty: DifficultyTier,
        levelNumber: Int = 6
    ): LevelSpec {
        val safeLevel = levelNumber.coerceAtLeast(1)
        return when (difficulty) {
            DifficultyTier.LOW, DifficultyTier.EASY -> {
                val (rows, cols) = when {
                    safeLevel <= 10 -> 6 to 6
                    safeLevel <= 20 -> 16 to 12
                    safeLevel <= 30 -> 24 to 18
                    else -> 40 to 30
                }
                // Simple, relaxed arrows across every grid size
                LevelSpec(
                    rows = rows,
                    cols = cols,
                    minPathLen = 1,
                    maxPathLen = 4,
                    minRunLen = 1,
                    maxRunLen = 3,
                    hugBias = false,
                    absorbSingles = false,
                    preferInward = false,
                    candidates = 1,
                    difficulty = DifficultyTier.LOW
                )
            }
            DifficultyTier.MEDIUM -> LevelSpec(
                rows = 10,
                cols = 8,
                minPathLen = 2,
                maxPathLen = 6,
                minRunLen = 1,
                maxRunLen = 4,
                hugBias = true,
                absorbSingles = false,
                preferInward = false,
                candidates = 2,
                difficulty = DifficultyTier.MEDIUM
            )
            DifficultyTier.HARD -> {
                val (rows, cols) = when {
                    safeLevel <= 20 -> 16 to 12
                    safeLevel <= 30 -> 24 to 18
                    else -> 40 to 30
                }
                // Clearly harder & longer interlocking paths than Low
                LevelSpec(
                    rows = rows,
                    cols = cols,
                    minPathLen = 2,
                    maxPathLen = 8,
                    minRunLen = 2,
                    maxRunLen = 5,
                    hugBias = true,
                    absorbSingles = true,
                    preferInward = false,
                    candidates = 2,
                    difficulty = DifficultyTier.HARD
                )
            }
            DifficultyTier.EXPERT -> {
                val (rows, cols) = when {
                    safeLevel <= 30 -> 24 to 18
                    else -> 40 to 30
                }
                // Deeper corridors than Hard, noticeably easier than Master's inward-trapped labyrinth
                LevelSpec(
                    rows = rows,
                    cols = cols,
                    minPathLen = 3,
                    maxPathLen = 9,
                    minRunLen = 1,
                    maxRunLen = 4,
                    hugBias = true,
                    absorbSingles = true,
                    preferInward = false,
                    candidates = 1,
                    difficulty = DifficultyTier.EXPERT
                )
            }
            DifficultyTier.MASTER -> LevelSpec(
                // 40×30 portrait labyrinth — very hard, hardest of 12 candidates selected
                rows = 40,
                cols = 30,
                minPathLen = 4,
                maxPathLen = 14,
                minRunLen = 2,
                maxRunLen = 6,
                hugBias = true,
                absorbSingles = true,
                preferInward = true,
                candidates = 12,
                difficulty = DifficultyTier.MASTER
            )
        }
    }

    fun generateClassicLevel(
        levelNumber: Int,
        difficultyOverride: DifficultyTier? = null
    ): PuzzleBoard {
        val safeLevel = levelNumber.coerceAtLeast(1)
        val resolvedDifficulty = difficultyOverride ?: resolveAutoDifficultyForLevel(safeLevel)
        val spec = specForDifficulty(
            difficulty = resolvedDifficulty,
            levelNumber = safeLevel
        )
        val seed = safeLevel.toLong() * 31337L + 9001L + (difficultyOverride?.ordinal?.toLong() ?: 0L) * 101L
        val arrows = generateBestSolvableBoard(spec, seed)
        return PuzzleBoard(
            title = "Level $safeLevel",
            subtitle = spec.difficulty.label,
            rows = spec.rows,
            cols = spec.cols,
            difficulty = spec.difficulty,
            arrows = arrows,
            mode = PuzzleMode.ClassicLevel(safeLevel)
        )
    }

    /**
     * Daily Challenge always follows the Level 31+ rule:
     * randomly selects from LOW, HARD, EXPERT & MASTER per dateKey
     * (all 40×30).
     */
    fun resolveDailyDifficulty(dateKey: String): DifficultyTier {
        val pool = listOf(
            DifficultyTier.LOW,
            DifficultyTier.HARD,
            DifficultyTier.EXPERT,
            DifficultyTier.MASTER
        )
        val rng = Random(dateKey.hashCode().toLong() * 48271L + 31L)
        return pool[rng.nextInt(pool.size)]
    }

    fun generateDailyChallenge(
        dateKey: String,
        displayDate: String,
        customGridSize: Int? = null,
        customSeed: Long? = null,
        customDifficulty: DifficultyTier? = null,
        rewardPoints: Int = 250,
        levelNumber: Int = 31,
        difficultyOverride: DifficultyTier? = null
    ): PuzzleBoard {
        // Daily Challenge always follows Level 31+ rules (all 40×30)
        val dailyRuleLevel = 31
        val seed = customSeed ?: (dateKey.hashCode().toLong() * 7919L + 104729L)
        val resolvedDifficulty = customDifficulty
            ?: difficultyOverride
            ?: resolveDailyDifficulty(dateKey)
        val spec = specForDifficulty(resolvedDifficulty, levelNumber = dailyRuleLevel)
        val arrows = generateBestSolvableBoard(spec, seed)
        return PuzzleBoard(
            title = "Daily Challenge",
            subtitle = displayDate,
            rows = spec.rows,
            cols = spec.cols,
            difficulty = spec.difficulty,
            arrows = arrows,
            mode = PuzzleMode.DailyChallenge(dateKey, displayDate, rewardPoints)
        )
    }

    fun generateWeeklyChallenge(
        challengeId: String,
        title: String,
        gridSize: Int,
        seed: Long,
        difficulty: DifficultyTier,
        rewardPoints: Int
    ): PuzzleBoard {
        // Match Weekly Challenge boards to the main game's Low / Hard / Expert / Master specifications
        val spec = specForDifficulty(difficulty, levelNumber = 6)
        val arrows = generateBestSolvableBoard(spec, seed)
        return PuzzleBoard(
            title = title,
            subtitle = spec.difficulty.label,
            rows = spec.rows,
            cols = spec.cols,
            difficulty = spec.difficulty,
            arrows = arrows,
            mode = PuzzleMode.WeeklyChallenge(challengeId, title, rewardPoints)
        )
    }

    /**
     * Checks if [arrow] has an unobstructed straight ray from its head cell to the border
     * in [arrow.direction] given the currently active [remainingArrows].
     */
    fun isPathClear(
        arrow: ArrowPiece,
        remainingArrows: List<ArrowPiece>,
        rows: Int,
        cols: Int
    ): Boolean {
        val occupied = BooleanArray(rows * cols)
        for (piece in remainingArrows) {
            for (cell in piece.cells) {
                occupied[cell.row * cols + cell.col] = true
            }
        }
        return isRayClearFast(arrow.head, arrow.direction, occupied, rows, cols)
    }

    /**
     * Returns the first blocking cell if [arrow]'s exit path is obstructed, or null if clear.
     */
    fun findBlockingCell(
        arrow: ArrowPiece,
        remainingArrows: List<ArrowPiece>,
        rows: Int,
        cols: Int
    ): GridCell? {
        val occupied = BooleanArray(rows * cols)
        for (piece in remainingArrows) {
            for (cell in piece.cells) {
                occupied[cell.row * cols + cell.col] = true
            }
        }
        var r = arrow.head.row + arrow.direction.dRow
        var c = arrow.head.col + arrow.direction.dCol
        while (r in 0 until rows && c in 0 until cols) {
            if (occupied[r * cols + c]) return GridCell(r, c)
            r += arrow.direction.dRow
            c += arrow.direction.dCol
        }
        return null
    }

    /**
     * Deducts 1 heart only on the first blocked crash of a given [arrowId];
     * subsequent crashes of the same arrow leave [currentHearts] unchanged.
     */
    fun nextHeartsAfterCrash(
        currentHearts: Int,
        arrowId: Int,
        previousMistakeArrowIds: Set<Int>
    ): Int = if (arrowId in previousMistakeArrowIds) {
        currentHearts
    } else {
        (currentHearts - 1).coerceAtLeast(0)
    }

    /**
     * Finds a guaranteed removable arrow ID for the Hint booster.
     */
    fun findHintArrowId(
        remainingArrows: List<ArrowPiece>,
        rows: Int,
        cols: Int
    ): Int? {
        if (remainingArrows.isEmpty()) return null
        val occupied = BooleanArray(rows * cols)
        for (piece in remainingArrows) {
            for (cell in piece.cells) {
                occupied[cell.row * cols + cell.col] = true
            }
        }
        return remainingArrows
            .filter { isRayClearFast(it.head, it.direction, occupied, rows, cols) }
            .maxByOrNull { it.cells.size }
            ?.id
    }

    /**
     * Computes parallel-peeling wave depth (number of unlock layers).
     */
    fun computeWaveDepth(
        arrows: List<ArrowPiece>,
        rows: Int,
        cols: Int
    ): Int {
        var remaining = arrows
        var waves = 0
        val occupied = BooleanArray(rows * cols)
        while (remaining.isNotEmpty()) {
            occupied.fill(false)
            for (piece in remaining) {
                for (cell in piece.cells) {
                    occupied[cell.row * cols + cell.col] = true
                }
            }
            val nextRemaining = ArrayList<ArrowPiece>(remaining.size)
            var removedAny = false
            for (piece in remaining) {
                if (isRayClearFast(piece.head, piece.direction, occupied, rows, cols)) {
                    removedAny = true
                } else {
                    nextRemaining.add(piece)
                }
            }
            if (!removedAny) break
            remaining = nextRemaining
            waves++
        }
        return waves
    }

    private fun isRayClearFast(
        head: GridCell,
        direction: ArrowDirection,
        occupied: BooleanArray,
        rows: Int,
        cols: Int
    ): Boolean {
        var r = head.row + direction.dRow
        var c = head.col + direction.dCol
        while (r in 0 until rows && c in 0 until cols) {
            if (occupied[r * cols + c]) return false
            r += direction.dRow
            c += direction.dCol
        }
        return true
    }

    private fun generateBestSolvableBoard(
        spec: LevelSpec,
        baseSeed: Long
    ): List<ArrowPiece> {
        if (spec.candidates <= 1) {
            return generateSolvableBoard(spec, baseSeed)
        }

        var bestBoard: List<ArrowPiece>? = null
        var bestScore = Int.MIN_VALUE

        for (i in 0 until spec.candidates) {
            val candidate = generateSolvableBoard(spec, baseSeed + i * 7919L)
            val score = scoreBoardHardness(candidate, spec.rows, spec.cols)
            if (score > bestScore) {
                bestScore = score
                bestBoard = candidate
            }
        }

        return bestBoard ?: generateSolvableBoard(spec, baseSeed)
    }

    private fun scoreBoardHardness(
        arrows: List<ArrowPiece>,
        rows: Int,
        cols: Int
    ): Int {
        var remaining = arrows
        var waves = 0
        var firstWaveOpen = 0
        val occupied = BooleanArray(rows * cols)
        while (remaining.isNotEmpty()) {
            occupied.fill(false)
            for (piece in remaining) {
                for (cell in piece.cells) {
                    occupied[cell.row * cols + cell.col] = true
                }
            }
            val nextRemaining = ArrayList<ArrowPiece>(remaining.size)
            var removed = 0
            for (piece in remaining) {
                if (isRayClearFast(piece.head, piece.direction, occupied, rows, cols)) {
                    removed++
                } else {
                    nextRemaining.add(piece)
                }
            }
            if (removed == 0) break
            if (waves == 0) firstWaveOpen = removed
            remaining = nextRemaining
            waves++
        }
        val singleCount = arrows.count { it.cells.size == 1 }
        val longCount = arrows.count { it.cells.size >= 4 }
        val avgLen = if (arrows.isEmpty()) 0f else arrows.sumOf { it.cells.size }.toFloat() / arrows.size
        return waves * 200 + longCount * 10 - firstWaveOpen * 35 - singleCount * 35 + (avgLen * 16f).toInt()
    }

    /**
     * Builds tightly packed crisp 90-degree corridor arrows with wall-hugging turns,
     * absorbs tiny single-cell pockets into neighbors, assigns natural straight arrowheads,
     * and guarantees 100% solvability via clean cycle resolution.
     */
    private fun generateSolvableBoard(
        spec: LevelSpec,
        seed: Long
    ): List<ArrowPiece> {
        val rows = spec.rows
        val cols = spec.cols
        val rng = Random(seed)
        val visited = BooleanArray(rows * cols)
        val rawPaths = mutableListOf<MutableList<GridCell>>()

        // Prefer starting near borders/edges so outer corridors frame the labyrinth naturally
        val allStarts = buildList(rows * cols) {
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    add(GridCell(r, c))
                }
            }
        }.shuffled(rng)

        for (start in allStarts) {
            val startIdx = start.row * cols + start.col
            if (visited[startIdx]) continue

            val targetLen = rng.nextInt(spec.minPathLen, spec.maxPathLen + 1)
            val path = mutableListOf(start)
            visited[startIdx] = true

            var currentDir: ArrowDirection? = null
            var currentRun = 0
            var targetRun = rng.nextInt(spec.minRunLen, spec.maxRunLen + 1)

            while (path.size < targetLen) {
                val cur = path.last()
                var bestNext: GridCell? = null
                var bestDir: ArrowDirection? = null
                var bestScore = Int.MIN_VALUE

                for (dir in ArrowDirection.entries) {
                    val nr = cur.row + dir.dRow
                    val nc = cur.col + dir.dCol
                    if (nr !in 0 until rows || nc !in 0 until cols) continue
                    val nIdx = nr * cols + nc
                    if (visited[nIdx]) continue

                    var score = rng.nextInt(0, 14)

                    if (spec.hugBias) {
                        // Hug existing walls & parallel tracks for tight architectural corridors
                        var hugCount = 0
                        for (hd in ArrowDirection.entries) {
                            val hr = nr + hd.dRow
                            val hc = nc + hd.dCol
                            if (hr == cur.row && hc == cur.col) continue
                            if (hr !in 0 until rows || hc !in 0 until cols || visited[hr * cols + hc]) {
                                hugCount++
                            }
                        }
                        score += when (hugCount) {
                            3 -> 48 // tuck cleanly into dead-end pocket so we avoid orphan singles
                            2 -> 34 // run neatly parallel beside an existing hallway
                            1 -> 14
                            else -> 0
                        }
                    }

                    if (currentDir != null) {
                        if (dir == currentDir) {
                            // Keep runs crisp and straight, then turn sharply to form U-turns & spirals
                            score += if (currentRun < targetRun) 36 else -28
                        } else {
                            score += if (currentRun >= targetRun) 30 else -12
                        }
                    }

                    if (score > bestScore) {
                        bestScore = score
                        bestNext = GridCell(nr, nc)
                        bestDir = dir
                    }
                }

                if (bestNext == null || bestDir == null) break
                visited[bestNext.row * cols + bestNext.col] = true
                path.add(bestNext)
                if (bestDir == currentDir) {
                    currentRun++
                } else {
                    currentDir = bestDir
                    currentRun = 1
                    targetRun = rng.nextInt(spec.minRunLen, spec.maxRunLen + 1)
                }
            }

            rawPaths.add(path)
        }

        // Merge orphan 1-cell dots onto adjacent corridor endpoints for clean maze visuals
        if (spec.absorbSingles) {
            absorbSingleCellPaths(rawPaths, rows, cols, spec.maxPathLen + 6)
        }

        val initialArrows = ArrayList<ArrowPiece>(rawPaths.size)
        var nextId = 1
        for (path in rawPaths) {
            val straightPieces = orientOrSplitPath(path, visited, rows, cols, rng, spec.preferInward)
            for ((orientedPath, direction) in straightPieces) {
                initialArrows.add(ArrowPiece(id = nextId++, cells = orientedPath, direction = direction))
            }
        }

        return ensureSolvable(initialArrows, rows, cols, rng)
    }

    private fun absorbSingleCellPaths(
        paths: MutableList<MutableList<GridCell>>,
        rows: Int,
        cols: Int,
        maxMergedLen: Int
    ) {
        val owner = IntArray(rows * cols) { -1 }
        for (i in paths.indices) {
            for (cell in paths[i]) {
                owner[cell.row * cols + cell.col] = i
            }
        }

        val removed = BooleanArray(paths.size)
        for (i in paths.indices) {
            if (removed[i] || paths[i].size != 1) continue
            val cell = paths[i][0]
            var merged = false

            for (dir in ArrowDirection.entries) {
                val nr = cell.row + dir.dRow
                val nc = cell.col + dir.dCol
                if (nr !in 0 until rows || nc !in 0 until cols) continue
                val neighborIdx = owner[nr * cols + nc]
                if (neighborIdx == -1 || neighborIdx == i || removed[neighborIdx]) continue
                val neighbor = paths[neighborIdx]
                if (neighbor.size >= maxMergedLen) continue

                val neighborCell = GridCell(nr, nc)
                if (neighbor.last() == neighborCell) {
                    neighbor.add(cell)
                    owner[cell.row * cols + cell.col] = neighborIdx
                    removed[i] = true
                    merged = true
                    break
                } else if (neighbor.first() == neighborCell) {
                    neighbor.add(0, cell)
                    owner[cell.row * cols + cell.col] = neighborIdx
                    removed[i] = true
                    merged = true
                    break
                }
            }
            if (!merged) continue
        }

        if (removed.any { it }) {
            val kept = ArrayList<MutableList<GridCell>>(paths.size)
            for (i in paths.indices) {
                if (!removed[i]) kept.add(paths[i])
            }
            paths.clear()
            paths.addAll(kept)
        }
    }

    /**
     * Strictly guarantees that every multi-cell arrow points straight along its final segment
     * (never grafting a sideways 90-degree arrowhead onto the side of a shaft).
     * If a double-ended spiral traps both ends against itself, splits cleanly into straight-headed segments.
     */
    private fun orientOrSplitPath(
        path: List<GridCell>,
        occupiedBoard: BooleanArray,
        rows: Int,
        cols: Int,
        rng: Random,
        preferInward: Boolean
    ): List<Pair<List<GridCell>, ArrowDirection>> {
        if (path.size == 1) {
            val cell = path[0]
            val dir = if (preferInward) {
                ArrowDirection.entries.shuffled(rng).maxBy { distanceToEdge(cell, it, rows, cols) }
            } else {
                nearestEdgeDirection(cell, rows, cols)
            }
            return listOf(path to dir)
        }

        val forward = path
        val backward = path.reversed()
        val candidates = ArrayList<Pair<List<GridCell>, ArrowDirection>>(2)

        for (oriented in listOf(forward, backward)) {
            val head = oriented.last()
            val prev = oriented[oriented.lastIndex - 1]
            val naturalDir = directionBetween(prev, head)
            if (naturalDir != null && !rayHitsOwnBody(head, naturalDir, oriented, rows, cols)) {
                candidates.add(oriented to naturalDir)
            }
        }

        if (candidates.isNotEmpty()) {
            val chosen = if (preferInward) {
                candidates.shuffled(rng).maxBy { (oriented, dir) ->
                    val head = oriented.last()
                    countBlockersAhead(head, dir, occupiedBoard, rows, cols) * 2 +
                        distanceToEdge(head, dir, rows, cols)
                }
            } else {
                candidates.minBy { (oriented, dir) ->
                    distanceToEdge(oriented.last(), dir, rows, cols)
                }
            }
            return listOf(chosen)
        }

        // Neither end has a straight non-self-blocking ray: split cleanly in half and recurse
        val mid = path.size / 2
        val left = path.subList(0, mid).toList()
        val right = path.subList(mid, path.size).toList()
        return orientOrSplitPath(left, occupiedBoard, rows, cols, rng, preferInward) +
            orientOrSplitPath(right, occupiedBoard, rows, cols, rng, preferInward)
    }

    private fun rayHitsOwnBody(
        head: GridCell,
        dir: ArrowDirection,
        ownCells: List<GridCell>,
        rows: Int,
        cols: Int
    ): Boolean {
        val dr = dir.dRow
        val dc = dir.dCol
        for (i in 0 until ownCells.lastIndex) {
            val cell = ownCells[i]
            if (dr != 0 && cell.col == head.col) {
                val delta = (cell.row - head.row) * dr
                if (delta > 0) return true
            } else if (dc != 0 && cell.row == head.row) {
                val delta = (cell.col - head.col) * dc
                if (delta > 0) return true
            }
        }
        return false
    }

    private fun countBlockersAhead(
        head: GridCell,
        dir: ArrowDirection,
        occupiedBoard: BooleanArray,
        rows: Int,
        cols: Int
    ): Int {
        var r = head.row + dir.dRow
        var c = head.col + dir.dCol
        var count = 0
        while (r in 0 until rows && c in 0 until cols) {
            if (occupiedBoard[r * cols + c]) count++
            r += dir.dRow
            c += dir.dCol
        }
        return count
    }

    /**
     * Resolves deadlock cycles while strictly preserving straight-aligned arrowheads:
     * 1) Reverse/keep along natural final segment to escape unpeeled set.
     * 2) Redirect single-cell arrows to any clear ray escaping unpeeled set.
     * 3) Smart-split a multi-cell arrow so at least one half exits straight out of unpeeled set.
     * 4) Ultimate fallback: split outermost arrow into straight single-cell arrows.
     */
    private fun ensureSolvable(
        initialArrows: List<ArrowPiece>,
        rows: Int,
        cols: Int,
        rng: Random
    ): List<ArrowPiece> {
        val working = initialArrows.toMutableList()
        var nextId = (working.maxOfOrNull { it.id } ?: 0) + 1
        val occupied = BooleanArray(rows * cols)
        val unpeeledGrid = BooleanArray(rows * cols)
        val maxGuards = (rows * cols * 4).coerceAtLeast(1000)

        var guard = 0
        while (guard < maxGuards) {
            guard++
            val unpeeled = findUnpeeledArrowsFast(working, rows, cols, occupied)
            if (unpeeled.isEmpty()) return working

            unpeeledGrid.fill(false)
            for (p in unpeeled) {
                for (c in p.cells) {
                    unpeeledGrid[c.row * cols + c.col] = true
                }
            }

            // Pass 1: Natural straight-segment reversal/orientation escaping unpeeled set
            var resolved = false
            val sortedUnpeeled = unpeeled.sortedBy { minDistanceToEdge(it.head, rows, cols) }
            for (target in sortedUnpeeled) {
                val naturalRedirect = tryRedirectNatural(target, unpeeledGrid, rows, cols)
                if (naturalRedirect != null) {
                    val idx = working.indexOfFirst { it.id == target.id }
                    if (idx >= 0) {
                        working[idx] = naturalRedirect
                        resolved = true
                        break
                    }
                }
            }
            if (resolved) continue

            // Pass 2: Single-cell arrows can rotate freely because they have no bend
            for (target in sortedUnpeeled) {
                if (target.cells.size != 1) continue
                val singleRedirect = tryRedirectSingleCell(target, unpeeledGrid, rows, cols)
                if (singleRedirect != null) {
                    val idx = working.indexOfFirst { it.id == target.id }
                    if (idx >= 0) {
                        working[idx] = singleRedirect
                        resolved = true
                        break
                    }
                }
            }
            if (resolved) continue

            // Pass 3: Split a multi-cell arrow at a point where at least one half exits straight
            val smartSplit = findBestStraightSplit(sortedUnpeeled, unpeeledGrid, rows, cols, rng)
            if (smartSplit != null) {
                val (targetId, newPieces) = smartSplit
                val idx = working.indexOfFirst { it.id == targetId }
                if (idx >= 0) {
                    working.removeAt(idx)
                    for ((cells, dir) in newPieces) {
                        working.add(ArrowPiece(id = nextId++, cells = cells, direction = dir))
                    }
                    continue
                }
            }

            // Pass 4: Halve longest multi-cell arrow keeping straight arrowheads
            val longTarget = sortedUnpeeled.firstOrNull { it.cells.size >= 4 }
            if (longTarget != null) {
                val idx = working.indexOfFirst { it.id == longTarget.id }
                if (idx >= 0) {
                    working.removeAt(idx)
                    val mid = longTarget.cells.size / 2
                    val parts = orientOrSplitPath(longTarget.cells.subList(0, mid).toList(), unpeeledGrid, rows, cols, rng, false) +
                        orientOrSplitPath(longTarget.cells.subList(mid, longTarget.cells.size).toList(), unpeeledGrid, rows, cols, rng, false)
                    for ((cells, dir) in parts) {
                        working.add(ArrowPiece(id = nextId++, cells = cells, direction = dir))
                    }
                    continue
                }
            }

            // Pass 5: Last-resort single-cell split on the outermost arrow
            val outer = sortedUnpeeled.first()
            val idx = working.indexOfFirst { it.id == outer.id }
            if (idx < 0) break
            working.removeAt(idx)
            val orderedCells = outer.cells.sortedBy { minDistanceToEdge(it, rows, cols) }
            for (cell in orderedCells) {
                val bestDir = ArrowDirection.entries
                    .sortedBy { distanceToEdge(cell, it, rows, cols) }
                    .firstOrNull { dir -> isRayClearFast(cell, dir, unpeeledGrid, rows, cols) }
                    ?: nearestEdgeDirection(cell, rows, cols)
                working.add(ArrowPiece(id = nextId++, cells = listOf(cell), direction = bestDir))
                unpeeledGrid[cell.row * cols + cell.col] = false
            }
        }

        // Ultimate safety guarantee: force any leftover deadlocked arrows outward by layer
        val remaining = findUnpeeledArrowsFast(working, rows, cols, occupied)
        if (remaining.isNotEmpty()) {
            val remainingIds = remaining.mapTo(HashSet()) { it.id }
            working.removeAll { it.id in remainingIds }
            val cells = remaining.flatMap { it.cells }.sortedBy { minDistanceToEdge(it, rows, cols) }
            for (cell in cells) {
                working.add(ArrowPiece(id = nextId++, cells = listOf(cell), direction = nearestEdgeDirection(cell, rows, cols)))
            }
        }
        return working
    }

    private fun findBestStraightSplit(
        sortedUnpeeled: List<ArrowPiece>,
        unpeeledGrid: BooleanArray,
        rows: Int,
        cols: Int,
        rng: Random
    ): Pair<Int, List<Pair<List<GridCell>, ArrowDirection>>>? {
        for (target in sortedUnpeeled) {
            if (target.cells.size < 3) continue
            // Try balanced split indices first so we keep sleek multi-cell corridors
            val mid = target.cells.size / 2
            val splitIndices = (1 until target.cells.size).sortedBy { abs(it - mid) }
            for (k in splitIndices) {
                val partA = target.cells.subList(0, k).toList()
                val partB = target.cells.subList(k, target.cells.size).toList()
                val aPieces = orientOrSplitPath(partA, unpeeledGrid, rows, cols, rng, false)
                val bPieces = orientOrSplitPath(partB, unpeeledGrid, rows, cols, rng, false)
                val aEscapes = aPieces.any { (c, d) -> isRayClearFast(c.last(), d, unpeeledGrid, rows, cols) }
                val bEscapes = bPieces.any { (c, d) -> isRayClearFast(c.last(), d, unpeeledGrid, rows, cols) }
                if (aEscapes || bEscapes) {
                    return target.id to (aPieces + bPieces)
                }
            }
        }
        return null
    }

    private fun tryRedirectNatural(
        piece: ArrowPiece,
        occupied: BooleanArray,
        rows: Int,
        cols: Int
    ): ArrowPiece? {
        if (piece.cells.size < 2) return null
        for (cells in listOf(piece.cells, piece.cells.reversed())) {
            val head = cells.last()
            val prev = cells[cells.lastIndex - 1]
            val naturalDir = directionBetween(prev, head) ?: continue
            if (isRayClearFast(head, naturalDir, occupied, rows, cols)) {
                return piece.copy(cells = cells, direction = naturalDir)
            }
        }
        return null
    }

    private fun tryRedirectSingleCell(
        piece: ArrowPiece,
        occupied: BooleanArray,
        rows: Int,
        cols: Int
    ): ArrowPiece? {
        if (piece.cells.size != 1) return null
        val head = piece.cells[0]
        val orderedDirs = ArrowDirection.entries.sortedBy { distanceToEdge(head, it, rows, cols) }
        for (dir in orderedDirs) {
            if (isRayClearFast(head, dir, occupied, rows, cols)) {
                return piece.copy(direction = dir)
            }
        }
        return null
    }

    private fun findUnpeeledArrowsFast(
        arrows: List<ArrowPiece>,
        rows: Int,
        cols: Int,
        occupied: BooleanArray
    ): List<ArrowPiece> {
        var remaining = arrows
        while (remaining.isNotEmpty()) {
            occupied.fill(false)
            for (piece in remaining) {
                for (cell in piece.cells) {
                    occupied[cell.row * cols + cell.col] = true
                }
            }
            val nextRemaining = ArrayList<ArrowPiece>(remaining.size)
            var removedAny = false
            for (piece in remaining) {
                if (isRayClearFast(piece.head, piece.direction, occupied, rows, cols)) {
                    removedAny = true
                } else {
                    nextRemaining.add(piece)
                }
            }
            if (!removedAny) break
            remaining = nextRemaining
        }
        return remaining
    }

    private fun directionBetween(from: GridCell, to: GridCell): ArrowDirection? {
        val dr = to.row - from.row
        val dc = to.col - from.col
        if (abs(dr) + abs(dc) != 1) return null
        return ArrowDirection.entries.firstOrNull { it.dRow == dr && it.dCol == dc }
    }

    private fun minDistanceToEdge(cell: GridCell, rows: Int, cols: Int): Int =
        minOf(cell.row, rows - 1 - cell.row, cell.col, cols - 1 - cell.col)

    private fun distanceToEdge(cell: GridCell, dir: ArrowDirection, rows: Int, cols: Int): Int =
        when (dir) {
            ArrowDirection.UP -> cell.row
            ArrowDirection.DOWN -> rows - 1 - cell.row
            ArrowDirection.LEFT -> cell.col
            ArrowDirection.RIGHT -> cols - 1 - cell.col
        }

    private fun nearestEdgeDirection(cell: GridCell, rows: Int, cols: Int): ArrowDirection =
        ArrowDirection.entries.minBy { distanceToEdge(cell, it, rows, cols) }

    private data class LevelSpec(
        val rows: Int,
        val cols: Int,
        val minPathLen: Int,
        val maxPathLen: Int,
        val minRunLen: Int,
        val maxRunLen: Int,
        val hugBias: Boolean,
        val absorbSingles: Boolean,
        val preferInward: Boolean,
        val candidates: Int,
        val difficulty: DifficultyTier
    )
}
