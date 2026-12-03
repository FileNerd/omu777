package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LocationEntry
import com.example.data.model.LocationStatus
import com.example.data.model.PahadCatalog
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.data.preferences.MapStyleOption
import com.example.data.preferences.ThemePreference
import com.example.data.remote.ImageCompressionUtil
import com.example.ui.components.EmptyArchiveState
import com.example.ui.components.EncodedPhotoImage
import com.example.ui.components.LocationJournalCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatTimestamp
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardProfileScreen(
    viewModel: MainViewModel,
    onOpenLocation: (String) -> Unit,
    onEditLocation: (LocationEntry) -> Unit,
    onOpenSubmit: () -> Unit,
    onOpenAdminConsole: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val profile by viewModel.myProfile.collectAsStateWithLifecycle()
    val role by viewModel.effectiveRole.collectAsStateWithLifecycle()
    val myLocationsState by viewModel.myLocations.collectAsStateWithLifecycle()
    val savedState by viewModel.savedLocations.collectAsStateWithLifecycle()
    val mySuggestions by viewModel.myEditSuggestions.collectAsStateWithLifecycle()
    val myActivity by viewModel.myActivity.collectAsStateWithLifecycle()
    val themePref by viewModel.themePreference.collectAsStateWithLifecycle()
    val mapStyle by viewModel.mapStyle.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "My Places", "Saved", "Profile & Settings")

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val myLocations = (myLocationsState as? UiState.Success)?.data.orEmpty()
    val savedList = (savedState as? UiState.Success)?.data.orEmpty()

    val approvedCount = myLocations.count { it.status == LocationStatus.APPROVED.wireValue }
    val pendingCount = myLocations.count { it.status == LocationStatus.PENDING_REVIEW.wireValue }
    val rejectedOrCorrCount = myLocations.count {
        it.status == LocationStatus.REJECTED.wireValue || it.status == LocationStatus.REQUIRES_CORRECTION.wireValue
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, maxLines = 1) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        // Overview
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!profile?.avatarData.isNullOrBlank()) {
                                        EncodedPhotoImage(
                                            dataOrUrl = profile!!.avatarData,
                                            contentDescription = "Explorer avatar",
                                            modifier = Modifier.size(58.dp).clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = CircleShape,
                                            modifier = Modifier.size(58.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Filled.Person, contentDescription = null)
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(profile?.fullName ?: "Explorer", style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            text = "@${profile?.username ?: "explorer"} · ${role.label}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        if (!profile?.state.isNullOrBlank()) {
                                            Text(profile!!.state, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }

                        if (role == UserRole.MODERATOR || role == UserRole.ADMIN) {
                            item {
                                Button(
                                    onClick = onOpenAdminConsole,
                                    modifier = Modifier.fillMaxWidth().testTag("open_admin_console_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                                ) {
                                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (role == UserRole.ADMIN) "Open Administration & Moderation Console" else "Open Moderation Queue")
                                }
                            }
                        }

                        item {
                            SectionHeader("Submission Ledger", "Live counts from your database records")
                        }

                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StatBox("Total", myLocations.size.toString(), Modifier.weight(1f))
                                    StatBox("Approved", approvedCount.toString(), Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StatBox("Pending", pendingCount.toString(), Modifier.weight(1f))
                                    StatBox("Needs Action", rejectedOrCorrCount.toString(), Modifier.weight(1f))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StatBox("Saved Places", savedList.size.toString(), Modifier.weight(1f))
                                    StatBox("Edit Proposals", mySuggestions.size.toString(), Modifier.weight(1f))
                                }
                            }
                        }

                        if (myActivity.isNotEmpty()) {
                            item {
                                SectionHeader("Contribution History")
                            }
                            items(myActivity.take(15), key = { it.id }) { act ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(act.description, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            formatTimestamp(act.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        // My Locations
                        if (myLocations.isEmpty()) {
                            item {
                                EmptyArchiveState(
                                    title = "No Submissions Yet",
                                    message = "Document your first historical ruin, abandoned village, or folklore site.",
                                    buttonLabel = "Submit Location",
                                    onActionClick = onOpenSubmit
                                )
                            }
                        } else {
                            items(myLocations, key = { it.id }) { loc ->
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LocationJournalCard(
                                        location = loc,
                                        showStatus = true,
                                        onClick = { onOpenLocation(loc.id) }
                                    )
                                    if (loc.moderationNotes.isNotBlank()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Moderator Note: ${loc.moderationNotes}",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (loc.status == LocationStatus.DRAFT.wireValue ||
                                            loc.status == LocationStatus.REQUIRES_CORRECTION.wireValue ||
                                            loc.status == LocationStatus.REJECTED.wireValue
                                        ) {
                                            OutlinedButton(
                                                onClick = { onEditLocation(loc) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Edit & Resubmit")
                                            }
                                        }
                                        if (loc.status == LocationStatus.DRAFT.wireValue) {
                                            OutlinedButton(
                                                onClick = { viewModel.deleteDraft(loc.id) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Delete Draft")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // Saved Locations & Personal Collections
                        if (savedList.isEmpty()) {
                            item {
                                EmptyArchiveState(
                                    title = "No Saved Locations",
                                    message = "Bookmark approved places from Discover or the Map to organize your expeditions.",
                                    buttonLabel = null
                                )
                            }
                        } else {
                            items(savedList, key = { it.id }) { saved ->
                                var folderMenuOpen by remember { mutableStateOf(false) }
                                Card(
                                    onClick = { onOpenLocation(saved.locationId) },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(saved.locationName, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${saved.category} · ${saved.state} · Folder: ${saved.collectionName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Box {
                                            IconButton(onClick = { folderMenuOpen = true }) {
                                                Icon(Icons.Filled.Folder, contentDescription = "Move collection")
                                            }
                                            DropdownMenu(expanded = folderMenuOpen, onDismissRequest = { folderMenuOpen = false }) {
                                                PahadCatalog.COLLECTION_FOLDERS.forEach { folder ->
                                                    DropdownMenuItem(
                                                        text = { Text("Move to $folder") },
                                                        onClick = {
                                                            viewModel.moveSavedToCollection(saved.locationId, folder)
                                                            folderMenuOpen = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    3 -> {
                        // Profile, Settings, About, Account Actions
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Explorer Profile", style = MaterialTheme.typography.titleLarge)
                                    Text("Name: ${profile?.fullName ?: "Explorer"}", style = MaterialTheme.typography.bodyMedium)
                                    Text("Handle: @${profile?.username ?: "explorer"}", style = MaterialTheme.typography.bodyMedium)
                                    Text("State: ${profile?.state?.ifBlank { "Not specified" } ?: "Not specified"}", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "Bio: ${profile?.biography?.ifBlank { "No biography added yet." } ?: "No biography added yet."}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        "Joined: ${formatTimestamp(profile?.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    OutlinedButton(
                                        onClick = { showEditProfileDialog = true },
                                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_button")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Edit Profile & Photo")
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Journal & Map Settings", style = MaterialTheme.typography.titleLarge)
                                    }
                                    Text("Theme", style = MaterialTheme.typography.titleSmall)
                                    ThemePreference.entries.forEach { mode ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            RadioButton(selected = themePref == mode, onClick = { viewModel.setThemeMode(mode) })
                                            Text(mode.label, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                    Text("Default Map Style", style = MaterialTheme.typography.titleSmall)
                                    MapStyleOption.entries.forEach { style ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            RadioButton(selected = mapStyle == style, onClick = { viewModel.setMapStyle(style) })
                                            Text(style.label, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("About The TaLeS of Pahad", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        "Every abandoned place has a story. Built as a living community-verified archive of Himalayan heritage, forgotten architecture, and regional folklore across Uttarakhand & Himachal Pradesh, powered by OpenStreetMap and MapLibre.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onSignOut,
                                    modifier = Modifier.weight(1f).testTag("sign_out_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sign Out")
                                }
                                OutlinedButton(
                                    onClick = { showDeleteConfirm = true },
                                    modifier = Modifier.weight(1f).testTag("delete_account_button")
                                ) {
                                    Text("Delete Account", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditProfileDialog) {
        var fullNameInput by remember { mutableStateOf(profile?.fullName.orEmpty()) }
        var usernameInput by remember { mutableStateOf(profile?.username.orEmpty()) }
        var stateInput by remember { mutableStateOf(profile?.state.orEmpty()) }
        var bioInput by remember { mutableStateOf(profile?.biography.orEmpty()) }
        var pickedAvatarData by remember { mutableStateOf<String?>(null) }

        val avatarPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                scope.launch {
                    ImageCompressionUtil.compressUriToDataUri(context, uri)
                        .onSuccess { pickedAvatarData = it }
                        .onFailure { viewModel.emitMessage("Could not process avatar image") }
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("Edit Explorer Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Text(if (pickedAvatarData != null) "New Avatar Ready" else "Choose Profile Photo")
                    }
                    OutlinedTextField(
                        value = fullNameInput,
                        onValueChange = { fullNameInput = it },
                        label = { Text("Full Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { usernameInput = it },
                        label = { Text("Unique Username (a-z, 0-9, _)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = stateInput,
                        onValueChange = { stateInput = it },
                        label = { Text("State (e.g. Uttarakhand)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = bioInput,
                        onValueChange = { bioInput = it },
                        label = { Text("Biography") },
                        minLines = 2
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateProfile(fullNameInput, usernameInput, stateInput, bioInput, pickedAvatarData) {
                        showEditProfileDialog = false
                    }
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Explorer Profile?") },
            text = {
                Text("This permanently deletes your profile, saved collections, and signs you out. Publicly approved historical entries remain attributed safely or archived.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteAccount { onSignOut() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete & Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
