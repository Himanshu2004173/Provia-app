package com.example.data.repository

import com.example.data.model.AppNotification
import com.example.data.model.BlockedUser
import com.example.data.model.ChatMessage
import com.example.data.model.Comment
import com.example.data.model.Community
import com.example.data.model.Conversation
import com.example.data.model.FollowEdge
import com.example.data.model.MessageType
import com.example.data.model.NotificationType
import com.example.data.model.Post
import com.example.data.model.PostType
import com.example.data.model.Profession
import com.example.data.model.PublicProfile
import com.example.data.model.UserAccount
import kotlinx.coroutines.flow.Flow

interface UserProfileDataSource {
    data class AccountSnapshot(
        val account: UserAccount?,
        val isPendingWrite: Boolean,
    )

    fun observeAccount(userId: String): Flow<AccountSnapshot>

    suspend fun completeOnboarding(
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
    ): Result<Unit>

    suspend fun ensureMyProfileExists(profession: Profession, account: UserAccount): Result<Unit>

    fun observeProfiles(profession: Profession): Flow<List<PublicProfile>>

    fun observeFollows(profession: Profession): Flow<List<FollowEdge>>

    suspend fun toggleFollow(
        profession: Profession,
        targetUserId: String,
        currentUserName: String,
        isCurrentlyFollowing: Boolean,
    ): Result<Boolean>

    suspend fun updateProfile(
        profession: Profession,
        fullName: String,
        subcategory: String,
        bio: String,
        location: String,
        skills: List<String>,
        interests: List<String>,
        achievements: List<String>,
    ): Result<Unit>

    suspend fun updatePrivacySettings(
        profession: Profession,
        publicProfile: Boolean,
        allowMessageRequests: Boolean,
        showLocation: Boolean,
        spamProtection: Boolean,
    ): Result<Unit>

    fun observeBlockedUsers(userId: String): Flow<List<BlockedUser>>

    suspend fun blockUser(blockedUid: String, blockedName: String): Result<Unit>

    suspend fun unblockUser(blockedUid: String): Result<Unit>

    fun observeSavedPostIds(userId: String): Flow<Set<String>>

    suspend fun toggleSavePost(profession: Profession, postId: String, currentlySaved: Boolean): Result<Unit>

    fun observeNotifications(userId: String): Flow<List<AppNotification>>

    suspend fun markNotificationRead(notificationId: String): Result<Unit>

    suspend fun sendNotification(
        recipientId: String,
        actorName: String,
        profession: Profession,
        type: NotificationType,
        message: String,
        targetId: String = "",
    ): Result<Unit>

    suspend fun submitReport(
        profession: Profession,
        targetType: String,
        targetId: String,
        reason: String,
        details: String,
    ): Result<Unit>
}

interface SocialDataSource {
    fun observePosts(profession: Profession): Flow<List<Post>>

    suspend fun createPost(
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
    ): Result<Unit>

    suspend fun toggleLike(
        profession: Profession,
        post: Post,
        currentUserName: String,
    ): Result<Boolean>

    suspend fun getLikedPostIds(profession: Profession, postIds: List<String>, userId: String): Set<String>

    suspend fun getVotedPostOptions(profession: Profession, postIds: List<String>, userId: String): Map<String, Int>

    suspend fun getJoinedCommunityIds(profession: Profession, communityIds: List<String>, userId: String): Set<String>

    suspend fun incrementShare(profession: Profession, postId: String): Result<Unit>

    suspend fun deletePost(profession: Profession, postId: String): Result<Unit>

    suspend fun votePoll(
        profession: Profession,
        post: Post,
        optionIndex: Int,
    ): Result<Unit>

    fun observeComments(profession: Profession, postId: String): Flow<List<Comment>>

    suspend fun addComment(
        profession: Profession,
        post: Post,
        authorName: String,
        authorSubcategory: String,
        text: String,
    ): Result<Unit>

    fun observeCommunities(profession: Profession): Flow<List<Community>>

    suspend fun createCommunity(
        profession: Profession,
        name: String,
        description: String,
        category: String,
        location: String,
    ): Result<String>

    suspend fun toggleJoinCommunity(profession: Profession, communityId: String): Result<Boolean>
}

interface MessagingDataSource {
    fun observeConversations(profession: Profession, userId: String): Flow<List<Conversation>>

    fun observeMessages(profession: Profession, convId: String, userId: String): Flow<List<ChatMessage>>

    suspend fun startMessageRequest(
        profession: Profession,
        senderName: String,
        receiverId: String,
        receiverName: String,
        openingMessage: String,
        messageType: MessageType = MessageType.TEXT,
        attachmentName: String = "",
    ): Result<String>

    suspend fun sendMessage(
        profession: Profession,
        convId: String,
        participantIds: List<String>,
        senderName: String,
        text: String,
        messageType: MessageType = MessageType.TEXT,
        attachmentName: String = "",
    ): Result<Unit>

    suspend fun respondToRequest(
        profession: Profession,
        convId: String,
        accept: Boolean,
    ): Result<Unit>

    suspend fun toggleStar(
        profession: Profession,
        conversation: Conversation,
    ): Result<Unit>
}
