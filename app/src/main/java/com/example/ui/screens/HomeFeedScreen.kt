package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Comment
import com.example.data.model.FeedTab
import com.example.data.model.Post
import com.example.data.model.PostType
import com.example.data.model.Profession
import com.example.data.model.UiState
import com.example.ui.components.AvatarMonogram
import com.example.ui.components.ProfessionBadge
import com.example.ui.components.ProviaEmptyState
import com.example.ui.components.ProviaLogoMark
import com.example.ui.components.ProviaPostCard
import com.example.ui.components.formatRelativeTime
import com.example.ui.viewmodel.ProviaViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeFeedScreen(
    viewModel: ProviaViewModel,
    profession: Profession,
    unreadNotifications: Int,
    onOpenNotifications: () -> Unit,
    onOpenCreate: () -> Unit,
    onOpenProfile: (String) -> Unit,
    switchToLatestTrigger: Int = 0,
) {
    val context = LocalContext.current
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val followsState by viewModel.followsState.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val savedIds by viewModel.savedPostIds.collectAsStateWithLifecycle()
    val votedOptions by viewModel.votedPostOptions.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(FeedTab.FOR_YOU) }
    var activeCommentPost by remember { mutableStateOf<Post?>(null) }
    var reportTargetPost by remember { mutableStateOf<Post?>(null) }

    LaunchedEffect(switchToLatestTrigger) {
        if (switchToLatestTrigger > 0) {
            selectedTab = FeedTab.LATEST
        }
    }

    val blockedUids = remember(blockedUsers) { blockedUsers.map { it.blockedUid }.toSet() }
    val followingUids = remember(followsState, viewModel.currentUserId) {
        (followsState as? UiState.Success)?.data
            ?.filter { it.followerId == viewModel.currentUserId }
            ?.map { it.targetId }
            ?.toSet() ?: emptySet()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Branded top header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProviaLogoMark(size = 34.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PROVIA",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "Connect. Learn. Grow.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ProfessionBadge(profession = profession, compact = true)
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("open_notifications_button"),
                    ) {
                        Box {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Notifications",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                            if (unreadNotifications > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .align(Alignment.TopEnd)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.error),
                                )
                            }
                        }
                    }
                }

                // Feed tabs
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(FeedTab.entries) { tab ->
                        val selected = selectedTab == tab
                        FilterChip(
                            selected = selected,
                            onClick = { selectedTab = tab },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                )
                            },
                            leadingIcon = if (tab == FeedTab.REELS) {
                                { Icon(Icons.Rounded.PlayCircleOutline, null, Modifier.size(16.dp)) }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("feed_tab_${tab.name.lowercase()}"),
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // Feed body
        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally),
        ) {
            when (val state = postsState) {
                UiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                is UiState.Error -> {
                    ProviaEmptyState(
                        icon = Icons.Rounded.DynamicFeed,
                        title = "Feed unavailable",
                        subtitle = state.message,
                        actionLabel = "Retry",
                        onAction = { viewModel.retrySync() },
                        modifier = Modifier.padding(16.dp),
                    )
                }

                is UiState.Success -> {
                    val visiblePosts = remember(state.data, selectedTab, followingUids, blockedUids) {
                        val unblocked = state.data.filterNot { it.authorId in blockedUids }
                        val nowSeconds = System.currentTimeMillis() / 1000L
                        when (selectedTab) {
                            FeedTab.FOR_YOU -> unblocked.sortedByDescending {
                                it.likesCount * 2 + it.commentsCount * 3 + (it.createdAt?.seconds ?: nowSeconds) / 3600L
                            }
                            FeedTab.FOLLOWING -> unblocked.filter {
                                it.authorId in followingUids || it.authorId == viewModel.currentUserId
                            }.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                            FeedTab.REELS -> unblocked.filter {
                                it.postTypeEnum == PostType.REEL || it.postTypeEnum == PostType.VIDEO
                            }.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                            FeedTab.LATEST -> unblocked.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                        }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        // Subtle isolation assurance banner
                        item(key = "isolation_banner") {
                            Surface(
                                color = profession.containerColor,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, profession.accentColor.copy(alpha = 0.16f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = profession.accentColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "${profession.displayName}-only space · Posts from other professions are blocked at the database layer.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = profession.accentColor,
                                    )
                                }
                            }
                        }

                        if (visiblePosts.isEmpty()) {
                            item(key = "empty_feed") {
                                ProviaEmptyState(
                                    icon = if (selectedTab == FeedTab.REELS) Icons.Rounded.PlayCircleOutline else Icons.Rounded.DynamicFeed,
                                    title = when (selectedTab) {
                                        FeedTab.FOLLOWING -> "No posts from people you follow yet"
                                        FeedTab.REELS -> "No Reels shared yet"
                                        else -> "Start the ${profession.displayName} conversation"
                                    },
                                    subtitle = "Share notes, photos, PDFs, polls, or questions exclusively with fellow ${profession.displayName.lowercase()} members.",
                                    actionLabel = "Create Post",
                                    onAction = onOpenCreate,
                                )
                            }
                        } else {
                            items(visiblePosts, key = { it.id }) { post ->
                                ProviaPostCard(
                                    post = post,
                                    profession = profession,
                                    currentUserId = viewModel.currentUserId,
                                    liked = post.id in likedIds,
                                    saved = post.id in savedIds,
                                    votedOption = votedOptions[post.id],
                                    onLike = { viewModel.toggleLike(post) },
                                    onComment = { activeCommentPost = post },
                                    onShare = {
                                        viewModel.sharePost(post)
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            putExtra(Intent.EXTRA_TEXT, "${post.authorName} on PROVIA (${profession.displayName}):\n${post.content}")
                                            type = "text/plain"
                                        }
                                        try {
                                            context.startActivity(Intent.createChooser(sendIntent, "Share post"))
                                        } catch (_: ActivityNotFoundException) {
                                            // No compatible share target installed on this device
                                        }
                                    },
                                    onSave = { viewModel.toggleSave(post) },
                                    onVote = { optionIdx -> viewModel.votePoll(post, optionIdx) },
                                    onAuthorClick = { onOpenProfile(post.authorId) },
                                    onReport = { reportTargetPost = post },
                                    onDelete = { viewModel.deletePost(post) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Comments Bottom Sheet
    activeCommentPost?.let { post ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeCommentPost = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            CommentsSheetContent(
                viewModel = viewModel,
                post = post,
                profession = profession,
                onDismiss = { activeCommentPost = null },
            )
        }
    }

    // Report Post Dialog
    reportTargetPost?.let { post ->
        ReportDialog(
            title = "Report post",
            onDismiss = { reportTargetPost = null },
            onSubmit = { reason, details ->
                viewModel.reportTarget("POST", post.id, reason, details)
                reportTargetPost = null
            },
        )
    }
}

@Composable
fun CommentsSheetContent(
    viewModel: ProviaViewModel,
    post: Post,
    profession: Profession,
    onDismiss: () -> Unit,
) {
    val commentsFlow = remember(post.id) { viewModel.observeComments(post.id) }
    val commentsState by commentsFlow.collectAsStateWithLifecycle(initialValue = UiState.Loading)
    var commentText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Comments", style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close comments")
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(12.dp))

        when (val state = commentsState) {
            UiState.Loading -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
            }
            is UiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
            is UiState.Success -> {
                if (state.data.isEmpty()) {
                    Text(
                        text = "No comments yet. Be the first to reply!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.data, key = { it.id }) { comment: Comment ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AvatarMonogram(
                                    name = comment.authorName,
                                    accentColor = profession.accentColor,
                                    containerColor = profession.containerColor,
                                    size = 34.dp,
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = comment.authorName,
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                            Text(
                                                text = formatRelativeTime(comment.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = comment.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = commentText,
                onValueChange = { commentText = it.take(600) },
                placeholder = { Text("Write a thoughtful reply...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("comment_input"),
            )
            IconButton(
                onClick = {
                    if (commentText.isNotBlank()) {
                        viewModel.addComment(post, commentText) {
                            commentText = ""
                        }
                    }
                },
                enabled = commentText.isNotBlank(),
                modifier = Modifier.testTag("send_comment_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send comment",
                    tint = if (commentText.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun ReportDialog(
    title: String,
    onDismiss: () -> Unit,
    onSubmit: (reason: String, details: String) -> Unit,
) {
    val reasons = listOf("Spam or scam", "Harassment", "Misinformation", "Wrong profession", "Inappropriate content")
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select a reason:", style = MaterialTheme.typography.labelLarge)
                reasons.forEach { reason ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selectedReason == reason) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer
                            )
                            .clickable { selectedReason = reason }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selectedReason == reason) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(500) },
                    label = { Text("Additional details (optional)") },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(selectedReason, details) }) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
