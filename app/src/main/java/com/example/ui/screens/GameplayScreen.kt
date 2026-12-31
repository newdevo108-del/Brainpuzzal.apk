package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.ArrowDirection
import com.example.game.ArrowPiece
import com.example.game.GridCell
import com.example.game.PuzzleMode
import com.example.ui.ActivePuzzleState
import com.example.ui.theme.AppBackground
import com.example.ui.theme.ArrowBlockedRed
import com.example.ui.theme.ArrowHintGold
import com.example.ui.theme.ArrowNavy
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueSoft
import com.example.ui.theme.CardSurface
import com.example.ui.theme.CardSurfaceSubtle
import com.example.ui.theme.DangerRed
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PrivacyIndigo
import com.example.ui.theme.TrophyGold
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GameplayScreen(
    puzzleState: ActivePuzzleState,
    hintsRemaining: Int,
    hintsEnabled: Boolean = true,
    showAds: Boolean,
    nextLevelNumber: Int,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onArrowTap: (Int) -> Unit,
    onHintClick: () -> Unit,
    onToggleGridGuide: () -> Unit,
    onRestart: () -> Unit,
    onContinueAfterOutOfHearts: () -> Unit,
    onNextLevel: () -> Unit
) {
    var zoomScale by remember(puzzleState.board) { mutableFloatStateOf(1f) }
    var panOffset by remember(puzzleState.board) { mutableStateOf(Offset.Zero) }

    // Concurrent snake-like path slither animations for cleared arrows (matching gameplay video)
    val flyProgresses = remember(puzzleState.board) { mutableStateMapOf<Int, Float>() }
    for (flying in puzzleState.flyingArrows) {
        key(flying.id) {
            LaunchedEffect(flying.id) {
                val anim = Animatable(0f)
                flyProgresses[flying.id] = 0f
                anim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutLinearInEasing)
                ) {
                    flyProgresses[flying.id] = value
                }
            }
        }
    }

    // Blocked arrow forward thrust-to-blocker and recoil animation (matching 00:14-00:15 in video)
    val lungeAnim = remember { Animatable(0f) }
    LaunchedEffect(puzzleState.blockedAttempt?.triggerCount) {
        if (puzzleState.blockedAttempt != null) {
            lungeAnim.snapTo(0f)
            lungeAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 125, easing = FastOutLinearInEasing)
            )
            lungeAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        } else {
            lungeAnim.snapTo(0f)
        }
    }

    // Red screen-edge vignette pulse when player taps a blocked arrow (matching gameplay video)
    val redVignetteAlpha = remember { Animatable(0f) }
    LaunchedEffect(puzzleState.redFlashTrigger) {
        if (puzzleState.redFlashTrigger > 0) {
            redVignetteAlpha.snapTo(0.58f)
            redVignetteAlpha.animateTo(0f, tween(durationMillis = 480, easing = FastOutSlowInEasing))
        }
    }

    // Pulsing golden hint animation
    val infiniteTransition = rememberInfiniteTransition(label = "hint_pulse")
    val hintPulse by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "hint_alpha"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
        // Top Header Bar matching video: Back | Level X | Reset + Settings
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("gameplay_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                    contentDescription = "Back",
                    tint = BrandBlue,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = puzzleState.board.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                    fontWeight = FontWeight.Bold
                )
                if (puzzleState.movesCount > 0) {
                    Text(
                        text = "${puzzleState.movesCount} moves",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onRestart,
                    modifier = Modifier.testTag("gameplay_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Restart Puzzle",
                        tint = InkSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("gameplay_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = BrandBlue,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Status Pill Row: Remaining Arrows | 3 Hearts | Difficulty Badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = CardSurfaceSubtle,
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NearMe,
                        contentDescription = "Arrows left",
                        tint = ArrowNavy,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${puzzleState.remainingArrows.size}",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { index ->
                    val filled = index < puzzleState.heartsRemaining
                    Icon(
                        imageVector = if (filled) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (filled) "Heart remaining" else "Heart lost",
                        tint = if (filled) DangerRed else Color(0xFFD5DCE6),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Surface(
                color = CardSurfaceSubtle,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = puzzleState.board.difficulty.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        // Interactive Zoomable & Pannable Arrow Puzzle Canvas
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
        ) {
            val density = LocalDensity.current
            val canvasWidthPx = with(density) { maxWidth.toPx() }
            val canvasHeightPx = with(density) { maxHeight.toPx() }
            val rows = puzzleState.board.rows
            val cols = puzzleState.board.cols
            val padPx = with(density) {
                if (maxOf(rows, cols) >= 22) 4.dp.toPx() else 8.dp.toPx()
            }

            val baseCellSize = minOf(
                (canvasWidthPx - padPx * 2) / cols,
                (canvasHeightPx - padPx * 2) / rows
            ).coerceAtLeast(10f)

            val boardWidth = baseCellSize * cols
            val boardHeight = baseCellSize * rows
            val baseOriginX = (canvasWidthPx - boardWidth) / 2f
            val baseOriginY = (canvasHeightPx - boardHeight) / 2f

            // Map cell -> arrowId for instant O(1) tap lookup
            val cellToArrowId = remember(puzzleState.remainingArrows) {
                buildMap {
                    for (arrow in puzzleState.remainingArrows) {
                        for (cell in arrow.cells) {
                            put(cell, arrow.id)
                        }
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("puzzle_board_canvas")
                    .pointerInput(puzzleState.board) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (zoomScale * zoom).coerceIn(0.85f, 4.5f)
                            val maxPanX = (canvasWidthPx * (nextScale - 0.8f) * 0.55f).coerceAtLeast(60f)
                            val maxPanY = (canvasHeightPx * (nextScale - 0.8f) * 0.55f).coerceAtLeast(60f)
                            zoomScale = nextScale
                            panOffset = Offset(
                                x = (panOffset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                y = (panOffset.y + pan.y).coerceIn(-maxPanY, maxPanY)
                            )
                        }
                    }
                    .pointerInput(puzzleState.remainingArrows, zoomScale, panOffset) {
                        detectTapGestures { tapPos ->
                            val centerX = canvasWidthPx / 2f
                            val centerY = canvasHeightPx / 2f
                            val unscaledX = (tapPos.x - centerX - panOffset.x) / zoomScale + centerX
                            val unscaledY = (tapPos.y - centerY - panOffset.y) / zoomScale + centerY

                            val colF = (unscaledX - baseOriginX) / baseCellSize
                            val rowF = (unscaledY - baseOriginY) / baseCellSize
                            val tappedCol = colF.toInt()
                            val tappedRow = rowF.toInt()

                            val directHit = if (tappedRow in 0 until rows && tappedCol in 0 until cols) {
                                cellToArrowId[GridCell(tappedRow, tappedCol)]
                            } else null

                            if (directHit != null) {
                                onArrowTap(directHit)
                            } else {
                                // Forgiving nearest-cell fallback within 0.70 cell radius for dense Expert/Master grids
                                var bestId: Int? = null
                                var bestDist = 0.70f
                                for ((cell, id) in cellToArrowId) {
                                    val dx = colF - (cell.col + 0.5f)
                                    val dy = rowF - (cell.row + 0.5f)
                                    val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                                    if (dist < bestDist) {
                                        bestDist = dist
                                        bestId = id
                                    }
                                }
                                bestId?.let(onArrowTap)
                            }
                        }
                    }
            ) {
                val centerX = size.width / 2f
                val centerY = size.height / 2f
                val cellSize = baseCellSize * zoomScale
                val originX = (baseOriginX - centerX) * zoomScale + centerX + panOffset.x
                val originY = (baseOriginY - centerY) * zoomScale + centerY + panOffset.y

                // Grid Guide Booster: subtle vertical & horizontal projection rays from arrow heads matching video
                if (puzzleState.gridGuideEnabled) {
                    val rayColor = Color(0xFFB7CEF4)
                    for (arrow in puzzleState.remainingArrows) {
                        val start = cellCenter(arrow.head, originX, originY, cellSize)
                        val end = when (arrow.direction) {
                            ArrowDirection.UP -> Offset(start.x, originY)
                            ArrowDirection.DOWN -> Offset(start.x, originY + rows * cellSize)
                            ArrowDirection.LEFT -> Offset(originX, start.y)
                            ArrowDirection.RIGHT -> Offset(originX + cols * cellSize, start.y)
                        }
                        drawLine(
                            color = rayColor,
                            start = start,
                            end = end,
                            strokeWidth = (cellSize * 0.06f).coerceIn(1.4f, 2.8f)
                        )
                    }
                } else if (maxOf(rows, cols) <= 18) {
                    // Ultra-subtle guide dots on smaller grids; keep dense Master mazes crisp pure white like screenshot
                    val dotColor = Color(0xFFEBF0F7)
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            drawCircle(
                                color = dotColor,
                                radius = (cellSize * 0.048f).coerceIn(1.2f, 3f),
                                center = cellCenter(GridCell(r, c), originX, originY, cellSize)
                            )
                        }
                    }
                }

                // Draw all remaining arrows (persisting red highlight on mistakeArrowIds & thrust-recoil on blocked tap)
                val activeBlocked = puzzleState.blockedAttempt
                for (arrow in puzzleState.remainingArrows) {
                    val isBlockedLunge = activeBlocked?.arrowId == arrow.id
                    val isMistakeRed = arrow.id in puzzleState.mistakeArrowIds
                    val isHinted = puzzleState.hintedArrowId == arrow.id

                    val strokeColor = when {
                        isBlockedLunge || isMistakeRed -> ArrowBlockedRed
                        isHinted -> ArrowHintGold
                        else -> ArrowNavy
                    }

                    if (isHinted) {
                        drawArrowPiece(
                            arrow = arrow,
                            originX = originX,
                            originY = originY,
                            cellSize = cellSize,
                            offset = Offset.Zero,
                            color = ArrowHintGold.copy(alpha = 0.28f * hintPulse),
                            strokeMultiplier = 2.4f
                        )
                    }

                    if (isBlockedLunge && activeBlocked != null) {
                        drawBlockedLungeArrow(
                            arrow = arrow,
                            blockingCell = activeBlocked.blockingCell,
                            originX = originX,
                            originY = originY,
                            cellSize = cellSize,
                            lungeProgress = lungeAnim.value,
                            color = strokeColor
                        )
                    } else {
                        drawArrowPiece(
                            arrow = arrow,
                            originX = originX,
                            originY = originY,
                            cellSize = cellSize,
                            offset = Offset.Zero,
                            color = strokeColor,
                            strokeMultiplier = 1f
                        )
                    }
                }

                // Draw concurrently slithering arrows following their own bends smoothly off the board
                for (flying in puzzleState.flyingArrows) {
                    val progress = (flyProgresses[flying.id] ?: 0f).coerceIn(0f, 1f)
                    drawSlitheringArrow(
                        arrow = flying,
                        originX = originX,
                        originY = originY,
                        cellSize = cellSize,
                        progress = progress,
                        color = BrandBlue
                    )
                }
            }

            // Compact Floating Zoom Controls in top-right of board
            Surface(
                color = CardSurface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(999.dp),
                shadowElevation = 3.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    IconButton(
                        onClick = {
                            zoomScale = (zoomScale - 0.25f).coerceAtLeast(0.85f)
                            if (zoomScale <= 1.05f) panOffset = Offset.Zero
                        },
                        modifier = Modifier.testTag("zoom_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Zoom out",
                            tint = InkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "${(zoomScale * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            }
                            .padding(horizontal = 4.dp)
                    )
                    IconButton(
                        onClick = { zoomScale = (zoomScale + 0.25f).coerceAtMost(4.5f) },
                        modifier = Modifier.testTag("zoom_in_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Zoom in",
                            tint = BrandBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Bottom 2-Button Booster Dock matching video screenshot (Hint + Grid Ruler)
        Surface(
            color = AppBackground,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Hint Lightbulb Button (only visible when Admin Hints toggle is ON)
                if (hintsEnabled) {
                    val hintBadge = when {
                        hintsRemaining > 0 -> "$hintsRemaining"
                        showAds -> "Ad"
                        else -> "+3"
                    }
                    BoosterCircleButton(
                        icon = Icons.Rounded.Lightbulb,
                        iconTint = TrophyGold,
                        label = "Hint",
                        badgeText = hintBadge,
                        active = puzzleState.hintedArrowId != null,
                        testTag = "gameplay_hint_button",
                        onClick = onHintClick
                    )
                }

                // Grid Booster Ruler Button
                BoosterCircleButton(
                    icon = Icons.Rounded.Straighten,
                    iconTint = PrivacyIndigo,
                    label = "Grid",
                    badgeText = if (puzzleState.gridGuideEnabled) "ON" else null,
                    active = puzzleState.gridGuideEnabled,
                    testTag = "gameplay_grid_booster_button",
                    onClick = onToggleGridGuide
                )
            }
        }
        }

        // Red Screen-Edge Vignette Glow on Wrong Tap (matches 00:08–00:09 of the gameplay video)
        if (redVignetteAlpha.value > 0.01f) {
            val vignetteColor = DangerRed.copy(alpha = redVignetteAlpha.value)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val borderDepth = minOf(size.width, size.height) * 0.18f
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(vignetteColor, Color.Transparent),
                        startY = 0f,
                        endY = borderDepth
                    )
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, vignetteColor),
                        startY = size.height - borderDepth,
                        endY = size.height
                    )
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(vignetteColor, Color.Transparent),
                        startX = 0f,
                        endX = borderDepth * 0.85f
                    )
                )
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, vignetteColor),
                        startX = size.width - borderDepth * 0.85f,
                        endX = size.width
                    )
                )
            }
        }

        // Full-Screen Celebratory Winner Image Overlay with Automatic Next-Game Launch
        AnimatedVisibility(
            visible = puzzleState.isVictory,
            enter = fadeIn(tween(durationMillis = 240, delayMillis = 220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize()
        ) {
            WinnerCelebrationOverlay(
                puzzleState = puzzleState,
                nextLevelNumber = nextLevelNumber,
                onStartNextGame = onNextLevel,
                onGoHome = onBack
            )
        }

        // Video-Matched "Out of Lives!" Modal Overlay (00:15 in video)
        AnimatedVisibility(
            visible = puzzleState.isOutOfHearts,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.fillMaxSize()
        ) {
            OutOfLivesModal(
                showContinueButton = showAds,
                onContinue = onContinueAfterOutOfHearts,
                onRestart = onRestart
            )
        }
    }
}

@Composable
private fun OutOfLivesModal(
    showContinueButton: Boolean,
    onContinue: () -> Unit,
    onRestart: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } }
            .background(Color(0x780F172A))
            .padding(28.dp)
            .testTag("out_of_lives_modal"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = CardSurface,
            shadowElevation = 20.dp,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Out of Lives!",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                // Soft circular medallion with Red Heart (+1 badge shown only when AdMob Continue is ON)
                Box(
                    modifier = Modifier.size(96.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF3F6FA)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Extra Life",
                            tint = Color(0xFFF04438),
                            modifier = Modifier.size(48.dp)
                        )
                    }
                    if (showContinueButton) {
                        Surface(
                            color = BrandBlue,
                            shape = CircleShape,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "+1",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))

                if (showContinueButton) {
                    Button(
                        onClick = onContinue,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("out_of_hearts_continue_button")
                    ) {
                        Text(
                            text = "Continue",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.PlayCircleOutline,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    TextButton(
                        onClick = onRestart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("out_of_hearts_restart_button")
                    ) {
                        Text(
                            text = "Restart Game",
                            style = MaterialTheme.typography.titleSmall,
                            color = BrandBlue,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Button(
                        onClick = onRestart,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("out_of_hearts_restart_button")
                    ) {
                        Text(
                            text = "Restart Game",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WinnerCelebrationOverlay(
    puzzleState: ActivePuzzleState,
    nextLevelNumber: Int,
    onStartNextGame: () -> Unit,
    onGoHome: () -> Unit
) {
    val autoAdvanceDurationMs = 2400
    val cardScale = remember(puzzleState.board) { Animatable(0.76f) }
    val trophyScale = remember(puzzleState.board) { Animatable(0.6f) }
    val countdownProgress = remember(puzzleState.board) { Animatable(0f) }
    var actionTaken by remember(puzzleState.board) { mutableStateOf(false) }

    LaunchedEffect(puzzleState.board) {
        cardScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    LaunchedEffect(puzzleState.board) {
        trophyScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow
            )
        )
    }

    // Automatic next-game timer: shows winner trophy image then launches next game automatically
    LaunchedEffect(puzzleState.board) {
        countdownProgress.snapTo(0f)
        countdownProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = autoAdvanceDurationMs, easing = LinearEasing)
        )
        if (!actionTaken) {
            actionTaken = true
            onStartNextGame()
        }
    }

    val sparkleTransition = rememberInfiniteTransition(label = "winner_sparkles")
    val sparklePhase by sparkleTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "sparkle_phase"
    )

    val secondsLeft = (((1f - countdownProgress.value) * (autoAdvanceDurationMs / 1000f))
        .toInt() + 1).coerceIn(1, 3)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } }
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xD90E2346),
                        Color(0xE6163468),
                        Color(0xEB0D1D3B)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("winner_celebration_overlay"),
        contentAlignment = Alignment.Center
    ) {
        // Subtle floating celebration confetti dots behind the winner card
        Canvas(modifier = Modifier.fillMaxSize()) {
            val colors = listOf(TrophyGold, Color(0xFF4BA3FF), Color(0xFFFFD86B), Color(0xFF5CE1A8), Color.White)
            for (i in 0 until 22) {
                val seedX = ((i * 73 + 19) % 100) / 100f
                val baseY = ((i * 41 + 11) % 100) / 100f
                val y = ((baseY + sparklePhase * (0.4f + (i % 3) * 0.25f)) % 1f) * size.height
                val x = seedX * size.width + sin((sparklePhase * 2 * PI + i).toDouble()).toFloat() * 14f
                val radius = (4f + (i % 4) * 2.5f)
                drawCircle(
                    color = colors[i % colors.size].copy(alpha = 0.65f),
                    radius = radius,
                    center = Offset(x, y)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(32.dp),
            color = CardSurface,
            shadowElevation = 24.dp,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = cardScale.value
                    scaleY = cardScale.value
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Golden WINNER Pill Badge
                Surface(
                    color = TrophyGold.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = TrophyGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "WINNER!",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFFB57B00),
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Prominent Winner Trophy Image
                Box(
                    modifier = Modifier
                        .size(182.dp)
                        .graphicsLayer {
                            scaleX = trophyScale.value
                            scaleY = trophyScale.value
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFFF6D6),
                                    Color.White
                                )
                            )
                        )
                        .border(3.dp, TrophyGold.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_trophy_gold_1797274353088),
                        contentDescription = "Winner Trophy",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(152.dp)
                            .clip(CircleShape)
                            .testTag("winner_trophy_image")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "${puzzleState.board.title} Cleared!",
                    style = MaterialTheme.typography.headlineSmall,
                    color = InkPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Completed in ${puzzleState.movesCount} moves",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    color = BrandBlueSoft,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "+${puzzleState.earnedPoints} Points",
                        style = MaterialTheme.typography.titleMedium,
                        color = BrandBlue,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Smooth Automatic Next-Game Progress Indicator
                Text(
                    text = "Starting Level $nextLevelNumber in ${secondsLeft}s...",
                    style = MaterialTheme.typography.labelLarge,
                    color = BrandBlue,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("winner_auto_next_label")
                )

                Spacer(modifier = Modifier.height(8.dp))

                LinearProgressIndicator(
                    progress = { countdownProgress.value.coerceIn(0f, 1f) },
                    color = BrandBlue,
                    trackColor = BrandBlueSoft,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (!actionTaken) {
                                actionTaken = true
                                onGoHome()
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("winner_home_button")
                    ) {
                        Text("Home", fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            if (!actionTaken) {
                                actionTaken = true
                                onStartNextGame()
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("victory_continue_button")
                    ) {
                        Text(
                            text = "Play Now",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BoosterCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    label: String,
    badgeText: String?,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.TopEnd) {
            Surface(
                onClick = onClick,
                shape = CircleShape,
                color = CardSurface,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(62.dp)
                    .then(
                        if (active) Modifier.border(2.5.dp, BrandBlue, CircleShape)
                        else Modifier
                    )
                    .testTag(testTag)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = iconTint,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            if (badgeText != null) {
                Surface(
                    color = BrandBlue,
                    shape = CircleShape,
                    modifier = Modifier.shadow(2.dp, CircleShape)
                ) {
                    Text(
                        text = badgeText,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = InkPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun cellCenter(cell: GridCell, originX: Float, originY: Float, cellSize: Float): Offset =
    Offset(
        x = originX + (cell.col + 0.5f) * cellSize,
        y = originY + (cell.row + 0.5f) * cellSize
    )

private fun buildArrowSpinePoints(
    arrow: ArrowPiece,
    originX: Float,
    originY: Float,
    cellSize: Float,
    offset: Offset = Offset.Zero
): List<Offset> {
    val headCenter = cellCenter(arrow.head, originX, originY, cellSize) + offset
    val tipPoint = headCenter + Offset(
        arrow.direction.dCol * cellSize * 0.44f,
        arrow.direction.dRow * cellSize * 0.44f
    )
    return if (arrow.cells.size == 1) {
        val tailPoint = headCenter - Offset(
            arrow.direction.dCol * cellSize * 0.36f,
            arrow.direction.dRow * cellSize * 0.36f
        )
        listOf(tailPoint, tipPoint)
    } else {
        buildList(arrow.cells.size + 1) {
            for (cell in arrow.cells) {
                add(cellCenter(cell, originX, originY, cellSize) + offset)
            }
            add(tipPoint)
        }
    }
}

private fun polylineLength(points: List<Offset>): Float {
    var total = 0f
    for (i in 0 until points.lastIndex) {
        val dx = points[i + 1].x - points[i].x
        val dy = points[i + 1].y - points[i].y
        total += hypot(dx, dy)
    }
    return total
}

private fun slicePolyline(points: List<Offset>, startDist: Float, endDist: Float): List<Offset> {
    if (points.size < 2 || endDist <= startDist) return emptyList()
    val result = mutableListOf<Offset>()
    var acc = 0f

    for (i in 0 until points.lastIndex) {
        val a = points[i]
        val b = points[i + 1]
        val segLen = hypot(b.x - a.x, b.y - a.y)
        if (segLen <= 0.0001f) continue
        val segStart = acc
        val segEnd = acc + segLen

        if (segEnd >= startDist && segStart <= endDist) {
            if (result.isEmpty()) {
                val t0 = ((startDist - segStart) / segLen).coerceIn(0f, 1f)
                result.add(Offset(a.x + (b.x - a.x) * t0, a.y + (b.y - a.y) * t0))
            }
            if (segEnd <= endDist) {
                result.add(b)
            } else {
                val t1 = ((endDist - segStart) / segLen).coerceIn(0f, 1f)
                result.add(Offset(a.x + (b.x - a.x) * t1, a.y + (b.y - a.y) * t1))
                break
            }
        }
        acc = segEnd
    }
    return result
}

private fun DrawScope.drawSlitheringArrow(
    arrow: ArrowPiece,
    originX: Float,
    originY: Float,
    cellSize: Float,
    progress: Float,
    color: Color
) {
    val spine = buildArrowSpinePoints(arrow, originX, originY, cellSize)
    val spineLen = polylineLength(spine)
    if (spine.size < 2 || spineLen <= 0.5f) return

    val tipPoint = spine.last()
    val distToEdge = when (arrow.direction) {
        ArrowDirection.UP -> tipPoint.y
        ArrowDirection.DOWN -> size.height - tipPoint.y
        ArrowDirection.LEFT -> tipPoint.x
        ArrowDirection.RIGHT -> size.width - tipPoint.x
    }.coerceAtLeast(cellSize)

    val exitExtension = distToEdge + spineLen + cellSize * 2f
    val exitPoint = tipPoint + Offset(
        arrow.direction.dCol * exitExtension,
        arrow.direction.dRow * exitExtension
    )
    val rail = spine + exitPoint
    val totalTravel = distToEdge + spineLen + cellSize * 1.1f
    val windowStart = progress * totalTravel
    val windowEnd = windowStart + spineLen

    val sliced = slicePolyline(rail, windowStart, windowEnd)
    if (sliced.size < 2) return

    val alpha = if (progress < 0.85f) 1f else ((1f - progress) / 0.15f).coerceIn(0f, 1f)
    drawSpineAndArrowHead(
        spinePoints = sliced,
        direction = arrow.direction,
        cellSize = cellSize,
        color = color.copy(alpha = alpha),
        strokeMultiplier = 1.05f
    )
}

private fun DrawScope.drawBlockedLungeArrow(
    arrow: ArrowPiece,
    blockingCell: GridCell?,
    originX: Float,
    originY: Float,
    cellSize: Float,
    lungeProgress: Float,
    color: Color
) {
    val spine = buildArrowSpinePoints(arrow, originX, originY, cellSize)
    if (spine.size < 2) return

    val headCenter = cellCenter(arrow.head, originX, originY, cellSize)
    val tipPoint = spine.last()
    val maxLungePx = if (blockingCell != null) {
        val blockerCenter = cellCenter(blockingCell, originX, originY, cellSize)
        val rawDistPx = (blockerCenter.x - headCenter.x) * arrow.direction.dCol +
            (blockerCenter.y - headCenter.y) * arrow.direction.dRow
        (rawDistPx - cellSize * 0.62f).coerceAtLeast(cellSize * 0.20f)
    } else {
        cellSize * 0.34f
    }

    val currentLungePx = maxLungePx * lungeProgress.coerceAtLeast(0f)
    val extendedTip = tipPoint + Offset(
        arrow.direction.dCol * currentLungePx,
        arrow.direction.dRow * currentLungePx
    )
    val lungedSpine = spine.dropLast(1) + extendedTip
    drawSpineAndArrowHead(
        spinePoints = lungedSpine,
        direction = arrow.direction,
        cellSize = cellSize,
        color = color,
        strokeMultiplier = 1f
    )
}

private fun DrawScope.drawArrowPiece(
    arrow: ArrowPiece,
    originX: Float,
    originY: Float,
    cellSize: Float,
    offset: Offset,
    color: Color,
    strokeMultiplier: Float
) {
    val spine = buildArrowSpinePoints(arrow, originX, originY, cellSize, offset)
    drawSpineAndArrowHead(
        spinePoints = spine,
        direction = arrow.direction,
        cellSize = cellSize,
        color = color,
        strokeMultiplier = strokeMultiplier
    )
}

private fun DrawScope.drawSpineAndArrowHead(
    spinePoints: List<Offset>,
    direction: ArrowDirection,
    cellSize: Float,
    color: Color,
    strokeMultiplier: Float
) {
    if (spinePoints.size < 2) return
    val baseStrokeW = (cellSize * 0.19f).coerceIn(1.7.dp.toPx(), 6.8.dp.toPx())
    val strokeW = baseStrokeW * strokeMultiplier

    // Rounded-vertex arrowhead proportioned directly to shaft thickness (matching reference close-up):
    // Visible width ≈ 2.86 * baseStrokeW, visible height ≈ 3.05 * baseStrokeW
    val coreHalfWidth = baseStrokeW * 1.18f
    val coreHeight = baseStrokeW * 2.55f
    val headCornerRound = baseStrokeW * 0.50f * (if (strokeMultiplier > 1.2f) strokeMultiplier * 0.85f else 1f)

    val dirX = direction.dCol.toFloat()
    val dirY = direction.dRow.toFloat()
    val perpX = -dirY
    val perpY = dirX

    val tipPoint = spinePoints.last()
    val prevPoint = spinePoints[spinePoints.lastIndex - 1]
    val lastSegLen = hypot(tipPoint.x - prevPoint.x, tipPoint.y - prevPoint.y)

    // Keep outer visible apex exactly at tipPoint after the rounded stroke expands outward
    val apex = Offset(
        x = tipPoint.x - dirX * (headCornerRound * 0.5f),
        y = tipPoint.y - dirY * (headCornerRound * 0.5f)
    )
    val baseCenter = Offset(
        x = apex.x - dirX * coreHeight,
        y = apex.y - dirY * coreHeight
    )

    // Stop shaft slightly inside the flat rear base of the arrowhead for a seamless, gap-free join
    val baseDistFromTip = coreHeight + headCornerRound * 0.5f
    val desiredPullback = (baseDistFromTip - baseStrokeW * 0.25f).coerceAtLeast(0f)
    val pullback = minOf(desiredPullback, lastSegLen * 0.85f)

    val bodyPath = Path().apply {
        moveTo(spinePoints.first().x, spinePoints.first().y)
        for (i in 1 until spinePoints.lastIndex) {
            lineTo(spinePoints[i].x, spinePoints[i].y)
        }
        lineTo(
            tipPoint.x - dirX * pullback,
            tipPoint.y - dirY * pullback
        )
    }

    drawPath(
        path = bodyPath,
        color = color,
        style = Stroke(
            width = strokeW,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    val leftCorner = Offset(
        x = baseCenter.x + perpX * coreHalfWidth,
        y = baseCenter.y + perpY * coreHalfWidth
    )
    val rightCorner = Offset(
        x = baseCenter.x - perpX * coreHalfWidth,
        y = baseCenter.y - perpY * coreHalfWidth
    )

    val headPath = Path().apply {
        moveTo(apex.x, apex.y)
        lineTo(leftCorner.x, leftCorner.y)
        lineTo(rightCorner.x, rightCorner.y)
        close()
    }
    // Solid fill + matching rounded stroke creates crisp, uniformly rounded triangle corners
    drawPath(path = headPath, color = color)
    drawPath(
        path = headPath,
        color = color,
        style = Stroke(
            width = headCornerRound,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}
