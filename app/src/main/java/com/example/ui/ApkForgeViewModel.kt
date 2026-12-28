package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ArchiveAnalysis
import com.example.core.AssetCategory
import com.example.core.BuildConfigAssets
import com.example.core.DeviceDiagnostics
import com.example.core.ExtractedFileItem
import com.example.core.ExtractionConfig
import com.example.core.ExtractionPhase
import com.example.core.ExtractionProgress
import com.example.core.ExtractionResult
import com.example.core.FileInspectorUtils
import com.example.core.FilePreviewContent
import com.example.core.FormatUtils
import com.example.core.OutputMode
import com.example.core.StorageInfo
import com.example.core.StreamingApkEngine
import com.example.core.ThemeMode
import com.example.data.ApkForgeDatabase
import com.example.data.ExtractionHistoryRepository
import com.example.data.ExtractionRecord
import com.example.data.PreferencesRepository
import com.example.data.UserPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

enum class AppTab {
    FORGE,
    ANALYZE,
    VAULT,
    SDK_CI
}

data class BrowserState(
    val record: ExtractionRecord,
    val rootDir: File,
    val currentDir: File,
    val items: List<ExtractedFileItem> = emptyList(),
    val isLoading: Boolean = false,
    val colors: List<String> = emptyList(),
    val searchQuery: String = "",
    val preview: FilePreviewContent? = null,
    val isLoadingPreview: Boolean = false
) {
    val canNavigateUp: Boolean
        get() = currentDir.absolutePath != rootDir.absolutePath

    val relativeBreadcrumbs: String
        get() {
            val baseLen = rootDir.absolutePath.length
            return if (currentDir.absolutePath.length > baseLen) {
                currentDir.absolutePath.drop(baseLen).trimStart('/')
            } else ""
        }
}

data class ApkForgeUiState(
    val selectedTab: AppTab = AppTab.FORGE,
    val storageInfo: StorageInfo = StorageInfo(0L, 0L, 0L, "Internal Storage"),
    val diagnostics: DeviceDiagnostics? = null,
    val analysis: ArchiveAnalysis? = null,
    val selectedCategories: Set<AssetCategory> = AssetCategory.entries.toSet(),
    val progress: ExtractionProgress = ExtractionProgress(),
    val lastResult: ExtractionResult? = null,
    val isExportingToSaf: Boolean = false,
    val exportStatusText: String = "",
    val analyzerSearchQuery: String = "",
    val analyzerCategoryFilter: AssetCategory? = null,
    val vaultSearchQuery: String = "",
    val browser: BrowserState? = null
) {
    val isBusy: Boolean
        get() = progress.phase == ExtractionPhase.ANALYZING ||
            progress.phase == ExtractionPhase.PREPARING ||
            progress.phase == ExtractionPhase.EXTRACTING ||
            progress.phase == ExtractionPhase.UNPACKING_NESTED ||
            progress.phase == ExtractionPhase.WRITING_REPORT ||
            isExportingToSaf

    val selectedEstimatedBytes: Long
        get() = analysis?.categorySummaries
            ?.filterKeys { it in selectedCategories }
            ?.values
            ?.sumOf { it.totalUncompressedBytes } ?: 0L

    val selectedEstimatedFiles: Int
        get() = analysis?.categorySummaries
            ?.filterKeys { it in selectedCategories }
            ?.values
            ?.sumOf { it.fileCount } ?: 0
}

class ApkForgeViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val engine = StreamingApkEngine(appContext)
    private val prefsRepo = PreferencesRepository(appContext)
    private val historyRepo = ExtractionHistoryRepository(
        ApkForgeDatabase.getInstance(appContext).extractionRecordDao()
    )

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences()
    )

    val historyRecords: StateFlow<List<ExtractionRecord>> = historyRepo.records.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _uiState = MutableStateFlow(
        ApkForgeUiState(
            storageInfo = FormatUtils.queryStorageInfo(appContext),
            diagnostics = BuildConfigAssets.collectDiagnostics(appContext)
        )
    )
    val uiState: StateFlow<ApkForgeUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var activeJob: Job? = null

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        if (tab == AppTab.FORGE || tab == AppTab.SDK_CI) {
            refreshDiagnostics()
        }
    }

    fun refreshDiagnostics() {
        _uiState.update {
            it.copy(
                storageInfo = FormatUtils.queryStorageInfo(appContext),
                diagnostics = BuildConfigAssets.collectDiagnostics(appContext)
            )
        }
    }

    fun onArchiveSelected(uri: Uri) {
        // Persist read permission safely if provider supports it
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    lastResult = null,
                    progress = ExtractionProgress(
                        phase = ExtractionPhase.ANALYZING,
                        currentEntry = FormatUtils.queryUriDisplayName(appContext, uri)
                    )
                )
            }
            try {
                val result = engine.analyzeArchive(uri) { progress ->
                    _uiState.update { it.copy(progress = progress) }
                }
                val nonEmptyCats = result.categorySummaries
                    .filter { it.value.fileCount > 0 }
                    .keys
                    .ifEmpty { AssetCategory.entries.toSet() }

                _uiState.update {
                    it.copy(
                        analysis = result,
                        selectedCategories = nonEmptyCats,
                        selectedTab = AppTab.ANALYZE,
                        analyzerCategoryFilter = null,
                        analyzerSearchQuery = "",
                        progress = ExtractionProgress(phase = ExtractionPhase.IDLE),
                        storageInfo = FormatUtils.queryStorageInfo(appContext)
                    )
                }
                _messages.tryEmit("Analyzed ${result.totalEntries} files • ${result.detectedEngine}")
            } catch (ce: CancellationException) {
                _uiState.update {
                    it.copy(progress = ExtractionProgress(phase = ExtractionPhase.CANCELLED))
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        progress = ExtractionProgress(
                            phase = ExtractionPhase.ERROR,
                            errorMessage = t.message ?: "Failed to analyze archive."
                        )
                    )
                }
                _messages.tryEmit(t.message ?: "Archive analysis failed.")
            }
        }
    }

    fun startExtraction(extractAll: Boolean = false) {
        val analysis = _uiState.value.analysis ?: run {
            _messages.tryEmit("Select an APK or game archive first.")
            return
        }
        val prefs = preferences.value
        val categories = if (extractAll) {
            AssetCategory.entries.toSet()
        } else {
            _uiState.value.selectedCategories.ifEmpty {
                _messages.tryEmit("Select at least one category folder to extract.")
                return
            }
        }

        if (prefs.outputMode == OutputMode.CUSTOM_SAF && prefs.customTreeUriString.isNullOrBlank()) {
            _messages.tryEmit("Please choose an internal storage folder first, or switch to Fast Internal Vault.")
            return
        }

        val storage = FormatUtils.queryStorageInfo(appContext)
        val needed = if (extractAll) analysis.totalUncompressedBytes else _uiState.value.selectedEstimatedBytes
        if (needed > 0L && storage.freeBytes > 0L && needed > storage.freeBytes) {
            _messages.tryEmit("Low storage: need ~${FormatUtils.formatBytes(needed)}, only ${FormatUtils.formatBytes(storage.freeBytes)} free.")
            return
        }

        val config = ExtractionConfig(
            selectedCategories = categories,
            preserveSubfolders = prefs.preserveSubfolders,
            smartGameGrouping = prefs.smartGameGrouping,
            unpackNestedArchives = prefs.unpackNestedArchives,
            bufferSizeBytes = prefs.bufferSizeBytes,
            outputMode = prefs.outputMode,
            customTreeUri = prefs.customTreeUriString?.let { Uri.parse(it) },
            customTreeLabel = prefs.customTreeLabel
        )

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    lastResult = null,
                    progress = ExtractionProgress(
                        phase = ExtractionPhase.PREPARING,
                        totalFilesEstimate = analysis.totalEntries,
                        totalBytesEstimate = analysis.totalUncompressedBytes
                    )
                )
            }
            try {
                val res = engine.extractArchive(analysis, config) { p ->
                    _uiState.update { it.copy(progress = p) }
                }
                val summaryJson = JSONObject().apply {
                    res.categoryCounts.forEach { (cat, count) ->
                        put(cat.folderName, JSONObject().apply {
                            put("files", count)
                            put("bytes", res.categoryBytes[cat] ?: 0L)
                        })
                    }
                }.toString()

                historyRepo.save(
                    ExtractionRecord(
                        archiveName = res.archiveName,
                        outputFolderName = res.outputFolderName,
                        outputPath = res.outputPathDisplay,
                        isSafOutput = res.isSafOutput,
                        outputRootUri = res.outputRootUriString,
                        detectedEngine = res.detectedEngine,
                        filesExtracted = res.filesExtracted,
                        skippedFiles = res.skippedFiles,
                        bytesWritten = res.bytesWritten,
                        durationMs = res.durationMs,
                        categorySummaryJson = summaryJson,
                        colorsCsv = res.extractedColors.joinToString(",")
                    )
                )

                _uiState.update {
                    it.copy(
                        lastResult = res,
                        progress = ExtractionProgress(phase = ExtractionPhase.COMPLETED),
                        storageInfo = FormatUtils.queryStorageInfo(appContext)
                    )
                }
                _messages.tryEmit("Extracted ${res.filesExtracted} files (${FormatUtils.formatBytes(res.bytesWritten)})!")
            } catch (ce: CancellationException) {
                _uiState.update {
                    it.copy(progress = ExtractionProgress(phase = ExtractionPhase.CANCELLED))
                }
                _messages.tryEmit("Extraction cancelled.")
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        progress = ExtractionProgress(
                            phase = ExtractionPhase.ERROR,
                            errorMessage = t.message ?: "Extraction failed."
                        )
                    )
                }
                _messages.tryEmit(t.message ?: "Extraction failed.")
            }
        }
    }

    fun cancelActiveJob() {
        activeJob?.cancel()
        activeJob = null
    }

    fun clearProgressBanner() {
        _uiState.update { it.copy(progress = ExtractionProgress(phase = ExtractionPhase.IDLE)) }
    }

    fun toggleCategory(category: AssetCategory) {
        _uiState.update { state ->
            val next = state.selectedCategories.toMutableSet()
            if (!next.add(category)) next.remove(category)
            state.copy(selectedCategories = next)
        }
    }

    fun selectAllNonEmptyCategories() {
        val analysis = _uiState.value.analysis ?: return
        val nonEmpty = analysis.categorySummaries.filter { it.value.fileCount > 0 }.keys
        _uiState.update { it.copy(selectedCategories = nonEmpty.ifEmpty { AssetCategory.entries.toSet() }) }
    }

    fun clearCategorySelection() {
        _uiState.update { it.copy(selectedCategories = emptySet()) }
    }

    fun updateAnalyzerSearch(query: String) {
        _uiState.update { it.copy(analyzerSearchQuery = query) }
    }

    fun updateAnalyzerCategoryFilter(category: AssetCategory?) {
        _uiState.update {
            it.copy(analyzerCategoryFilter = if (it.analyzerCategoryFilter == category) null else category)
        }
    }

    fun updateVaultSearch(query: String) {
        _uiState.update { it.copy(vaultSearchQuery = query) }
    }

    // --- Preferences ---
    fun setOutputMode(mode: OutputMode) {
        viewModelScope.launch { prefsRepo.setOutputMode(mode) }
    }

    fun onCustomOutputFolderSelected(uri: Uri) {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            appContext.contentResolver.takePersistableUriPermission(uri, flags)
        }
        val label = uri.lastPathSegment?.substringAfterLast(':')?.ifBlank { "Selected Folder" } ?: "Selected Folder"
        viewModelScope.launch {
            prefsRepo.setCustomTree(uri, label)
            _messages.tryEmit("Output folder set to: $label")
        }
    }

    fun setBufferSize(bytes: Int) {
        viewModelScope.launch { prefsRepo.setBufferSize(bytes) }
    }

    fun setPreserveSubfolders(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setPreserveSubfolders(enabled) }
    }

    fun setSmartGameGrouping(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setSmartGameGrouping(enabled) }
    }

    fun setUnpackNestedArchives(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setUnpackNestedArchives(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    // --- Vault Browser & Export ---
    fun openRecordInBrowser(record: ExtractionRecord) {
        if (record.isSafOutput) {
            _messages.tryEmit("Saved directly to your custom storage folder: ${record.outputPath}")
            return
        }
        val dir = File(record.outputPath)
        if (!dir.exists() || !dir.isDirectory) {
            _messages.tryEmit("Extracted folder was moved or deleted from device storage.")
            return
        }
        val colors = record.colorsCsv.split(',').filter { it.isNotBlank() }
        val state = BrowserState(
            record = record,
            rootDir = dir,
            currentDir = dir,
            isLoading = true,
            colors = colors
        )
        _uiState.update { it.copy(selectedTab = AppTab.VAULT, browser = state) }
        loadDirectoryItems(dir, dir)
    }

    fun navigateIntoFolder(folder: File) {
        val b = _uiState.value.browser ?: return
        _uiState.update { it.copy(browser = b.copy(currentDir = folder, isLoading = true, searchQuery = "")) }
        loadDirectoryItems(b.rootDir, folder)
    }

    fun navigateUpFolder() {
        val b = _uiState.value.browser ?: return
        if (b.preview != null) {
            _uiState.update { it.copy(browser = b.copy(preview = null)) }
            return
        }
        if (b.canNavigateUp) {
            val parent = b.currentDir.parentFile ?: b.rootDir
            val safeParent = if (parent.absolutePath.startsWith(b.rootDir.absolutePath)) parent else b.rootDir
            _uiState.update { it.copy(browser = b.copy(currentDir = safeParent, isLoading = true, searchQuery = "")) }
            loadDirectoryItems(b.rootDir, safeParent)
        } else {
            _uiState.update { it.copy(browser = null) }
        }
    }

    fun closeBrowser() {
        _uiState.update { it.copy(browser = null) }
    }

    fun updateBrowserSearch(query: String) {
        _uiState.update { state ->
            state.copy(browser = state.browser?.copy(searchQuery = query))
        }
    }

    fun openFilePreview(file: File) {
        val b = _uiState.value.browser ?: return
        _uiState.update { it.copy(browser = b.copy(isLoadingPreview = true)) }
        viewModelScope.launch {
            val content = FileInspectorUtils.loadPreview(file)
            _uiState.update { state ->
                state.copy(browser = state.browser?.copy(preview = content, isLoadingPreview = false))
            }
        }
    }

    fun closeFilePreview() {
        _uiState.update { state -> state.copy(browser = state.browser?.copy(preview = null)) }
    }

    private fun loadDirectoryItems(root: File, current: File) {
        viewModelScope.launch {
            val items = FileInspectorUtils.listDirectory(root, current)
            _uiState.update { state ->
                val cur = state.browser ?: return@update state
                if (cur.currentDir.absolutePath == current.absolutePath) {
                    state.copy(browser = cur.copy(items = items, isLoading = false))
                } else {
                    state
                }
            }
        }
    }

    fun deleteRecord(record: ExtractionRecord, deleteFilesOnDisk: Boolean) {
        viewModelScope.launch {
            if (deleteFilesOnDisk && !record.isSafOutput) {
                FileInspectorUtils.deleteDirectoryRecursively(File(record.outputPath))
            }
            historyRepo.delete(record.id)
            if (_uiState.value.browser?.record?.id == record.id) {
                _uiState.update { it.copy(browser = null) }
            }
            refreshDiagnostics()
            _messages.tryEmit("Removed ${record.archiveName} from Vault.")
        }
    }

    fun exportRecordToSafFolder(record: ExtractionRecord, treeUri: Uri) {
        if (record.isSafOutput) {
            _messages.tryEmit("Already stored in custom folder: ${record.outputPath}")
            return
        }
        val localDir = File(record.outputPath)
        if (!localDir.exists() || !localDir.isDirectory) {
            _messages.tryEmit("Local extracted folder not found.")
            return
        }
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.update {
                it.copy(isExportingToSaf = true, exportStatusText = "Preparing export…")
            }
            try {
                val copied = engine.exportLocalFolderToSaf(localDir, treeUri) { count, bytes, name ->
                    _uiState.update {
                        it.copy(
                            exportStatusText = "Exported $count files (${FormatUtils.formatBytes(bytes)}) • $name"
                        )
                    }
                }
                _uiState.update { it.copy(isExportingToSaf = false, exportStatusText = "") }
                _messages.tryEmit("Exported $copied files to your chosen internal storage folder!")
            } catch (ce: CancellationException) {
                _uiState.update { it.copy(isExportingToSaf = false, exportStatusText = "") }
                _messages.tryEmit("Export cancelled.")
            } catch (t: Throwable) {
                _uiState.update { it.copy(isExportingToSaf = false, exportStatusText = "") }
                _messages.tryEmit(t.message ?: "Export failed.")
            }
        }
    }
}
