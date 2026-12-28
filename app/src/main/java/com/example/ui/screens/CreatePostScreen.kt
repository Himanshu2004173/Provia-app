package com.example.ui.screens

import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Send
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PostType
import com.example.data.model.Profession
import com.example.data.model.UiState
import com.example.ui.components.ProfessionBadge
import com.example.ui.components.ProviaPrimaryButton
import com.example.ui.components.postTypeIcon
import com.example.ui.viewmodel.ProviaViewModel

@Composable
fun CreatePostScreen(
    viewModel: ProviaViewModel,
    profession: Profession,
    onPostCreated: () -> Unit,
    onBack: () -> Unit = onPostCreated,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val communitiesState by viewModel.communitiesState.collectAsStateWithLifecycle()
    val communities = (communitiesState as? UiState.Success)?.data.orEmpty()

    var selectedType by remember { mutableStateOf(PostType.TEXT) }
    var content by remember { mutableStateOf("") }
    var mediaLabel by remember { mutableStateOf("") }
    var documentName by remember { mutableStateOf("") }
    var location by remember { mutableStateOf(viewModel.currentAccount?.location.orEmpty()) }
    var tagsText by remember { mutableStateOf("") }
    var selectedCommunityId by remember { mutableStateOf("") }
    var selectedCommunityName by remember { mutableStateOf("") }
    val pollOptions = remember { mutableStateListOf("", "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Zero-permission Photo/Video Picker (Play Policy compliant!)
    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            mediaLabel = uri.lastPathSegment?.substringAfterLast("/") ?: "Selected media"
        }
    }

    // Zero-permission SAF Document Picker
    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var resolved = "Document.pdf"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0 && cursor.moveToFirst()) {
                    resolved = cursor.getString(nameIdx) ?: resolved
                }
            }
            documentName = resolved
        }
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("create_post_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to feed")
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Create Post", style = MaterialTheme.typography.headlineMedium)
                }
                Box(modifier = Modifier.padding(end = 8.dp)) {
                    ProfessionBadge(profession = profession, compact = true)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Post Type selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Format", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PostType.entries) { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type; errorMessage = null },
                            leadingIcon = { Icon(postTypeIcon(type), null, Modifier.size(16.dp)) },
                            label = { Text(type.label) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("post_type_${type.name.lowercase()}"),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = content,
                onValueChange = { content = it.take(2000); errorMessage = null },
                label = {
                    Text(
                        when (selectedType) {
                            PostType.QUESTION -> "Ask your question..."
                            PostType.POLL -> "Poll question"
                            else -> "Share knowledge with ${profession.displayName} peers"
                        }
                    )
                },
                minLines = 4,
                maxLines = 8,
                shape = RoundedCornerShape(16.dp),
                supportingText = { Text("${content.length}/2000") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_post_content_input"),
            )

            // Format-specific controls
            when (selectedType) {
                PostType.PHOTO, PostType.VIDEO, PostType.REEL -> {
                    OutlinedButton(
                        onClick = {
                            val visualType = if (selectedType == PostType.PHOTO) {
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            } else {
                                ActivityResultContracts.PickVisualMedia.VideoOnly
                            }
                            mediaPicker.launch(PickVisualMediaRequest(visualType))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Icon(Icons.Rounded.Image, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (mediaLabel.isBlank()) "Pick ${selectedType.label} from device" else "Change ${selectedType.label}")
                    }
                    OutlinedTextField(
                        value = mediaLabel,
                        onValueChange = { mediaLabel = it.take(120) },
                        label = { Text("Caption / media title") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                PostType.DOCUMENT -> {
                    OutlinedButton(
                        onClick = {
                            documentPicker.launch(arrayOf("application/pdf", "application/msword", "text/plain"))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Icon(Icons.Rounded.AttachFile, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (documentName.isBlank()) "Attach PDF / Document" else "Replace document")
                    }
                    if (documentName.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Outlined.Description, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(documentName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                IconButton(onClick = { documentName = "" }) {
                                    Icon(Icons.Rounded.Close, "Remove document")
                                }
                            }
                        }
                    }
                }

                PostType.POLL -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Poll Options (2 to 4)", style = MaterialTheme.typography.labelLarge)
                        pollOptions.forEachIndexed { idx, value ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = value,
                                    onValueChange = { pollOptions[idx] = it.take(100); errorMessage = null },
                                    label = { Text("Option ${idx + 1}") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                if (pollOptions.size > 2) {
                                    IconButton(onClick = { pollOptions.removeAt(idx) }) {
                                        Icon(Icons.Rounded.Close, "Remove option")
                                    }
                                }
                            }
                        }
                        if (pollOptions.size < 4) {
                            OutlinedButton(
                                onClick = { pollOptions.add("") },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Option")
                            }
                        }
                    }
                }

                else -> Unit
            }

            // Optional community selector
            if (communities.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Post to community (optional)", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(communities, key = { it.id }) { comm ->
                            val selected = selectedCommunityId == comm.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (selected) {
                                        selectedCommunityId = ""
                                        selectedCommunityName = ""
                                    } else {
                                        selectedCommunityId = comm.id
                                        selectedCommunityName = comm.name
                                    }
                                },
                                label = { Text(comm.name) },
                                modifier = Modifier.height(48.dp),
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text("Tags") },
                    placeholder = { Text("notes, tips") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it.take(80) },
                    label = { Text("Location") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
            }

            if (errorMessage != null) {
                Text(errorMessage ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            ProviaPrimaryButton(
                text = if (isBusy) "Publishing..." else "Publish to ${profession.displayName} Network",
                icon = Icons.Rounded.Send,
                enabled = !isBusy,
                testTag = "publish_post_button",
                onClick = {
                    val trimmedOptions = pollOptions.map { it.trim() }.filter { it.isNotEmpty() }
                    when {
                        content.trim().isEmpty() -> errorMessage = "Write something before publishing."
                        selectedType == PostType.POLL && trimmedOptions.size < 2 ->
                            errorMessage = "Please fill at least 2 poll options."
                        else -> {
                            viewModel.createPost(
                                postType = selectedType,
                                content = content,
                                mediaLabel = mediaLabel,
                                documentName = documentName,
                                location = location,
                                communityId = selectedCommunityId,
                                communityName = selectedCommunityName,
                                pollOptions = trimmedOptions,
                                tags = tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                                onSuccess = {
                                    content = ""
                                    mediaLabel = ""
                                    documentName = ""
                                    tagsText = ""
                                    onPostCreated()
                                },
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
