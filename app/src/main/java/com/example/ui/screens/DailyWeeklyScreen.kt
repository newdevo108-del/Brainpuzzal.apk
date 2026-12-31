package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChallengeDoc
import com.example.game.ArrowPuzzleEngine
import com.example.game.DifficultyTier
import com.example.ui.UnifiedSessionState
import com.example.ui.theme.AppBackground
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueBright
import com.example.ui.theme.BrandBlueSoft
import com.example.ui.theme.CardSurface
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.TrophyGold
import com.example.ui.theme.TrophyGreen
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun DailyWeeklyScreen(
    state: UnifiedSessionState,
    onPlayDaily: (dateKey: String, displayDate: String) -> Unit,
    onPlayWeekly: (ChallengeDoc) -> Unit,
    onRequestSignIn: () -> Unit
) {
    var selectedMode by remember { mutableIntStateOf(0) } // 0 = Daily, 1 = Weekly

    val todayCal = remember { Calendar.getInstance() }
    val todayYear = todayCal.get(Calendar.YEAR)
    val todayMonth = todayCal.get(Calendar.MONTH)
    val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)

    var displayYear by remember { mutableIntStateOf(todayYear) }
    var displayMonth by remember { mutableIntStateOf(todayMonth) }
    var selectedDay by remember { mutableIntStateOf(todayDay) }

    val monthCal = remember(displayYear, displayMonth) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOffset = monthCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    val monthTitle = remember(displayYear, displayMonth) {
        SimpleDateFormat("MMMM yyyy", Locale.US).format(monthCal.time)
    }
    val monthPrefix = String.format(Locale.US, "%04d-%02d-", displayYear, displayMonth + 1)
    val completedThisMonth = state.completedDailyDates.count { it.startsWith(monthPrefix) }
    val canGoNextMonth = displayYear < todayYear || (displayYear == todayYear && displayMonth < todayMonth)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Vibrant Blue Header Banner with 3D Trophy Illustration matching reference screenshot
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(255.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF1E82F7), Color(0xFF2B8DFA), Color(0xFF1A73E8))
                    )
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_trophy_daily_1797274352570),
                contentDescription = "Daily Challenge 3D Trophy",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Top title & dark blue gradient scrim for crystal-clear white title contrast
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xAA08275E), Color(0x4408275E), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(top = 12.dp, bottom = 22.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Text(
                    text = if (selectedMode == 0) "Daily Challenges" else "Weekly Challenges",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            if (selectedMode == 0) {
                IconButton(
                    onClick = {
                        if (displayMonth == 0) {
                            displayYear -= 1
                            displayMonth = 11
                        } else {
                            displayMonth -= 1
                        }
                        selectedDay = 1
                    },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 8.dp)
                        .testTag("calendar_prev_month_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Previous month",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }

                if (canGoNextMonth) {
                    IconButton(
                        onClick = {
                            if (displayMonth == 11) {
                                displayYear += 1
                                displayMonth = 0
                            } else {
                                displayMonth += 1
                            }
                            selectedDay = if (displayYear == todayYear && displayMonth == todayMonth) todayDay else 1
                        },
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 8.dp)
                            .testTag("calendar_next_month_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next month",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }
        }

        // Segmented Daily | Weekly Toggle Pill
        Surface(
            color = AppBackground,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(4.dp)) {
                SegmentedPillTab(
                    label = "Daily Calendar",
                    selected = selectedMode == 0,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("challenges_daily_tab"),
                    onClick = { selectedMode = 0 }
                )
                SegmentedPillTab(
                    label = "Weekly Events",
                    selected = selectedMode == 1,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("challenges_weekly_tab"),
                    onClick = { selectedMode = 1 }
                )
            }
        }

        if (selectedMode == 0) {
            // Month Header & Star Progress Counter (e.g. 0/31)
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = monthTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(TrophyGold),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Completed days",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$completedThisMonth/$daysInMonth",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Day-of-week header
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEach { dayLabel ->
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = InkSecondary,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Calendar Grid
                val totalSlots = firstDayOffset + daysInMonth
                val weeks = (totalSlots + 6) / 7
                for (week in 0 until weeks) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                    ) {
                        for (dow in 0..6) {
                            val slotIndex = week * 7 + dow
                            val dayNum = slotIndex - firstDayOffset + 1
                            if (dayNum in 1..daysInMonth) {
                                val isFuture = displayYear > todayYear ||
                                    (displayYear == todayYear && displayMonth > todayMonth) ||
                                    (displayYear == todayYear && displayMonth == todayMonth && dayNum > todayDay)
                                val dateKey = String.format(
                                    Locale.US,
                                    "%04d-%02d-%02d",
                                    displayYear,
                                    displayMonth + 1,
                                    dayNum
                                )
                                val isCompleted = dateKey in state.completedDailyDates
                                val isSelected = dayNum == selectedDay && !isFuture

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1.1f)
                                        .clip(CircleShape)
                                        .clickable(enabled = !isFuture) { selectedDay = dayNum },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isSelected -> BrandBlueBright
                                                    isCompleted -> TrophyGold.copy(alpha = 0.2f)
                                                    else -> Color.Transparent
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isCompleted && !isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = "Day $dayNum completed",
                                                tint = TrophyGold,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        } else {
                                            Text(
                                                text = "$dayNum",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                color = when {
                                                    isSelected -> Color.White
                                                    isFuture -> Color(0xFF7B8BA3)
                                                    else -> InkPrimary
                                                }
                                            )
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Large Pill Blue Play Button matching screenshot
                val clampedDay = selectedDay.coerceIn(1, daysInMonth)
                val playDateKey = String.format(Locale.US, "%04d-%02d-%02d", displayYear, displayMonth + 1, clampedDay)
                val playDisplay = SimpleDateFormat("MMMM d", Locale.US).format(
                    Calendar.getInstance().apply {
                        set(displayYear, displayMonth, clampedDay)
                    }.time
                )

                Button(
                    onClick = { onPlayDaily(playDateKey, playDisplay) },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlueBright),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .shadow(10.dp, RoundedCornerShape(999.dp), ambientColor = BrandBlue, spotColor = BrandBlue)
                        .testTag("daily_play_button")
                ) {
                    Text(
                        text = if (playDateKey in state.completedDailyDates) "Replay $playDisplay" else "Play",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        } else {
            // Weekly Challenges Section
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.isGuest) {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = BrandBlueSoft),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Sign in to unlock Weekly Challenges",
                                tint = BrandBlue,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Unlock Weekly Challenges",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Sign in with Google to compete in live Admin-curated Weekly Events, earn bonus rewards, and sync to the global leaderboard.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onRequestSignIn,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                                modifier = Modifier.testTag("weekly_guest_signin_button")
                            ) {
                                Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Sign in with Google")
                            }
                        }
                    }
                }

                val weeklyList = state.activeChallenges.filter { it.challengeType == "WEEKLY" && it.active }
                if (weeklyList.isEmpty()) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = AppBackground),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weekly_challenges_off_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = "Weekly Challenge paused",
                                tint = InkSecondary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Weekly Challenge is Currently OFF",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Check back later when the next Weekly Challenge goes live.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                weeklyList.forEach { challenge ->
                    val cid = challenge.id.ifBlank { challenge.dateKey }
                    val completed = cid in state.completedWeeklyIds
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = AppBackground),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (completed) TrophyGreen.copy(alpha = 0.16f) else BrandBlueSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (completed) Icons.Rounded.CheckCircle else Icons.Rounded.EmojiEvents,
                                    contentDescription = challenge.title,
                                    tint = if (completed) TrophyGreen else TrophyGold,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = challenge.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                val tier = DifficultyTier.fromRaw(challenge.difficulty)
                                val boardDim = ArrowPuzzleEngine.boardDimensionsLabel(tier)
                                Text(
                                    text = "${challenge.dateKey} · ${tier.label} · $boardDim",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                                Text(
                                    text = "+${challenge.rewardPoints} Bonus Pts",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BrandBlue,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (state.isGuest) onRequestSignIn() else onPlayWeekly(challenge)
                                },
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (completed) TrophyGreen else BrandBlue
                                )
                            ) {
                                Text(
                                    text = if (state.isGuest) "Unlock" else if (completed) "Replay" else "Play",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun SegmentedPillTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) BrandBlue else Color.Transparent,
        modifier = modifier.height(42.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else InkPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
