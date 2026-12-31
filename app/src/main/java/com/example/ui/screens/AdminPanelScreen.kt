package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChallengeDoc
import com.example.data.GuestPlayerDoc
import com.example.data.UserProfile
import com.example.game.ArrowPuzzleEngine
import com.example.game.DifficultyTier
import com.example.ui.UiState
import com.example.ui.UnifiedSessionState
import com.example.ui.theme.AppBackground
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandBlueBright
import com.example.ui.theme.BrandBlueSoft
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.TrophyGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminPanelScreen(
    state: UnifiedSessionState,
    onBack: () -> Unit,
    onUpdateUser: (userId: String, level: Int, score: Long, banned: Boolean) -> Unit,
    onDeleteUser: (userId: String) -> Unit,
    onUpdateGuest: (guestId: String, level: Int, score: Long, banned: Boolean) -> Unit,
    onDeleteGuest: (guestId: String) -> Unit,
    onSaveChallenge: (
        existingId: String?,
        title: String,
        type: String,
        dateKey: String,
        difficulty: String,
        gridSize: Int,
        seed: Long,
        rewardPoints: Int,
        active: Boolean
    ) -> Unit,
    onDeleteChallenge: (challengeId: String) -> Unit,
    onSaveAppConfig: (
        adsEnabled: Boolean,
        hintsEnabled: Boolean,
        gameDifficulty: String,
        weeklyChallengesEnabled: Boolean,
        weeklyLeaderboardResetEnabled: Boolean,
        announcementTitle: String,
        announcementBody: String,
        announcementActive: Boolean,
        maintenanceMode: Boolean
    ) -> Unit,
    onToggleAdsEnabled: (Boolean) -> Unit,
    onToggleHintsEnabled: (Boolean) -> Unit,
    onToggleWeeklyChallenges: (Boolean) -> Unit,
    onToggleWeeklyLeaderboardReset: (Boolean) -> Unit,
    onResetLeaderboardNow: () -> Unit
) {
    if (!state.isAdmin) {
        Column(modifier = Modifier.fillMaxSize().background(AppBackground)) {
            SubScreenTopBar(title = "Access Restricted", onBack = onBack)
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Admin privileges are required to view this dashboard.", color = DangerRed)
            }
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Users, 1 = Challenges, 2 = App & Ads

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        SubScreenTopBar(title = "Admin Control Panel", onBack = onBack)

        Surface(
            color = CardSurface,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(modifier = Modifier.padding(4.dp)) {
                SegmentedPillTab("Users", selectedTab == 0, Modifier.weight(1f).testTag("admin_tab_users")) { selectedTab = 0 }
                SegmentedPillTab("Challenges", selectedTab == 1, Modifier.weight(1f).testTag("admin_tab_challenges")) { selectedTab = 1 }
                SegmentedPillTab("Game & Ads", selectedTab == 2, Modifier.weight(1f).testTag("admin_tab_settings")) { selectedTab = 2 }
            }
        }

        when (selectedTab) {
            0 -> AdminUsersTab(
                usersState = state.adminUsers,
                guestsState = state.adminGuestPlayers,
                currentAdminUid = state.userId,
                onUpdateUser = onUpdateUser,
                onDeleteUser = onDeleteUser,
                onUpdateGuest = onUpdateGuest,
                onDeleteGuest = onDeleteGuest
            )

            1 -> AdminChallengesTab(
                challengesState = state.adminChallenges,
                weeklyChallengesEnabled = state.appConfig.weeklyChallengesEnabled,
                onToggleWeeklyChallenges = onToggleWeeklyChallenges,
                onSaveChallenge = onSaveChallenge,
                onDeleteChallenge = onDeleteChallenge
            )

            2 -> AdminAppConfigTab(
                state = state,
                onSaveAppConfig = onSaveAppConfig,
                onToggleAdsEnabled = onToggleAdsEnabled,
                onToggleHintsEnabled = onToggleHintsEnabled,
                onToggleWeeklyLeaderboardReset = onToggleWeeklyLeaderboardReset,
                onResetLeaderboardNow = onResetLeaderboardNow
            )
        }
    }
}

@Composable
private fun AdminUsersTab(
    usersState: UiState<List<UserProfile>>,
    guestsState: UiState<List<GuestPlayerDoc>>,
    currentAdminUid: String,
    onUpdateUser: (String, Int, Long, Boolean) -> Unit,
    onDeleteUser: (String) -> Unit,
    onUpdateGuest: (String, Int, Long, Boolean) -> Unit,
    onDeleteGuest: (String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var playerFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Registered, 2 = Guests
    var editingUser by remember { mutableStateOf<UserProfile?>(null) }
    var deletingUser by remember { mutableStateOf<UserProfile?>(null) }
    var editingGuest by remember { mutableStateOf<GuestPlayerDoc?>(null) }
    var deletingGuest by remember { mutableStateOf<GuestPlayerDoc?>(null) }

    val isLoading = usersState is UiState.Loading && guestsState is UiState.Loading
    val fatalError = (usersState as? UiState.Error)?.message

    when {
        isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = BrandBlue)
        }

        fatalError != null -> Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            Text(fatalError, color = DangerRed)
        }

        else -> {
            val allUsers = (usersState as? UiState.Success)?.data ?: emptyList()
            val allGuests = (guestsState as? UiState.Success)?.data ?: emptyList()
            val bannedCount = allUsers.count { it.banned } + allGuests.count { it.banned }

            val filteredUsers = remember(allUsers, search, playerFilter) {
                if (playerFilter == 2) emptyList()
                else if (search.isBlank()) allUsers
                else allUsers.filter {
                    it.displayName.contains(search, ignoreCase = true) ||
                        (it.email ?: "").contains(search, ignoreCase = true) ||
                        (it.phoneNumber ?: "").contains(search, ignoreCase = true) ||
                        it.userId.contains(search, ignoreCase = true)
                }
            }

            val filteredGuests = remember(allGuests, search, playerFilter) {
                if (playerFilter == 1) emptyList()
                else if (search.isBlank()) allGuests
                else allGuests.filter {
                    it.displayName.contains(search, ignoreCase = true) ||
                        it.guestId.contains(search, ignoreCase = true)
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        AdminStatTile("Registered", "${allUsers.size}", BrandBlue, Modifier.weight(1f))
                        AdminStatTile("Guest Players", "${allGuests.size}", TrophyGreen, Modifier.weight(1f))
                        AdminStatTile("Banned", "$bannedCount", DangerRed, Modifier.weight(1f))
                    }
                }

                item {
                    Surface(
                        color = CardSurface,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            SegmentedPillTab(
                                label = "All (${allUsers.size + allGuests.size})",
                                selected = playerFilter == 0,
                                modifier = Modifier.weight(1f).testTag("admin_filter_all")
                            ) { playerFilter = 0 }
                            SegmentedPillTab(
                                label = "Registered",
                                selected = playerFilter == 1,
                                modifier = Modifier.weight(1f).testTag("admin_filter_registered")
                            ) { playerFilter = 1 }
                            SegmentedPillTab(
                                label = "Guests (${allGuests.size})",
                                selected = playerFilter == 2,
                                modifier = Modifier.weight(1f).testTag("admin_filter_guests")
                            ) { playerFilter = 2 }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search users, emails, phones, or guests...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (filteredUsers.isEmpty() && filteredGuests.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = CardSurface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = when (playerFilter) {
                                    2 -> "No guest players synced yet. Guest players appear here automatically with their unique guest name as soon as someone plays in Guest Mode."
                                    else -> "No matching players found."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                }

                items(filteredUsers, key = { "user_${it.userId.ifBlank { it.id }}" }) { user ->
                    val uid = user.userId.ifBlank { user.id }
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = CardSurface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = user.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = InkPrimary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (user.banned) {
                                            Spacer(Modifier.width(6.dp))
                                            Surface(color = DangerRed.copy(alpha = 0.14f), shape = RoundedCornerShape(999.dp)) {
                                                Text(
                                                    "BANNED",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = DangerRed,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = user.email?.takeIf { it.isNotBlank() }
                                            ?: user.phoneNumber?.takeIf { it.isNotBlank() }
                                            ?: uid,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Level ${user.currentLevel} · Score ${user.totalScore} · ${user.puzzlesSolved} solved",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BrandBlue
                                    )
                                }

                                IconButton(onClick = { editingUser = user }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit user", tint = BrandBlue)
                                }
                                if (uid != currentAdminUid) {
                                    IconButton(onClick = {
                                        onUpdateUser(uid, user.currentLevel, user.totalScore, !user.banned)
                                    }) {
                                        Icon(
                                            imageVector = if (user.banned) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                                            contentDescription = if (user.banned) "Unban user" else "Ban user",
                                            tint = if (user.banned) TrophyGreen else DangerRed
                                        )
                                    }
                                    IconButton(onClick = { deletingUser = user }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete user", tint = DangerRed)
                                    }
                                }
                            }
                        }
                    }
                }

                items(filteredGuests, key = { "guest_${it.guestId.ifBlank { it.id }}" }) { guest ->
                    val gid = guest.guestId.ifBlank { guest.id }
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = CardSurface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_guest_card_$gid")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = guest.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = InkPrimary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Surface(
                                            color = BrandBlueSoft,
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = "GUEST",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BrandBlue,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (guest.banned) {
                                            Spacer(Modifier.width(6.dp))
                                            Surface(color = DangerRed.copy(alpha = 0.14f), shape = RoundedCornerShape(999.dp)) {
                                                Text(
                                                    "BANNED",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = DangerRed,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "Guest ID: $gid",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Level ${guest.currentLevel} · Score ${guest.totalScore} · ${guest.puzzlesSolved} solved",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TrophyGreen,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                IconButton(onClick = { editingGuest = guest }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit guest", tint = BrandBlue)
                                }
                                IconButton(onClick = {
                                    onUpdateGuest(gid, guest.currentLevel, guest.totalScore, !guest.banned)
                                }) {
                                    Icon(
                                        imageVector = if (guest.banned) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                                        contentDescription = if (guest.banned) "Unban guest" else "Ban guest",
                                        tint = if (guest.banned) TrophyGreen else DangerRed
                                    )
                                }
                                IconButton(onClick = { deletingGuest = guest }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete guest", tint = DangerRed)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingUser?.let { target ->
        var levelText by remember(target) { mutableStateOf(target.currentLevel.toString()) }
        var scoreText by remember(target) { mutableStateOf(target.totalScore.toString()) }
        var bannedFlag by remember(target) { mutableStateOf(target.banned) }
        AlertDialog(
            onDismissRequest = { editingUser = null },
            title = { Text("Edit ${target.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = levelText,
                        onValueChange = { levelText = it.filter(Char::isDigit) },
                        label = { Text("Current Level") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = scoreText,
                        onValueChange = { scoreText = it.filter(Char::isDigit) },
                        label = { Text("Total Score") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Account Banned")
                        Switch(checked = bannedFlag, onCheckedChange = { bannedFlag = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val lvl = levelText.toIntOrNull()?.coerceIn(1, 100000) ?: target.currentLevel
                        val sc = scoreText.toLongOrNull()?.coerceIn(0L, 1_000_000_000L) ?: target.totalScore
                        onUpdateUser(target.userId.ifBlank { target.id }, lvl, sc, bannedFlag)
                        editingUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlue)
                ) {
                    Text("Save Changes")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingUser = null }) { Text("Cancel") }
            }
        )
    }

    deletingUser?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingUser = null },
            title = { Text("Delete Account?") },
            text = { Text("Permanently remove ${target.displayName}'s profile and leaderboard record from Firestore?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteUser(target.userId.ifBlank { target.id })
                        deletingUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingUser = null }) { Text("Cancel") }
            }
        )
    }

    editingGuest?.let { target ->
        var levelText by remember(target) { mutableStateOf(target.currentLevel.toString()) }
        var scoreText by remember(target) { mutableStateOf(target.totalScore.toString()) }
        var bannedFlag by remember(target) { mutableStateOf(target.banned) }
        AlertDialog(
            onDismissRequest = { editingGuest = null },
            title = { Text("Edit Guest: ${target.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = levelText,
                        onValueChange = { levelText = it.filter(Char::isDigit) },
                        label = { Text("Current Level") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = scoreText,
                        onValueChange = { scoreText = it.filter(Char::isDigit) },
                        label = { Text("Total Score") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Guest Banned")
                        Switch(checked = bannedFlag, onCheckedChange = { bannedFlag = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val lvl = levelText.toIntOrNull()?.coerceIn(1, 100000) ?: target.currentLevel
                        val sc = scoreText.toLongOrNull()?.coerceIn(0L, 1_000_000_000L) ?: target.totalScore
                        onUpdateGuest(target.guestId.ifBlank { target.id }, lvl, sc, bannedFlag)
                        editingGuest = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlue)
                ) {
                    Text("Save Changes")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingGuest = null }) { Text("Cancel") }
            }
        )
    }

    deletingGuest?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingGuest = null },
            title = { Text("Delete Guest Record?") },
            text = { Text("Remove guest player ${target.displayName} from the Admin Panel?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteGuest(target.guestId.ifBlank { target.id })
                        deletingGuest = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingGuest = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminChallengesTab(
    challengesState: UiState<List<ChallengeDoc>>,
    weeklyChallengesEnabled: Boolean,
    onToggleWeeklyChallenges: (Boolean) -> Unit,
    onSaveChallenge: (String?, String, String, String, String, Int, Long, Int, Boolean) -> Unit,
    onDeleteChallenge: (String) -> Unit
) {
    var showEditor by remember { mutableStateOf(false) }
    var editingDoc by remember { mutableStateOf<ChallengeDoc?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.End
        ) {
            Button(
                onClick = {
                    editingDoc = null
                    showEditor = true
                },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                modifier = Modifier.testTag("admin_new_challenge_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Push New Challenge")
            }
        }

        when (challengesState) {
            UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BrandBlue)
            }

            is UiState.Error -> Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                Text(challengesState.message, color = DangerRed)
            }

            is UiState.Success -> {
                val list = challengesState.data
                val weeklyCount = list.count { it.challengeType == "WEEKLY" }
                val dailyCount = list.count { it.challengeType == "DAILY" }
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = CardSurface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_weekly_master_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Weekly Challenge",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = InkPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (weeklyChallengesEnabled) {
                                                "ON · Live on Home & Weekly Events"
                                            } else {
                                                "OFF · Hidden from all players"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (weeklyChallengesEnabled) TrophyGreen else DangerRed,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Switch(
                                        checked = weeklyChallengesEnabled,
                                        onCheckedChange = onToggleWeeklyChallenges,
                                        colors = SwitchDefaults.colors(checkedTrackColor = BrandBlueBright),
                                        modifier = Modifier.testTag("admin_weekly_master_switch")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = BrandBlueSoft,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "Weekly: $weeklyCount",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BrandBlue,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                Surface(
                                    color = CardSurface,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "Daily: $dailyCount",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = InkSecondary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (list.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = CardSurface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No challenges yet. Tap \"Push New Challenge\" to publish a live Daily or Weekly puzzle without an app update.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkSecondary,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    }

                    items(list, key = { it.id }) { chal ->
                        val isWeekly = chal.challengeType == "WEEKLY"
                        val isDefaultUnsaved = chal.createdBy.isBlank()
                        val diffTier = DifficultyTier.fromRaw(chal.difficulty)
                        val boardLabel = if (isWeekly) {
                            ArrowPuzzleEngine.boardDimensionsLabel(diffTier)
                        } else {
                            "${chal.gridSize}×${chal.gridSize}"
                        }
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = CardSurface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_challenge_card_${chal.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = chal.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = InkPrimary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isDefaultUnsaved) {
                                            Surface(
                                                color = BrandBlueSoft,
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Text(
                                                    text = "DEFAULT",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = BrandBlue,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${chal.challengeType} · ${chal.dateKey} · $boardLabel · ${diffTier.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary
                                    )
                                    Text(
                                        text = "+${chal.rewardPoints} pts · ${if (chal.active) "Published" else "Hidden"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (chal.active) TrophyGreen else InkSecondary
                                    )
                                }
                                if (isWeekly) {
                                    Switch(
                                        checked = chal.active && weeklyChallengesEnabled,
                                        onCheckedChange = { checked ->
                                            if (checked && !weeklyChallengesEnabled) {
                                                onToggleWeeklyChallenges(true)
                                            }
                                            onSaveChallenge(
                                                chal.id,
                                                chal.title,
                                                chal.challengeType,
                                                chal.dateKey,
                                                chal.difficulty,
                                                chal.gridSize,
                                                chal.seed,
                                                chal.rewardPoints,
                                                checked
                                            )
                                        },
                                        colors = SwitchDefaults.colors(checkedTrackColor = BrandBlueBright),
                                        modifier = Modifier.testTag("admin_challenge_toggle_${chal.id}")
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                                IconButton(
                                    onClick = {
                                        editingDoc = chal
                                        showEditor = true
                                    },
                                    modifier = Modifier.testTag("admin_edit_challenge_${chal.id}")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit challenge", tint = BrandBlue)
                                }
                                if (!isDefaultUnsaved) {
                                    IconButton(
                                        onClick = { onDeleteChallenge(chal.id) },
                                        modifier = Modifier.testTag("admin_delete_challenge_${chal.id}")
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete challenge", tint = DangerRed)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
        val nextWeekNum = remember(challengesState) {
            val existingCount = (challengesState as? UiState.Success)?.data
                ?.count { it.challengeType == "WEEKLY" } ?: 1
            (52 + existingCount).coerceAtMost(99)
        }
        var title by remember(editingDoc) { mutableStateOf(editingDoc?.title ?: "Weekly Arrow Challenge") }
        var type by remember(editingDoc) { mutableStateOf(editingDoc?.challengeType ?: "WEEKLY") }
        var dateKey by remember(editingDoc) {
            mutableStateOf(
                editingDoc?.dateKey ?: if (type == "DAILY") todayStr else "2026-W$nextWeekNum"
            )
        }
        var difficulty by remember(editingDoc) { mutableStateOf(editingDoc?.difficulty ?: "HARD") }
        var gridSize by remember(editingDoc) { mutableStateOf((editingDoc?.gridSize ?: 10).toString()) }
        var seedText by remember(editingDoc) { mutableStateOf((editingDoc?.seed ?: (System.currentTimeMillis() % 999999L)).toString()) }
        var rewardText by remember(editingDoc) { mutableStateOf((editingDoc?.rewardPoints ?: 500).toString()) }
        var active by remember(editingDoc) { mutableStateOf(editingDoc?.active ?: true) }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editingDoc == null) "Push Live Challenge" else "Edit Challenge") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 80) title = it },
                        label = { Text("Title") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = type == "DAILY", onClick = { type = "DAILY" }, label = { Text("DAILY") })
                        FilterChip(selected = type == "WEEKLY", onClick = { type = "WEEKLY" }, label = { Text("WEEKLY") })
                    }
                    OutlinedTextField(
                        value = dateKey,
                        onValueChange = { if (it.length <= 32) dateKey = it },
                        label = { Text(if (type == "DAILY") "Date Key (YYYY-MM-DD)" else "Week Key (YYYY-Www)") },
                        singleLine = true
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("LOW" to "Low", "HARD" to "Hard", "EXPERT" to "Expert", "MASTER" to "Master")
                            .chunked(2)
                            .forEach { pairRow ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    pairRow.forEach { (diffKey, diffLabel) ->
                                        FilterChip(
                                            selected = difficulty.equals(diffKey, ignoreCase = true),
                                            onClick = { difficulty = diffKey },
                                            label = { Text(diffLabel, fontWeight = FontWeight.SemiBold) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        if (type == "WEEKLY") {
                            val selectedTier = DifficultyTier.fromRaw(difficulty)
                            Text(
                                text = "Matches Main Game ${selectedTier.label} board (${ArrowPuzzleEngine.boardDimensionsLabel(selectedTier)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = BrandBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (type == "DAILY") {
                            OutlinedTextField(
                                value = gridSize,
                                onValueChange = { gridSize = it.filter(Char::isDigit) },
                                label = { Text("Grid (4-12)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = rewardText,
                            onValueChange = { rewardText = it.filter(Char::isDigit) },
                            label = { Text("Reward Pts") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = seedText,
                        onValueChange = { seedText = it.filter(Char::isDigit) },
                        label = { Text("Grid Seed") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Published (Active)")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val safeGrid = if (type == "WEEKLY") {
                            when (difficulty.uppercase()) {
                                "LOW", "EASY" -> 6
                                "EXPERT" -> 11
                                "MASTER" -> 12
                                else -> 10
                            }
                        } else {
                            gridSize.toIntOrNull()?.coerceIn(4, 12) ?: 7
                        }
                        onSaveChallenge(
                            editingDoc?.id,
                            title,
                            type,
                            dateKey,
                            difficulty,
                            safeGrid,
                            seedText.toLongOrNull()?.coerceIn(0L, 999_999_999L) ?: 1001L,
                            rewardText.toIntOrNull()?.coerceIn(10, 10000) ?: 500,
                            active
                        )
                        showEditor = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlue)
                ) {
                    Text("Publish Live")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminAppConfigTab(
    state: UnifiedSessionState,
    onSaveAppConfig: (Boolean, Boolean, String, Boolean, Boolean, String, String, Boolean, Boolean) -> Unit,
    onToggleAdsEnabled: (Boolean) -> Unit,
    onToggleHintsEnabled: (Boolean) -> Unit,
    onToggleWeeklyLeaderboardReset: (Boolean) -> Unit,
    onResetLeaderboardNow: () -> Unit
) {
    var adsEnabled by remember(state.appConfig) { mutableStateOf(state.appConfig.adsEnabled) }
    var hintsEnabled by remember(state.appConfig) { mutableStateOf(state.appConfig.hintsEnabled) }
    var weeklyChallengesEnabled by remember(state.appConfig) {
        mutableStateOf(state.appConfig.weeklyChallengesEnabled)
    }
    var weeklyLeaderboardResetEnabled by remember(state.appConfig) {
        mutableStateOf(state.appConfig.weeklyLeaderboardResetEnabled)
    }
    var showResetLeaderboardConfirm by remember { mutableStateOf(false) }
    var gameDifficulty by remember(state.appConfig) {
        mutableStateOf(state.appConfig.gameDifficulty.uppercase().ifBlank { "AUTO" })
    }
    var announcementActive by remember(state.appConfig) { mutableStateOf(state.appConfig.announcementActive) }
    var announcementTitle by remember(state.appConfig) { mutableStateOf(state.appConfig.announcementTitle) }
    var announcementBody by remember(state.appConfig) { mutableStateOf(state.appConfig.announcementBody) }
    var maintenanceMode by remember(state.appConfig) { mutableStateOf(state.appConfig.maintenanceMode) }

    val registeredList = (state.adminUsers as? UiState.Success)?.data.orEmpty().filter { !it.banned }
    val guestList = (state.adminGuestPlayers as? UiState.Success)?.data.orEmpty().filter { !it.banned }
    val activeRegistered = registeredList.size
    val activeGuests = guestList.size
    val savedDifficulty = state.appConfig.gameDifficulty.uppercase().ifBlank { "AUTO" }
    val autoIsSavedLive = savedDifficulty == "AUTO"
    var previewLevel by remember { mutableIntStateOf(1) }

    val playerBandCounts = remember(registeredList, guestList) {
        val allLevels = registeredList.map { it.currentLevel } + guestList.map { it.currentLevel }
        allLevels.groupingBy { level ->
            when {
                level <= 10 -> 0
                level <= 20 -> 1
                level <= 30 -> 2
                else -> 3
            }
        }.eachCount()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = BrandBlueSoft),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(BrandBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Total Active Players", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                    Text(
                        text = "$activeRegistered Registered · $activeGuests Guests",
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Game Control Card: Low, Hard, Expert, Master (+ Auto)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_game_control_card")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(BrandBlueSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Game Control",
                                tint = BrandBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Game Control",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Set live game difficulty for all players",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                    }

                    val badgeIsLiveAuto = gameDifficulty == "AUTO" && autoIsSavedLive
                    Surface(
                        color = if (badgeIsLiveAuto) TrophyGreen.copy(alpha = 0.14f) else BrandBlueSoft,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("admin_auto_status_badge")
                    ) {
                        Text(
                            text = when (gameDifficulty) {
                                "LOW" -> "Low"
                                "HARD" -> "Hard"
                                "EXPERT" -> "Expert"
                                "MASTER" -> "Master"
                                else -> if (autoIsSavedLive) "Auto · Live" else "Auto · Unsaved"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (badgeIsLiveAuto) Color(0xFF15803D) else BrandBlue,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                val tiers = listOf(
                    Triple("LOW", "Low", "6×6–40×30 · Simple"),
                    Triple("HARD", "Hard", "16×12–40×30 · Harder"),
                    Triple("EXPERT", "Expert", "24×18 / 40×30 · Expert"),
                    Triple("MASTER", "Master", "40×30 · Very Hard")
                )

                tiers.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { (key, title, subtitle) ->
                            val selected = gameDifficulty == key
                            val accent = when (key) {
                                "LOW" -> TrophyGreen
                                "HARD" -> BrandBlue
                                "EXPERT" -> Color(0xFF7B4BFF)
                                else -> DangerRed
                            }
                            Surface(
                                onClick = { gameDifficulty = key },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) accent.copy(alpha = 0.12f) else AppBackground,
                                border = BorderStroke(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) accent else Color(0xFFDDE5F0)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_difficulty_${key.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (selected) accent else InkPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "$title selected",
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Auto (Level-Based) progressive option
                val autoSelected = gameDifficulty == "AUTO"
                Surface(
                    onClick = { gameDifficulty = "AUTO" },
                    shape = RoundedCornerShape(14.dp),
                    color = if (autoSelected) BrandBlueSoft else AppBackground,
                    border = BorderStroke(
                        width = if (autoSelected) 1.5.dp else 1.dp,
                        color = if (autoSelected) BrandBlue else Color(0xFFDDE5F0)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_difficulty_auto")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto (Random Level-Based Mode)",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (autoSelected) BrandBlue else InkPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "L1–10 Low · L11–20 Random Low/Hard · L21–30 +Expert · L31+ +Master",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                        }
                        if (autoSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Auto selected",
                                tint = BrandBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Live Auto Mode Working Panel
                AnimatedVisibility(visible = autoSelected) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = AppBackground,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (autoIsSavedLive) TrophyGreen.copy(alpha = 0.45f) else BrandBlue.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_auto_live_panel")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(if (autoIsSavedLive) TrophyGreen else BrandBlue)
                                    )
                                    Text(
                                        text = if (autoIsSavedLive) "AUTO RANDOM ACTIVE" else "AUTO RANDOM PREVIEW (UNSAVED)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (autoIsSavedLive) Color(0xFF15803D) else BrandBlue,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${activeRegistered + activeGuests} players",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            if (!autoIsSavedLive) {
                                Text(
                                    text = "Currently live: $savedDifficulty. Tap \"Publish Settings Live\" below to activate Auto mode for all players.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }

                            val autoBands = listOf(
                                Triple(0, "L1 – L10", "Low (6×6)" to TrophyGreen),
                                Triple(1, "L11 – L20", "Random Low/Hard (16×12)" to BrandBlue),
                                Triple(2, "L21 – L30", "Random L/H/E (24×18)" to Color(0xFF7B4BFF)),
                                Triple(3, "L31+", "Random L/H/E/M · 40×30" to DangerRed)
                            )

                            autoBands.forEach { (bandIdx, rangeLabel, poolAndColor) ->
                                val (poolLabel, tierColor) = poolAndColor
                                val count = playerBandCounts[bandIdx] ?: 0
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = tierColor.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = rangeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tierColor,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Text(
                                            text = poolLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (count == 1) "1 player" else "$count players",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (count > 0) InkPrimary else InkSecondary,
                                        fontWeight = if (count > 0) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            HorizontalDivider(color = Color(0xFFDDE5F0))

                            val previewTier = ArrowPuzzleEngine.resolveAutoDifficultyForLevel(previewLevel)
                            val previewDims = ArrowPuzzleEngine.autoLevelDimensionsLabel(previewLevel)
                            val previewColor = when (previewTier) {
                                DifficultyTier.LOW, DifficultyTier.EASY -> TrophyGreen
                                DifficultyTier.MEDIUM -> Color(0xFFD97706)
                                DifficultyTier.HARD -> BrandBlue
                                DifficultyTier.EXPERT -> Color(0xFF7B4BFF)
                                DifficultyTier.MASTER -> DangerRed
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Check any level:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkSecondary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = previewColor.copy(alpha = 0.14f),
                                        modifier = Modifier.testTag("admin_auto_preview_result")
                                    ) {
                                        Text(
                                            text = "L$previewLevel → ${previewTier.label.uppercase()} ($previewDims)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = previewColor,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(1, 5, 10, 11, 12, 21, 22, 23, 31, 32, 33, 34).forEach { lvl ->
                                        val selected = previewLevel == lvl
                                        Surface(
                                            onClick = { previewLevel = lvl },
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (selected) BrandBlue else CardSurface,
                                            border = BorderStroke(1.dp, if (selected) BrandBlue else Color(0xFFDDE5F0)),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("admin_auto_preview_chip_L$lvl")
                                        ) {
                                            Text(
                                                text = "L$lvl",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) Color.White else InkPrimary,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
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

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("AdMob & Global Controls", style = MaterialTheme.typography.titleMedium, color = InkPrimary, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Global AdMob Ads", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                        Text(
                            text = if (adsEnabled) {
                                "ON · Ads & Out of Lives Continue button shown"
                            } else {
                                "OFF · Ads & Continue button hidden"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (adsEnabled) TrophyGreen else InkSecondary
                        )
                    }
                    Switch(
                        checked = adsEnabled,
                        onCheckedChange = { enabled ->
                            adsEnabled = enabled
                            onToggleAdsEnabled(enabled)
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = BrandBlueBright),
                        modifier = Modifier.testTag("admin_ads_switch")
                    )
                }

                HorizontalDivider(color = Color(0xFFEEF2F7))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Hints Button", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                        Text(
                            text = if (hintsEnabled) {
                                "ON · Hint button visible in gameplay"
                            } else {
                                "OFF · Hint button hidden in gameplay"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hintsEnabled) TrophyGreen else InkSecondary
                        )
                    }
                    Switch(
                        checked = hintsEnabled,
                        onCheckedChange = { enabled ->
                            hintsEnabled = enabled
                            onToggleHintsEnabled(enabled)
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = BrandBlueBright),
                        modifier = Modifier.testTag("admin_hints_switch")
                    )
                }

                HorizontalDivider(color = Color(0xFFEEF2F7))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Weekly Challenge", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                        Text(
                            text = if (weeklyChallengesEnabled) "ON · Visible to all players" else "OFF · Hidden from all players",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (weeklyChallengesEnabled) TrophyGreen else InkSecondary
                        )
                    }
                    Switch(
                        checked = weeklyChallengesEnabled,
                        onCheckedChange = { weeklyChallengesEnabled = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = BrandBlueBright),
                        modifier = Modifier.testTag("admin_settings_weekly_switch")
                    )
                }

                HorizontalDivider(color = Color(0xFFEEF2F7))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Weekly Leaderboard Reset",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Text(
                                text = if (weeklyLeaderboardResetEnabled) {
                                    "ON · Resets to 0 every Monday (00:00 UTC)"
                                } else {
                                    "OFF · Scores never reset weekly"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (weeklyLeaderboardResetEnabled) TrophyGreen else InkSecondary
                            )
                        }
                        Switch(
                            checked = weeklyLeaderboardResetEnabled,
                            onCheckedChange = { enabled ->
                                weeklyLeaderboardResetEnabled = enabled
                                onToggleWeeklyLeaderboardReset(enabled)
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = BrandBlueBright),
                            modifier = Modifier.testTag("admin_weekly_leaderboard_reset_switch")
                        )
                    }

                    AnimatedVisibility(visible = weeklyLeaderboardResetEnabled) {
                        OutlinedButton(
                            onClick = { showResetLeaderboardConfirm = true },
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_reset_leaderboard_now_button")
                        ) {
                            Text(
                                text = "Reset Leaderboard to 0 Now",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Maintenance Banner", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                        Text("Display scheduled maintenance notice", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    }
                    Switch(checked = maintenanceMode, onCheckedChange = { maintenanceMode = it })
                }
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("In-App Announcement", style = MaterialTheme.typography.titleMedium, color = InkPrimary, fontWeight = FontWeight.Bold)
                    Switch(checked = announcementActive, onCheckedChange = { announcementActive = it })
                }
                OutlinedTextField(
                    value = announcementTitle,
                    onValueChange = { if (it.length <= 100) announcementTitle = it },
                    label = { Text("Announcement Headline") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = announcementBody,
                    onValueChange = { if (it.length <= 400) announcementBody = it },
                    label = { Text("Announcement Message") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Button(
            onClick = {
                onSaveAppConfig(
                    adsEnabled,
                    hintsEnabled,
                    gameDifficulty,
                    weeklyChallengesEnabled,
                    weeklyLeaderboardResetEnabled,
                    announcementTitle,
                    announcementBody,
                    announcementActive,
                    maintenanceMode
                )
            },
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("admin_save_config_button")
        ) {
            Text("Publish Settings Live", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }

    if (showResetLeaderboardConfirm) {
        AlertDialog(
            onDismissRequest = { showResetLeaderboardConfirm = false },
            title = {
                Text(
                    text = "Reset Leaderboard to 0?",
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary
                )
            },
            text = {
                Text(
                    text = "All public leaderboard scores will be set to 0 immediately. Private player lifetime totals stay safely preserved.",
                    color = InkSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetLeaderboardConfirm = false
                        onResetLeaderboardNow()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                    modifier = Modifier.testTag("admin_confirm_reset_leaderboard_button")
                ) {
                    Text("Reset to 0", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetLeaderboardConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AdminStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = InkPrimary,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}
