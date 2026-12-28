package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AssetCategory
import com.example.core.ExtractionPhase
import com.example.core.ExtractionProgress
import com.example.core.FormatUtils
import com.example.ui.theme.CatAmber
import com.example.ui.theme.CatCyan
import com.example.ui.theme.CatEmerald
import com.example.ui.theme.CatIndigo
import com.example.ui.theme.CatMuted
import com.example.ui.theme.CatOrange
import com.example.ui.theme.CatRed
import com.example.ui.theme.CatRose
import com.example.ui.theme.CatSky
import com.example.ui.theme.CatSlate
import com.example.ui.theme.CatTeal
import com.example.ui.theme.CatViolet

fun categoryAccentColor(category: AssetCategory): Color = when (category) {
    AssetCategory.GRAPHICS_IMAGES -> CatCyan
    AssetCategory.ANIMATIONS -> CatViolet
    AssetCategory.VEHICLES_3D_MODELS -> CatAmber
    AssetCategory.COLORS_SHADERS -> CatRose
    AssetCategory.WEB_ASSETS -> CatSky
    AssetCategory.NATIVE_CPP -> CatRed
    AssetCategory.APP_CODE_SCRIPTS -> CatEmerald
    AssetCategory.AUDIO_VIDEO -> CatOrange
    AssetCategory.FONTS -> CatIndigo
    AssetCategory.CONFIGS_DATA -> CatTeal
    AssetCategory.APK_CORE -> CatSlate
    AssetCategory.OTHER -> CatMuted
}

fun categoryIcon(category: AssetCategory): ImageVector = when (category) {
    AssetCategory.GRAPHICS_IMAGES -> Icons.Rounded.Image
    AssetCategory.ANIMATIONS -> Icons.Rounded.Animation
    AssetCategory.VEHICLES_3D_MODELS -> Icons.Rounded.DirectionsCar
    AssetCategory.COLORS_SHADERS -> Icons.Rounded.Palette
    AssetCategory.WEB_ASSETS -> Icons.Rounded.Language
    AssetCategory.NATIVE_CPP -> Icons.Rounded.Memory
    AssetCategory.APP_CODE_SCRIPTS -> Icons.Rounded.Code
    AssetCategory.AUDIO_VIDEO -> Icons.Rounded.GraphicEq
    AssetCategory.FONTS -> Icons.Rounded.FontDownload
    AssetCategory.CONFIGS_DATA -> Icons.Rounded.DataObject
    AssetCategory.APK_CORE -> Icons.Rounded.FolderZip
    AssetCategory.OTHER -> Icons.Rounded.InsertDriveFile
}

@Composable
fun CategoryIconBadge(
    category: AssetCategory,
    modifier: Modifier = Modifier,
    sizeDp: Int = 40
) {
    val accent = categoryAccentColor(category)
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = categoryIcon(category),
            contentDescription = category.displayName,
            tint = accent,
            modifier = Modifier.size((sizeDp * 0.54f).dp)
        )
    }
}

@Composable
fun EngineBadgeChip(
    label: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LiveProgressBanner(
    progress: ExtractionProgress,
    isExportingToSaf: Boolean,
    exportStatusText: String,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val show = progress.phase != ExtractionPhase.IDLE || isExportingToSaf
    AnimatedVisibility(
        visible = show,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val isActive = isExportingToSaf || progress.phase in setOf(
            ExtractionPhase.ANALYZING,
            ExtractionPhase.PREPARING,
            ExtractionPhase.EXTRACTING,
            ExtractionPhase.UNPACKING_NESTED,
            ExtractionPhase.WRITING_REPORT
        )
        val isError = progress.phase == ExtractionPhase.ERROR
        val accent = when {
            isError -> MaterialTheme.colorScheme.error
            progress.phase == ExtractionPhase.COMPLETED -> MaterialTheme.colorScheme.tertiary
            progress.phase == ExtractionPhase.CANCELLED -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.primary
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, accent.copy(alpha = 0.45f), MaterialTheme.shapes.medium),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = MaterialTheme.shapes.medium
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            isExportingToSaf -> "Exporting to Storage…"
                            progress.phase == ExtractionPhase.ANALYZING -> "Analyzing Archive Structure…"
                            progress.phase == ExtractionPhase.PREPARING -> "Preparing Category Folders…"
                            progress.phase == ExtractionPhase.EXTRACTING -> "Extracting & Sorting Files…"
                            progress.phase == ExtractionPhase.UNPACKING_NESTED -> "Unpacking Nested APK / OBB…"
                            progress.phase == ExtractionPhase.WRITING_REPORT -> "Generating Extraction Report…"
                            progress.phase == ExtractionPhase.COMPLETED -> "Extraction Complete"
                            progress.phase == ExtractionPhase.CANCELLED -> "Operation Cancelled"
                            else -> "Operation Failed"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = accent,
                        modifier = Modifier.weight(1f)
                    )
                    if (isActive) {
                        TextButton(
                            onClick = onCancel,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag("cancel_operation_button")
                        ) {
                            Text("Cancel")
                        }
                    } else {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("dismiss_progress_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                val subtitle = when {
                    isExportingToSaf -> exportStatusText
                    isError -> progress.errorMessage ?: "Unknown error"
                    progress.phase == ExtractionPhase.COMPLETED -> "All selected folders are ready in your Vault / internal storage."
                    progress.currentEntry.isNotBlank() -> progress.currentEntry
                    else -> "Streaming safely with low RAM footprint…"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (isActive) {
                    Spacer(Modifier.height(10.dp))
                    if (progress.progressFraction > 0f && !isExportingToSaf && progress.phase != ExtractionPhase.ANALYZING) {
                        LinearProgressIndicator(
                            progress = { progress.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = accent,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = accent,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round
                        )
                    }

                    if (!isExportingToSaf) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${progress.filesProcessed} files" +
                                    if (progress.totalFilesEstimate > 0) " / ${progress.totalFilesEstimate}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = FormatUtils.formatBytes(progress.bytesProcessed) +
                                    if (progress.speedBytesPerSec > 0.0) " • ${FormatUtils.formatSpeed(progress.speedBytesPerSec)}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                            Text(
                                text = if (progress.etaSeconds > 0L) "ETA ${FormatUtils.formatDuration(progress.etaSeconds)}"
                                else FormatUtils.formatDuration(progress.elapsedSeconds),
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

@Composable
fun StatMetricBox(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SectionHeaderRow(
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (!trailing.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
