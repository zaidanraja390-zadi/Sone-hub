package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DesignItem
import com.example.ui.components.DesignCatalogCard
import com.example.ui.components.FilterBottomSheet
import com.example.ui.components.ServerConnectionPill
import com.example.ui.viewmodel.TailorUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    uiState: TailorUiState,
    onSearchChange: (String) -> Unit,
    onCategorySelect: (String) -> Unit,
    onApplyFilters: (minPrice: Double?, maxPrice: Double?, maxDays: Int?, sort: String) -> Unit,
    onResetFilters: () -> Unit,
    onRefresh: () -> Unit,
    onOpenServerDialog: () -> Unit,
    onDesignClick: (DesignItem) -> Unit,
    onCustomOrderClick: () -> Unit,
    onCreateDesignClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showFilterSheet by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }

        PullToRefreshBox(
            isRefreshing = uiState.isLoadingCatalog,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                // Editorial Hero Banner
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(196.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_atelier_hero),
                            contentDescription = "Bespoke tailoring worktable",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0.0f to Color(0xECFAF6F1),
                                        0.52f to Color(0xD8FAF6F1),
                                        1.0f to Color(0x30FAF6F1),
                                    ),
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxWidth(0.68f)
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.catalog_hero_kicker).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = uiState.shopInfo.shopName.ifBlank { stringResource(R.string.catalog_hero_title) },
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color(0xFF231B1A),
                            )
                            Text(
                                text = uiState.shopInfo.bio.ifBlank { stringResource(R.string.catalog_hero_body) },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF4A3D3A),
                                maxLines = 2,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            ServerConnectionPill(
                                isConfigured = uiState.isServerConfigured,
                                isConnected = uiState.serverConnected,
                                isChecking = uiState.serverChecking,
                                onClick = onOpenServerDialog,
                            )
                        }
                    }
                }

                // Search Bar + Filter Button
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = uiState.filter.query,
                            onValueChange = onSearchChange,
                            placeholder = { Text(stringResource(R.string.catalog_search_hint)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (uiState.filter.query.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("catalog_search_input"),
                        )

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (uiState.filter.activeFilterCount > 0) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                1.dp,
                                if (uiState.filter.activeFilterCount > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                        ) {
                            IconButton(
                                onClick = { showFilterSheet = true },
                                modifier = Modifier
                                    .size(52.dp)
                                    .testTag("catalog_filter_button"),
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (uiState.filter.activeFilterCount > 0) {
                                            Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                                Text(uiState.filter.activeFilterCount.toString())
                                            }
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Tune,
                                        contentDescription = stringResource(R.string.catalog_filter_button),
                                        tint = if (uiState.filter.activeFilterCount > 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // Category Chips
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val allCategories = remember(uiState.categories) {
                        listOf("All") + uiState.categories.filterNot { it.equals("All", ignoreCase = true) }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        allCategories.forEach { category ->
                            val selected = uiState.filter.category.equals(category, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = { onCategorySelect(category) },
                                label = { Text(category) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.testTag("category_chip_${category.lowercase().replace(' ', '_')}"),
                            )
                        }
                    }
                }

                // Server Error / Unconfigured Banner or Empty States
                if (!uiState.isServerConfigured) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyCatalogPanel(
                            title = stringResource(R.string.catalog_server_not_configured_title),
                            body = stringResource(R.string.catalog_server_not_configured_body),
                            primaryLabel = stringResource(R.string.action_configure_server),
                            onPrimaryClick = onOpenServerDialog,
                            secondaryLabel = null,
                            onSecondaryClick = null,
                            icon = Icons.Rounded.Dns,
                        )
                    }
                } else if (uiState.designs.isEmpty() && !uiState.isLoadingCatalog) {
                    val isFiltered = uiState.filter.query.isNotBlank() ||
                        uiState.filter.category != "All" ||
                        uiState.filter.activeFilterCount > 0

                    item(span = { GridItemSpan(maxLineSpan) }) {
                        when {
                            uiState.catalogError != null -> EmptyCatalogPanel(
                                title = "Could not load designs",
                                body = uiState.catalogError,
                                primaryLabel = stringResource(R.string.action_retry),
                                onPrimaryClick = onRefresh,
                                secondaryLabel = stringResource(R.string.action_configure_server),
                                onSecondaryClick = onOpenServerDialog,
                                icon = Icons.Rounded.Refresh,
                            )
                            isFiltered -> EmptyCatalogPanel(
                                title = stringResource(R.string.catalog_no_matches_title),
                                body = stringResource(R.string.catalog_no_matches_body),
                                primaryLabel = "Reset Filters",
                                onPrimaryClick = onResetFilters,
                                secondaryLabel = null,
                                onSecondaryClick = null,
                                icon = Icons.Rounded.Search,
                            )
                            else -> EmptyCatalogPanel(
                                title = stringResource(R.string.catalog_empty_title),
                                body = stringResource(R.string.catalog_empty_body),
                                primaryLabel = if (uiState.isSignedIn) stringResource(R.string.studio_add_design) else "Request Custom Order",
                                onPrimaryClick = if (uiState.isSignedIn) onCreateDesignClick else onCustomOrderClick,
                                secondaryLabel = stringResource(R.string.action_refresh),
                                onSecondaryClick = onRefresh,
                                icon = Icons.Rounded.Add,
                            )
                        }
                    }
                } else if (uiState.designs.isEmpty() && uiState.isLoadingCatalog) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                } else {
                    // Section count header
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${uiState.designs.size} ${if (uiState.designs.size == 1) "Design" else "Designs"}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            if (uiState.filter.activeFilterCount > 0 || uiState.filter.category != "All" || uiState.filter.query.isNotBlank()) {
                                OutlinedButton(onClick = onResetFilters) {
                                    Text("Clear filters", style = MaterialTheme.typography.labelMedium)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onCustomOrderClick,
                                    modifier = Modifier.testTag("custom_order_button"),
                                ) {
                                    Text("Custom Request", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    items(uiState.designs, key = { it.id }) { design ->
                        DesignCatalogCard(
                            design = design,
                            onClick = { onDesignClick(design) },
                        )
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        FilterBottomSheet(
            currentMinPrice = uiState.filter.minPrice,
            currentMaxPrice = uiState.filter.maxPrice,
            currentMaxDays = uiState.filter.maxDays,
            currentSort = uiState.filter.sort,
            onApply = onApplyFilters,
            onClear = onResetFilters,
            onDismiss = { showFilterSheet = false },
        )
    }
}

@Composable
private fun EmptyCatalogPanel(
    title: String,
    body: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String?,
    onSecondaryClick: (() -> Unit)?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.img_empty_catalog),
                contentDescription = title,
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Button(onClick = onPrimaryClick, modifier = Modifier.testTag("empty_primary_action")) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(primaryLabel)
                }
                if (secondaryLabel != null && onSecondaryClick != null) {
                    OutlinedButton(onClick = onSecondaryClick) {
                        Text(secondaryLabel)
                    }
                }
            }
        }
    }
}
