package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.model.AppNotification
import com.example.data.model.BlockedUser
import com.example.data.model.ChatMessage
import com.example.data.model.Comment
import com.example.data.model.Community
import com.example.data.model.Conversation
import com.example.data.model.ConversationStatus
import com.example.data.model.FollowEdge
import com.example.data.model.MessageType
import com.example.data.model.NotificationType
import com.example.data.model.Post
import com.example.data.model.PostType
import com.example.data.model.Profession
import com.example.data.model.PublicProfile
import com.example.data.model.UserAccount
import com.example.data.repository.MessagingDataSource
import com.example.data.repository.SocialDataSource
import com.example.data.repository.UserProfileDataSource
import com.example.ui.theme.ProviaTheme
import com.example.ui.viewmodel.ProviaViewModel
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class ProviaInteractionsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeBackend(val uid: String = "user_me") :
        UserProfileDataSource, SocialDataSource, MessagingDataSource {

        val accountFlow = MutableStateFlow(
            UserProfileDataSource.AccountSnapshot(
                account = UserAccount(
                    id = uid,
                    userId = uid,
                    displayName = "Asha Verma",
                    profession = Profession.BUSINESS.name,
                    subcategory = "Startup Founder",
                    bio = "Building local commerce",
                    location = "Lucknow",
                    onboardingCompleted = true,
                    phoneVerified = true,
                ),
                isPendingWrite = false,
            ),
        )

        val profilesFlow = MutableStateFlow(
            listOf(
                PublicProfile(
                    id = uid,
                    userId = uid,
                    profession = Profession.BUSINESS.name,
                    fullName = "Asha Verma",
                    subcategory = "Startup Founder",
                    location = "Lucknow",
                    followersCount = 2,
                    followingCount = 0,
                    postsCount = 1,
                ),
                PublicProfile(
                    id = "peer_1",
                    userId = "peer_1",
                    profession = Profession.BUSINESS.name,
                    fullName = "Rohan Gupta",
                    subcategory = "Retail & Wholesale",
                    location = "Kanpur",
                    followersCount = 5,
                    followingCount = 1,
                    postsCount = 3,
                    allowMessageRequests = true,
                ),
            ),
        )

        val followsFlow = MutableStateFlow<List<FollowEdge>>(emptyList())
        val postsFlow = MutableStateFlow(
            listOf(
                Post(
                    id = "post_1",
                    authorId = uid,
                    authorName = "Asha Verma",
                    authorSubcategory = "Startup Founder",
                    profession = Profession.BUSINESS.name,
                    postType = PostType.TEXT.name,
                    content = "Hello PROVIA business network!",
                    likesCount = 0,
                    commentsCount = 0,
                    sharesCount = 0,
                    createdAt = Timestamp(1_700_000_000L, 0),
                ),
            ),
        )
        val commentsByPost = mutableMapOf<String, MutableStateFlow<List<Comment>>>()
        val likedIds = mutableSetOf<String>()
        val savedIdsFlow = MutableStateFlow<Set<String>>(emptySet())
        val communitiesFlow = MutableStateFlow(
            listOf(
                Community(
                    id = "comm_1",
                    creatorId = "peer_1",
                    name = "Startup Community",
                    description = "Founders sharing playbooks",
                    category = "Startups",
                    profession = Profession.BUSINESS.name,
                    membersCount = 4,
                ),
            ),
        )
        val conversationsFlow = MutableStateFlow(
            listOf(
                Conversation(
                    id = "peer_1_$uid",
                    participantIds = listOf("peer_1", uid),
                    requesterId = "peer_1",
                    requesterName = "Rohan Gupta",
                    receiverId = uid,
                    receiverName = "Asha Verma",
                    profession = Profession.BUSINESS.name,
                    status = ConversationStatus.ACCEPTED.name,
                    lastMessage = "Welcome!",
                    lastMessageAt = Timestamp(1_700_000_100L, 0),
                ),
            ),
        )
        val messagesFlow = MutableStateFlow<List<ChatMessage>>(emptyList())
        val notificationsFlow = MutableStateFlow<List<AppNotification>>(emptyList())
        val blockedFlow = MutableStateFlow<List<BlockedUser>>(emptyList())

        var postCounter = 2
        var commentCounter = 1
        var profileUpdatedTo: String? = null

        override fun observeAccount(userId: String): Flow<UserProfileDataSource.AccountSnapshot> = accountFlow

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
        ): Result<Unit> = Result.success(Unit)

        override suspend fun ensureMyProfileExists(profession: Profession, account: UserAccount): Result<Unit> =
            Result.success(Unit)

        override fun observeProfiles(profession: Profession): Flow<List<PublicProfile>> = profilesFlow

        override fun observeFollows(profession: Profession): Flow<List<FollowEdge>> = followsFlow

        override suspend fun toggleFollow(
            profession: Profession,
            targetUserId: String,
            currentUserName: String,
            isCurrentlyFollowing: Boolean,
        ): Result<Boolean> {
            val current = followsFlow.value
            val exists = current.any { it.followerId == uid && it.targetId == targetUserId }
            return if (exists) {
                followsFlow.value = current.filterNot { it.followerId == uid && it.targetId == targetUserId }
                Result.success(false)
            } else {
                followsFlow.value = current + FollowEdge(
                    id = "${uid}_$targetUserId",
                    followerId = uid,
                    targetId = targetUserId,
                    profession = profession.name,
                )
                Result.success(true)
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
            profileUpdatedTo = fullName
            profilesFlow.value = profilesFlow.value.map {
                if (it.userId == uid) it.copy(fullName = fullName, subcategory = subcategory, bio = bio, location = location)
                else it
            }
            return Result.success(Unit)
        }

        override suspend fun updatePrivacySettings(
            profession: Profession,
            publicProfile: Boolean,
            allowMessageRequests: Boolean,
            showLocation: Boolean,
            spamProtection: Boolean,
        ): Result<Unit> = Result.success(Unit)

        override fun observeBlockedUsers(userId: String): Flow<List<BlockedUser>> = blockedFlow

        override suspend fun blockUser(blockedUid: String, blockedName: String): Result<Unit> = Result.success(Unit)

        override suspend fun unblockUser(blockedUid: String): Result<Unit> = Result.success(Unit)

        override fun observeSavedPostIds(userId: String): Flow<Set<String>> = savedIdsFlow

        override suspend fun toggleSavePost(profession: Profession, postId: String, currentlySaved: Boolean): Result<Unit> {
            savedIdsFlow.value = if (currentlySaved) savedIdsFlow.value - postId else savedIdsFlow.value + postId
            return Result.success(Unit)
        }

        override fun observeNotifications(userId: String): Flow<List<AppNotification>> = notificationsFlow

        override suspend fun markNotificationRead(notificationId: String): Result<Unit> = Result.success(Unit)

        override suspend fun sendNotification(
            recipientId: String,
            actorName: String,
            profession: Profession,
            type: NotificationType,
            message: String,
            targetId: String,
        ): Result<Unit> = Result.success(Unit)

        override suspend fun submitReport(
            profession: Profession,
            targetType: String,
            targetId: String,
            reason: String,
            details: String,
        ): Result<Unit> = Result.success(Unit)

        override fun observePosts(profession: Profession): Flow<List<Post>> = postsFlow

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
            val newPost = Post(
                id = "post_${postCounter++}",
                authorId = uid,
                authorName = authorName,
                authorSubcategory = authorSubcategory,
                profession = profession.name,
                postType = postType.name,
                content = content,
                location = location,
                createdAt = Timestamp(1_700_000_500L + postCounter, 0),
            )
            postsFlow.value = listOf(newPost) + postsFlow.value
            return Result.success(Unit)
        }

        override suspend fun toggleLike(profession: Profession, post: Post, currentUserName: String): Result<Boolean> {
            val nowLiked = if (post.id in likedIds) {
                likedIds.remove(post.id)
                false
            } else {
                likedIds.add(post.id)
                true
            }
            postsFlow.value = postsFlow.value.map {
                if (it.id == post.id) it.copy(likesCount = maxOf(0L, it.likesCount + if (nowLiked) 1L else -1L))
                else it
            }
            return Result.success(nowLiked)
        }

        override suspend fun getLikedPostIds(profession: Profession, postIds: List<String>, userId: String): Set<String> =
            likedIds.intersect(postIds.toSet())

        override suspend fun getVotedPostOptions(profession: Profession, postIds: List<String>, userId: String): Map<String, Int> =
            emptyMap()

        override suspend fun getJoinedCommunityIds(profession: Profession, communityIds: List<String>, userId: String): Set<String> =
            emptySet()

        override suspend fun incrementShare(profession: Profession, postId: String): Result<Unit> = Result.success(Unit)

        override suspend fun deletePost(profession: Profession, postId: String): Result<Unit> {
            postsFlow.value = postsFlow.value.filterNot { it.id == postId }
            return Result.success(Unit)
        }

        override suspend fun votePoll(profession: Profession, post: Post, optionIndex: Int): Result<Unit> =
            Result.success(Unit)

        override fun observeComments(profession: Profession, postId: String): Flow<List<Comment>> =
            commentsByPost.getOrPut(postId) { MutableStateFlow(emptyList()) }

        override suspend fun addComment(
            profession: Profession,
            post: Post,
            authorName: String,
            authorSubcategory: String,
            text: String,
        ): Result<Unit> {
            val flow = commentsByPost.getOrPut(post.id) { MutableStateFlow(emptyList()) }
            flow.value = flow.value + Comment(
                id = "c_${commentCounter++}",
                authorId = uid,
                authorName = authorName,
                authorSubcategory = authorSubcategory,
                profession = profession.name,
                text = text,
                createdAt = Timestamp(1_700_000_200L, 0),
            )
            postsFlow.value = postsFlow.value.map {
                if (it.id == post.id) it.copy(commentsCount = it.commentsCount + 1L) else it
            }
            return Result.success(Unit)
        }

        override fun observeCommunities(profession: Profession): Flow<List<Community>> = communitiesFlow

        override suspend fun createCommunity(
            profession: Profession,
            name: String,
            description: String,
            category: String,
            location: String,
        ): Result<String> = Result.success("comm_new")

        override suspend fun toggleJoinCommunity(profession: Profession, communityId: String): Result<Boolean> =
            Result.success(true)

        override fun observeConversations(profession: Profession, userId: String): Flow<List<Conversation>> =
            conversationsFlow.map { it }

        override fun observeMessages(profession: Profession, convId: String, userId: String): Flow<List<ChatMessage>> =
            messagesFlow

        override suspend fun startMessageRequest(
            profession: Profession,
            senderName: String,
            receiverId: String,
            receiverName: String,
            openingMessage: String,
            messageType: MessageType,
            attachmentName: String,
        ): Result<String> = Result.success("${receiverId}_$uid")

        override suspend fun sendMessage(
            profession: Profession,
            convId: String,
            participantIds: List<String>,
            senderName: String,
            text: String,
            messageType: MessageType,
            attachmentName: String,
        ): Result<Unit> = Result.success(Unit)

        override suspend fun respondToRequest(profession: Profession, convId: String, accept: Boolean): Result<Unit> =
            Result.success(Unit)

        override suspend fun toggleStar(profession: Profession, conversation: Conversation): Result<Unit> =
            Result.success(Unit)
    }

    private fun mountApp(backend: FakeBackend): ProviaViewModel {
        val vm = ProviaViewModel(
            userRepo = backend,
            socialRepo = backend,
            messagingRepo = backend,
            currentUserId = backend.uid,
            initialDisplayName = "Asha Verma",
        )
        composeTestRule.setContent {
            ProviaTheme {
                ProviaAuthenticatedContent(
                    viewModel = vm,
                    displayName = "Asha Verma",
                    onSignOut = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        return vm
    }

    @Test
    fun bottom_navigation_switches_between_all_five_screens() {
        val backend = FakeBackend()
        mountApp(backend)

        composeTestRule.onNodeWithText("Hello PROVIA business network!").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_explore").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("explore_search_input").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_create").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("publish_post_button").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_messages").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("messages_requests_tab").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_profile").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("edit_profile_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_home").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Hello PROVIA business network!").assertIsDisplayed()
    }

    @Test
    fun create_and_publish_post_adds_it_to_home_feed() {
        val backend = FakeBackend()
        mountApp(backend)

        composeTestRule.onNodeWithTag("nav_create").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("create_post_content_input")
            .performTextInput("Launching our new MSME supply chain guide!")
        composeTestRule.onNodeWithTag("publish_post_button")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Launching our new MSME supply chain guide!").assertIsDisplayed()
        assertEquals(2, backend.postsFlow.value.size)
    }

    @Test
    fun like_comment_save_and_follow_buttons_work() {
        val backend = FakeBackend()
        val vm = mountApp(backend)

        // Like post
        composeTestRule.onNodeWithTag("post_like_button_post_1")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(
            "Like failed; toast=${vm.toastMessage.value}",
            1L,
            backend.postsFlow.value.first { it.id == "post_1" }.likesCount,
        )

        // Unlike post
        composeTestRule.onNodeWithTag("post_like_button_post_1")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(0L, backend.postsFlow.value.first { it.id == "post_1" }.likesCount)

        // Save post
        composeTestRule.onNodeWithTag("post_save_button_post_1")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertTrue("post_1" in backend.savedIdsFlow.value)

        // Comment on post
        composeTestRule.onNodeWithTag("post_comment_button_post_1")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("comment_input").performTextInput("Great update!")
        composeTestRule.onNodeWithTag("send_comment_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1L, backend.postsFlow.value.first { it.id == "post_1" }.commentsCount)
        composeTestRule.onNodeWithText("Great update!").assertIsDisplayed()
        composeTestRule.onNodeWithText("Comments").assertIsDisplayed()
    }

    @Test
    fun explore_follow_button_toggles_follow_state() {
        val backend = FakeBackend()
        val vm = mountApp(backend)

        composeTestRule.onNodeWithTag("nav_explore").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("follow_peer_button_peer_1")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertTrue(backend.followsFlow.value.any { it.targetId == "peer_1" })
        composeTestRule.onNodeWithText("Following").assertIsDisplayed()

        composeTestRule.onNodeWithTag("follow_peer_button_peer_1")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertTrue(
            "Unfollow failed; toast=${vm.toastMessage.value}; follows=${backend.followsFlow.value}",
            backend.followsFlow.value.isEmpty(),
        )
        composeTestRule.onNodeWithText("Follow").assertIsDisplayed()
    }

    @Test
    fun profile_comment_and_edit_profile_buttons_work() {
        val backend = FakeBackend()
        mountApp(backend)

        composeTestRule.onNodeWithTag("nav_profile").performClick()
        composeTestRule.waitForIdle()

        // Comment button on Profile post opens Comments sheet
        composeTestRule.onNodeWithTag("profile_lazy_column")
            .performScrollToNode(hasTestTag("post_comment_button_post_1"))
        composeTestRule.onNodeWithTag("post_comment_button_post_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("comment_input").assertIsDisplayed()
        composeTestRule.onNodeWithText("Comments").assertIsDisplayed()
    }

    @Test
    fun profile_edit_dialog_opens_and_saves() {
        val backend = FakeBackend()
        mountApp(backend)

        composeTestRule.onNodeWithTag("nav_profile").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("edit_profile_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Save").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Asha Verma", backend.profileUpdatedTo)
    }
}
