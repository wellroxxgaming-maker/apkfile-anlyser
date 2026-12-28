package com.example.ui.screens

import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.ExtractedFileItem
import com.example.core.FileInspectorUtils
import com.example.core.FilePreviewContent
import com.example.core.FormatUtils
import com.example.core.PreviewKind
import com.example.data.ExtractionRecord
import com.example.ui.ApkForgeUiState
import com.example.ui.BrowserState
import com.example.ui.components.EngineBadgeChip
import com.example.ui.components.LiveProgressBanner
import com.example.ui.theme.JetBrainsMonoFamily
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VaultScreen(
    uiState: ApkForgeUiState,
    records: List<ExtractionRecord>,
    onSearchChange: (String) -> Unit,
    onOpenRecord: (ExtractionRecord) -> Unit,
    onExportRecord: (ExtractionRecord) -> Unit,
    onDeleteRecord: (ExtractionRecord, Boolean) -> Unit,
    onNavigateIntoFolder: (File) -> Unit,
    onNavigateUpFolder: () -> Unit,
    onCloseBrowser: () -> Unit,
    onBrowserSearchChange: (String) -> Unit,
    onOpenFilePreview: (File) -> Unit,
    onCloseFilePreview: () -> Unit,
    onPickNewApk: () -> Unit,
    onCancelJob: () -> Unit,
    onDismissProgress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val browser = uiState.browser
    if (browser != null) {
        BackHandler {
            onNavigateUpFolder()
        }
        ExtractedBrowserView(
            browser = browser,
            onBack = onNavigateUpFolder,
            onClose = onCloseBrowser,
            onSearchChange = onBrowserSearchChange,
            onOpenFolder = onNavigateIntoFolder,
            onOpenFile = onOpenFilePreview,
            onClosePreview = onCloseFilePreview,
            modifier = modifier
        )
        return
    }

    var recordToDelete by remember { mutableStateOf<ExtractionRecord?>(null) }

    val filtered = remember(records, uiState.vaultSearchQuery) {
        val q = uiState.vaultSearchQuery.trim().lowercase(Locale.US)
        if (q.isEmpty()) records
        else records.filter {
            it.archiveName.lowercase(Locale.US).contains(q) ||
                it.detectedEngine.lowercase(Locale.US).contains(q) ||
                it.outputFolderName.lowercase(Locale.US).contains(q)
        }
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
                Column {
                    Text(
                        text = "Extracted Vault",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Browse separated folders, inspect code/images/colors & export to internal storage",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

            if (records.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val previewPainter = if (LocalInspectionMode.current) {
                                painterResource(R.drawable.img_empty_vault_1798472243161)
                            } else null

                            AsyncImage(
                                model = R.drawable.img_empty_vault_1798472243161,
                                contentDescription = stringResource(R.string.cd_empty_vault),
                                placeholder = previewPainter,
                                error = previewPainter,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 2.6f)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "Your Vault Is Empty",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Extract an APK, XAPK, or OBB archive to browse organized images, 3D vehicles, HTML/JS, C++ libs, animations, and hex color palettes here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = onPickNewApk,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("vault_pick_apk_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Select APK to Extract")
                            }
                        }
                    }
                }
            } else {
                item {
                    OutlinedTextField(
                        value = uiState.vaultSearchQuery,
                        onValueChange = onSearchChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_search_input"),
                        placeholder = { Text("Filter extracted games & apps…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (uiState.vaultSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                items(filtered, key = { it.id }) { record ->
                    VaultRecordCard(
                        record = record,
                        isBusy = uiState.isBusy,
                        onOpen = { onOpenRecord(record) },
                        onExport = { onExportRecord(record) },
                        onDelete = { recordToDelete = record }
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    recordToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { recordToDelete = null },
            title = { Text("Remove Extracted Project?") },
            text = {
                Text(
                    if (target.isSafOutput) {
                        "Remove \"${target.archiveName}\" from history? Files stored in your custom folder remain untouched."
                    } else {
                        "Delete \"${target.archiveName}\" from Vault history and free ${FormatUtils.formatBytes(target.bytesWritten)} from internal storage?"
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteRecord(target, true)
                        recordToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (target.isSafOutput) "Remove" else "Delete Files")
                }
            },
            dismissButton = {
                TextButton(onClick = { recordToDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun VaultRecordCard(
    record: ExtractionRecord,
    isBusy: Boolean,
    onOpen: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val dateLabel = remember(record.timestampMs) {
        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(record.timestampMs))
    }
    val colors = remember(record.colorsCsv) {
        record.colorsCsv.split(',').filter { it.startsWith("#") }.take(10)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.archiveName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    EngineBadgeChip(
                        label = record.detectedEngine,
                        accent = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_record_${record.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete record",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "${record.filesExtracted} files • ${FormatUtils.formatBytes(record.bytesWritten)} • ${FormatUtils.formatDuration(record.durationMs / 1000L)} • $dateLabel",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = record.outputPath,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (colors.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Palette:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    colors.forEach { hex ->
                        val parsed = runCatching { Color(AndroidColor.parseColor(hex)) }.getOrNull()
                        if (parsed != null) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(parsed)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpen,
                    enabled = !record.isSafOutput,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("browse_record_${record.id}"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (record.isSafOutput) "In Custom Folder" else "Browse Files")
                }
                if (!record.isSafOutput) {
                    OutlinedButton(
                        onClick = onExport,
                        enabled = !isBusy,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("export_record_${record.id}"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.DriveFileMove, contentDescription = "Export to storage", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export")
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtractedBrowserView(
    browser: BrowserState,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenFolder: (File) -> Unit,
    onOpenFile: (File) -> Unit,
    onClosePreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val preview = browser.preview

    if (preview != null) {
        FilePreviewScreen(
            preview = preview,
            onBack = onClosePreview,
            onShare = { FileInspectorUtils.shareFile(context, preview.file) },
            modifier = modifier
        )
        return
    }

    val filteredItems = remember(browser.items, browser.searchQuery) {
        val q = browser.searchQuery.trim().lowercase(Locale.US)
        if (q.isEmpty()) browser.items
        else browser.items.filter { it.file.name.lowercase(Locale.US).contains(q) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("browser_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = browser.record.archiveName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (browser.relativeBreadcrumbs.isBlank()) "Root Extracted Folders"
                    else "/${browser.relativeBreadcrumbs}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.testTag("browser_close_button")) {
                Icon(Icons.Rounded.Close, contentDescription = "Close browser")
            }
        }

        if (browser.colors.isNotEmpty() && !browser.canNavigateUp) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                browser.colors.take(24).forEach { hex ->
                    val color = runCatching { Color(AndroidColor.parseColor(hex)) }.getOrNull()
                    if (color != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                )
                                Text(
                                    text = hex,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = browser.searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search inside current folder…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp)
        )
        Spacer(Modifier.height(10.dp))

        if (browser.isLoading || browser.isLoadingPreview) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (filteredItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No matching files in this folder.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filteredItems, key = { it.file.absolutePath }) { item ->
                    BrowserItemRow(
                        item = item,
                        onClick = {
                            if (item.isDirectory) onOpenFolder(item.file) else onOpenFile(item.file)
                        },
                        onShare = {
                            if (!item.isDirectory) FileInspectorUtils.shareFile(context, item.file)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun BrowserItemRow(
    item: ExtractedFileItem,
    onClick: () -> Unit,
    onShare: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val icon = when {
                item.isDirectory -> Icons.Rounded.Folder
                item.kind == PreviewKind.IMAGE -> Icons.Rounded.Image
                item.kind == PreviewKind.CODE_TEXT -> Icons.Rounded.Code
                else -> Icons.AutoMirrored.Rounded.InsertDriveFile
            }
            val tint = when {
                item.isDirectory -> MaterialTheme.colorScheme.secondary
                item.kind == PreviewKind.IMAGE -> MaterialTheme.colorScheme.primary
                item.kind == PreviewKind.CODE_TEXT -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.file.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.isDirectory) "${item.childCount} items"
                    else FormatUtils.formatBytes(item.sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!item.isDirectory) {
                IconButton(onClick = onShare) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share ${item.file.name}",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun FilePreviewScreen(
    preview: FilePreviewContent,
    onBack: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("preview_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = preview.file.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${FormatUtils.formatBytes(preview.file.length())} • ${preview.kind.name.replace('_', ' ')}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onShare, modifier = Modifier.testTag("preview_share_button")) {
                Icon(Icons.Rounded.Share, contentDescription = "Share file")
            }
        }
        Spacer(Modifier.height(10.dp))

        when (preview.kind) {
            PreviewKind.IMAGE -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = preview.file,
                        contentDescription = preview.file.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    )
                }
            }
            PreviewKind.CODE_TEXT, PreviewKind.HEX_BINARY -> {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        if (preview.truncated) {
                            Text(
                                text = if (preview.kind == PreviewKind.HEX_BINARY) "Showing first 1 KB binary hex header"
                                else "Preview truncated to first 128 KB (share file to open full contents)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = preview.textContent,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
