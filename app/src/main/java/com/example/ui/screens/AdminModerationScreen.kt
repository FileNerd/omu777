package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.LocationEntry
import com.example.data.model.LocationStatus
import com.example.data.model.UserRole
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCoordinates
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.CoordinateTextStyle
import com.example.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminModerationScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenLocation: (String) -> Unit
) {
    val role by viewModel.effectiveRole.collectAsStateWithLifecycle()
    val allLocations by viewModel.moderationLocations.collectAsStateWithLifecycle()
    val reports by viewModel.moderationReports.collectAsStateWithLifecycle()
    val editSuggestions by viewModel.moderationEditSuggestions.collectAsStateWithLifecycle()
    val profiles by viewModel.allProfiles.collectAsStateWithLifecycle()
    val customCategories by viewModel.customCategories.collectAsStateWithLifecycle()
    val platformConfig by viewModel.platformConfig.collectAsStateWithLifecycle()
    val auditLogs by viewModel.adminAuditLogs.collectAsStateWithLifecycle()

    val isAdmin = role == UserRole.ADMIN
    val tabs = buildList {
        add("Overview")
        add("Submissions (${allLocations.count { it.status == LocationStatus.PENDING_REVIEW.wireValue }})")
        add("Reports (${reports.count { it.status == "open" }})")
        add("Edits (${editSuggestions.count { it.status == "pending" }})")
        if (isAdmin) {
            add("Users & Roles")
            add("Categories & Config")
            add("Audit Logs")
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var moderationTarget by remember { mutableStateOf<LocationEntry?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isAdmin) "Administration & Moderation" else "Moderation Queue") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp)
            ) {
                ScrollableTabRow(selectedTabIndex = selectedTab.coerceAtMost(tabs.lastIndex)) {
                    tabs.forEachIndexed { idx, label ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(label) }
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            // Platform Overview (real database counts)
                            item {
                                SectionHeader("Platform Telemetry", "Computed directly from Firestore collections")
                            }
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AdminMetricCard("Approved Locations", allLocations.count { it.status == "approved" }, Modifier.weight(1f))
                                        AdminMetricCard("Pending Review", allLocations.count { it.status == "pending_review" }, Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AdminMetricCard("Rejected / Corrections", allLocations.count { it.status == "rejected" || it.status == "requires_correction" }, Modifier.weight(1f))
                                        AdminMetricCard("Open Reports", reports.count { it.status == "open" }, Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AdminMetricCard("Pending Edit Proposals", editSuggestions.count { it.status == "pending" }, Modifier.weight(1f))
                                        AdminMetricCard("Registered Explorers", profiles.size, Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        1 -> {
                            // Pending & All Location Submissions
                            if (allLocations.isEmpty()) {
                                item { Text("No location submissions in the database yet.") }
                            } else {
                                items(allLocations, key = { it.id }) { loc ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(loc.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                                StatusPill(loc.status)
                                            }
                                            Text(
                                                "${loc.category} · ${loc.district}, ${loc.state} · by ${loc.submittedByName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(formatCoordinates(loc.latitude, loc.longitude), style = CoordinateTextStyle)
                                            Text(loc.description, style = MaterialTheme.typography.bodySmall, maxLines = 3)
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(onClick = { onOpenLocation(loc.id) }) {
                                                    Text("Inspect")
                                                }
                                                Button(onClick = { moderationTarget = loc }) {
                                                    Text("Review Decision")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        2 -> {
                            // Reports Management
                            if (reports.isEmpty()) {
                                item { Text("No reports filed.") }
                            } else {
                                items(reports, key = { it.id }) { report ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("${report.locationName} · ${report.reportType}", style = MaterialTheme.typography.titleMedium)
                                            Text("Status: ${report.status}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                            Text(report.description, style = MaterialTheme.typography.bodySmall)
                                            if (report.status == "open") {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(onClick = {
                                                        viewModel.resolveReport(report.id, "resolved", "Resolved by moderator")
                                                    }) {
                                                        Text("Mark Resolved")
                                                    }
                                                    OutlinedButton(onClick = {
                                                        viewModel.resolveReport(report.id, "dismissed", "Dismissed after review")
                                                    }) {
                                                        Text("Dismiss")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            // Edit Suggestions Comparison & Review
                            if (editSuggestions.isEmpty()) {
                                item { Text("No community edit suggestions yet.") }
                            } else {
                                items(editSuggestions, key = { it.id }) { sug ->
                                    val original = allLocations.firstOrNull { it.id == sug.locationId }
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("${sug.locationName}: ${sug.fieldSummary}", style = MaterialTheme.typography.titleMedium)
                                            Text("Suggested by ${sug.suggestedByName} · Status: ${sug.status}", style = MaterialTheme.typography.labelMedium)
                                            Text("Rationale: ${sug.rationale}", style = MaterialTheme.typography.bodySmall)
                                            if (sug.proposedHistoricalBackground.isNotBlank()) {
                                                Text("Current History: ${original?.historicalBackground?.take(120) ?: "—"}", style = MaterialTheme.typography.labelSmall)
                                                Text("Proposed History: ${sug.proposedHistoricalBackground}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                            if (sug.proposedLocalLegends.isNotBlank()) {
                                                Text("Proposed Legends: ${sug.proposedLocalLegends}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                            }
                                            if (sug.status == "pending") {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Button(onClick = { viewModel.reviewEditSuggestion(sug, approve = true) }) {
                                                        Icon(Icons.Filled.Check, contentDescription = null)
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Apply Edit")
                                                    }
                                                    OutlinedButton(onClick = { viewModel.reviewEditSuggestion(sug, approve = false) }) {
                                                        Icon(Icons.Filled.Close, contentDescription = null)
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Reject")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        4 -> if (isAdmin) {
                            // User & Moderator Management
                            items(profiles, key = { it.id }) { user ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("${user.fullName} (@${user.username})", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Role: ${UserRole.fromWire(user.role).label} · Suspended: ${user.suspended}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(onClick = { viewModel.setUserRole(user.userId, UserRole.EXPLORER) }) {
                                                Text("Explorer")
                                            }
                                            OutlinedButton(onClick = { viewModel.setUserRole(user.userId, UserRole.MODERATOR) }) {
                                                Text("Moderator")
                                            }
                                            OutlinedButton(onClick = { viewModel.toggleSuspendUser(user.userId, !user.suspended) }) {
                                                Text(if (user.suspended) "Reinstate" else "Suspend")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        5 -> if (isAdmin) {
                            // Categories & Platform Configuration
                            item {
                                var catName by remember { mutableStateOf("") }
                                var catDesc by remember { mutableStateOf("") }
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Add Custom Category", style = MaterialTheme.typography.titleMedium)
                                        OutlinedTextField(value = catName, onValueChange = { catName = it }, label = { Text("Category Name") }, modifier = Modifier.fillMaxWidth())
                                        OutlinedTextField(value = catDesc, onValueChange = { catDesc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                                        Button(
                                            onClick = {
                                                viewModel.addCategory(catName, catDesc)
                                                catName = ""; catDesc = ""
                                            },
                                            enabled = catName.trim().length >= 2
                                        ) { Text("Add Category") }
                                    }
                                }
                            }
                            items(customCategories, key = { it.id }) { cat ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cat.name, style = MaterialTheme.typography.titleSmall)
                                            Text(cat.description, style = MaterialTheme.typography.bodySmall)
                                        }
                                        IconButton(onClick = { viewModel.deleteCategory(cat.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete category")
                                        }
                                    }
                                }
                            }
                            item {
                                var banner by remember(platformConfig) { mutableStateOf(platformConfig?.maintenanceBanner.orEmpty()) }
                                var submissionsOpen by remember(platformConfig) { mutableStateOf(platformConfig?.submissionsOpen ?: true) }
                                var requireMod by remember(platformConfig) { mutableStateOf(platformConfig?.requireModeration ?: true) }
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Platform Configuration", style = MaterialTheme.typography.titleMedium)
                                        OutlinedTextField(
                                            value = banner,
                                            onValueChange = { banner = it },
                                            label = { Text("Notice Banner (optional)") },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                            Text("Accepting New Submissions")
                                            Switch(checked = submissionsOpen, onCheckedChange = { submissionsOpen = it })
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                            Text("Require Moderator Approval")
                                            Switch(checked = requireMod, onCheckedChange = { requireMod = it })
                                        }
                                        Button(onClick = { viewModel.updatePlatformConfig(banner, submissionsOpen, requireMod) }) {
                                            Text("Save Platform Settings")
                                        }
                                    }
                                }
                            }
                        }

                        6 -> if (isAdmin) {
                            // Audit Logs
                            items(auditLogs, key = { it.id }) { log ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("${log.activityType}: ${log.description}", style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "User ${log.userId.take(8)} · ${formatTimestamp(log.createdAt)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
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

    if (moderationTarget != null) {
        val target = moderationTarget!!
        var modNotes by remember { mutableStateOf(target.moderationNotes) }
        AlertDialog(
            onDismissRequest = { moderationTarget = null },
            title = { Text("Moderate: ${target.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = modNotes,
                        onValueChange = { modNotes = it },
                        label = { Text("Moderation Notes / Reason") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        viewModel.moderateLocation(target, LocationStatus.REJECTED, modNotes)
                        moderationTarget = null
                    }) {
                        Text("Reject", color = MaterialTheme.colorScheme.error)
                    }
                    OutlinedButton(onClick = {
                        viewModel.moderateLocation(target, LocationStatus.REQUIRES_CORRECTION, modNotes)
                        moderationTarget = null
                    }) {
                        Text("Needs Fix")
                    }
                    Button(
                        onClick = {
                            viewModel.moderateLocation(target, LocationStatus.APPROVED, modNotes)
                            moderationTarget = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Approve")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { moderationTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminMetricCard(label: String, count: Int, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(count.toString(), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
