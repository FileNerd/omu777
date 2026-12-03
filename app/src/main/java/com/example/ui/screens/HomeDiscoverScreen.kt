package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.LocationEntry
import com.example.data.model.PahadCatalog
import com.example.data.model.UiState
import com.example.ui.components.BroadsheetRule
import com.example.ui.components.EmptyArchiveState
import com.example.ui.components.LocationJournalCard
import com.example.ui.components.MonochromeColorFilter
import com.example.ui.components.NewspaperMasthead
import com.example.ui.components.SectionHeader
import com.example.ui.viewmodel.DiscoverSort
import com.example.ui.viewmodel.MainViewModel

@Composable
fun HomeDiscoverScreen(
    viewModel: MainViewModel,
    onOpenLocation: (String) -> Unit,
    onOpenMap: () -> Unit,
    onOpenSubmit: () -> Unit
) {
    val approvedState by viewModel.approvedLocations.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedState by viewModel.selectedState.collectAsStateWithLifecycle()
    val selectedDistrict by viewModel.selectedDistrict.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val customCategories by viewModel.customCategories.collectAsStateWithLifecycle()
    val platformConfig by viewModel.platformConfig.collectAsStateWithLifecycle()

    var showSortMenu by remember { mutableStateOf(false) }
    var showDistrictMenu by remember { mutableStateOf(false) }

    val allCategories = remember(customCategories) {
        (PahadCatalog.CATEGORIES + customCategories.map { it.name }).distinct()
    }

    val districtsForState = remember(selectedState) {
        if (selectedState != null) PahadCatalog.STATES_AND_DISTRICTS[selectedState].orEmpty() else emptyList()
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        containerColor = MaterialTheme.colorScheme.surface,
        labelColor = MaterialTheme.colorScheme.onSurface
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!platformConfig?.maintenanceBanner.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(2.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "NOTICE: ${platformConfig?.maintenanceBanner.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Newspaper Front-Page Masthead & Lead Feature Box
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NewspaperMasthead()

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(2.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column {
                            Image(
                                painter = painterResource(id = R.drawable.img_hero_pahad),
                                contentDescription = "Himalayan expedition arch",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(145.dp),
                                contentScale = ContentScale.Crop,
                                colorFilter = MonochromeColorFilter
                            )
                            BroadsheetRule(thickness = 1.dp, heavy = true)
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "FIELD DISPATCH & CARTOGRAPHIC INDEX",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Explore verified historical sites, ruined hill stations & oral folklore across the Garhwal, Kumaon & Himachal ranges.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onOpenMap,
                                        shape = RoundedCornerShape(2.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("hero_explore_map_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Explore Map", style = MaterialTheme.typography.labelMedium)
                                    }
                                    OutlinedButton(
                                        onClick = onOpenSubmit,
                                        shape = RoundedCornerShape(2.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("hero_submit_location_button"),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.AddLocationAlt,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Document Place", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Search & Discovery Controls
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = viewModel::updateSearch,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discover_search_input"),
                        placeholder = { Text("Search index by name, district, state, tag...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { viewModel.updateSearch("") }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(2.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedState == null,
                            onClick = { viewModel.selectState(null) },
                            label = { Text("All Regions") },
                            shape = RoundedCornerShape(2.dp),
                            colors = chipColors
                        )
                        PahadCatalog.STATES_AND_DISTRICTS.keys.forEach { stateName ->
                            FilterChip(
                                selected = selectedState == stateName,
                                onClick = {
                                    viewModel.selectState(if (selectedState == stateName) null else stateName)
                                },
                                label = { Text(stateName) },
                                shape = RoundedCornerShape(2.dp),
                                colors = chipColors
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (districtsForState.isNotEmpty()) {
                            Box {
                                OutlinedButton(
                                    onClick = { showDistrictMenu = true },
                                    shape = RoundedCornerShape(2.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Icon(Icons.Filled.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(selectedDistrict ?: "District")
                                }
                                DropdownMenu(
                                    expanded = showDistrictMenu,
                                    onDismissRequest = { showDistrictMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("All Districts") },
                                        onClick = {
                                            viewModel.selectDistrict(null)
                                            showDistrictMenu = false
                                        }
                                    )
                                    districtsForState.forEach { dist ->
                                        DropdownMenuItem(
                                            text = { Text(dist) },
                                            onClick = {
                                                viewModel.selectDistrict(dist)
                                                showDistrictMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Box {
                            OutlinedButton(
                                onClick = { showSortMenu = true },
                                shape = RoundedCornerShape(2.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(sortOption.label)
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                DiscoverSort.entries.forEach { sort ->
                                    DropdownMenuItem(
                                        text = { Text(sort.label) },
                                        onClick = {
                                            viewModel.selectSort(sort)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        val approvedList = (approvedState as? UiState.Success)?.data.orEmpty()
                        if (approvedList.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    val pick = approvedList.random()
                                    onOpenLocation(pick.id)
                                },
                                shape = RoundedCornerShape(2.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.testTag("random_discovery_button")
                            ) {
                                Icon(Icons.Filled.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Random")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { viewModel.selectCategory(null) },
                            label = { Text("All Categories") },
                            shape = RoundedCornerShape(2.dp),
                            colors = chipColors
                        )
                        allCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = {
                                    viewModel.selectCategory(if (selectedCategory == cat) null else cat)
                                },
                                label = { Text(cat) },
                                shape = RoundedCornerShape(2.dp),
                                colors = chipColors
                            )
                        }
                    }
                }
            }

            // Content State
            when (val state = approvedState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(2.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    val allApproved = state.data
                    if (allApproved.isEmpty()) {
                        item {
                            EmptyArchiveState(
                                title = "The Archive Awaits Its First Discovery",
                                message = "No locations documented yet. Be the first explorer to document a place and share its story.",
                                buttonLabel = "Submit Your First Location",
                                onActionClick = onOpenSubmit
                            )
                        }
                    } else {
                        val filtered = filterAndSortLocations(
                            list = allApproved,
                            query = searchQuery,
                            category = selectedCategory,
                            stateFilter = selectedState,
                            districtFilter = selectedDistrict,
                            sort = sortOption
                        )

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SectionHeader(
                                    title = "Verified Himalayan Archive",
                                    subtitle = "${filtered.size} of ${allApproved.size} documented locations"
                                )
                            }
                            if (searchQuery.isNotBlank() || selectedCategory != null || selectedState != null || selectedDistrict != null) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = viewModel::clearFilters) {
                                        Text("Reset Filters")
                                    }
                                }
                            }
                        }

                        if (filtered.isEmpty()) {
                            item {
                                EmptyArchiveState(
                                    title = "No matching records",
                                    message = "No approved locations match your current search or filters.",
                                    buttonLabel = "Clear Filters",
                                    onActionClick = viewModel::clearFilters
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { loc ->
                                LocationJournalCard(
                                    location = loc,
                                    onClick = { onOpenLocation(loc.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

fun filterAndSortLocations(
    list: List<LocationEntry>,
    query: String,
    category: String?,
    stateFilter: String?,
    districtFilter: String?,
    sort: DiscoverSort
): List<LocationEntry> {
    val q = query.trim().lowercase()
    val filtered = list.filter { loc ->
        val matchesQuery = q.isEmpty() ||
            loc.name.lowercase().contains(q) ||
            loc.alternativeName.lowercase().contains(q) ||
            loc.district.lowercase().contains(q) ||
            loc.state.lowercase().contains(q) ||
            loc.category.lowercase().contains(q) ||
            loc.tags.any { it.lowercase().contains(q) }
        val matchesCat = category == null || loc.category.equals(category, ignoreCase = true)
        val matchesState = stateFilter == null || loc.state.equals(stateFilter, ignoreCase = true)
        val matchesDistrict = districtFilter == null || loc.district.equals(districtFilter, ignoreCase = true)
        matchesQuery && matchesCat && matchesState && matchesDistrict
    }
    return when (sort) {
        DiscoverSort.RECENTLY_APPROVED -> filtered.sortedByDescending { it.approvedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
        DiscoverSort.RECENTLY_UPDATED -> filtered.sortedByDescending { it.updatedAt?.seconds ?: 0L }
        DiscoverSort.ALPHABETICAL -> filtered.sortedBy { it.name.lowercase() }
        DiscoverSort.MOST_DOCUMENTED -> filtered.sortedByDescending {
            it.mediaCount * 100 +
                it.historicalBackground.length +
                it.localLegends.length +
                it.informationSources.length
        }
    }
}
