package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Community
import com.example.data.model.PostType
import com.example.data.model.Profession
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.ui.components.AvatarMonogram
import com.example.ui.components.ProfessionBadge
import com.example.ui.components.ProviaEmptyState
import com.example.ui.viewmodel.ProviaViewModel

@Composable
fun ExploreScreen(
    viewModel: ProviaViewModel,
    profession: Profession,
    onOpenProfile: (String) -> Unit,
    onOpenChat: (String) -> Unit,
) {
    val profilesState by viewModel.profilesState.collectAsStateWithLifecycle()
    val followsState by viewModel.followsState.collectAsStateWithLifecycle()
    val communitiesState by viewModel.communitiesState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val joinedCommunityIds by viewModel.joinedCommunityIds.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var nearMeOnly by remember { mutableStateOf(false) }
    var showCreateCommunity by remember { mutableStateOf(false) }
    var messageTarget by remember { mutableStateOf<PublicProfile?>(null) }

    val myLocation = viewModel.currentAccount?.location?.trim().orEmpty()
    val blockedUids = remember(blockedUsers) { blockedUsers.map { it.blockedUid }.toSet() }
    val followingUids = remember(followsState, viewModel.currentUserId) {
        (followsState as? UiState.Success)?.data
            ?.filter { it.followerId == viewModel.currentUserId }
            ?.map { it.targetId }
            ?.toSet() ?: emptySet()
    }

    val profiles = (profilesState as? UiState.Success)?.data.orEmpty()
        .filter { it.userId != viewModel.currentUserId && it.userId !in blockedUids }
        .filter { p ->
            val q = query.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                p.fullName.lowercase().contains(q) ||
                p.subcategory.lowercase().contains(q) ||
                p.location.lowercase().contains(q)
            val matchesLocation = !nearMeOnly || (myLocation.isNotEmpty() && p.location.equals(myLocation, ignoreCase = true))
            matchesQuery && matchesLocation
        }

    val communities = (communitiesState as? UiState.Success)?.data.orEmpty()
        .filter { c ->
            val q = query.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                c.name.lowercase().contains(q) ||
                c.category.lowercase().contains(q) ||
                c.description.lowercase().contains(q)
            val matchesLocation = !nearMeOnly || (myLocation.isNotEmpty() && c.location.equals(myLocation, ignoreCase = true))
            matchesQuery && matchesLocation
        }

    val reels = (postsState as? UiState.Success)?.data.orEmpty()
        .filter { it.postTypeEnum == PostType.REEL || it.postTypeEnum == PostType.VIDEO }
        .take(8)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Explore",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    ProfessionBadge(profession = profession, compact = true)
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search ${profession.displayName.lowercase()} peers, topics, groups...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explore_search_input"),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = nearMeOnly,
                        onClick = { nearMeOnly = !nearMeOnly },
                        leadingIcon = { Icon(Icons.Outlined.LocationOn, null, Modifier.size(16.dp)) },
                        label = { Text(if (myLocation.isNotBlank()) "Near $myLocation" else "Location filter") },
                        modifier = Modifier.height(48.dp),
                    )
                    FilterChip(
                        selected = false,
                        onClick = { showCreateCommunity = true },
                        leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(16.dp)) },
                        label = { Text("New community") },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("open_create_community_button"),
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally),
        ) {
            // Trending topics
            item(key = "trending") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.TrendingUp, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text("Trending in ${profession.displayName}", style = MaterialTheme.typography.titleMedium)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(profession.trendingTopics) { topic ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { query = topic.removePrefix("#") },
                            ) {
                                Text(
                                    text = topic,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Popular Reels
            if (reels.isNotEmpty()) {
                item(key = "popular_reels") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.PlayCircleOutline, null, tint = profession.accentColor, modifier = Modifier.size(20.dp))
                            Text("Popular Reels & Videos", style = MaterialTheme.typography.titleMedium)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(reels, key = { it.id }) { reel ->
                                Surface(
                                    color = profession.containerColor,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, profession.accentColor.copy(alpha = 0.2f)),
                                    modifier = Modifier
                                        .width(160.dp)
                                        .height(175.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { onOpenProfile(reel.authorId) },
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Icon(
                                            Icons.Rounded.PlayCircleOutline,
                                            contentDescription = "Reel",
                                            tint = profession.accentColor,
                                            modifier = Modifier.size(32.dp),
                                        )
                                        Column {
                                            Text(
                                                text = reel.mediaLabel.ifBlank { reel.content },
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = reel.authorName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = profession.accentColor,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Suggested People
            item(key = "suggested_header") {
                Text("Suggested ${profession.displayName} Peers", style = MaterialTheme.typography.titleMedium)
            }
            if (profilesState is UiState.Error) {
                item(key = "error_people") {
                    ProviaEmptyState(
                        icon = Icons.Rounded.Groups,
                        title = "Peers unavailable",
                        subtitle = (profilesState as UiState.Error).message,
                        actionLabel = "Retry",
                        onAction = { viewModel.retrySync() },
                    )
                }
            } else if (profiles.isEmpty()) {
                item(key = "empty_people") {
                    ProviaEmptyState(
                        icon = Icons.Rounded.Groups,
                        title = "No peers found yet",
                        subtitle = "When other ${profession.displayName.lowercase()} members join PROVIA, they'll appear right here for safe, isolated networking.",
                    )
                }
            } else {
                items(profiles, key = { "peer_${it.userId}" }) { person ->
                    val isFollowing = person.userId in followingUids
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onOpenProfile(person.userId) },
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AvatarMonogram(
                                name = person.fullName,
                                accentColor = profession.accentColor,
                                containerColor = profession.containerColor,
                                size = 48.dp,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = person.fullName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = person.subcategory,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = profession.accentColor,
                                    maxLines = 1,
                                )
                                if (person.showLocation && person.location.isNotBlank()) {
                                    Text(
                                        text = person.location,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (person.allowMessageRequests) {
                                IconButton(
                                    onClick = { messageTarget = person },
                                    modifier = Modifier.testTag("message_peer_button_${person.userId}"),
                                ) {
                                    Icon(
                                        Icons.Outlined.ChatBubbleOutline,
                                        contentDescription = "Send message request",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            if (isFollowing) {
                                OutlinedButton(
                                    onClick = { viewModel.toggleFollow(person, true) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("follow_peer_button_${person.userId}"),
                                ) {
                                    Text("Following")
                                }
                            } else {
                                Button(
                                    onClick = { viewModel.toggleFollow(person, false) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("follow_peer_button_${person.userId}"),
                                ) {
                                    Text("Follow")
                                }
                            }
                        }
                    }
                }
            }

            // Communities
            item(key = "communities_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${profession.displayName} Communities", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { showCreateCommunity = true }) {
                        Text("+ Create")
                    }
                }
            }

            if (communitiesState is UiState.Error) {
                item(key = "error_communities") {
                    ProviaEmptyState(
                        icon = Icons.Rounded.Groups,
                        title = "Communities unavailable",
                        subtitle = (communitiesState as UiState.Error).message,
                        actionLabel = "Retry",
                        onAction = { viewModel.retrySync() },
                    )
                }
            } else if (communities.isEmpty()) {
                items(profession.starterCommunities, key = { "tpl_${it.name}" }) { template ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(template.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = profession.accentColor)
                                Text(template.name, style = MaterialTheme.typography.titleSmall)
                                Text(template.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Button(
                                onClick = { viewModel.launchTemplateCommunity(template) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("Launch")
                            }
                        }
                    }
                }
            } else {
                items(communities, key = { "comm_${it.id}" }) { community: Community ->
                    val joined = community.id in joinedCommunityIds || community.creatorId == viewModel.currentUserId
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(profession.containerColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Groups, null, tint = profession.accentColor)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(community.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${community.category} · ${community.membersCount} members",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = profession.accentColor,
                                )
                                Text(
                                    text = community.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            if (joined) {
                                OutlinedButton(
                                    onClick = { viewModel.toggleJoinCommunity(community) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("join_community_button_${community.id}"),
                                ) {
                                    Text("Joined")
                                }
                            } else {
                                Button(
                                    onClick = { viewModel.toggleJoinCommunity(community) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("join_community_button_${community.id}"),
                                ) {
                                    Text("Join")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateCommunity) {
        CreateCommunityDialog(
            profession = profession,
            onDismiss = { showCreateCommunity = false },
            onCreate = { name, desc, cat, loc ->
                viewModel.createCommunity(name, desc, cat, loc) {
                    showCreateCommunity = false
                }
            },
        )
    }

    messageTarget?.let { target ->
        SendMessageRequestDialog(
            targetName = target.fullName,
            onDismiss = { messageTarget = null },
            onSend = { text ->
                viewModel.startMessageRequest(target, text) { convId ->
                    messageTarget = null
                    onOpenChat(convId)
                }
            },
        )
    }
}

@Composable
private fun CreateCommunityDialog(
    profession: Profession,
    onDismiss: () -> Unit,
    onCreate: (name: String, desc: String, cat: String, loc: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(profession.starterCommunities.firstOrNull()?.category ?: "General") }
    var location by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create ${profession.displayName} Community") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80); error = null },
                    label = { Text("Community Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it.take(60) },
                    label = { Text("Category") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(500); error = null },
                    label = { Text("Description") },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it.take(80) },
                    label = { Text("Location (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when {
                        name.trim().length < 3 -> error = "Name must be at least 3 characters."
                        description.trim().length < 5 -> error = "Description must be at least 5 characters."
                        else -> onCreate(name, description, category, location)
                    }
                },
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun SendMessageRequestDialog(
    targetName: String,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit,
) {
    var message by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Message Request") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Send a short intro to $targetName. They can accept before the full chat begins.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it.take(1000) },
                    placeholder = { Text("Hi! I'd love to connect...") },
                    minLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (message.isNotBlank()) onSend(message) },
                enabled = message.isNotBlank(),
            ) { Text("Send Request") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
