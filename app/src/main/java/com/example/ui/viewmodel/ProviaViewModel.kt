package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.extractFirestoreError
import com.example.data.firebase.toFriendlyMessage
import com.example.data.model.AppNotification
import com.example.data.model.BlockedUser
import com.example.data.model.ChatMessage
import com.example.data.model.Comment
import com.example.data.model.Community
import com.example.data.model.CommunityTemplate
import com.example.data.model.Conversation
import com.example.data.model.FollowEdge
import com.example.data.model.MessageType
import com.example.data.model.Post
import com.example.data.model.PostType
import com.example.data.model.Profession
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.data.repository.MessagingDataSource
import com.example.data.repository.SocialDataSource
import com.example.data.repository.UserProfileDataSource
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ProviaViewModel(
    private val userRepo: UserProfileDataSource,
    private val socialRepo: SocialDataSource,
    private val messagingRepo: MessagingDataSource,
    val currentUserId: String,
    val initialDisplayName: String,
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _likedPostIds = MutableStateFlow<Set<String>>(emptySet())
    val likedPostIds: StateFlow<Set<String>> = _likedPostIds.asStateFlow()

    private val _votedPostOptions = MutableStateFlow<Map<String, Int>>(emptyMap())
    val votedPostOptions: StateFlow<Map<String, Int>> = _votedPostOptions.asStateFlow()

    private val _joinedCommunityIds = MutableStateFlow<Set<String>>(emptySet())
    val joinedCommunityIds: StateFlow<Set<String>> = _joinedCommunityIds.asStateFlow()

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun showMessage(msg: String) {
        _toastMessage.value = msg
    }

    private val _retryTrigger = MutableStateFlow(0)

    fun retrySync() {
        _retryTrigger.value = _retryTrigger.value + 1
    }

    // --- Account stream (private anchor doc with pending-write awareness) ---
    private val rawAccountState: StateFlow<UiState<UserProfileDataSource.AccountSnapshot>> =
        _retryTrigger
            .flatMapLatest {
                userRepo.observeAccount(currentUserId)
                    .map<UserProfileDataSource.AccountSnapshot, UiState<UserProfileDataSource.AccountSnapshot>> {
                        UiState.Success(it)
                    }
                    .catch { error ->
                        val fsErr = error.extractFirestoreError()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(UiState.Error((fsErr ?: error).toFriendlyMessage("Unable to load account.")))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    private var hasConfirmedAccountDoc = false
    private var profileEnsuredForUid: String? = null
    private var lastHydratedPostIds: Set<String> = emptySet()
    private var lastHydratedCommunityIds: Set<String> = emptySet()

    val accountState: StateFlow<UiState<UserAccount?>> = rawAccountState
        .map { state ->
            when (state) {
                UiState.Loading -> UiState.Loading
                is UiState.Error -> state
                is UiState.Success -> {
                    if (!state.data.isPendingWrite && state.data.account != null) {
                        hasConfirmedAccountDoc = true
                        val acc = state.data.account
                        val prof = acc.professionEnum
                        if (acc.onboardingCompleted && prof != null && profileEnsuredForUid != currentUserId) {
                            profileEnsuredForUid = currentUserId
                            viewModelScope.launch {
                                userRepo.ensureMyProfileExists(prof, acc)
                            }
                        }
                    }
                    // Hold in Loading only while the initial anchor doc write is awaiting server ack
                    if (state.data.isPendingWrite && state.data.account != null && !hasConfirmedAccountDoc) {
                        UiState.Loading
                    } else {
                        UiState.Success(state.data.account)
                    }
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    // Only emit profession once /users/{uid} is confirmed on the Firestore server
    private val activeProfession: Flow<Profession?> = rawAccountState
        .map { state ->
            val snap = (state as? UiState.Success)?.data
            when {
                snap == null -> null
                !snap.isPendingWrite -> snap.account?.professionEnum
                hasConfirmedAccountDoc -> snap.account?.professionEnum
                else -> null
            }
        }
        .distinctUntilChanged()

    private val activeProfessionWithRetry: Flow<Pair<Profession?, Int>> =
        combine(activeProfession, _retryTrigger) { profession, retry -> profession to retry }

    val currentAccount: UserAccount?
        get() = (accountState.value as? UiState.Success)?.data

    val currentProfession: Profession?
        get() = currentAccount?.professionEnum

    private fun <T> Flow<T>.retryOnTransientPermissionDenied(): Flow<T> =
        retryWhen { cause, attempt ->
            val fsErr = cause.extractFirestoreError()
            if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && attempt < 2) {
                delay((attempt + 1) * 750L)
                true
            } else {
                false
            }
        }

    // --- Profession-scoped streams ---
    val postsState: StateFlow<UiState<List<Post>>> = activeProfessionWithRetry
        .flatMapLatest { (profession, _) ->
            if (profession == null) {
                flowOf<UiState<List<Post>>>(UiState.Success(emptyList()))
            } else {
                socialRepo.observePosts(profession)
                    .retryOnTransientPermissionDenied()
                    .map<List<Post>, UiState<List<Post>>> { posts ->
                        val postIds = posts.map { it.id }.filter { it.isNotBlank() }.toSet()
                        val newIds = postIds - lastHydratedPostIds
                        if (newIds.isNotEmpty()) {
                            lastHydratedPostIds = lastHydratedPostIds + newIds
                            val pollIds = posts.filter { it.id in newIds && it.postTypeEnum == PostType.POLL }.map { it.id }
                            viewModelScope.launch {
                                val liked = socialRepo.getLikedPostIds(profession, newIds.toList(), currentUserId)
                                if (liked.isNotEmpty()) {
                                    _likedPostIds.value = _likedPostIds.value + liked
                                }
                                if (pollIds.isNotEmpty()) {
                                    val voted = socialRepo.getVotedPostOptions(profession, pollIds, currentUserId)
                                    if (voted.isNotEmpty()) {
                                        _votedPostOptions.value = _votedPostOptions.value + voted
                                    }
                                }
                            }
                        }
                        UiState.Success(posts)
                    }
                    .catch { error ->
                        val fsErr = error.extractFirestoreError()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(UiState.Error((fsErr ?: error).toFriendlyMessage("Unable to load posts.")))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val profilesState: StateFlow<UiState<List<PublicProfile>>> = activeProfessionWithRetry
        .flatMapLatest { (profession, _) ->
            if (profession == null) {
                flowOf<UiState<List<PublicProfile>>>(UiState.Success(emptyList()))
            } else {
                userRepo.observeProfiles(profession)
                    .retryOnTransientPermissionDenied()
                    .map<List<PublicProfile>, UiState<List<PublicProfile>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsErr = error.extractFirestoreError()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(UiState.Error((fsErr ?: error).toFriendlyMessage("Unable to load network.")))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val followsState: StateFlow<UiState<List<FollowEdge>>> = activeProfessionWithRetry
        .flatMapLatest { (profession, _) ->
            if (profession == null) {
                flowOf<UiState<List<FollowEdge>>>(UiState.Success(emptyList()))
            } else {
                userRepo.observeFollows(profession)
                    .retryOnTransientPermissionDenied()
                    .map<List<FollowEdge>, UiState<List<FollowEdge>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsErr = error.extractFirestoreError()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(UiState.Error((fsErr ?: error).toFriendlyMessage("Unable to load follows.")))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val communitiesState: StateFlow<UiState<List<Community>>> = activeProfessionWithRetry
        .flatMapLatest { (profession, _) ->
            if (profession == null) {
                flowOf<UiState<List<Community>>>(UiState.Success(emptyList()))
            } else {
                socialRepo.observeCommunities(profession)
                    .retryOnTransientPermissionDenied()
                    .map<List<Community>, UiState<List<Community>>> { communities ->
                        val commIds = communities.map { it.id }.filter { it.isNotBlank() }.toSet()
                        val newIds = commIds - lastHydratedCommunityIds
                        if (newIds.isNotEmpty()) {
                            lastHydratedCommunityIds = lastHydratedCommunityIds + newIds
                            viewModelScope.launch {
                                val joined = socialRepo.getJoinedCommunityIds(profession, newIds.toList(), currentUserId)
                                if (joined.isNotEmpty()) {
                                    _joinedCommunityIds.value = _joinedCommunityIds.value + joined
                                }
                            }
                        }
                        UiState.Success(communities)
                    }
                    .catch { error ->
                        val fsErr = error.extractFirestoreError()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(UiState.Error((fsErr ?: error).toFriendlyMessage("Unable to load communities.")))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val conversationsState: StateFlow<UiState<List<Conversation>>> = activeProfessionWithRetry
        .flatMapLatest { (profession, _) ->
            if (profession == null) {
                flowOf<UiState<List<Conversation>>>(UiState.Success(emptyList()))
            } else {
                messagingRepo.observeConversations(profession, currentUserId)
                    .retryOnTransientPermissionDenied()
                    .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsErr = error.extractFirestoreError()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(UiState.Error((fsErr ?: error).toFriendlyMessage("Unable to load messages.")))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val savedPostIds: StateFlow<Set<String>> = userRepo.observeSavedPostIds(currentUserId)
        .catch { error ->
            val fsErr = error.extractFirestoreError()
            if (fsErr == null && error is CancellationException) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptySet())

    val blockedUsers: StateFlow<List<BlockedUser>> = userRepo.observeBlockedUsers(currentUserId)
        .catch { error ->
            val fsErr = error.extractFirestoreError()
            if (fsErr == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val notificationsState: StateFlow<UiState<List<AppNotification>>> = userRepo.observeNotifications(currentUserId)
        .map<List<AppNotification>, UiState<List<AppNotification>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = error.extractFirestoreError()
            if (fsErr == null && error is CancellationException) throw error
            emit(UiState.Error((fsErr ?: error).toFriendlyMessage("Unable to load notifications.")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private fun requireAccountOrNotify(): Pair<UserAccount, Profession>? {
        val acc = currentAccount
        val prof = acc?.professionEnum
        if (acc == null || prof == null) {
            showMessage("Your profile is still syncing. Please try again in a moment.")
            return null
        }
        return acc to prof
    }

    // --- Actions ---
    fun completeOnboarding(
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
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            userRepo.completeOnboarding(
                fullName = fullName,
                mobileNumber = mobileNumber,
                profession = profession,
                subcategory = subcategory,
                bio = bio,
                location = location,
                skills = skills,
                interests = interests,
                achievements = achievements,
                phoneVerified = phoneVerified,
            ).onSuccess {
                showMessage("Welcome to PROVIA ${profession.displayName} Network!")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.toFriendlyMessage("Could not save profile."))
            }
            _isBusy.value = false
        }
    }

    fun createPost(
        postType: PostType,
        content: String,
        mediaLabel: String = "",
        documentName: String = "",
        location: String = "",
        communityId: String = "",
        communityName: String = "",
        pollOptions: List<String> = emptyList(),
        tags: List<String> = emptyList(),
        onSuccess: () -> Unit = {},
    ) {
        val (acc, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            userRepo.ensureMyProfileExists(profession, acc)
            socialRepo.createPost(
                profession = profession,
                authorName = acc.displayName,
                authorSubcategory = acc.subcategory,
                postType = postType,
                content = content,
                mediaLabel = mediaLabel,
                documentName = documentName,
                location = location.ifBlank { acc.location },
                communityId = communityId,
                communityName = communityName,
                pollOptions = pollOptions,
                tags = tags,
            ).onSuccess {
                showMessage("Published to ${profession.displayName} network")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.toFriendlyMessage("Failed to publish post."))
            }
            _isBusy.value = false
        }
    }

    fun toggleLike(post: Post) {
        val (acc, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            socialRepo.toggleLike(profession, post, acc.displayName)
                .onSuccess { liked ->
                    _likedPostIds.value = if (liked) _likedPostIds.value + post.id else _likedPostIds.value - post.id
                }
                .onFailure { err ->
                    showMessage(err.toFriendlyMessage("Could not update like."))
                }
        }
    }

    fun toggleSave(post: Post) {
        val (_, profession) = requireAccountOrNotify() ?: return
        val currentlySaved = post.id in savedPostIds.value
        viewModelScope.launch {
            userRepo.toggleSavePost(profession, post.id, currentlySaved)
                .onSuccess {
                    showMessage(if (currentlySaved) "Removed from saved" else "Saved to your library")
                }
                .onFailure { err ->
                    showMessage(err.toFriendlyMessage("Could not update bookmark."))
                }
        }
    }

    fun sharePost(post: Post) {
        val (_, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            socialRepo.incrementShare(profession, post.id)
                .onFailure { err ->
                    showMessage(err.toFriendlyMessage("Could not share post."))
                }
        }
    }

    fun deletePost(post: Post) {
        val (_, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            socialRepo.deletePost(profession, post.id)
                .onSuccess { showMessage("Post deleted") }
                .onFailure { err -> showMessage(err.toFriendlyMessage("Could not delete post.")) }
        }
    }

    fun votePoll(post: Post, optionIndex: Int) {
        val (_, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            socialRepo.votePoll(profession, post, optionIndex)
                .onSuccess {
                    _votedPostOptions.value = _votedPostOptions.value + (post.id to optionIndex)
                    showMessage("Vote recorded")
                }
                .onFailure { err ->
                    showMessage(err.toFriendlyMessage("Unable to vote."))
                }
        }
    }

    fun observeComments(postId: String): Flow<UiState<List<Comment>>> {
        val profession = currentProfession ?: return flowOf(UiState.Success(emptyList()))
        return socialRepo.observeComments(profession, postId)
            .map<List<Comment>, UiState<List<Comment>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = error.extractFirestoreError()
                if (fsErr == null && error is CancellationException) throw error
                emit(UiState.Error((fsErr ?: error).toFriendlyMessage("Unable to load comments.")))
            }
    }

    fun addComment(post: Post, text: String, onSuccess: () -> Unit = {}) {
        val (acc, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            socialRepo.addComment(profession, post, acc.displayName, acc.subcategory, text)
                .onSuccess {
                    showMessage("Comment posted")
                    onSuccess()
                }
                .onFailure { err -> showMessage(err.toFriendlyMessage("Could not post comment.")) }
        }
    }

    fun toggleFollow(target: PublicProfile, isFollowing: Boolean) {
        val (acc, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            userRepo.toggleFollow(profession, target.userId, acc.displayName, isFollowing)
                .onSuccess { nowFollowing ->
                    showMessage(if (nowFollowing) "Following ${target.fullName}" else "Unfollowed ${target.fullName}")
                }
                .onFailure { err -> showMessage(err.toFriendlyMessage("Could not update follow status.")) }
        }
    }

    fun createCommunity(
        name: String,
        description: String,
        category: String,
        location: String = "",
        onSuccess: () -> Unit = {},
    ) {
        val (acc, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            socialRepo.createCommunity(profession, name, description, category, location.ifBlank { acc.location })
                .onSuccess { newId ->
                    _joinedCommunityIds.value = _joinedCommunityIds.value + newId
                    showMessage("Created \"$name\"")
                    onSuccess()
                }
                .onFailure { err -> showMessage(err.toFriendlyMessage("Could not create community.")) }
            _isBusy.value = false
        }
    }

    fun launchTemplateCommunity(template: CommunityTemplate) {
        createCommunity(
            name = template.name,
            description = template.description,
            category = template.category,
        )
    }

    fun toggleJoinCommunity(community: Community) {
        val (_, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            socialRepo.toggleJoinCommunity(profession, community.id)
                .onSuccess { joined ->
                    _joinedCommunityIds.value = if (joined) {
                        _joinedCommunityIds.value + community.id
                    } else {
                        _joinedCommunityIds.value - community.id
                    }
                    showMessage(if (joined) "Joined ${community.name}" else "Left ${community.name}")
                }
                .onFailure { err -> showMessage(err.toFriendlyMessage("Could not update membership.")) }
        }
    }

    fun startMessageRequest(
        receiver: PublicProfile,
        openingMessage: String,
        onCreated: (String) -> Unit = {},
    ) {
        val (acc, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            messagingRepo.startMessageRequest(
                profession = profession,
                senderName = acc.displayName,
                receiverId = receiver.userId,
                receiverName = receiver.fullName,
                openingMessage = openingMessage,
            ).onSuccess { convId ->
                showMessage("Message request sent to ${receiver.fullName}")
                onCreated(convId)
            }.onFailure { err ->
                showMessage(err.toFriendlyMessage("Could not send message request."))
            }
        }
    }

    fun observeMessages(convId: String): Flow<UiState<List<ChatMessage>>> {
        val profession = currentProfession ?: return flowOf(UiState.Success(emptyList()))
        return messagingRepo.observeMessages(profession, convId, currentUserId)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = error.extractFirestoreError()
                if (fsErr == null && error is CancellationException) throw error
                emit(UiState.Error((fsErr ?: error).toFriendlyMessage("Unable to load chat.")))
            }
    }

    fun sendMessage(
        conversation: Conversation,
        text: String,
        messageType: MessageType = MessageType.TEXT,
        attachmentName: String = "",
        onSuccess: () -> Unit = {},
    ) {
        val (acc, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            messagingRepo.sendMessage(
                profession = profession,
                convId = conversation.id,
                participantIds = conversation.participantIds,
                senderName = acc.displayName,
                text = text,
                messageType = messageType,
                attachmentName = attachmentName,
            ).onSuccess { onSuccess() }
                .onFailure { err -> showMessage(err.toFriendlyMessage("Failed to send message.")) }
        }
    }

    fun respondToRequest(conversation: Conversation, accept: Boolean) {
        val (_, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            messagingRepo.respondToRequest(profession, conversation.id, accept)
                .onSuccess { showMessage(if (accept) "Request accepted" else "Request declined") }
                .onFailure { err -> showMessage(err.toFriendlyMessage("Could not update request.")) }
        }
    }

    fun toggleStarConversation(conversation: Conversation) {
        val (_, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            messagingRepo.toggleStar(profession, conversation)
                .onFailure { err -> showMessage(err.toFriendlyMessage("Could not update star status.")) }
        }
    }

    fun updateProfile(
        fullName: String,
        subcategory: String,
        bio: String,
        location: String,
        skills: List<String>,
        interests: List<String>,
        achievements: List<String>,
        onSuccess: () -> Unit = {},
    ) {
        val (_, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            _isBusy.value = true
            userRepo.updateProfile(
                profession, fullName, subcategory, bio, location, skills, interests, achievements
            ).onSuccess {
                showMessage("Profile updated")
                onSuccess()
            }.onFailure { err ->
                showMessage(err.toFriendlyMessage("Could not update profile."))
            }
            _isBusy.value = false
        }
    }

    fun updatePrivacy(
        publicProfile: Boolean,
        allowMessageRequests: Boolean,
        showLocation: Boolean,
        spamProtection: Boolean,
    ) {
        val (_, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            userRepo.updatePrivacySettings(
                profession, publicProfile, allowMessageRequests, showLocation, spamProtection
            ).onSuccess {
                showMessage("Privacy settings saved")
            }.onFailure { err ->
                showMessage(err.toFriendlyMessage("Could not save privacy settings."))
            }
        }
    }

    fun blockUser(targetUid: String, targetName: String) {
        viewModelScope.launch {
            userRepo.blockUser(targetUid, targetName)
                .onSuccess { showMessage("Blocked $targetName") }
                .onFailure { err -> showMessage(err.toFriendlyMessage("Could not block user.")) }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            userRepo.unblockUser(targetUid)
                .onSuccess { showMessage("User unblocked") }
                .onFailure { err -> showMessage(err.toFriendlyMessage("Could not unblock user.")) }
        }
    }

    fun reportTarget(targetType: String, targetId: String, reason: String, details: String = "") {
        val (_, profession) = requireAccountOrNotify() ?: return
        viewModelScope.launch {
            userRepo.submitReport(profession, targetType, targetId, reason, details)
                .onSuccess { showMessage("Report submitted for safety review") }
                .onFailure { err -> showMessage(err.toFriendlyMessage("Could not submit report.")) }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            userRepo.markNotificationRead(notificationId)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
