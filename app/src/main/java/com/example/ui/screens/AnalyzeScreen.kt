package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Games
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AssetCategory
import com.example.core.FormatUtils
import com.example.ui.ApkForgeUiState
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.EngineBadgeChip
import com.example.ui.components.LiveProgressBanner
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatMetricBox
import com.example.ui.components.categoryAccentColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyzeScreen(
    uiState: ApkForgeUiState,
    onSelectArchive: () -> Unit,
    onToggleCategory: (AssetCategory) -> Unit,
    onSelectAllCategories: () -> Unit,
    onClearCategories: () -> Unit,
    onExtractSelected: () -> Unit,
    onSearchChange: (String) -> Unit,
    onFilterCategory: (AssetCategory?) -> Unit,
    onCancelJob: () -> Unit,
    onDismissProgress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val analysis = uiState.analysis
    if (analysis == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderZip,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                }
                Text(
                    text = "No Archive Loaded Yet",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Select an APK, XAPK, APKS, OBB, or ZIP game package to inspect its engine, ABIs, graphics, animations, vehicles, shaders, HTML/JS, and C++ libraries before extracting.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                LiveProgressBanner(
                    progress = uiState.progress,
                    isExportingToSaf = uiState.isExportingToSaf,
                    exportStatusText = uiState.exportStatusText,
                    onCancel = onCancelJob,
                    onDismiss = onDismissProgress
                )
                Button(
                    onClick = onSelectArchive,
                    enabled = !uiState.isBusy,
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("analyze_pick_apk_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Select APK / Game Archive")
                }
            }
        }
        return
    }

    val filteredEntries = remember(analysis, uiState.analyzerSearchQuery, uiState.analyzerCategoryFilter) {
        val q = uiState.analyzerSearchQuery.trim().lowercase()
        analysis.entryPreviews.filter { entry ->
            (uiState.analyzerCategoryFilter == null || entry.category == uiState.analyzerCategoryFilter) &&
                (q.isEmpty() || entry.path.lowercase().contains(q) || entry.tags.any { it.lowercase().contains(q) })
        }.take(120)
    }

    val nonEmptySummaries = remember(analysis) {
        AssetCategory.entries
            .mapNotNull { analysis.categorySummaries[it] }
            .filter { it.fileCount > 0 }
            .sortedByDescending { it.totalUncompressedBytes.takeIf { b -> b > 0L } ?: it.fileCount.toLong() }
    }

    val maxCategoryBytes = remember(nonEmptySummaries) {
        nonEmptySummaries.maxOfOrNull { it.totalUncompressedBytes }?.coerceAtLeast(1L) ?: 1L
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = analysis.fileName,
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Scanned in ${analysis.analysisDurationMs} ms" +
                                if (analysis.isZip64OrHuge) " • Huge Zip64 Stream Mode" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onSelectArchive,
                        enabled = !uiState.isBusy,
                        modifier = Modifier.testTag("change_apk_button")
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = "Pick another APK")
                    }
                }
            }

            item {
                LiveProgressBanner(
                    progress = uiState.progress,
                    isExportingToSaf = uiState.isExportingToSaf,
                    exportStatusText = uiState.exportStatusText,
                    onCancel = onCancelJob,
                    onDismiss = onDismissProgress
                )
            }

            // Detected Engine Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            MaterialTheme.shapes.medium
                        ),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Games,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = analysis.detectedEngine,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatMetricBox(
                                label = "Archive Size",
                                value = FormatUtils.formatBytes(analysis.archiveSizeBytes),
                                modifier = Modifier.weight(1f)
                            )
                            StatMetricBox(
                                label = "Total Files",
                                value = "${analysis.totalEntries}",
                                accent = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f)
                            )
                            StatMetricBox(
                                label = "Unpacked Est.",
                                value = if (analysis.estimatedSizeKnown) {
                                    FormatUtils.formatBytes(analysis.totalUncompressedBytes)
                                } else "~" + FormatUtils.formatBytes(analysis.archiveSizeBytes),
                                accent = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (analysis.detectedAbis.isNotEmpty() || analysis.nestedArchives.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                analysis.detectedAbis.forEach { abi ->
                                    EngineBadgeChip(label = abi, accent = MaterialTheme.colorScheme.error)
                                }
                                if (analysis.nestedArchives.isNotEmpty()) {
                                    EngineBadgeChip(
                                        label = "${analysis.nestedArchives.size} Nested APK/OBB",
                                        accent = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Detected Game Asset Keyword Tags
            if (analysis.tagCounts.isNotEmpty()) {
                item {
                    SectionHeaderRow(title = "Detected Game Elements")
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        analysis.tagCounts.forEach { (tag, count) ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Text(
                                    text = "$tag ($count)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Primary Extract CTA Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${uiState.selectedCategories.size} folders selected",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${uiState.selectedEstimatedFiles} files • ${FormatUtils.formatBytes(uiState.selectedEstimatedBytes)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = onExtractSelected,
                            enabled = !uiState.isBusy && uiState.selectedCategories.isNotEmpty(),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("extract_selected_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Extract", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // Category Breakdown Header + Select/Clear
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Categories to Extract",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Row {
                        TextButton(onClick = onSelectAllCategories) { Text("All") }
                        TextButton(onClick = onClearCategories) { Text("None") }
                    }
                }
            }

            items(nonEmptySummaries, key = { it.category.name }) { summary ->
                val isChecked = summary.category in uiState.selectedCategories
                val accent = categoryAccentColor(summary.category)
                val fraction = (summary.totalUncompressedBytes.toFloat() / maxCategoryBytes.toFloat()).coerceIn(0.03f, 1f)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onToggleCategory(summary.category) }
                        .border(
                            width = if (isChecked) 1.5.dp else 1.dp,
                            color = if (isChecked) accent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
                            shape = MaterialTheme.shapes.medium
                        ),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CategoryIconBadge(category = summary.category, sizeDp = 42)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = summary.category.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${summary.category.folderName}/ • ${summary.fileCount} files • ${FormatUtils.formatBytes(summary.totalUncompressedBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = if (isChecked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (isChecked) "Selected" else "Not selected",
                                tint = if (isChecked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = accent,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round
                        )
                        if (summary.sampleFiles.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Samples: " + summary.sampleFiles.take(4).joinToString(", "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Pre-extraction searchable entry list
            item {
                Spacer(Modifier.height(6.dp))
                SectionHeaderRow(
                    title = "Preview Entries Inside Archive",
                    trailing = if (analysis.hasMoreEntries) "First 1,500" else "${analysis.totalEntries} total"
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = uiState.analyzerSearchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("analyzer_search_input"),
                    placeholder = { Text("Search truck, color, anim, .so, .html, .js…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.analyzerSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = uiState.analyzerCategoryFilter == null,
                        onClick = { onFilterCategory(null) },
                        label = { Text("All") }
                    )
                    nonEmptySummaries.forEach { s ->
                        FilterChip(
                            selected = uiState.analyzerCategoryFilter == s.category,
                            onClick = { onFilterCategory(s.category) },
                            label = { Text(s.category.shortLabel) }
                        )
                    }
                }
            }

            items(filteredEntries, key = { it.path }) { entry ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CategoryIconBadge(category = entry.category, sizeDp = 32)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.fileName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = entry.path,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (entry.sizeBytes > 0L) {
                            Text(
                                text = FormatUtils.formatBytes(entry.sizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
