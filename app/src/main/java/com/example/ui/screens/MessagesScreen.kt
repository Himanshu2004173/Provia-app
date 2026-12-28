package com.example.ui.screens

import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ConversationStatus
import com.example.data.model.MessageType
import com.example.data.model.Profession
import com.example.data.model.UiState
import com.example.ui.components.AvatarMonogram
import com.example.ui.components.ProfessionBadge
import com.example.ui.components.ProviaEmptyState
import com.example.ui.components.formatRelativeTime
import com.example.ui.viewmodel.ProviaViewModel

@Composable
fun MessagesScreen(
    viewModel: ProviaViewModel,
    profession: Profession,
    activeConversationId: String?,
    onSelectConversation: (String?) -> Unit,
    onOpenExplore: () -> Unit,
) {
    val convState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val conversations = (convState as? UiState.Success)?.data.orEmpty()

    if (activeConversationId != null) {
        val activeConv = conversations.firstOrNull { it.id == activeConversationId }
        if (activeConv != null) {
            ChatThreadScreen(
                viewModel = viewModel,
                profession = profession,
                conversation = activeConv,
                onBack = { onSelectConversation(null) },
            )
            return
        }
        BackHandler(onBack = { onSelectConversation(null) })
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { onSelectConversation(null) },
                        modifier = Modifier.testTag("chat_fallback_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to messages")
                    }
                    Text("Conversation", style = MaterialTheme.typography.titleMedium)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                when (val st = convState) {
                    UiState.Loading -> CircularProgressIndicator()
                    is UiState.Error -> ProviaEmptyState(
                        icon = Icons.Rounded.ChatBubbleOutline,
                        title = "Could not open chat",
                        subtitle = st.message,
                        actionLabel = "Retry",
                        onAction = { viewModel.retrySync() },
                    )
                    is UiState.Success -> ProviaEmptyState(
                        icon = Icons.Rounded.ChatBubbleOutline,
                        title = "Conversation unavailable",
                        subtitle = "This chat could not be found or is still syncing.",
                        actionLabel = "Back to Messages",
                        onAction = { onSelectConversation(null) },
                    )
                }
            }
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0: All, 1: Requests, 2: Starred
    val currentUserId = viewModel.currentUserId

    val acceptedChats = remember(conversations) {
        conversations.filter { it.statusEnum == ConversationStatus.ACCEPTED }
    }
    val requestChats = remember(conversations) {
        conversations.filter { it.statusEnum == ConversationStatus.REQUESTED }
    }
    val starredChats = remember(conversations, currentUserId) {
        conversations.filter { currentUserId in it.starredBy }
    }

    val displayed = when (selectedTab) {
        1 -> requestChats
        2 -> starredChats
        else -> acceptedChats
    }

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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Messages", style = MaterialTheme.typography.headlineMedium)
                    ProfessionBadge(profession = profession, compact = true)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("All (${acceptedChats.size})") },
                        modifier = Modifier.height(48.dp),
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("Requests (${requestChats.size})") },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("messages_requests_tab"),
                    )
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        label = { Text("Starred (${starredChats.size})") },
                        modifier = Modifier.height(48.dp),
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when (val state = convState) {
            UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(16.dp)) {
                ProviaEmptyState(
                    icon = Icons.Rounded.ChatBubbleOutline,
                    title = "Messages unavailable",
                    subtitle = state.message,
                    actionLabel = "Retry",
                    onAction = { viewModel.retrySync() },
                )
            }
            is UiState.Success -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .align(Alignment.CenterHorizontally),
                ) {
                    if (displayed.isEmpty()) {
                        item {
                            ProviaEmptyState(
                                icon = if (selectedTab == 1) Icons.Rounded.Lock else Icons.Rounded.ChatBubbleOutline,
                                title = when (selectedTab) {
                                    1 -> "No pending message requests"
                                    2 -> "No starred conversations"
                                    else -> "Your inbox is quiet"
                                },
                                subtitle = "Unknown ${profession.displayName.lowercase()} peers must send a message request before starting a chat.",
                                actionLabel = "Find Peers",
                                onAction = onOpenExplore,
                            )
                        }
                    } else {
                        items(displayed, key = { it.id }) { conv ->
                            val otherName = conv.otherParticipantName(currentUserId)
                            val isStarred = currentUserId in conv.starredBy
                            val isIncomingRequest = conv.statusEnum == ConversationStatus.REQUESTED && conv.receiverId == currentUserId

                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isIncomingRequest) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                    else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onSelectConversation(conv.id) },
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        AvatarMonogram(
                                            name = otherName,
                                            accentColor = profession.accentColor,
                                            containerColor = profession.containerColor,
                                            size = 46.dp,
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(otherName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    formatRelativeTime(conv.lastMessageAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = conv.lastMessage,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        IconButton(onClick = { viewModel.toggleStarConversation(conv) }) {
                                            Icon(
                                                imageVector = if (isStarred) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                                contentDescription = if (isStarred) "Unstar chat" else "Star chat",
                                                tint = if (isStarred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }

                                    if (isIncomingRequest) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { viewModel.respondToRequest(conv, accept = true) },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f).height(48.dp),
                                            ) {
                                                Text("Accept")
                                            }
                                            OutlinedButton(
                                                onClick = { viewModel.respondToRequest(conv, accept = false) },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f).height(48.dp),
                                            ) {
                                                Text("Decline")
                                            }
                                        }
                                    } else if (conv.statusEnum == ConversationStatus.REQUESTED) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Waiting for $otherName to accept your request",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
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

@Composable
private fun ChatThreadScreen(
    viewModel: ProviaViewModel,
    profession: Profession,
    conversation: Conversation,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val messagesFlow = remember(conversation.id) { viewModel.observeMessages(conversation.id) }
    val messagesState by messagesFlow.collectAsStateWithLifecycle(initialValue = UiState.Loading)
    var inputText by remember { mutableStateOf("") }

    val otherName = conversation.otherParticipantName(viewModel.currentUserId)
    val isStarred = viewModel.currentUserId in conversation.starredBy
    val isIncomingRequest = conversation.statusEnum == ConversationStatus.REQUESTED && conversation.receiverId == viewModel.currentUserId
    val canSend = conversation.statusEnum != ConversationStatus.DECLINED && !isIncomingRequest

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val label = uri.lastPathSegment?.substringAfterLast("/") ?: "Photo.jpg"
            viewModel.sendMessage(conversation, "Shared a photo", MessageType.PHOTO, label)
        }
    }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            var name = "Document.pdf"
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) name = c.getString(idx) ?: name
            }
            viewModel.sendMessage(conversation, "Shared a document", MessageType.DOCUMENT, name)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to messages")
                }
                AvatarMonogram(otherName, profession.accentColor, profession.containerColor, size = 38.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(otherName, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    Text("${profession.displayName} Network", style = MaterialTheme.typography.labelSmall, color = profession.accentColor)
                }
                IconButton(onClick = { viewModel.toggleStarConversation(conversation) }) {
                    Icon(
                        if (isStarred) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                        contentDescription = "Star conversation",
                        tint = if (isStarred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (isIncomingRequest) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "$otherName wants to message you. Accept to unlock replies.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.respondToRequest(conversation, true) },
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("Accept") }
                        OutlinedButton(
                            onClick = { viewModel.respondToRequest(conversation, false) },
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) { Text("Decline") }
                    }
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (val state = messagesState) {
                UiState.Loading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                is UiState.Error -> Box(modifier = Modifier.align(Alignment.Center).padding(16.dp)) {
                    ProviaEmptyState(
                        icon = Icons.Rounded.ChatBubbleOutline,
                        title = "Chat unavailable",
                        subtitle = state.message,
                        actionLabel = "Back to Messages",
                        onAction = onBack,
                    )
                }
                is UiState.Success -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.data, key = { it.id }) { msg: ChatMessage ->
                            val isMine = msg.senderId == viewModel.currentUserId
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                            ) {
                                Surface(
                                    color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(
                                        topStart = 16.dp,
                                        topEnd = 16.dp,
                                        bottomStart = if (isMine) 16.dp else 4.dp,
                                        bottomEnd = if (isMine) 4.dp else 16.dp,
                                    ),
                                    border = if (isMine) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.widthIn(max = 280.dp),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        if (msg.messageTypeEnum != MessageType.TEXT && msg.attachmentName.isNotBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(
                                                    imageVector = if (msg.messageTypeEnum == MessageType.PHOTO) Icons.Rounded.Image else Icons.Outlined.Description,
                                                    contentDescription = null,
                                                    tint = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    text = msg.attachmentName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                        }
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = formatRelativeTime(msg.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isMine) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = canSend,
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = "Share photo")
                }
                IconButton(
                    onClick = { docPicker.launch(arrayOf("application/pdf", "application/msword", "text/plain")) },
                    enabled = canSend,
                ) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = "Share document")
                }
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it.take(1000) },
                    placeholder = { Text(if (canSend) "Message..." else "Accept request to reply") },
                    enabled = canSend,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("chat_message_input"),
                )
                IconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            viewModel.sendMessage(conversation, inputText) { inputText = "" }
                        }
                    },
                    enabled = canSend && inputText.isNotBlank(),
                    modifier = Modifier.testTag("chat_send_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send message",
                        tint = if (canSend && inputText.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
