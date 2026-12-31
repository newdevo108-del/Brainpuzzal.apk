package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AssignmentTurnedIn
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GameCatalog
import com.example.ui.UnifiedSessionState
import com.example.ui.theme.AchievementLime
import com.example.ui.theme.AppBackground
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueBright
import com.example.ui.theme.BrandBlueSoft
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DividerLight
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PrivacyIndigo
import com.example.ui.theme.PrivacyTeal
import com.example.ui.theme.SupportHeaderBlue
import com.example.ui.theme.TrophyGold
import com.example.ui.theme.TrophyGreen
import java.util.Calendar
import java.util.Locale

@Composable
fun MeProfileScreen(
    state: UnifiedSessionState,
    onOpenAwards: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenLeaderboard: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onRemoveAds: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onRequestSignIn: () -> Unit,
    onSignOut: () -> Unit
) {
    var showEditNameDialog by remember { mutableStateOf(false) }
    var nameDraft by remember(state.displayName) { mutableStateOf(state.displayName) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        // Centered Top Header matching reference screenshot
        Surface(color = CardSurface, shadowElevation = 0.5.dp) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Me",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Player Account Card (with Guest upgrade or Google account badge)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val avatarColor = AvatarPalette[state.avatarColorIndex.coerceIn(0, AvatarPalette.lastIndex)]
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(avatarColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.displayName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = state.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            IconButton(
                                onClick = {
                                    nameDraft = state.displayName
                                    showEditNameDialog = true
                                },
                                modifier = Modifier
                                    .size(30.dp)
                                    .testTag("me_edit_name_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit display name",
                                    tint = InkSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        val accountTag = when {
                            state.isGuest -> "Guest Player"
                            !state.email.isNullOrBlank() -> state.email
                            !state.phoneNumber.isNullOrBlank() -> state.phoneNumber
                            else -> "Account Synced"
                        }
                        Text(
                            text = "Level ${state.currentLevel} · ${state.totalScore} pts · $accountTag",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (state.isGuest) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onRequestSignIn,
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                            modifier = Modifier.testTag("me_upgrade_guest_button")
                        ) {
                            Text(
                                text = "Sign In",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("me_sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Sign out",
                                tint = InkSecondary
                            )
                        }
                    }
                }
            }

            // Role-Protected Admin Panel Card (ONLY visible to verified Admin email/UID!)
            if (state.isAdmin) {
                Card(
                    onClick = onOpenAdminPanel,
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = BrandBlueSoft),
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .testTag("me_admin_panel_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(BrandBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = "Admin Control Panel",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Admin Control Panel",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrandBlue,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Manage users, dynamic challenges, ads & announcements",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = BrandBlue
                        )
                    }
                }
            }

            // Awards Card matching reference screenshot
            MeFeaturedCard(
                icon = Icons.Rounded.EmojiEvents,
                iconBg = BrandBlueSoft,
                iconTint = TrophyGold,
                title = "Awards",
                subtitle = "${state.completedDailyDates.size} daily trophies · ${state.completedWeeklyIds.size} events",
                testTag = "me_awards_card",
                onClick = onOpenAwards
            )

            // Achievements Card matching reference screenshot
            MeFeaturedCard(
                icon = Icons.Rounded.SportsEsports,
                iconBg = AchievementLime.copy(alpha = 0.16f),
                iconTint = Color(0xFF7CB518),
                title = "Achievements",
                subtitle = "${state.unlockedAchievements.size} of ${GameCatalog.achievements.size} unlocked",
                testTag = "me_achievements_card",
                onClick = onOpenAchievements
            )

            // Global Leaderboard Card ("Join More Users")
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
            ) {
                MeMenuRow(
                    icon = Icons.Rounded.Leaderboard,
                    iconBg = BrandBlue,
                    title = "Leaderboard (Join More Users)",
                    testTag = "me_leaderboard_row",
                    onClick = onOpenLeaderboard
                )
            }

            // Settings Card matching reference screenshot
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
            ) {
                MeMenuRow(
                    icon = Icons.Rounded.Settings,
                    iconBg = BrandBlueBright,
                    title = "Settings",
                    testTag = "me_settings_row",
                    onClick = onOpenSettings
                )
            }

            // Help / About / Privacy Group Card matching reference screenshot
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
            ) {
                Column {
                    MeMenuRow(
                        icon = Icons.AutoMirrored.Rounded.HelpOutline,
                        iconBg = TrophyGreen,
                        title = "Help",
                        testTag = "me_help_row",
                        onClick = onOpenSupport
                    )
                    HorizontalDivider(color = DividerLight, modifier = Modifier.padding(start = 60.dp))
                    MeMenuRow(
                        icon = Icons.Rounded.Info,
                        iconBg = BrandBlueBright,
                        title = "About Game",
                        testTag = "me_about_row",
                        onClick = onOpenAbout
                    )
                    HorizontalDivider(color = DividerLight, modifier = Modifier.padding(start = 60.dp))
                    MeMenuRow(
                        icon = Icons.Rounded.AssignmentTurnedIn,
                        iconBg = PrivacyIndigo,
                        title = "Privacy Rights",
                        testTag = "me_privacy_rights_row",
                        onClick = onOpenPrivacy
                    )
                    HorizontalDivider(color = DividerLight, modifier = Modifier.padding(start = 60.dp))
                    MeMenuRow(
                        icon = Icons.Rounded.ManageAccounts,
                        iconBg = PrivacyTeal,
                        title = "Privacy Preferences",
                        testTag = "me_privacy_prefs_row",
                        onClick = onOpenPrivacy
                    )
                }
            }

            // Remove Ads Card matching reference screenshot
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
            ) {
                MeMenuRow(
                    icon = if (state.adsRemoved || !state.appConfig.adsEnabled) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                    iconBg = if (state.adsRemoved || !state.appConfig.adsEnabled) TrophyGreen else DangerRed,
                    title = when {
                        !state.appConfig.adsEnabled -> "Ads Disabled Globally"
                        state.adsRemoved -> "Ad-Free Active"
                        else -> "Remove Ads"
                    },
                    showChevron = false,
                    testTag = "me_remove_ads_row",
                    onClick = {
                        if (!state.adsRemoved && state.appConfig.adsEnabled) onRemoveAds()
                    }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Edit Player Name") },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { if (it.length <= 40) nameDraft = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameDraft.isNotBlank()) {
                            onUpdateDisplayName(nameDraft.trim())
                            showEditNameDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlue)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun MeFeaturedCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        modifier = Modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = InkMuted
            )
        }
    }
}

@Composable
private fun MeMenuRow(
    icon: ImageVector,
    iconBg: Color,
    title: String,
    showChevron: Boolean = true,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = InkPrimary,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = InkMuted
            )
        }
    }
}

/**
 * Awards Screen matching Screenshot_20261214-230510:
 * Segmented Daily | Events pill, Year header, 3-column trophy shelf with gold vs locked frosted glass cups.
 */
@Composable
fun AwardsScreen(
    state: UnifiedSessionState,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Daily, 1 = Events
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }

    val months = remember {
        listOf(
            "December" to Pair(12, 31),
            "November" to Pair(11, 30),
            "October" to Pair(10, 31),
            "September" to Pair(9, 30),
            "August" to Pair(8, 31),
            "July" to Pair(7, 31),
            "June" to Pair(6, 30),
            "May" to Pair(5, 31),
            "April" to Pair(4, 30),
            "March" to Pair(3, 31),
            "February" to Pair(2, 28),
            "January" to Pair(1, 31)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        SubScreenTopBar(title = "Awards", onBack = onBack)

        Surface(
            color = AppBackground,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Row(modifier = Modifier.padding(4.dp)) {
                SegmentedPillTab(
                    label = "Daily",
                    selected = selectedTab == 0,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 0 }
                )
                SegmentedPillTab(
                    label = "Events",
                    selected = selectedTab == 1,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 1 }
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = "$currentYear",
                style = MaterialTheme.typography.headlineLarge,
                color = InkPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 14.dp)
            )

            if (selectedTab == 0) {
                months.chunked(3).forEach { rowMonths ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowMonths.forEach { (monthName, pair) ->
                            val (monthNum, totalDays) = pair
                            val prefix = String.format(Locale.US, "%04d-%02d-", currentYear, monthNum)
                            val count = state.completedDailyDates.count { it.startsWith(prefix) }
                            val completed = count >= totalDays

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Image(
                                    painter = painterResource(
                                        id = if (completed) R.drawable.img_trophy_gold_1797274353088
                                        else R.drawable.img_trophy_locked_1797274352788
                                    ),
                                    contentDescription = "$monthName trophy",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(104.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = monthName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = InkPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                if (completed) {
                                    Text(
                                        text = "Completed",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TrophyGreen,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Completed",
                                        tint = BrandBlueBright,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        progress = { (count.toFloat() / totalDays).coerceIn(0f, 1f) },
                                        color = BrandBlueBright,
                                        trackColor = DividerLight,
                                        modifier = Modifier
                                            .width(64.dp)
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "$count of $totalDays",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = InkSecondary,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        repeat(3 - rowMonths.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                val events = state.activeChallenges.filter { it.challengeType == "WEEKLY" && it.active }
                events.chunked(2).forEach { rowEvents ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowEvents.forEach { ev ->
                            val cid = ev.id.ifBlank { ev.dateKey }
                            val done = cid in state.completedWeeklyIds
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = AppBackground),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Image(
                                        painter = painterResource(
                                            id = if (done) R.drawable.img_trophy_gold_1797274353088
                                            else R.drawable.img_trophy_locked_1797274352788
                                        ),
                                        contentDescription = ev.title,
                                        modifier = Modifier
                                            .size(88.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = ev.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = InkPrimary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2
                                    )
                                    Text(
                                        text = if (done) "Completed" else ev.dateKey,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (done) TrophyGreen else InkSecondary
                                    )
                                }
                            }
                        }
                        if (rowEvents.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun AchievementsScreen(
    state: UnifiedSessionState,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        SubScreenTopBar(title = "Achievements", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GameCatalog.achievements.forEach { ach ->
                val unlocked = ach.id in state.unlockedAchievements || ach.isUnlocked(
                    state.currentLevel,
                    state.puzzlesSolved,
                    state.completedDailyDates.size,
                    state.completedWeeklyIds.size,
                    state.totalScore
                )
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = CardSurface),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (unlocked) 2.dp else 0.5.dp),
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
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    if (unlocked) TrophyGold.copy(alpha = 0.18f) else DividerLight
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (unlocked) Icons.Rounded.EmojiEvents else Icons.Rounded.SportsEsports,
                                contentDescription = ach.title,
                                tint = if (unlocked) TrophyGold else InkMuted,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ach.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = ach.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                            Text(
                                text = ach.targetLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (unlocked) TrophyGreen else BrandBlue
                            )
                        }
                        if (unlocked) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Unlocked",
                                tint = TrophyGreen
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Settings Screen matching Screenshot_20261214-230531:
 * Grouped white card with toggle switches for Sounds, Vibration, Auto-Lock.
 */
@Composable
fun SettingsScreen(
    state: UnifiedSessionState,
    onBack: () -> Unit,
    onToggleSounds: (Boolean) -> Unit,
    onToggleVibration: (Boolean) -> Unit,
    onToggleAutoLock: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        SubScreenTopBar(title = "Settings", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
            ) {
                Column {
                    SettingSwitchRow(
                        label = "Sounds",
                        checked = state.settings.soundsEnabled,
                        testTag = "settings_sounds_switch",
                        onCheckedChange = onToggleSounds
                    )
                    HorizontalDivider(color = DividerLight, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingSwitchRow(
                        label = "Vibration",
                        checked = state.settings.vibrationEnabled,
                        testTag = "settings_vibration_switch",
                        onCheckedChange = onToggleVibration
                    )
                    HorizontalDivider(color = DividerLight, modifier = Modifier.padding(horizontal = 16.dp))
                    SettingSwitchRow(
                        label = "Auto-Lock",
                        checked = state.settings.autoLockEnabled,
                        testTag = "settings_autolock_switch",
                        onCheckedChange = onToggleAutoLock
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = InkPrimary,
            fontWeight = FontWeight.SemiBold
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = BrandBlueBright,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFFDDE4EE),
                uncheckedBorderColor = Color.Transparent
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

/**
 * Support / Help Center Screen matching Screenshot_20261214-230544:
 * Deep indigo header bar, live FAQ search, collapsible Help Center, interactive FAQ accordion.
 */
@Composable
fun SupportScreen(onBack: () -> Unit) {
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var helpExpanded by remember { mutableStateOf(true) }
    var expandedFaqId by remember { mutableStateOf<String?>(null) }

    val filteredFaqs = remember(searchQuery) {
        if (searchQuery.isBlank()) GameCatalog.faqs
        else GameCatalog.faqs.filter {
            it.question.contains(searchQuery, ignoreCase = true) ||
                it.answer.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .navigationBarsPadding()
    ) {
        // Indigo Support Top Bar matching screenshot
        Surface(color = SupportHeaderBlue) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("support_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = "Support",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            searchOpen = !searchOpen
                            if (!searchOpen) searchQuery = ""
                        },
                        modifier = Modifier.testTag("support_search_toggle")
                    ) {
                        Icon(
                            imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Search FAQ",
                            tint = Color.White
                        )
                    }
                }
                AnimatedVisibility(visible = searchOpen) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Search help articles...",
                                color = InkMuted
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary,
                            focusedPlaceholderColor = InkMuted,
                            unfocusedPlaceholderColor = InkMuted,
                            focusedBorderColor = Color.White,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.85f),
                            cursorColor = BrandBlue
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("support_search_input")
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { helpExpanded = !helpExpanded }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Help Center",
                    style = MaterialTheme.typography.titleMedium,
                    color = SupportHeaderBlue,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = if (helpExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Toggle Help Center",
                    tint = SupportHeaderBlue
                )
            }

            AnimatedVisibility(visible = helpExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val grouped = filteredFaqs.groupBy { it.category }
                    grouped.forEach { (category, items) ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = category,
                            style = MaterialTheme.typography.labelLarge,
                            color = InkSecondary
                        )
                        items.forEach { faq ->
                            val expanded = expandedFaqId == faq.id
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        expandedFaqId = if (expanded) null else faq.id
                                    }
                                    .padding(vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = faq.question,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = InkPrimary,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = InkMuted
                                    )
                                }
                                AnimatedVisibility(visible = expanded) {
                                    Text(
                                        text = faq.answer,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = InkSecondary,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = DividerLight)
                        }
                    }

                    if (filteredFaqs.isEmpty()) {
                        Text(
                            text = "No matching help articles found for \"$searchQuery\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                            modifier = Modifier.padding(vertical = 20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AboutGameScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        SubScreenTopBar(title = "About Game", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_brain_puzzle_logo_clean),
                        contentDescription = "Brain Puzzle Icon",
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Brain Puzzle",
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary
                    )
                    Text(
                        text = "Version 1.0.0",
                        style = MaterialTheme.typography.labelMedium,
                        color = BrandBlue
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Train your spatial reasoning with unlimited interlocking directional arrow puzzles. Enjoy smooth animations, zoomable Master grids, Daily & Weekly trophies, and live global rankings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun PrivacyRightsScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        SubScreenTopBar(title = "Privacy Rights", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardSurface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Data Minimization & Security", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                    Text(
                        "• Private account details (such as your email address) are isolated in your private profile and never exposed on the public leaderboard.\n" +
                            "• Guest Mode stores progress strictly on your device without sending data to the cloud.\n" +
                            "• When you sign in with Google, only your display name, level reached, and total score appear in the global rankings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun SubScreenTopBar(title: String, onBack: () -> Unit) {
    Surface(color = CardSurface, shadowElevation = 0.5.dp) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .testTag("subscreen_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                    contentDescription = "Back",
                    tint = BrandBlue
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}
