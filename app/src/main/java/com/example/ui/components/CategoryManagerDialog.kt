package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.CatalogPriority
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.HighCardSurface
import com.example.ui.theme.InactivePillGlass
import com.example.ui.theme.MatchGreen
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText

private enum class GroupFilterTab(val label: String) {
    ALL("All"),
    PINNED("Pinned"),
    VISIBLE("Visible"),
    HIDDEN("Hidden")
}

private val GoldAccent = Color(0xFFFFD54F)

@Composable
fun CategoryManagerDialog(
    categoryCounts: Map<String, Int>,
    hiddenCategories: Set<String>,
    pinnedCategories: List<String>,
    onToggleHidden: (String) -> Unit,
    onTogglePinned: (String) -> Unit,
    onMovePinned: (String, Int) -> Unit,
    onShowAll: (List<String>) -> Unit,
    onHideAllExceptPinned: (List<String>) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(GroupFilterTab.ALL) }

    val allCategoriesSorted = remember(categoryCounts, pinnedCategories) {
        val allNames = (categoryCounts.keys + pinnedCategories + hiddenCategories).distinct()
        CatalogPriority.sortCategoriesWithPins(allNames, pinnedCategories)
    }

    val filteredCategories = remember(allCategoriesSorted, searchQuery, activeTab, hiddenCategories, pinnedCategories) {
        val q = searchQuery.trim()
        allCategoriesSorted.filter { name ->
            val matchesQuery = q.isEmpty() || name.contains(q, ignoreCase = true)
            val matchesTab = when (activeTab) {
                GroupFilterTab.ALL -> true
                GroupFilterTab.PINNED -> name in pinnedCategories
                GroupFilterTab.VISIBLE -> name !in hiddenCategories
                GroupFilterTab.HIDDEN -> name in hiddenCategories
            }
            matchesQuery && matchesTab
        }
    }

    val hiddenCount = remember(allCategoriesSorted, hiddenCategories) {
        allCategoriesSorted.count { it in hiddenCategories }
    }
    val visibleCount = (allCategoriesSorted.size - hiddenCount).coerceAtLeast(0)
    val pinnedCount = remember(allCategoriesSorted, pinnedCategories) {
        pinnedCategories.count { it in allCategoriesSorted }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBlack.copy(alpha = 0.84f))
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ElevatedCardSurface,
                border = BorderStroke(1.dp, GlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 740.dp)
                    .fillMaxHeight(0.90f)
                    .testTag("category_manager_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.Tune,
                                contentDescription = null,
                                tint = NetflixCrimson,
                                modifier = Modifier.size(26.dp)
                            )
                            Column {
                                Text(
                                    text = "Manage Categories & Groups",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$visibleCount visible · $hiddenCount hidden · $pinnedCount pinned",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverText
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("category_manager_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close category manager",
                                tint = PureWhite
                            )
                        }
                    }

                    // Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search groups (e.g. Kannada, Sports, Movies)…", color = MutedText) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = SilverText
                            )
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear search",
                                        tint = SilverText
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = ObsidianBlack,
                            unfocusedContainerColor = ObsidianBlack,
                            focusedBorderColor = PureWhite,
                            unfocusedBorderColor = GlassBorder,
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite,
                            cursorColor = NetflixCrimson
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("category_manager_search_input")
                    )

                    // Filter Tabs + Bulk Actions
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(GroupFilterTab.entries) { tab ->
                            val selected = activeTab == tab
                            val countSuffix = when (tab) {
                                GroupFilterTab.ALL -> " (${allCategoriesSorted.size})"
                                GroupFilterTab.PINNED -> " ($pinnedCount)"
                                GroupFilterTab.VISIBLE -> " ($visibleCount)"
                                GroupFilterTab.HIDDEN -> " ($hiddenCount)"
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { activeTab = tab },
                                label = { Text(tab.label + countSuffix) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PureWhite,
                                    selectedLabelColor = ObsidianBlack,
                                    containerColor = InactivePillGlass,
                                    labelColor = SilverText
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = GlassBorder
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onShowAll(allCategoriesSorted) },
                            border = BorderStroke(1.dp, GlassBorder),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("category_manager_show_all_button")
                        ) {
                            Text("Show All", color = PureWhite, style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onHideAllExceptPinned(allCategoriesSorted) },
                            enabled = pinnedCount > 0,
                            border = BorderStroke(1.dp, if (pinnedCount > 0) GoldAccent.copy(alpha = 0.7f) else GlassBorder),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("category_manager_keep_pinned_button")
                        ) {
                            Text(
                                text = "Only Pinned",
                                color = if (pinnedCount > 0) GoldAccent else MutedText,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        OutlinedButton(
                            onClick = onResetAll,
                            border = BorderStroke(1.dp, NetflixCrimson.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("category_manager_reset_button")
                        ) {
                            Text("Reset", color = NetflixCrimson, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    HorizontalDivider(color = GlassBorder)

                    // Category Rows List
                    if (filteredCategories.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No matching categories found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverText
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(
                                items = filteredCategories,
                                key = { "mgr_cat_$it" },
                                contentType = { "category_row" }
                            ) { category ->
                                val isHidden = category in hiddenCategories
                                val pinIdx = pinnedCategories.indexOf(category)
                                val isPinned = pinIdx >= 0
                                val count = categoryCounts[category] ?: 0

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = when {
                                        isPinned -> HighCardSurface
                                        isHidden -> ObsidianBlack.copy(alpha = 0.55f)
                                        else -> ObsidianBlack.copy(alpha = 0.36f)
                                    },
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = when {
                                            isPinned -> GoldAccent.copy(alpha = 0.55f)
                                            isHidden -> GlassBorder.copy(alpha = 0.45f)
                                            else -> GlassBorder
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = CinemaDisplayHelper.cleanCategoryLabel(category),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = if (isPinned) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isHidden) MutedText else PureWhite,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (isPinned) {
                                                    Surface(
                                                        color = GoldAccent.copy(alpha = 0.16f),
                                                        shape = RoundedCornerShape(4.dp)
                                                    ) {
                                                        Text(
                                                            text = "PIN #${pinIdx + 1}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = GoldAccent,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                                if (isHidden) {
                                                    Surface(
                                                        color = NetflixCrimson.copy(alpha = 0.16f),
                                                        shape = RoundedCornerShape(4.dp)
                                                    ) {
                                                        Text(
                                                            text = "HIDDEN",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = NetflixCrimson,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = "$count items",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isHidden) MutedText else SilverText
                                            )
                                        }

                                        // Reorder arrows for pinned categories
                                        if (isPinned && pinnedCategories.size > 1) {
                                            IconButton(
                                                onClick = { onMovePinned(category, -1) },
                                                enabled = pinIdx > 0
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.KeyboardArrowUp,
                                                    contentDescription = "Move $category up",
                                                    tint = if (pinIdx > 0) PureWhite else MutedText.copy(alpha = 0.4f)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onMovePinned(category, +1) },
                                                enabled = pinIdx < pinnedCategories.lastIndex
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                                    contentDescription = "Move $category down",
                                                    tint = if (pinIdx < pinnedCategories.lastIndex) PureWhite else MutedText.copy(alpha = 0.4f)
                                                )
                                            }
                                        }

                                        // Pin to Top button
                                        IconButton(onClick = { onTogglePinned(category) }) {
                                            Icon(
                                                imageVector = StreamFlixIcons.PushPin,
                                                contentDescription = if (isPinned) "Unpin $category" else "Pin $category to top",
                                                tint = if (isPinned) GoldAccent else SilverText
                                            )
                                        }

                                        // Hide / Show Toggle button
                                        IconButton(onClick = { onToggleHidden(category) }) {
                                            Icon(
                                                imageVector = if (isHidden) StreamFlixIcons.VisibilityOff else StreamFlixIcons.Visibility,
                                                contentDescription = if (isHidden) "Show $category" else "Hide $category",
                                                tint = if (isHidden) NetflixCrimson else MatchGreen
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Footer Done CTA
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NetflixCrimson,
                                contentColor = PureWhite
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("category_manager_done_button")
                        ) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Done", style = MaterialTheme.typography.labelLarge)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                    }
                }
            }
        }
    }
}
