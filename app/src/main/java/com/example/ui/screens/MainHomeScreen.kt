package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ChallengeDoc
import com.example.game.ArrowPuzzleEngine
import com.example.game.DifficultyTier
import com.example.ui.UiState
import com.example.ui.UnifiedSessionState
import com.example.ui.theme.AppBackground
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueBright
import com.example.ui.theme.BrandBlueSky
import com.example.ui.theme.BrandBlueSoft
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.TrophyGold
import com.example.ui.theme.TrophyGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MainHomeScreen(
    state: UnifiedSessionState,
    onPlayDaily: (dateKey: String, displayDate: String) -> Unit,
    onPlayChallenge: (ChallengeDoc) -> Unit,
    onOpenChallengesTab: () -> Unit,
    onContinueGame: () -> Unit,
    onPlayNewGame: () -> Unit,
    onOpenLeaderboard: () -> Unit
) {
    val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val todayLabel = SimpleDateFormat("MMMM d", Locale.US).format(Date())
    val isTodayCompleted = todayKey in state.completedDailyDates

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        // Subtle diagonal arrow watermark art matching reference screenshot
        ArrowWatermarkBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Utility Bar: Score Chip & "Join More Users" Leaderboard Button
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = AppBackground,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Total Score",
                                tint = TrophyGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${state.totalScore}",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    val activeMode = DifficultyTier.fromAdminControl(state.appConfig.gameDifficulty)
                        ?: ArrowPuzzleEngine.resolveAutoDifficultyForLevel(state.currentLevel)
                    val modeColor = when (activeMode) {
                        DifficultyTier.LOW, DifficultyTier.EASY -> TrophyGreen
                        DifficultyTier.HARD -> BrandBlue
                        DifficultyTier.EXPERT -> Color(0xFF7B4BFF)
                        DifficultyTier.MASTER -> DangerRed
                        else -> BrandBlue
                    }
                    Surface(
                        color = modeColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("main_active_difficulty_badge")
                    ) {
                        Text(
                            text = activeMode.label.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = modeColor,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                // Live Admin Announcement Banner when active in Firestore
                if (state.appConfig.announcementActive && state.appConfig.announcementTitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = BrandBlueSoft,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = "Announcement",
                                tint = BrandBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = state.appConfig.announcementTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (state.appConfig.announcementBody.isNotBlank()) {
                                    Text(
                                        text = state.appConfig.announcementBody,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Side-by-side Hero Cards: Daily Challenge & Leaderboard matching marked layout
            val playerRankLabel = when (val lb = state.leaderboard) {
                is UiState.Success -> {
                    val idx = lb.data.indexOfFirst { it.userId == state.userId }
                    if (idx >= 0) "Rank #${idx + 1}" else "Top Players"
                }
                else -> "Top Players"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Daily Challenge Blue Gradient Hero Card
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .shadow(
                            elevation = 14.dp,
                            shape = RoundedCornerShape(24.dp),
                            ambientColor = BrandBlue,
                            spotColor = BrandBlue
                        )
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF2884F8), BrandBlue, Color(0xFF1252C2))
                            )
                        )
                        .clickable { onPlayDaily(todayKey, todayLabel) }
                        .padding(horizontal = 14.dp, vertical = 20.dp)
                        .testTag("main_daily_challenge_card"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(14.dp),
                                shadowElevation = 4.dp,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = "Daily Challenge Calendar",
                                        tint = TrophyGold,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = if (isTodayCompleted) "DAILY DONE" else "DAILY CHALLENGE",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.92f),
                                letterSpacing = 0.6.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = todayLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Surface(
                            onClick = { onPlayDaily(todayKey, todayLabel) },
                            color = Color.White.copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("main_daily_play_button")
                        ) {
                            Text(
                                text = if (isTodayCompleted) "Replay" else "Play",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                // Leaderboard Matching Hero Card beside Daily Challenge
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .shadow(
                            elevation = 14.dp,
                            shape = RoundedCornerShape(24.dp),
                            ambientColor = Color(0xFF4F46E5),
                            spotColor = Color(0xFF4F46E5)
                        )
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF8B5CF6), Color(0xFF6366F1), Color(0xFF4338CA))
                            )
                        )
                        .clickable { onOpenLeaderboard() }
                        .padding(horizontal = 14.dp, vertical = 20.dp)
                        .testTag("main_leaderboard_card"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(14.dp),
                                shadowElevation = 4.dp,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Leaderboard,
                                        contentDescription = "Global Leaderboard",
                                        tint = Color(0xFF4F46E5),
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "LEADERBOARD",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.92f),
                                letterSpacing = 0.6.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = playerRankLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Surface(
                            onClick = onOpenLeaderboard,
                            color = Color.White.copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("main_leaderboard_button")
                        ) {
                            Text(
                                text = "View",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Center Brand Title matching screenshot
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Brain Puzzle",
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp),
                    color = InkPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (state.isGuest) "${state.displayName} · Guest Mode" else "Welcome back, ${state.displayName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Active Challenges Showcase directly on the Home Page
            val homeChallenges = state.activeChallenges.filter { it.active }
            if (homeChallenges.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("main_home_challenges_section")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = "Challenges",
                                tint = TrophyGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Challenges",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = BrandBlueSoft,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "${homeChallenges.size} Live",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrandBlue,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Text(
                            text = "See All",
                            style = MaterialTheme.typography.labelLarge,
                            color = BrandBlue,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenChallengesTab() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("main_challenges_see_all")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(homeChallenges, key = { it.id.ifBlank { it.dateKey } }) { chal ->
                            val cid = chal.id.ifBlank { chal.dateKey }
                            val isDone = if (chal.challengeType == "DAILY") {
                                chal.dateKey in state.completedDailyDates
                            } else {
                                cid in state.completedWeeklyIds
                            }
                            val diffLabel = DifficultyTier.fromRaw(chal.difficulty).label
                            val diffColor = when (chal.difficulty.uppercase()) {
                                "LOW", "EASY" -> TrophyGreen
                                "EXPERT" -> Color(0xFF7B4BFF)
                                "MASTER" -> DangerRed
                                else -> BrandBlue
                            }

                            Card(
                                onClick = {
                                    if (chal.challengeType == "DAILY") {
                                        onPlayDaily(chal.dateKey, chal.title.ifBlank { chal.dateKey })
                                    } else {
                                        onPlayChallenge(chal)
                                    }
                                },
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = CardSurface),
                                border = BorderStroke(1.dp, Color(0xFFE4ECF7)),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier
                                    .width(226.dp)
                                    .testTag("home_challenge_card_$cid")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = BrandBlueSoft,
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = chal.challengeType,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BrandBlue,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Surface(
                                            color = diffColor.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = diffLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = diffColor,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = chal.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = InkPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val cardBoardDim = if (chal.challengeType == "WEEKLY") {
                                            ArrowPuzzleEngine.boardDimensionsLabel(DifficultyTier.fromRaw(chal.difficulty))
                                        } else {
                                            "${chal.gridSize}×${chal.gridSize}"
                                        }
                                        Text(
                                            text = "$cardBoardDim · +${chal.rewardPoints} pts",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = InkSecondary,
                                            fontWeight = FontWeight.Medium
                                        )

                                        if (isDone) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Challenge Completed",
                                                tint = TrophyGreen,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        } else {
                                            Surface(
                                                color = BrandBlue,
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.PlayArrow,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = "Play",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Large Pill-Shaped Blue "Continue" CTA + "New Game" Secondary CTA at Bottom
            val continueSubtitle = if (state.hasPausedClassicPuzzle) {
                "Resume ${state.pausedClassicPuzzle?.board?.title ?: "Level ${state.currentLevel}"}"
            } else {
                "Level ${state.currentLevel}"
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Button(
                    onClick = onContinueGame,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(vertical = 10.dp, horizontal = 24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandBlue,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 68.dp)
                        .shadow(
                            elevation = 14.dp,
                            shape = RoundedCornerShape(999.dp),
                            ambientColor = BrandBlue,
                            spotColor = BrandBlue
                        )
                        .testTag("main_continue_button")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Continue",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = continueSubtitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.96f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onPlayNewGame,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.5.dp, BrandBlue.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White.copy(alpha = 0.92f),
                        contentColor = BrandBlue
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp, horizontal = 24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("main_new_game_button")
                ) {
                    Text(
                        text = "New Game · Level ${state.currentLevel}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BrandBlue,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
