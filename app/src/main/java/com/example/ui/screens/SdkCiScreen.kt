package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.BufferSizeOption
import com.example.core.BuildConfigAssets
import com.example.core.FileInspectorUtils
import com.example.core.FormatUtils
import com.example.core.OutputMode
import com.example.core.ThemeMode
import com.example.data.UserPreferences
import com.example.ui.ApkForgeUiState
import com.example.ui.components.EngineBadgeChip
import com.example.ui.components.SectionHeaderRow
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun SdkCiScreen(
    uiState: ApkForgeUiState,
    preferences: UserPreferences,
    onOutputModeChange: (OutputMode) -> Unit,
    onChooseCustomFolder: () -> Unit,
    onBufferSizeChange: (Int) -> Unit,
    onPreserveSubfoldersChange: (Boolean) -> Unit,
    onSmartGroupingChange: (Boolean) -> Unit,
    onUnpackNestedChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val diagnostics = uiState.diagnostics

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Android SDK & GitHub CI",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Streaming engine tuning, storage targets & ready-to-use GitHub build YAML",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Extraction Output Mode Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeaderRow(title = "Output Storage Target")
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            OutputMode.entries.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = preferences.outputMode == mode,
                                    onClick = { onOutputModeChange(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, OutputMode.entries.size),
                                    modifier = Modifier.testTag("output_mode_${mode.name.lowercase()}")
                                ) {
                                    Text(
                                        text = if (mode == OutputMode.APP_VAULT) "Fast Vault" else "Custom Folder",
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Text(
                            text = preferences.outputMode.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onChooseCustomFolder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sdk_choose_folder_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (preferences.customTreeLabel.isNotBlank()) {
                                    "Folder: ${preferences.customTreeLabel}"
                                } else {
                                    "Pick Internal Storage Folder (SAF)"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Streaming Engine Controls
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeaderRow(title = "Large File Engine (10 GB+)")
                        Text(
                            text = "Stream Buffer Size (larger buffers boost speed on huge game OBB/XAPK archives)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BufferSizeOption.entries.forEach { opt ->
                                FilterChip(
                                    selected = preferences.bufferSizeBytes == opt.bytes,
                                    onClick = { onBufferSizeChange(opt.bytes) },
                                    label = { Text(opt.label) }
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        SettingSwitchRow(
                            title = "Smart Game Asset Grouping",
                            subtitle = "Sub-sort vehicles/trucks, UI icons, ABIs, shaders & ending screens",
                            checked = preferences.smartGameGrouping,
                            onCheckedChange = onSmartGroupingChange
                        )
                        SettingSwitchRow(
                            title = "Preserve Original Subfolders",
                            subtitle = "Keep internal res/ and assets/ paths inside each category folder",
                            checked = preferences.preserveSubfolders,
                            onCheckedChange = onPreserveSubfoldersChange
                        )
                        SettingSwitchRow(
                            title = "Auto-Unpack Nested APK / OBB",
                            subtitle = "Automatically extract inner APKs & OBB packs inside XAPK/APKS bundles",
                            checked = preferences.unpackNestedArchives,
                            onCheckedChange = onUnpackNestedChange
                        )
                    }
                }
            }

            // Theme Mode
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeaderRow(title = "Appearance")
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = preferences.themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size)
                                ) {
                                    Text(mode.label)
                                }
                            }
                        }
                    }
                }
            }

            // Real Device Android SDK Diagnostics
            if (diagnostics != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Android,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "Device & Android SDK Status",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            DiagRow("Device", diagnostics.deviceModel)
                            DiagRow("Android Version", "Android ${diagnostics.androidVersion} (API ${diagnostics.sdkInt})")
                            DiagRow("Supported ABIs", diagnostics.supportedAbis)
                            DiagRow("App Heap Limit", "${diagnostics.maxHeapMb} MB (Streaming uses < 4 MB)")
                            DiagRow(
                                "Internal Storage",
                                "${FormatUtils.formatBytes(diagnostics.totalStorage.freeBytes)} free / ${FormatUtils.formatBytes(diagnostics.totalStorage.totalBytes)}"
                            )
                            DiagRow("Package ID", diagnostics.packageName)
                            DiagRow("Build SDK Config", "Compile/Target API 37 • Min API 24 • AGP 9.1.1")
                        }
                    }
                }
            }

            // GitHub Actions Build YAML Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "GitHub Build YAML",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            EngineBadgeChip(label = "INCLUDED IN REPO", accent = MaterialTheme.colorScheme.tertiary)
                        }
                        Text(
                            text = "Saved at .github/workflows/android-build.yml — automatically sets up JDK 21, accepts Android SDK licenses, installs the detected compileSdk platform, creates debug.keystore if missing, and builds the APK cleanly.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 180.dp, max = 280.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = BuildConfigAssets.GITHUB_BUILD_YAML,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(
                                        ClipData.newPlainText(
                                            "android-build.yml",
                                            BuildConfigAssets.GITHUB_BUILD_YAML
                                        )
                                    )
                                    onShowMessage("Copied android-build.yml to clipboard!")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("copy_yaml_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copy YAML")
                            }
                            OutlinedButton(
                                onClick = {
                                    FileInspectorUtils.shareTextAsFile(
                                        context = context,
                                        fileName = "android-build.yml",
                                        content = BuildConfigAssets.GITHUB_BUILD_YAML,
                                        mimeType = "text/yaml"
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("share_yaml_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export YAML")
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
