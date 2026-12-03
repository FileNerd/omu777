package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CommunityPost
import com.example.data.model.LocationEntry
import com.example.data.model.PahadCatalog
import com.example.data.model.UiState
import com.example.ui.components.EmptyArchiveState
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatTimestamp
import com.example.ui.viewmodel.MainViewModel

@Composable
fun CommunityScreen(
    viewModel: MainViewModel,
    onOpenLocation: (String) -> Unit
) {
    val postsState by viewModel.communityPosts.collectAsStateWithLifecycle()
    val approvedState by viewModel.approvedLocations.collectAsStateWithLifecycle()

    var selectedTopic by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var activePost by remember { mutableStateOf<CommunityPost?>(null) }

    val approvedLocations = (approvedState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("community_new_post_fab")
            ) {
                Icon(Icons.Filled.AddComment, contentDescription = "Start discussion")
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Explorer Circle & Forum",
                        subtitle = "Discuss historical references, trail conditions, and regional folklore"
                    )
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedTopic == null,
                            onClick = { selectedTopic = null },
                            label = { Text("All Topics") }
                        )
                        PahadCatalog.FORUM_TOPICS.forEach { topic ->
                            FilterChip(
                                selected = selectedTopic == topic,
                                onClick = { selectedTopic = if (selectedTopic == topic) null else topic },
                                label = { Text(topic) }
                            )
                        }
                    }
                }

                when (val state = postsState) {
                    is UiState.Loading -> {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            Text(state.message, color = MaterialTheme.colorScheme.error)
                        }
                    }

                    is UiState.Success -> {
                        val filtered = state.data.filter { post ->
                            selectedTopic == null || post.topic.equals(selectedTopic, ignoreCase = true)
                        }
                        if (filtered.isEmpty()) {
                            item {
                                EmptyArchiveState(
                                    title = "No Field Discussions Yet",
                                    message = "Start the first thread to discuss Himalayan architecture, gazetteer sources, or trail safety.",
                                    buttonLabel = "Start a Discussion",
                                    onActionClick = { showCreateDialog = true }
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { post ->
                                CommunityPostCard(
                                    post = post,
                                    onClick = { activePost = post },
                                    onOpenLocation = onOpenLocation
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePostDialog(
            approvedLocations = approvedLocations,
            onDismiss = { showCreateDialog = false },
            onPublish = { title, body, topic, linkedLocation ->
                viewModel.createCommunityPost(title, body, topic, linkedLocation) {
                    showCreateDialog = false
                }
            }
        )
    }

    if (activePost != null) {
        PostThreadDialog(
            post = activePost!!,
            viewModel = viewModel,
            onDismiss = { activePost = null }
        )
    }
}

@Composable
private fun CommunityPostCard(
    post: CommunityPost,
    onClick: () -> Unit,
    onOpenLocation: (String) -> Unit
) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = post.topic,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "${post.replyCount} replies",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(post.title, style = MaterialTheme.typography.titleLarge)
            Text(post.body, style = MaterialTheme.typography.bodyMedium, maxLines = 4)
            if (post.relatedLocationId.isNotBlank() && post.relatedLocationName.isNotBlank()) {
                TextButton(
                    onClick = { onOpenLocation(post.relatedLocationId) },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Linked Site: ${post.relatedLocationName}")
                }
            }
            Text(
                text = "By ${post.authorName} · ${formatTimestamp(post.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreatePostDialog(
    approvedLocations: List<LocationEntry>,
    onDismiss: () -> Unit,
    onPublish: (String, String, String, LocationEntry?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf(PahadCatalog.FORUM_TOPICS.first()) }
    var linkedLocation by remember { mutableStateOf<LocationEntry?>(null) }
    var locationMenuOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Field Discussion") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PahadCatalog.FORUM_TOPICS.forEach { t ->
                        FilterChip(selected = topic == t, onClick = { topic = t }, label = { Text(t) })
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Headline (min 3 chars)") },
                    modifier = Modifier.fillMaxWidth().testTag("community_post_title_input")
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Share observations, sources, or questions") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("community_post_body_input")
                )
                if (approvedLocations.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = locationMenuOpen,
                        onExpandedChange = { locationMenuOpen = !locationMenuOpen }
                    ) {
                        OutlinedTextField(
                            value = linkedLocation?.name ?: "None (General Discussion)",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Link Location (Optional)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = locationMenuOpen) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = locationMenuOpen,
                            onDismissRequest = { locationMenuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("None") },
                                onClick = { linkedLocation = null; locationMenuOpen = false }
                            )
                            approvedLocations.forEach { loc ->
                                DropdownMenuItem(
                                    text = { Text(loc.name) },
                                    onClick = { linkedLocation = loc; locationMenuOpen = false }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onPublish(title, body, topic, linkedLocation) },
                enabled = title.trim().length >= 3 && body.trim().length >= 5,
                modifier = Modifier.testTag("community_publish_button")
            ) {
                Text("Publish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PostThreadDialog(
    post: CommunityPost,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val repliesFlow = remember(post.id) { viewModel.observePostReplies(post.id) }
    val replies by repliesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var replyText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Forum, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(post.title, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(post.body, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "By ${post.authorName} · ${formatTimestamp(post.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider()
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (replies.isEmpty()) {
                        item {
                            Text(
                                "No replies yet. Add the first response.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(replies, key = { it.id }) { rep ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(rep.body, style = MaterialTheme.typography.bodySmall)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "${rep.authorName} · ${formatTimestamp(rep.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        placeholder = { Text("Write a reply...") },
                        modifier = Modifier.weight(1f),
                        maxLines = 3
                    )
                    IconButton(
                        onClick = {
                            if (replyText.isNotBlank()) {
                                viewModel.addCommunityReply(post, replyText) {
                                    replyText = ""
                                }
                            }
                        },
                        enabled = replyText.isNotBlank()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send reply")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
