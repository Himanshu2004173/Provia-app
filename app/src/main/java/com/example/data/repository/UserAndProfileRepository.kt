package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.extractFirestoreError
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AppNotification
import com.example.data.model.BlockedUser
import com.example.data.model.FollowEdge
import com.example.data.model.NotificationType
import com.example.data.model.Profession
import com.example.data.model.PublicProfile
import com.example.data.model.SavedPostRef
import com.example.data.model.UserAccount
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UserAndProfileRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) : UserProfileDataSource {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    override fun observeAccount(userId: String): Flow<UserProfileDataSource.AccountSnapshot> {
        val path = "users/$userId"
        return db.collection("users").document(userId)
            .snapshots(com.google.firebase.firestore.MetadataChanges.INCLUDE)
            .map { snapshot ->
                val account = if (snapshot.exists()) {
                    snapshot.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
                UserProfileDataSource.AccountSnapshot(
                    account = account,
                    isPendingWrite = snapshot.metadata.hasPendingWrites(),
                )
            }
            .catch { error ->
                val fsError = error.extractFirestoreError()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.GET, path)
                }
                throw error
            }
    }

    override suspend fun completeOnboarding(
        fullName: String,
        mobileNumber: String,
        profession: Profession,
        subcategory: String,
        bio: String,
        location: String,
        skills: List<String>,
        interests: List<String>,
        achievements: List<String>,
        phoneVerified: Boolean,
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim()
            val cleanSub = subcategory.trim()
            require(cleanName.length in 2..80) { "Full name must be between 2 and 80 characters." }
            require(cleanSub.length in 1..80) { "Please select a subcategory." }
            val cleanMobile = mobileNumber.trim().take(24)
            val cleanBio = bio.trim().take(400)
            val cleanLocation = location.trim().take(80)
            val cleanSkills = skills.map { it.trim() }.filter { it.isNotEmpty() }.take(12)
            val cleanInterests = interests.map { it.trim() }.filter { it.isNotEmpty() }.take(12)
            val cleanAchievements = achievements.map { it.trim() }.filter { it.isNotEmpty() }.take(12)

            val userRef = db.collection("users").document(uid)

            path = userRef.path
            val existingUserSnap = userRef.get().await()
            val effectiveProfession = if (existingUserSnap.exists()) {
                Profession.fromRaw(existingUserSnap.getString("profession")) ?: profession
            } else {
                profession
            }
            val profileRef = db.collection("professions").document(effectiveProfession.name)
                .collection("profiles").document(uid)

            if (existingUserSnap.exists()) {
                userRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "mobileNumber" to cleanMobile,
                        "subcategory" to cleanSub,
                        "bio" to cleanBio,
                        "location" to cleanLocation,
                        "onboardingCompleted" to true,
                        "phoneVerified" to phoneVerified,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                val userPayload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "mobileNumber" to cleanMobile,
                    "profession" to effectiveProfession.name,
                    "subcategory" to cleanSub,
                    "bio" to cleanBio,
                    "location" to cleanLocation,
                    "onboardingCompleted" to true,
                    "phoneVerified" to phoneVerified,
                    "publicProfile" to true,
                    "allowMessageRequests" to true,
                    "showLocation" to true,
                    "spamProtection" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                // Write and await server commit for anchor user doc BEFORE profile create or social queries
                userRef.set(userPayload).await()
            }

            path = profileRef.path
            val existingProfileSnap = profileRef.get().await()
            if (existingProfileSnap.exists()) {
                profileRef.update(
                    mapOf(
                        "fullName" to cleanName,
                        "subcategory" to cleanSub,
                        "bio" to cleanBio,
                        "location" to cleanLocation,
                        "skills" to cleanSkills,
                        "interests" to cleanInterests,
                        "achievements" to cleanAchievements,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else {
                val profilePayload = mapOf(
                    "userId" to uid,
                    "profession" to effectiveProfession.name,
                    "fullName" to cleanName,
                    "subcategory" to cleanSub,
                    "bio" to cleanBio,
                    "location" to cleanLocation,
                    "skills" to cleanSkills,
                    "interests" to cleanInterests,
                    "achievements" to cleanAchievements,
                    "avatarKey" to effectiveProfession.name.lowercase(),
                    "coverKey" to effectiveProfession.name.lowercase(),
                    "publicProfile" to true,
                    "showLocation" to true,
                    "allowMessageRequests" to true,
                    "verified" to false,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "postsCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                profileRef.set(profilePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun ensureMyProfileExists(profession: Profession, account: UserAccount): Result<Unit> {
        var path = "professions/${profession.name}/profiles"
        return try {
            val uid = requireUserId()
            val profileRef = db.collection("professions").document(profession.name)
                .collection("profiles").document(uid)
            path = profileRef.path
            val snap = profileRef.get().await()
            if (!snap.exists()) {
                val safeName = account.displayName.trim().take(80).let { if (it.length >= 2) it else "Member" }
                val safeSub = account.subcategory.trim().take(80).ifEmpty { profession.displayName }
                profileRef.set(
                    mapOf(
                        "userId" to uid,
                        "profession" to profession.name,
                        "fullName" to safeName,
                        "subcategory" to safeSub,
                        "bio" to account.bio.trim().take(400),
                        "location" to account.location.trim().take(80),
                        "skills" to emptyList<String>(),
                        "interests" to emptyList<String>(),
                        "achievements" to emptyList<String>(),
                        "avatarKey" to profession.name.lowercase(),
                        "coverKey" to profession.name.lowercase(),
                        "publicProfile" to account.publicProfile,
                        "showLocation" to account.showLocation,
                        "allowMessageRequests" to account.allowMessageRequests,
                        "verified" to false,
                        "followersCount" to 0L,
                        "followingCount" to 0L,
                        "postsCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override fun observeProfiles(profession: Profession): Flow<List<PublicProfile>> {
        val path = "professions/${profession.name}/profiles"
        return db.collection("professions").document(profession.name)
            .collection("profiles")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.followersCount }
            }
            .catch { error ->
                val fsError = error.extractFirestoreError()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    override fun observeFollows(profession: Profession): Flow<List<FollowEdge>> {
        val path = "professions/${profession.name}/follows"
        return db.collection("professions").document(profession.name)
            .collection("follows")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FollowEdge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val fsError = error.extractFirestoreError()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    override suspend fun toggleFollow(
        profession: Profession,
        targetUserId: String,
        currentUserName: String,
        isCurrentlyFollowing: Boolean,
    ): Result<Boolean> {
        val path = "professions/${profession.name}/follows"
        return try {
            val uid = requireUserId()
            require(targetUserId.isNotBlank() && targetUserId != uid) { "Invalid follow target." }
            val followId = "${uid}_$targetUserId"
            val profRef = db.collection("professions").document(profession.name)
            val followRef = profRef.collection("follows").document(followId)
            val targetProfileRef = profRef.collection("profiles").document(targetUserId)
            val myProfileRef = profRef.collection("profiles").document(uid)

            val nowFollowing = db.runTransaction { tx ->
                val followSnap = tx.get(followRef)
                val targetSnap = tx.get(targetProfileRef)
                val mySnap = tx.get(myProfileRef)

                val actuallyFollowing = followSnap.exists()
                if (actuallyFollowing) {
                    tx.delete(followRef)
                    if (targetSnap.exists()) {
                        val currentFollowers = (targetSnap.get("followersCount") as? Number)?.toLong() ?: 0L
                        tx.update(
                            targetProfileRef,
                            mapOf(
                                "followersCount" to maxOf(0L, currentFollowers - 1L),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    }
                    if (mySnap.exists()) {
                        val currentFollowing = (mySnap.get("followingCount") as? Number)?.toLong() ?: 0L
                        tx.update(
                            myProfileRef,
                            mapOf(
                                "followingCount" to maxOf(0L, currentFollowing - 1L),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    }
                    false
                } else {
                    tx.set(
                        followRef,
                        mapOf(
                            "followerId" to uid,
                            "targetId" to targetUserId,
                            "profession" to profession.name,
                            "createdAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    if (targetSnap.exists()) {
                        val currentFollowers = (targetSnap.get("followersCount") as? Number)?.toLong() ?: 0L
                        tx.update(
                            targetProfileRef,
                            mapOf(
                                "followersCount" to currentFollowers + 1L,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    }
                    if (mySnap.exists()) {
                        val currentFollowing = (mySnap.get("followingCount") as? Number)?.toLong() ?: 0L
                        tx.update(
                            myProfileRef,
                            mapOf(
                                "followingCount" to currentFollowing + 1L,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    }
                    true
                }
            }.await()

            if (nowFollowing) {
                sendNotification(
                    recipientId = targetUserId,
                    actorName = currentUserName,
                    profession = profession,
                    type = NotificationType.FOLLOW,
                    message = "$currentUserName started following you.",
                    targetId = uid,
                )
            }
            Result.success(nowFollowing)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateProfile(
        profession: Profession,
        fullName: String,
        subcategory: String,
        bio: String,
        location: String,
        skills: List<String>,
        interests: List<String>,
        achievements: List<String>,
    ): Result<Unit> {
        var path = "professions/${profession.name}/profiles"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim()
            val cleanSub = subcategory.trim()
            require(cleanName.length in 2..80) { "Full name must be between 2 and 80 characters." }
            require(cleanSub.length in 1..80) { "Subcategory is required." }

            val cleanBio = bio.trim().take(400)
            val cleanLocation = location.trim().take(80)
            val cleanSkills = skills.map { it.trim() }.filter { it.isNotEmpty() }.take(12)
            val cleanInterests = interests.map { it.trim() }.filter { it.isNotEmpty() }.take(12)
            val cleanAchievements = achievements.map { it.trim() }.filter { it.isNotEmpty() }.take(12)

            val userRef = db.collection("users").document(uid)
            val profileRef = db.collection("professions").document(profession.name)
                .collection("profiles").document(uid)
            path = profileRef.path

            val profileSnap = profileRef.get().await()
            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "displayName" to cleanName,
                    "subcategory" to cleanSub,
                    "bio" to cleanBio,
                    "location" to cleanLocation,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (profileSnap.exists()) {
                batch.update(
                    profileRef,
                    mapOf(
                        "fullName" to cleanName,
                        "subcategory" to cleanSub,
                        "bio" to cleanBio,
                        "location" to cleanLocation,
                        "skills" to cleanSkills,
                        "interests" to cleanInterests,
                        "achievements" to cleanAchievements,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            } else {
                batch.set(
                    profileRef,
                    mapOf(
                        "userId" to uid,
                        "profession" to profession.name,
                        "fullName" to cleanName,
                        "subcategory" to cleanSub,
                        "bio" to cleanBio,
                        "location" to cleanLocation,
                        "skills" to cleanSkills,
                        "interests" to cleanInterests,
                        "achievements" to cleanAchievements,
                        "avatarKey" to profession.name.lowercase(),
                        "coverKey" to profession.name.lowercase(),
                        "publicProfile" to true,
                        "showLocation" to true,
                        "allowMessageRequests" to true,
                        "verified" to false,
                        "followersCount" to 0L,
                        "followingCount" to 0L,
                        "postsCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updatePrivacySettings(
        profession: Profession,
        publicProfile: Boolean,
        allowMessageRequests: Boolean,
        showLocation: Boolean,
        spamProtection: Boolean,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val profileRef = db.collection("professions").document(profession.name)
                .collection("profiles").document(uid)
            path = userRef.path

            val profileSnap = profileRef.get().await()
            val batch = db.batch()
            batch.update(
                userRef,
                mapOf(
                    "publicProfile" to publicProfile,
                    "allowMessageRequests" to allowMessageRequests,
                    "showLocation" to showLocation,
                    "spamProtection" to spamProtection,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            if (profileSnap.exists()) {
                batch.update(
                    profileRef,
                    mapOf(
                        "publicProfile" to publicProfile,
                        "allowMessageRequests" to allowMessageRequests,
                        "showLocation" to showLocation,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override fun observeBlockedUsers(userId: String): Flow<List<BlockedUser>> {
        val path = "users/$userId/blocks"
        return db.collection("users").document(userId).collection("blocks")
            .snapshots()
            .map { it.toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsError = error.extractFirestoreError()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    override suspend fun blockUser(blockedUid: String, blockedName: String): Result<Unit> {
        var path = "users/blocks"
        return try {
            val uid = requireUserId()
            require(blockedUid.isNotBlank() && blockedUid != uid) { "Cannot block this user." }
            val ref = db.collection("users").document(uid).collection("blocks").document(blockedUid)
            path = ref.path
            ref.set(
                mapOf(
                    "blockedUid" to blockedUid,
                    "blockedName" to blockedName.trim().take(80),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun unblockUser(blockedUid: String): Result<Unit> {
        var path = "users/blocks/$blockedUid"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("blocks").document(blockedUid)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override fun observeSavedPostIds(userId: String): Flow<Set<String>> {
        val path = "users/$userId/saved"
        return db.collection("users").document(userId).collection("saved")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SavedPostRef::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.postId.ifBlank { it.id } }
                    .toSet()
            }
            .catch { error ->
                val fsError = error.extractFirestoreError()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    override suspend fun toggleSavePost(profession: Profession, postId: String, currentlySaved: Boolean): Result<Unit> {
        var path = "users/saved/$postId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("saved").document(postId)
            path = ref.path
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "postId" to postId,
                        "profession" to profession.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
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

    override fun observeNotifications(userId: String): Flow<List<AppNotification>> {
        val path = "users/$userId/notifications"
        return db.collection("users").document(userId).collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { it.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsError = error.extractFirestoreError()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    override suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var path = "users/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("notifications").document(notificationId)
            path = ref.path
            ref.update(mapOf("read" to true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun sendNotification(
        recipientId: String,
        actorName: String,
        profession: Profession,
        type: NotificationType,
        message: String,
        targetId: String,
    ): Result<Unit> {
        val path = "users/$recipientId/notifications"
        return try {
            val uid = requireUserId()
            if (recipientId.isBlank() || recipientId == uid) return Result.success(Unit)
            val ref = db.collection("users").document(recipientId).collection("notifications").document()
            val payload = mapOf(
                "recipientId" to recipientId,
                "actorId" to uid,
                "actorName" to actorName.trim().take(80).ifEmpty { "Someone" },
                "profession" to profession.name,
                "type" to type.name,
                "message" to message.trim().take(240),
                "targetId" to targetId.take(128),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun submitReport(
        profession: Profession,
        targetType: String,
        targetId: String,
        reason: String,
        details: String,
    ): Result<Unit> {
        val path = "professions/${profession.name}/reports"
        return try {
            val uid = requireUserId()
            require(targetType == "USER" || targetType == "POST") { "Invalid report target." }
            require(targetId.isNotBlank()) { "Target ID is required." }
            val cleanReason = reason.trim().take(100)
            require(cleanReason.length >= 2) { "Please select a reason." }
            val ref = db.collection("professions").document(profession.name)
                .collection("reports").document()
            ref.set(
                mapOf(
                    "reporterId" to uid,
                    "profession" to profession.name,
                    "targetType" to targetType,
                    "targetId" to targetId.take(128),
                    "reason" to cleanReason,
                    "details" to details.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
