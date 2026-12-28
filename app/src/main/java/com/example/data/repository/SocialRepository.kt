package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.extractFirestoreError
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.Comment
import com.example.data.model.Community
import com.example.data.model.NotificationType
import com.example.data.model.Post
import com.example.data.model.PostType
import com.example.data.model.Profession
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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

class SocialRepository(
    private val db: FirebaseFirestore,
    private val userRepo: UserProfileDataSource,
    private val auth: FirebaseAuth = Firebase.auth,
) : SocialDataSource {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    override fun observePosts(profession: Profession): Flow<List<Post>> {
        val path = "professions/${profession.name}/posts"
        return db.collection("professions").document(profession.name)
            .collection("posts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Post::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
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

    fun observeLikedPostIds(profession: Profession, postIds: List<String>): Flow<List<Post>> =
        observePosts(profession)

    override suspend fun createPost(
        profession: Profession,
        authorName: String,
        authorSubcategory: String,
        postType: PostType,
        content: String,
        mediaLabel: String,
        documentName: String,
        location: String,
        communityId: String,
        communityName: String,
        pollOptions: List<String>,
        tags: List<String>,
    ): Result<Unit> {
        var path = "professions/${profession.name}/posts"
        return try {
            val uid = requireUserId()
            val cleanContent = content.trim()
            require(cleanContent.length in 1..2000) { "Post content must be between 1 and 2000 characters." }

            val cleanPollOptions = if (postType == PostType.POLL) {
                pollOptions.map { it.trim() }.filter { it.isNotEmpty() }.take(4)
            } else {
                emptyList()
            }
            if (postType == PostType.POLL) {
                require(cleanPollOptions.size >= 2) { "Please add at least 2 poll options." }
            }
            val cleanPollVotes = List(cleanPollOptions.size) { 0L }
            val cleanTags = tags.map {
                val t = it.trim()
                if (t.startsWith("#")) t else "#$t"
            }.filter { it.length > 1 }.take(6)

            val profRef = db.collection("professions").document(profession.name)
            val postRef = profRef.collection("posts").document()
            val profileRef = profRef.collection("profiles").document(uid)
            path = postRef.path

            val payload = mutableMapOf<String, Any>(
                "authorId" to uid,
                "authorName" to authorName.trim().take(80).ifEmpty { "Member" },
                "authorSubcategory" to authorSubcategory.trim().take(80).ifEmpty { profession.displayName },
                "profession" to profession.name,
                "postType" to postType.name,
                "content" to cleanContent,
                "tags" to cleanTags,
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "sharesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (mediaLabel.isNotBlank()) payload["mediaLabel"] = mediaLabel.trim().take(120)
            if (documentName.isNotBlank()) payload["documentName"] = documentName.trim().take(120)
            if (location.isNotBlank()) payload["location"] = location.trim().take(80)
            if (communityId.isNotBlank()) payload["communityId"] = communityId.take(128)
            if (communityName.isNotBlank()) payload["communityName"] = communityName.trim().take(100)
            if (cleanPollOptions.isNotEmpty()) {
                payload["pollOptions"] = cleanPollOptions
                payload["pollVotes"] = cleanPollVotes
            }

            val profileExists = try {
                profileRef.get().await().exists()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            val batch = db.batch()
            batch.set(postRef, payload)
            if (profileExists) {
                batch.update(
                    profileRef,
                    mapOf(
                        "postsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleLike(
        profession: Profession,
        post: Post,
        currentUserName: String,
    ): Result<Boolean> {
        val path = "professions/${profession.name}/posts/${post.id}/likes"
        return try {
            val uid = requireUserId()
            val postRef = db.collection("professions").document(profession.name)
                .collection("posts").document(post.id)
            val likeRef = postRef.collection("likes").document(uid)

            val nowLiked = db.runTransaction { tx ->
                val postSnap = tx.get(postRef)
                if (!postSnap.exists()) {
                    throw IllegalStateException("This post is no longer available.")
                }
                val likeSnap = tx.get(likeRef)
                val currentLikes = (postSnap.get("likesCount") as? Number)?.toLong() ?: 0L

                if (likeSnap.exists()) {
                    tx.delete(likeRef)
                    tx.update(
                        postRef,
                        mapOf(
                            "likesCount" to maxOf(0L, currentLikes - 1L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    false
                } else {
                    tx.set(
                        likeRef,
                        mapOf(
                            "userId" to uid,
                            "profession" to profession.name,
                            "createdAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    tx.update(
                        postRef,
                        mapOf(
                            "likesCount" to currentLikes + 1L,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    true
                }
            }.await()

            if (nowLiked && post.authorId != uid) {
                userRepo.sendNotification(
                    recipientId = post.authorId,
                    actorName = currentUserName,
                    profession = profession,
                    type = NotificationType.LIKE,
                    message = "$currentUserName liked your ${post.postTypeEnum.label.lowercase()}.",
                    targetId = post.id,
                )
            }
            Result.success(nowLiked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun getLikedPostIds(profession: Profession, postIds: List<String>, userId: String): Set<String> {
        val result = mutableSetOf<String>()
        val postsCol = db.collection("professions").document(profession.name).collection("posts")
        for (postId in postIds.take(50)) {
            if (postId.isBlank()) continue
            try {
                if (postsCol.document(postId).collection("likes").document(userId).get().await().exists()) {
                    result.add(postId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Skip individual lookup failures
            }
        }
        return result
    }

    override suspend fun getVotedPostOptions(profession: Profession, postIds: List<String>, userId: String): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        val postsCol = db.collection("professions").document(profession.name).collection("posts")
        for (postId in postIds.take(50)) {
            if (postId.isBlank()) continue
            try {
                val snap = postsCol.document(postId).collection("pollVotes").document(userId).get().await()
                if (snap.exists()) {
                    val idx = (snap.get("optionIndex") as? Number)?.toInt()
                    if (idx != null) result[postId] = idx
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Skip individual lookup failures
            }
        }
        return result
    }

    override suspend fun getJoinedCommunityIds(profession: Profession, communityIds: List<String>, userId: String): Set<String> {
        val result = mutableSetOf<String>()
        val commsCol = db.collection("professions").document(profession.name).collection("communities")
        for (commId in communityIds.take(50)) {
            if (commId.isBlank()) continue
            try {
                if (commsCol.document(commId).collection("members").document(userId).get().await().exists()) {
                    result.add(commId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Skip individual lookup failures
            }
        }
        return result
    }

    override suspend fun incrementShare(profession: Profession, postId: String): Result<Unit> {
        val path = "professions/${profession.name}/posts/$postId"
        return try {
            requireUserId()
            db.collection("professions").document(profession.name)
                .collection("posts").document(postId)
                .update(
                    mapOf(
                        "sharesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deletePost(profession: Profession, postId: String): Result<Unit> {
        val path = "professions/${profession.name}/posts/$postId"
        return try {
            val uid = requireUserId()
            val profRef = db.collection("professions").document(profession.name)
            val profileRef = profRef.collection("profiles").document(uid)
            db.runTransaction { tx ->
                val profileSnap = tx.get(profileRef)
                tx.delete(profRef.collection("posts").document(postId))
                if (profileSnap.exists()) {
                    val currentPosts = (profileSnap.get("postsCount") as? Number)?.toLong() ?: 0L
                    tx.update(
                        profileRef,
                        mapOf(
                            "postsCount" to maxOf(0L, currentPosts - 1L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun votePoll(
        profession: Profession,
        post: Post,
        optionIndex: Int,
    ): Result<Unit> {
        val path = "professions/${profession.name}/posts/${post.id}/pollVotes"
        return try {
            val uid = requireUserId()
            require(optionIndex in post.pollOptions.indices && optionIndex <= 3) { "Invalid poll option." }
            val postRef = db.collection("professions").document(profession.name)
                .collection("posts").document(post.id)
            val voteRef = postRef.collection("pollVotes").document(uid)

            db.runTransaction { tx ->
                val existingVote = tx.get(voteRef)
                if (existingVote.exists()) {
                    throw IllegalStateException("You have already voted in this poll.")
                }
                val postSnap = tx.get(postRef)
                if (!postSnap.exists()) {
                    throw IllegalStateException("This poll is no longer available.")
                }
                @Suppress("UNCHECKED_CAST")
                val rawVotes = postSnap.get("pollVotes") as? List<*> ?: emptyList<Any>()
                val updatedVotes = post.pollOptions.indices.map { idx ->
                    val current = (rawVotes.getOrNull(idx) as? Number)?.toLong() ?: 0L
                    if (idx == optionIndex) current + 1L else current
                }
                tx.set(
                    voteRef,
                    mapOf(
                        "userId" to uid,
                        "optionIndex" to optionIndex,
                        "profession" to profession.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
                tx.update(
                    postRef,
                    mapOf(
                        "pollVotes" to updatedVotes,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override fun observeComments(profession: Profession, postId: String): Flow<List<Comment>> {
        val path = "professions/${profession.name}/posts/$postId/comments"
        return db.collection("professions").document(profession.name)
            .collection("posts").document(postId)
            .collection("comments")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { it.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fsError = error.extractFirestoreError()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    override suspend fun addComment(
        profession: Profession,
        post: Post,
        authorName: String,
        authorSubcategory: String,
        text: String,
    ): Result<Unit> {
        val path = "professions/${profession.name}/posts/${post.id}/comments"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.length in 1..600) { "Comment must be between 1 and 600 characters." }

            val postRef = db.collection("professions").document(profession.name)
                .collection("posts").document(post.id)
            val commentRef = postRef.collection("comments").document()

            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "authorId" to uid,
                    "authorName" to authorName.trim().take(80).ifEmpty { "Member" },
                    "authorSubcategory" to authorSubcategory.trim().take(80).ifEmpty { profession.displayName },
                    "profession" to profession.name,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()

            if (post.authorId != uid) {
                userRepo.sendNotification(
                    recipientId = post.authorId,
                    actorName = authorName,
                    profession = profession,
                    type = NotificationType.COMMENT,
                    message = "$authorName commented: \"${cleanText.take(60)}\"",
                    targetId = post.id,
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override fun observeCommunities(profession: Profession): Flow<List<Community>> {
        val path = "professions/${profession.name}/communities"
        return db.collection("professions").document(profession.name)
            .collection("communities")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Community::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.membersCount }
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

    override suspend fun createCommunity(
        profession: Profession,
        name: String,
        description: String,
        category: String,
        location: String,
    ): Result<String> {
        var path = "professions/${profession.name}/communities"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanDesc = description.trim()
            val cleanCat = category.trim()
            require(cleanName.length in 3..80) { "Community name must be 3–80 characters." }
            require(cleanDesc.length in 5..500) { "Description must be 5–500 characters." }
            require(cleanCat.length in 2..60) { "Category is required." }

            val commRef = db.collection("professions").document(profession.name)
                .collection("communities").document()
            val memberRef = commRef.collection("members").document(uid)
            path = commRef.path

            val payload = mutableMapOf<String, Any>(
                "creatorId" to uid,
                "name" to cleanName,
                "description" to cleanDesc,
                "category" to cleanCat,
                "profession" to profession.name,
                "membersCount" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (location.isNotBlank()) payload["location"] = location.trim().take(80)

            val batch = db.batch()
            batch.set(commRef, payload)
            batch.set(
                memberRef,
                mapOf(
                    "userId" to uid,
                    "role" to "ADMIN",
                    "profession" to profession.name,
                    "joinedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(commRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleJoinCommunity(profession: Profession, communityId: String): Result<Boolean> {
        val path = "professions/${profession.name}/communities/$communityId/members"
        return try {
            val uid = requireUserId()
            val commRef = db.collection("professions").document(profession.name)
                .collection("communities").document(communityId)
            val memberRef = commRef.collection("members").document(uid)

            val nowJoined = db.runTransaction { tx ->
                val commSnap = tx.get(commRef)
                if (!commSnap.exists()) {
                    throw IllegalStateException("This community is no longer available.")
                }
                val memberSnap = tx.get(memberRef)
                val currentMembers = (commSnap.get("membersCount") as? Number)?.toLong() ?: 1L
                if (memberSnap.exists()) {
                    if (currentMembers <= 1L) {
                        throw IllegalStateException("As the only member, you can't leave this community.")
                    }
                    tx.delete(memberRef)
                    tx.update(
                        commRef,
                        mapOf(
                            "membersCount" to maxOf(1L, currentMembers - 1L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    false
                } else {
                    tx.set(
                        memberRef,
                        mapOf(
                            "userId" to uid,
                            "role" to "MEMBER",
                            "profession" to profession.name,
                            "joinedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    tx.update(
                        commRef,
                        mapOf(
                            "membersCount" to currentMembers + 1L,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    true
                }
            }.await()
            Result.success(nowJoined)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
