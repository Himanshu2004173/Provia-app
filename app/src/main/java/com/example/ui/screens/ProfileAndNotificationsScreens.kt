package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.AppNotification
import com.example.data.model.FutureModules
import com.example.data.model.Post
import com.example.data.model.Profession
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.ui.components.AvatarMonogram
import com.example.ui.components.ProfessionBadge
import com.example.ui.components.ProviaEmptyState
import com.example.ui.components.ProviaPostCard
import com.example.ui.components.formatRelativeTime
import com.example.ui.viewmodel.ProviaViewModel

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ProviaViewModel,
    profession: Profession,
    viewingUserId: String,
    isSecondaryRoute: Boolean,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    if (isSecondaryRoute) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    val isOwnProfile = viewingUserId == viewModel.currentUserId
    val accountState by viewModel.accountState.collectAsStateWithLifecycle()
    val profilesState by viewModel.profilesState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val followsState by viewModel.followsState.collectAsStateWithLifecycle()
    val savedIds by viewModel.savedPostIds.collectAsStateWithLifecycle()
    val likedIds by viewModel.likedPostIds.collectAsStateWithLifecycle()
    val votedOptions by viewModel.votedPostOptions.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()

    val account = (accountState as? UiState.Success)?.data
    val profile = (profilesState as? UiState.Success)?.data?.firstOrNull { it.userId == viewingUserId }
    val userPosts = (postsState as? UiState.Success)?.data.orEmpty().filter { it.authorId == viewingUserId }
    val isFollowing = (followsState as? UiState.Success)?.data.orEmpty()
        .any { it.followerId == viewModel.currentUserId && it.targetId == viewingUserId }
    val isBlocked = blockedUsers.any { it.blockedUid == viewingUserId }

    var showEditDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showMessageDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var activeCommentPost by remember { mutableStateOf<Post?>(null) }
    var reportTargetPost by remember { mutableStateOf<Post?>(null) }

    val displayName = profile?.fullName ?: account?.displayName.takeIf { isOwnProfile } ?: "Member"
    val subcategory = profile?.subcategory ?: account?.subcategory.takeIf { isOwnProfile } ?: profession.displayName
    val bio = profile?.bio.orEmpty().ifBlank { if (isOwnProfile) account?.bio.orEmpty() else "" }
    val location = profile?.location.orEmpty().ifBlank { if (isOwnProfile) account?.location.orEmpty() else "" }

    val coverPreview = if (LocalInspectionMode.current) painterResource(profession.coverDrawable) else null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("profile_lazy_column"),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "profile_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = profession.coverDrawable,
                        contentDescription = "${profession.displayName} cover banner",
                        placeholder = coverPreview,
                        error = coverPreview,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 7f),
                    )
                    if (isSecondaryRoute) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .padding(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                                .align(Alignment.TopStart),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    } else if (isOwnProfile) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            IconButton(
                                onClick = { showPrivacyDialog = true },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                                    .testTag("open_privacy_settings_button"),
                            ) {
                                Icon(Icons.Outlined.Settings, contentDescription = "Privacy & Safety Settings")
                            }
                        }
                    }
                }

                // Overlapping avatar + action button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Surface(
                        shape = CircleShape,
                        border = BorderStroke(3.dp, MaterialTheme.colorScheme.surface),
                        modifier = Modifier.offset(y = (-28).dp),
                    ) {
                        AvatarMonogram(
                            name = displayName,
                            accentColor = profession.accentColor,
                            containerColor = profession.containerColor,
                            size = 76.dp,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 10.dp),
                    ) {
                        if (isOwnProfile) {
                            OutlinedButton(
                                onClick = { showEditDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("edit_profile_button"),
                            ) {
                                Icon(Icons.Outlined.Edit, null, Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Edit Profile")
                            }
                        } else if (profile != null) {
                            if (isFollowing) {
                                OutlinedButton(
                                    onClick = { viewModel.toggleFollow(profile, true) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp),
                                ) { Text("Following") }
                            } else {
                                Button(
                                    onClick = { viewModel.toggleFollow(profile, false) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(48.dp),
                                ) { Text("Follow") }
                            }
                            if (profile.allowMessageRequests && !isBlocked) {
                                IconButton(onClick = { showMessageDialog = true }) {
                                    Icon(Icons.Outlined.ChatBubbleOutline, "Message request", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = (-14).dp)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(displayName, style = MaterialTheme.typography.headlineMedium)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ProfessionBadge(profession = profession, compact = true)
                        Text(subcategory, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (location.isNotBlank() && (isOwnProfile || profile?.showLocation == true)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Outlined.LocationOn, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(location, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (bio.isNotBlank()) {
                        Text(bio, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }

                    // Stats row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        ProfileStat((profile?.followersCount ?: 0L).toString(), "Followers")
                        ProfileStat((profile?.followingCount ?: 0L).toString(), "Following")
                        ProfileStat(userPosts.size.toString(), "Posts")
                    }

                    // Safety actions for other users
                    if (!isOwnProfile) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (isBlocked) viewModel.unblockUser(viewingUserId)
                                    else viewModel.blockUser(viewingUserId, displayName)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Outlined.Block, null, Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isBlocked) "Unblock" else "Block")
                            }
                            OutlinedButton(
                                onClick = { showReportDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Outlined.Flag, null, Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Report")
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        // Skills, Interests, Achievements
        if (profile != null && (profile.skills.isNotEmpty() || profile.interests.isNotEmpty() || profile.achievements.isNotEmpty())) {
            item(key = "profile_details") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (profile.skills.isNotEmpty()) {
                            TagSection("Skills", profile.skills, profession)
                        }
                        if (profile.interests.isNotEmpty()) {
                            TagSection("Interests", profile.interests, profession)
                        }
                        if (profile.achievements.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Achievements", style = MaterialTheme.typography.titleSmall)
                                profile.achievements.forEach { ach ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Rounded.EmojiEvents, null, tint = profession.accentColor, modifier = Modifier.size(18.dp))
                                        Text(ach, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Own profile: Privacy & Safety summary + Expandable Roadmap + Sign Out
        if (isOwnProfile) {
            item(key = "privacy_card") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { showPrivacyDialog = true },
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Shield, null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Privacy & Safety Controls", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Profile visibility, message requests, location, spam guard & blocked users",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item(key = "roadmap_card") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text("Upcoming PROVIA Modules", style = MaterialTheme.typography.titleSmall)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FutureModules.forEach { module ->
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Text(
                                        text = module.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "sign_out_btn") {
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .height(48.dp)
                        .testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign out")
                }
            }
        }

        // Posts section
        item(key = "posts_title") {
            Text(
                text = if (isOwnProfile) "Your Posts (${userPosts.size})" else "Posts (${userPosts.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
        items(userPosts, key = { "pp_${it.id}" }) { post ->
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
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
                            // No share target available
                        }
                    },
                    onSave = { viewModel.toggleSave(post) },
                    onVote = { idx -> viewModel.votePoll(post, idx) },
                    onAuthorClick = {},
                    onReport = { reportTargetPost = post },
                    onDelete = { viewModel.deletePost(post) },
                )
            }
        }
    }

    val editableProfile = profile ?: account?.takeIf { isOwnProfile }?.let { acc ->
        PublicProfile(
            userId = acc.userId.ifBlank { viewModel.currentUserId },
            profession = acc.profession.ifBlank { profession.name },
            fullName = acc.displayName,
            subcategory = acc.subcategory,
            bio = acc.bio,
            location = acc.location,
            publicProfile = acc.publicProfile,
            showLocation = acc.showLocation,
            allowMessageRequests = acc.allowMessageRequests,
        )
    }

    if (showEditDialog && editableProfile != null) {
        EditProfileDialog(
            profile = editableProfile,
            onDismiss = { showEditDialog = false },
            onSave = { name, sub, b, loc, sk, intr, ach ->
                viewModel.updateProfile(name, sub, b, loc, sk, intr, ach) {
                    showEditDialog = false
                }
            },
        )
    }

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

    if (showPrivacyDialog && account != null) {
        PrivacySettingsDialog(
            account = account,
            blockedCount = blockedUsers.size,
            onDismiss = { showPrivacyDialog = false },
            onSave = { pub, msgReq, showLoc, spam ->
                viewModel.updatePrivacy(pub, msgReq, showLoc, spam)
                showPrivacyDialog = false
            },
        )
    }

    if (showMessageDialog && profile != null) {
        SendMessageRequestDialog(
            targetName = profile.fullName,
            onDismiss = { showMessageDialog = false },
            onSend = { text ->
                viewModel.startMessageRequest(profile, text) { convId ->
                    showMessageDialog = false
                    onOpenChat(convId)
                }
            },
        )
    }

    if (showReportDialog) {
        ReportDialog(
            title = "Report $displayName",
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                viewModel.reportTarget("USER", viewingUserId, reason, details)
                showReportDialog = false
            },
        )
    }
}

@Composable
private fun ProfileStat(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagSection(title: String, items: List<String>, profession: Profession) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { tag ->
                Surface(
                    color = profession.containerColor,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = tag,
                        style = MaterialTheme.typography.labelMedium,
                        color = profession.accentColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EditProfileDialog(
    profile: PublicProfile,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, List<String>, List<String>, List<String>) -> Unit,
) {
    var name by remember { mutableStateOf(profile.fullName) }
    var subcategory by remember { mutableStateOf(profile.subcategory) }
    var bio by remember { mutableStateOf(profile.bio) }
    var location by remember { mutableStateOf(profile.location) }
    var skills by remember { mutableStateOf(profile.skills.joinToString(", ")) }
    var interests by remember { mutableStateOf(profile.interests.joinToString(", ")) }
    var achievements by remember { mutableStateOf(profile.achievements.joinToString(", ")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .widthIn(max = 520.dp),
        title = { Text("Edit Profile") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(name, { name = it.take(80) }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(subcategory, { subcategory = it.take(80) }, label = { Text("Subcategory") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(bio, { bio = it.take(400) }, label = { Text("Bio") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(location, { location = it.take(80) }, label = { Text("Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(skills, { skills = it }, label = { Text("Skills (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(interests, { interests = it }, label = { Text("Interests (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(achievements, { achievements = it }, label = { Text("Achievements (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    name, subcategory, bio, location,
                    skills.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    interests.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    achievements.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PrivacySettingsDialog(
    account: UserAccount,
    blockedCount: Int,
    onDismiss: () -> Unit,
    onSave: (Boolean, Boolean, Boolean, Boolean) -> Unit,
) {
    var publicProfile by remember { mutableStateOf(account.publicProfile) }
    var allowMessageRequests by remember { mutableStateOf(account.allowMessageRequests) }
    var showLocation by remember { mutableStateOf(account.showLocation) }
    var spamProtection by remember { mutableStateOf(account.spamProtection) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Security, null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Privacy & Safety") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrivacyToggleRow("Public within profession", "Appear in Explore suggestions", publicProfile) { publicProfile = it }
                PrivacyToggleRow("Allow message requests", "Peers can send request-first chats", allowMessageRequests) { allowMessageRequests = it }
                PrivacyToggleRow("Show location", "Share city for local networking", showLocation) { showLocation = it }
                PrivacyToggleRow("Spam protection", "Filter repeated unsolicited requests", spamProtection) { spamProtection = it }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Blocked users", style = MaterialTheme.typography.bodyMedium)
                    Text("$blockedCount blocked", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Lock, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(
                        "Profession (${account.profession}) is permanently locked by backend rules.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(publicProfile, allowMessageRequests, showLocation, spamProtection) }) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun PrivacyToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun NotificationsScreen(
    viewModel: ProviaViewModel,
    profession: Profession,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val notifState by viewModel.notificationsState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Notifications", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                ProfessionBadge(profession = profession, compact = true)
                Spacer(modifier = Modifier.width(8.dp))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when (val state = notifState) {
            UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading notifications...", style = MaterialTheme.typography.bodyMedium)
            }
            is UiState.Error -> ProviaEmptyState(
                icon = Icons.Rounded.NotificationsNone,
                title = "Notifications unavailable",
                subtitle = state.message,
                actionLabel = "Retry",
                onAction = { viewModel.retrySync() },
                modifier = Modifier.padding(16.dp),
            )
            is UiState.Success -> {
                if (state.data.isEmpty()) {
                    Box(Modifier.padding(16.dp)) {
                        ProviaEmptyState(
                            icon = Icons.Outlined.Notifications,
                            title = "All caught up",
                            subtitle = "Likes, comments, new followers, message requests, and community invites will show up here.",
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).align(Alignment.CenterHorizontally),
                    ) {
                        items(state.data, key = { it.id }) { notif: AppNotification ->
                            Surface(
                                color = if (!notif.read) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { if (!notif.read) viewModel.markNotificationRead(notif.id) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    AvatarMonogram(
                                        name = notif.actorName,
                                        accentColor = profession.accentColor,
                                        containerColor = profession.containerColor,
                                        size = 40.dp,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = notif.typeEnum.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = profession.accentColor,
                                        )
                                        Text(notif.message, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            text = formatRelativeTime(notif.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (!notif.read) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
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
}
