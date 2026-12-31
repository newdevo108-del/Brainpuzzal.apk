package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

class BrainPuzzleRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    private fun handleStreamError(error: Throwable, operation: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
        throw error
    }

    suspend fun checkIsAdmin(userId: String): Boolean {
        val user = auth.currentUser ?: return false
        if (user.uid != userId) return false
        if (user.email.equals(GameCatalog.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified) {
            return true
        }
        return try {
            val doc = db.collection("admins").document(userId).get().await()
            doc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$userId")
            false
        }
    }

    /**
     * Ensures the signed-in user's profile and public leaderboard document exist,
     * merging any Guest Mode progress seamlessly without losing levels or scores.
     */
    suspend fun ensureUserInitialized(guestToMerge: GuestProgress?): Result<UserProfile> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not authenticated"))
        val user = auth.currentUser!!
        val userPath = "users/$uid"
        val lbPath = "leaderboard/$uid"
        return try {
            val userDocRef = db.collection("users").document(uid)
            val lbDocRef = db.collection("leaderboard").document(uid)
            val snapshot = userDocRef.get().await()

            val defaultName = (user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: user.phoneNumber?.takeLast(4)?.let { "Player-$it" }
                ?: guestToMerge?.displayName?.takeIf { it.isNotBlank() }
                ?: "Puzzle Player").take(60)
            val colorIdx = abs(uid.hashCode()) % 8

            if (!snapshot.exists()) {
                val startLevel = (guestToMerge?.currentLevel ?: 1).coerceIn(1, 100000)
                val startScore = (guestToMerge?.totalScore ?: 0L).coerceIn(0L, 1_000_000_000L)
                val startSolved = (guestToMerge?.puzzlesSolved ?: 0).coerceIn(0, 100000)
                val startHints = (guestToMerge?.hintsRemaining ?: 5).coerceIn(0, 999)
                val dailyDates = (guestToMerge?.completedDailyDates ?: emptyList()).distinct().take(400)
                val weeklyIds = (guestToMerge?.completedWeeklyIds ?: emptyList()).distinct().take(200)
                val achievements = computeUnlockedAchievements(
                    startLevel, startSolved, dailyDates.size, weeklyIds.size, startScore,
                    guestToMerge?.unlockedAchievements ?: emptyList()
                )
                val adsRemoved = guestToMerge?.adsRemoved ?: false

                val userPayload = mapOf(
                    "userId" to uid,
                    "displayName" to defaultName,
                    "email" to user.email?.take(120),
                    "phoneNumber" to user.phoneNumber?.take(32),
                    "currentLevel" to startLevel,
                    "totalScore" to startScore,
                    "puzzlesSolved" to startSolved,
                    "hintsRemaining" to startHints,
                    "avatarColorIndex" to colorIdx,
                    "completedDailyDates" to dailyDates,
                    "completedWeeklyIds" to weeklyIds,
                    "unlockedAchievements" to achievements,
                    "banned" to false,
                    "adsRemoved" to adsRemoved,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                userDocRef.set(userPayload).await()

                val lbPayload = mapOf(
                    "userId" to uid,
                    "displayName" to defaultName,
                    "avatarColorIndex" to colorIdx,
                    "currentLevel" to startLevel,
                    "totalScore" to startScore,
                    "puzzlesSolved" to startSolved,
                    "visible" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                lbDocRef.set(lbPayload).await()

                Result.success(
                    UserProfile(
                        id = uid,
                        userId = uid,
                        displayName = defaultName,
                        email = user.email,
                        phoneNumber = user.phoneNumber,
                        currentLevel = startLevel,
                        totalScore = startScore,
                        puzzlesSolved = startSolved,
                        hintsRemaining = startHints,
                        avatarColorIndex = colorIdx,
                        completedDailyDates = dailyDates,
                        completedWeeklyIds = weeklyIds,
                        unlockedAchievements = achievements,
                        banned = false,
                        adsRemoved = adsRemoved
                    )
                )
            } else {
                val existing = snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(id = uid, userId = uid, displayName = defaultName)

                // Merge guest progress if guest had meaningful local play
                val hasGuestProgress = guestToMerge != null && (
                    guestToMerge.puzzlesSolved > 0 ||
                        guestToMerge.totalScore > 0L ||
                        guestToMerge.completedDailyDates.isNotEmpty()
                    )

                if (hasGuestProgress && !existing.banned && guestToMerge != null) {
                    val mergedLevel = maxOf(existing.currentLevel, guestToMerge.currentLevel).coerceIn(1, 100000)
                    val mergedScore = (existing.totalScore + guestToMerge.totalScore).coerceIn(0L, 1_000_000_000L)
                    val mergedSolved = (existing.puzzlesSolved + guestToMerge.puzzlesSolved).coerceIn(0, 100000)
                    val mergedDaily = (existing.completedDailyDates + guestToMerge.completedDailyDates).distinct().take(400)
                    val mergedWeekly = (existing.completedWeeklyIds + guestToMerge.completedWeeklyIds).distinct().take(200)
                    val mergedAch = computeUnlockedAchievements(
                        mergedLevel, mergedSolved, mergedDaily.size, mergedWeekly.size, mergedScore,
                        existing.unlockedAchievements + guestToMerge.unlockedAchievements
                    )
                    userDocRef.update(
                        mapOf(
                            "currentLevel" to mergedLevel,
                            "totalScore" to mergedScore,
                            "puzzlesSolved" to mergedSolved,
                            "completedDailyDates" to mergedDaily,
                            "completedWeeklyIds" to mergedWeekly,
                            "unlockedAchievements" to mergedAch,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    syncLeaderboardDoc(
                        uid = uid,
                        displayName = existing.displayName,
                        avatarColorIndex = existing.avatarColorIndex,
                        level = mergedLevel,
                        score = mergedScore,
                        solved = mergedSolved
                    )
                } else if (!existing.banned) {
                    val lbSnap = lbDocRef.get().await()
                    if (!lbSnap.exists()) {
                        lbDocRef.set(
                            mapOf(
                                "userId" to uid,
                                "displayName" to existing.displayName.take(60).ifBlank { defaultName },
                                "avatarColorIndex" to existing.avatarColorIndex.coerceIn(0, 7),
                                "currentLevel" to existing.currentLevel.coerceIn(1, 100000),
                                "totalScore" to existing.totalScore.coerceIn(0L, 1_000_000_000L),
                                "puzzlesSolved" to existing.puzzlesSolved.coerceIn(0, 100000),
                                "visible" to true,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                Result.success(existing)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$userPath | $lbPath")
            Result.failure(e)
        }
    }

    private suspend fun syncLeaderboardDoc(
        uid: String,
        displayName: String,
        avatarColorIndex: Int,
        level: Int,
        score: Long,
        solved: Int,
        pointsEarned: Int = 0,
        weeklyResetEnabled: Boolean = false
    ) {
        val lbRef = db.collection("leaderboard").document(uid)
        val snap = lbRef.get().await()
        if (snap.exists()) {
            val (targetScore, targetSolved) = if (weeklyResetEnabled) {
                val existingUpdatedMs = snap.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                val weekStartMs = GameCatalog.currentWeekStartUtcMs()
                val existingScore = (snap.getLong("totalScore") ?: 0L).coerceAtLeast(0L)
                val existingSolved = (snap.getLong("puzzlesSolved") ?: 0L).toInt().coerceAtLeast(0)
                val safeEarned = pointsEarned.coerceAtLeast(0).toLong()
                if (existingUpdatedMs < weekStartMs) {
                    safeEarned to (if (safeEarned > 0L) 1 else 0)
                } else {
                    (existingScore + safeEarned).coerceIn(0L, 1_000_000_000L) to
                        (existingSolved + 1).coerceIn(0, 100000)
                }
            } else {
                score.coerceIn(0L, 1_000_000_000L) to solved.coerceIn(0, 100000)
            }
            lbRef.update(
                mapOf(
                    "displayName" to displayName.take(60).ifBlank { "Player" },
                    "avatarColorIndex" to avatarColorIndex.coerceIn(0, 7),
                    "currentLevel" to level.coerceIn(1, 100000),
                    "totalScore" to targetScore,
                    "puzzlesSolved" to targetSolved,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val initialScore = if (weeklyResetEnabled && pointsEarned > 0) {
                pointsEarned.toLong().coerceIn(0L, 1_000_000_000L)
            } else {
                score.coerceIn(0L, 1_000_000_000L)
            }
            val initialSolved = if (weeklyResetEnabled && pointsEarned > 0) 1 else solved.coerceIn(0, 100000)
            lbRef.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to displayName.take(60).ifBlank { "Player" },
                    "avatarColorIndex" to avatarColorIndex.coerceIn(0, 7),
                    "currentLevel" to level.coerceIn(1, 100000),
                    "totalScore" to initialScore,
                    "puzzlesSolved" to initialSolved,
                    "visible" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { handleStreamError(it, OperationType.GET, path, uid) }
        )
    }

    /**
     * Global leaderboard stream sorted strictly Highest to Lowest (totalScore DESC, currentLevel DESC).
     * Query includes whereEqualTo("visible", true) matching firestore.rules allow list predicate.
     */
    fun observeLeaderboard(userId: String): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereEqualTo("visible", true)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<LeaderboardEntry> { it.totalScore }
                                .thenByDescending { it.currentLevel }
                                .thenBy { it.displayName }
                        )
                }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    /**
     * Public read-only leaderboard stream accessible without login (non-PII visible entries only).
     */
    fun observePublicLeaderboard(): Flow<List<LeaderboardEntry>> =
        db.collection("leaderboard")
            .whereEqualTo("visible", true)
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<LeaderboardEntry> { it.totalScore }
                            .thenByDescending { it.currentLevel }
                            .thenBy { it.displayName }
                    )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, "leaderboard")
                }
                throw error
            }

    /**
     * Syncs a Guest player's non-PII profile (unique guestId + unique generated displayName)
     * to /guest_players/{guestId} so Admins can view & moderate guest activity in the Admin Panel.
     */
    suspend fun syncGuestPlayer(guest: GuestProgress): Result<Unit> {
        val gid = guest.guestId.trim()
        if (gid.length < 18 || gid.length > 40 || !gid.startsWith("guest_")) {
            return Result.failure(IllegalArgumentException("Invalid guest ID format"))
        }
        val safeName = guest.displayName.trim().take(40).ifBlank { "Guest" }
        val path = "guest_players/$gid"
        return try {
            val docRef = db.collection("guest_players").document(gid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existingBanned = snap.getBoolean("banned") ?: false
                if (existingBanned) {
                    return Result.failure(IllegalStateException("Guest profile is suspended by Admin"))
                }
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "avatarColorIndex" to guest.avatarColorIndex.coerceIn(0, 7),
                        "currentLevel" to guest.currentLevel.coerceIn(1, 100000),
                        "totalScore" to guest.totalScore.coerceIn(0L, 1_000_000_000L),
                        "puzzlesSolved" to guest.puzzlesSolved.coerceIn(0, 100000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "guestId" to gid,
                        "displayName" to safeName,
                        "avatarColorIndex" to guest.avatarColorIndex.coerceIn(0, 7),
                        "currentLevel" to guest.currentLevel.coerceIn(1, 100000),
                        "totalScore" to guest.totalScore.coerceIn(0L, 1_000_000_000L),
                        "puzzlesSolved" to guest.puzzlesSolved.coerceIn(0, 100000),
                        "banned" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observePublicActiveChallenges(): Flow<List<ChallengeDoc>> =
        db.collection("challenges")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChallengeDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.dateKey }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }

    fun observePublicAppConfig(): Flow<AppConfigDoc> =
        db.collection("app_config").document("global")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(AppConfigDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AppConfigDoc()
                } else {
                    AppConfigDoc()
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(AppConfigDoc())
            }

    fun observeActiveChallenges(userId: String): Flow<List<ChallengeDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "challenges"
        emitAll(
            db.collection("challenges")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChallengeDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateKey }
                }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    fun observeAppConfig(userId: String): Flow<AppConfigDoc> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "app_config/global"
        emitAll(
            db.collection("app_config").document("global")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AppConfigDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: AppConfigDoc()
                    } else {
                        AppConfigDoc()
                    }
                }
                .catch { handleStreamError(it, OperationType.GET, path, uid) }
        )
    }

    suspend fun recordPuzzleCompletion(
        current: UserProfile,
        newLevel: Int,
        pointsEarned: Int,
        completedDailyDate: String? = null,
        completedWeeklyId: String? = null,
        hintsAfter: Int = current.hintsRemaining,
        weeklyLeaderboardResetEnabled: Boolean = false
    ): Result<Unit> {
        val path = "users/${current.userId}"
        return try {
            val uid = requireUserId()
            check(uid == current.userId) { "User ID mismatch" }
            if (current.banned) return Result.failure(IllegalStateException("Account is suspended."))

            val safeLevel = newLevel.coerceIn(1, 100000)
            val safeScore = (current.totalScore + pointsEarned.coerceAtLeast(0)).coerceIn(0L, 1_000_000_000L)
            val safeSolved = (current.puzzlesSolved + 1).coerceIn(0, 100000)
            val safeHints = hintsAfter.coerceIn(0, 999)
            val dailyList = if (completedDailyDate != null) {
                (current.completedDailyDates + completedDailyDate).distinct().take(400)
            } else current.completedDailyDates
            val weeklyList = if (completedWeeklyId != null) {
                (current.completedWeeklyIds + completedWeeklyId).distinct().take(200)
            } else current.completedWeeklyIds
            val achievements = computeUnlockedAchievements(
                safeLevel, safeSolved, dailyList.size, weeklyList.size, safeScore,
                current.unlockedAchievements
            )

            db.collection("users").document(uid).update(
                mapOf(
                    "currentLevel" to safeLevel,
                    "totalScore" to safeScore,
                    "puzzlesSolved" to safeSolved,
                    "hintsRemaining" to safeHints,
                    "completedDailyDates" to dailyList,
                    "completedWeeklyIds" to weeklyList,
                    "unlockedAchievements" to achievements,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            syncLeaderboardDoc(
                uid = uid,
                displayName = current.displayName,
                avatarColorIndex = current.avatarColorIndex,
                level = safeLevel,
                score = safeScore,
                solved = safeSolved,
                pointsEarned = pointsEarned,
                weeklyResetEnabled = weeklyLeaderboardResetEnabled
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateHintsRemaining(userId: String, hints: Int): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "hintsRemaining" to hints.coerceIn(0, 999),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setAdsRemoved(userId: String, removed: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "adsRemoved" to removed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(current: UserProfile, newName: String): Result<Unit> {
        val trimmed = newName.trim().take(60)
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Name cannot be empty"))
        val path = "users/${current.userId}"
        return try {
            val uid = requireUserId()
            check(uid == current.userId)
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to trimmed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (!current.banned) {
                val lbRef = db.collection("leaderboard").document(uid)
                val snap = lbRef.get().await()
                if (snap.exists()) {
                    lbRef.update(
                        mapOf(
                            "displayName" to trimmed,
                            "avatarColorIndex" to current.avatarColorIndex.coerceIn(0, 7)
                        )
                    ).await()
                } else {
                    syncLeaderboardDoc(
                        uid = uid,
                        displayName = trimmed,
                        avatarColorIndex = current.avatarColorIndex,
                        level = current.currentLevel,
                        score = current.totalScore,
                        solved = current.puzzlesSolved
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN CONTROL PANEL OPERATIONS (Server-enforced via firestore.rules isAdmin()) ---

    fun observeAllUsersAdmin(adminUid: String): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        check(uid == adminUid)
        val path = "users"
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.totalScore }
                }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    fun observeAllGuestPlayersAdmin(adminUid: String): Flow<List<GuestPlayerDoc>> = flow {
        val uid = requireUserId()
        check(uid == adminUid)
        val path = "guest_players"
        emitAll(
            db.collection("guest_players")
                .snapshots()
                .map { snap ->
                    snap.toObjects(GuestPlayerDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.totalScore }
                }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    fun observeAllChallengesAdmin(adminUid: String): Flow<List<ChallengeDoc>> = flow {
        val uid = requireUserId()
        check(uid == adminUid)
        val path = "challenges"
        emitAll(
            db.collection("challenges")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChallengeDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateKey }
                }
                .catch { handleStreamError(it, OperationType.LIST, path, uid) }
        )
    }

    suspend fun adminUpdateUserStats(
        targetUserId: String,
        newLevel: Int,
        newScore: Long,
        banned: Boolean
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            require(targetUserId.isNotBlank())
            val safeLevel = newLevel.coerceIn(1, 100000)
            val safeScore = newScore.coerceIn(0L, 1_000_000_000L)
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "currentLevel" to safeLevel,
                    "totalScore" to safeScore,
                    "banned" to banned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val lbRef = db.collection("leaderboard").document(targetUserId)
            val lbSnap = lbRef.get().await()
            if (lbSnap.exists()) {
                lbRef.update(
                    mapOf(
                        "currentLevel" to safeLevel,
                        "totalScore" to safeScore,
                        "visible" to !banned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteUser(targetUserId: String): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            require(targetUserId.isNotBlank())
            db.collection("users").document(targetUserId).delete().await()
            val lbRef = db.collection("leaderboard").document(targetUserId)
            if (lbRef.get().await().exists()) {
                lbRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateGuestPlayer(
        guestId: String,
        newLevel: Int,
        newScore: Long,
        banned: Boolean
    ): Result<Unit> {
        val path = "guest_players/$guestId"
        return try {
            requireUserId()
            require(guestId.isNotBlank())
            val safeLevel = newLevel.coerceIn(1, 100000)
            val safeScore = newScore.coerceIn(0L, 1_000_000_000L)
            db.collection("guest_players").document(guestId).update(
                mapOf(
                    "currentLevel" to safeLevel,
                    "totalScore" to safeScore,
                    "banned" to banned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteGuestPlayer(guestId: String): Result<Unit> {
        val path = "guest_players/$guestId"
        return try {
            requireUserId()
            require(guestId.isNotBlank())
            db.collection("guest_players").document(guestId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSaveChallenge(
        existingId: String?,
        title: String,
        challengeType: String,
        dateKey: String,
        difficulty: String,
        gridSize: Int,
        seed: Long,
        rewardPoints: Int,
        active: Boolean
    ): Result<Unit> {
        val sanitizedTitle = title.trim().take(80)
        val sanitizedDate = dateKey.trim().take(32)
        if (sanitizedTitle.isEmpty() || sanitizedDate.isEmpty()) {
            return Result.failure(IllegalArgumentException("Title and date key are required"))
        }
        val docId = existingId?.takeIf { it.isNotBlank() }
            ?: "${challengeType.lowercase()}_${sanitizedDate.replace(Regex("[^a-zA-Z0-9_-]"), "_")}"
        val path = "challenges/$docId"
        return try {
            val adminUid = requireUserId()
            val docRef = db.collection("challenges").document(docId)
            val snap = docRef.get().await()
            val safeGrid = gridSize.coerceIn(4, 12)
            val safeSeed = seed.coerceIn(0L, 999_999_999L)
            val safeReward = rewardPoints.coerceIn(10, 10000)
            val safeType = if (challengeType == "DAILY") "DAILY" else "WEEKLY"
            val safeDiff = if (difficulty in listOf("LOW", "EASY", "MEDIUM", "HARD", "EXPERT", "MASTER")) difficulty else "HARD"

            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "title" to sanitizedTitle,
                        "challengeType" to safeType,
                        "dateKey" to sanitizedDate,
                        "difficulty" to safeDiff,
                        "gridSize" to safeGrid,
                        "seed" to safeSeed,
                        "rewardPoints" to safeReward,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "title" to sanitizedTitle,
                        "challengeType" to safeType,
                        "dateKey" to sanitizedDate,
                        "difficulty" to safeDiff,
                        "gridSize" to safeGrid,
                        "seed" to safeSeed,
                        "rewardPoints" to safeReward,
                        "active" to active,
                        "createdBy" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteChallenge(challengeId: String): Result<Unit> {
        val path = "challenges/$challengeId"
        return try {
            requireUserId()
            require(challengeId.isNotBlank())
            db.collection("challenges").document(challengeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateAppConfig(
        adsEnabled: Boolean,
        hintsEnabled: Boolean = true,
        gameDifficulty: String,
        weeklyChallengesEnabled: Boolean = true,
        weeklyLeaderboardResetEnabled: Boolean = false,
        announcementTitle: String,
        announcementBody: String,
        announcementActive: Boolean,
        maintenanceMode: Boolean
    ): Result<Unit> {
        val path = "app_config/global"
        return try {
            val adminUid = requireUserId()
            val safeDifficulty = gameDifficulty.uppercase().takeIf {
                it in listOf("AUTO", "LOW", "HARD", "EXPERT", "MASTER")
            } ?: "AUTO"
            val docRef = db.collection("app_config").document("global")
            val payload = mapOf(
                "adsEnabled" to adsEnabled,
                "hintsEnabled" to hintsEnabled,
                "gameDifficulty" to safeDifficulty,
                "weeklyChallengesEnabled" to weeklyChallengesEnabled,
                "weeklyLeaderboardResetEnabled" to weeklyLeaderboardResetEnabled,
                "announcementTitle" to announcementTitle.trim().take(100),
                "announcementBody" to announcementBody.trim().take(400),
                "announcementActive" to announcementActive,
                "maintenanceMode" to maintenanceMode,
                "updatedBy" to adminUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(payload).await()
            } else {
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Immediately zeroes public leaderboard scores (totalScore = 0, puzzlesSolved = 0)
     * without wiping private users/{uid}.totalScore records.
     */
    suspend fun adminResetLeaderboardToZero(): Result<Int> {
        val path = "leaderboard"
        return try {
            requireUserId()
            val snap = db.collection("leaderboard").get().await()
            val docs = snap.documents
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "totalScore" to 0L,
                            "puzzlesSolved" to 0,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(docs.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        fun computeUnlockedAchievements(
            level: Int,
            solved: Int,
            dailyCount: Int,
            weeklyCount: Int,
            score: Long,
            existing: List<String>
        ): List<String> {
            val earned = GameCatalog.achievements
                .filter { it.isUnlocked(level, solved, dailyCount, weeklyCount, score) }
                .map { it.id }
            return (existing + earned).distinct().take(50)
        }
    }
}
