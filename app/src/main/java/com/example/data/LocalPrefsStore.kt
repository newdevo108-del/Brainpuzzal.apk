package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.SecureRandom
import kotlin.math.abs

private val Context.brainPuzzleDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "brain_puzzle_local_prefs"
)

class LocalPrefsStore(context: Context) {
    private val dataStore = context.applicationContext.brainPuzzleDataStore

    private object Keys {
        val SOUNDS = booleanPreferencesKey("settings_sounds")
        val VIBRATION = booleanPreferencesKey("settings_vibration")
        val AUTO_LOCK = booleanPreferencesKey("settings_auto_lock")

        val GUEST_ACTIVE = booleanPreferencesKey("guest_active")
        val GUEST_ID = stringPreferencesKey("guest_id")
        val GUEST_NAME = stringPreferencesKey("guest_name")
        val GUEST_AVATAR_COLOR = intPreferencesKey("guest_avatar_color")
        val GUEST_LEVEL = intPreferencesKey("guest_level")
        val GUEST_SCORE = longPreferencesKey("guest_score")
        val GUEST_SOLVED = intPreferencesKey("guest_solved")
        val GUEST_HINTS = intPreferencesKey("guest_hints")
        val GUEST_DAILY_DATES = stringSetPreferencesKey("guest_daily_dates")
        val GUEST_WEEKLY_IDS = stringSetPreferencesKey("guest_weekly_ids")
        val GUEST_ACHIEVEMENTS = stringSetPreferencesKey("guest_achievements")
        val GUEST_ADS_REMOVED = booleanPreferencesKey("guest_ads_removed")

        val PENDING_EMAIL_LINK_ADDRESS = stringPreferencesKey("pending_email_link_address")
    }

    val settingsFlow: Flow<PlayerSettings> = dataStore.data.map { prefs ->
        PlayerSettings(
            soundsEnabled = prefs[Keys.SOUNDS] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION] ?: true,
            autoLockEnabled = prefs[Keys.AUTO_LOCK] ?: true
        )
    }

    val guestProgressFlow: Flow<GuestProgress> = dataStore.data.map { prefs ->
        GuestProgress(
            guestActive = prefs[Keys.GUEST_ACTIVE] ?: false,
            guestId = prefs[Keys.GUEST_ID] ?: "",
            displayName = prefs[Keys.GUEST_NAME]?.takeIf { it.isNotBlank() && it != "Guest Player" } ?: "",
            avatarColorIndex = (prefs[Keys.GUEST_AVATAR_COLOR] ?: 0).coerceIn(0, 7),
            currentLevel = (prefs[Keys.GUEST_LEVEL] ?: 1).coerceAtLeast(1),
            totalScore = (prefs[Keys.GUEST_SCORE] ?: 0L).coerceAtLeast(0L),
            puzzlesSolved = (prefs[Keys.GUEST_SOLVED] ?: 0).coerceAtLeast(0),
            hintsRemaining = (prefs[Keys.GUEST_HINTS] ?: 5).coerceAtLeast(0),
            completedDailyDates = (prefs[Keys.GUEST_DAILY_DATES] ?: emptySet()).sorted(),
            completedWeeklyIds = (prefs[Keys.GUEST_WEEKLY_IDS] ?: emptySet()).sorted(),
            unlockedAchievements = (prefs[Keys.GUEST_ACHIEVEMENTS] ?: emptySet()).sorted(),
            adsRemoved = prefs[Keys.GUEST_ADS_REMOVED] ?: false
        )
    }

    suspend fun getGuestSnapshot(): GuestProgress = guestProgressFlow.first()

    /**
     * Generates and persists a unique high-entropy Guest ID and unique Guest display name
     * (e.g., "Guest-K7M4P") if this device does not have one yet.
     */
    suspend fun ensureGuestIdentity(): GuestProgress {
        var resolvedId = ""
        var resolvedName = ""
        var resolvedColor = 0
        dataStore.edit { prefs ->
            val existingId = prefs[Keys.GUEST_ID]
            val validId = existingId != null && GUEST_ID_REGEX.matches(existingId) && existingId.length >= 18
            resolvedId = if (validId) existingId!! else generateUniqueGuestId()
            prefs[Keys.GUEST_ID] = resolvedId

            val existingName = prefs[Keys.GUEST_NAME]
            resolvedName = if (!existingName.isNullOrBlank() && existingName != "Guest Player") {
                existingName.take(40)
            } else {
                generateUniqueGuestName()
            }
            prefs[Keys.GUEST_NAME] = resolvedName

            resolvedColor = prefs[Keys.GUEST_AVATAR_COLOR] ?: (abs(resolvedId.hashCode()) % 8)
            prefs[Keys.GUEST_AVATAR_COLOR] = resolvedColor.coerceIn(0, 7)
        }
        return getGuestSnapshot().copy(
            guestId = resolvedId,
            displayName = resolvedName,
            avatarColorIndex = resolvedColor
        )
    }

    suspend fun setGuestActive(active: Boolean) {
        if (active) {
            ensureGuestIdentity()
        }
        dataStore.edit { it[Keys.GUEST_ACTIVE] = active }
    }

    suspend fun updateGuestDisplayName(newName: String): GuestProgress {
        val sanitized = newName.trim().take(40)
        if (sanitized.isNotEmpty()) {
            dataStore.edit { prefs ->
                prefs[Keys.GUEST_NAME] = sanitized
            }
        }
        return ensureGuestIdentity()
    }

    suspend fun updateSettings(
        soundsEnabled: Boolean? = null,
        vibrationEnabled: Boolean? = null,
        autoLockEnabled: Boolean? = null
    ) {
        dataStore.edit { prefs ->
            soundsEnabled?.let { prefs[Keys.SOUNDS] = it }
            vibrationEnabled?.let { prefs[Keys.VIBRATION] = it }
            autoLockEnabled?.let { prefs[Keys.AUTO_LOCK] = it }
        }
    }

    suspend fun saveGuestProgress(progress: GuestProgress) {
        val ensured = if (progress.guestId.isBlank() || progress.displayName.isBlank()) {
            ensureGuestIdentity()
        } else null
        val safeId = progress.guestId.ifBlank { ensured?.guestId ?: generateUniqueGuestId() }
        val safeName = progress.displayName.ifBlank { ensured?.displayName ?: generateUniqueGuestName() }.take(40)
        dataStore.edit { prefs ->
            prefs[Keys.GUEST_ACTIVE] = progress.guestActive
            prefs[Keys.GUEST_ID] = safeId
            prefs[Keys.GUEST_NAME] = safeName
            prefs[Keys.GUEST_AVATAR_COLOR] = progress.avatarColorIndex.coerceIn(0, 7)
            prefs[Keys.GUEST_LEVEL] = progress.currentLevel.coerceAtLeast(1)
            prefs[Keys.GUEST_SCORE] = progress.totalScore.coerceAtLeast(0L)
            prefs[Keys.GUEST_SOLVED] = progress.puzzlesSolved.coerceAtLeast(0)
            prefs[Keys.GUEST_HINTS] = progress.hintsRemaining.coerceIn(0, 999)
            prefs[Keys.GUEST_DAILY_DATES] = progress.completedDailyDates.toSet()
            prefs[Keys.GUEST_WEEKLY_IDS] = progress.completedWeeklyIds.toSet()
            prefs[Keys.GUEST_ACHIEVEMENTS] = progress.unlockedAchievements.toSet()
            prefs[Keys.GUEST_ADS_REMOVED] = progress.adsRemoved
        }
    }

    suspend fun clearGuestProgressAfterUpgrade() {
        dataStore.edit { prefs ->
            prefs[Keys.GUEST_ACTIVE] = false
            prefs[Keys.GUEST_LEVEL] = 1
            prefs[Keys.GUEST_SCORE] = 0L
            prefs[Keys.GUEST_SOLVED] = 0
            prefs[Keys.GUEST_HINTS] = 5
            prefs[Keys.GUEST_DAILY_DATES] = emptySet()
            prefs[Keys.GUEST_WEEKLY_IDS] = emptySet()
            prefs[Keys.GUEST_ACHIEVEMENTS] = emptySet()
        }
    }

    suspend fun savePendingEmailForLink(email: String) {
        dataStore.edit { it[Keys.PENDING_EMAIL_LINK_ADDRESS] = email.trim() }
    }

    suspend fun getPendingEmailForLink(): String? {
        return dataStore.data.first()[Keys.PENDING_EMAIL_LINK_ADDRESS]?.takeIf { it.isNotBlank() }
    }

    suspend fun clearPendingEmailForLink() {
        dataStore.edit { it.remove(Keys.PENDING_EMAIL_LINK_ADDRESS) }
    }

    companion object {
        private val secureRandom = SecureRandom()
        private const val ID_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789"
        private const val TAG_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private val GUEST_ID_REGEX = Regex("^guest_[a-zA-Z0-9]+$")

        fun generateUniqueGuestId(): String {
            val sb = StringBuilder("guest_")
            repeat(16) {
                sb.append(ID_CHARS[secureRandom.nextInt(ID_CHARS.length)])
            }
            return sb.toString()
        }

        fun generateUniqueGuestName(): String {
            val sb = StringBuilder("Guest-")
            repeat(5) {
                sb.append(TAG_CHARS[secureRandom.nextInt(TAG_CHARS.length)])
            }
            return sb.toString()
        }
    }
}
