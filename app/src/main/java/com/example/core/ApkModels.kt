package com.example.core

import android.net.Uri

enum class OutputMode(val title: String, val subtitle: String) {
    APP_VAULT(
        title = "Fast Internal Vault",
        subtitle = "Fastest I/O for huge 10 GB games; saved under Android/data/…/Extracted/"
    ),
    CUSTOM_SAF(
        title = "Custom Internal Folder",
        subtitle = "Extracts directly into any folder you choose (e.g., Documents/APKForge/)"
    )
}

enum class BufferSizeOption(val bytes: Int, val label: String) {
    KB_128(128 * 1024, "128 KB"),
    KB_256(256 * 1024, "256 KB"),
    KB_512(512 * 1024, "512 KB"),
    MB_1(1024 * 1024, "1 MB")
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

data class CategorySummary(
    val category: AssetCategory,
    val fileCount: Int,
    val totalUncompressedBytes: Long,
    val totalCompressedBytes: Long,
    val sampleFiles: List<String>
)

data class ArchiveEntryPreview(
    val path: String,
    val fileName: String,
    val sizeBytes: Long,
    val category: AssetCategory,
    val subFolder: String,
    val tags: Set<String>
)

data class ArchiveAnalysis(
    val sourceUri: Uri,
    val fileName: String,
    val archiveSizeBytes: Long,
    val totalEntries: Int,
    val totalUncompressedBytes: Long,
    val detectedEngine: String,
    val detectedAbis: List<String>,
    val nestedArchives: List<String>,
    val tagCounts: Map<String, Int>,
    val categorySummaries: Map<AssetCategory, CategorySummary>,
    val entryPreviews: List<ArchiveEntryPreview>,
    val hasMoreEntries: Boolean,
    val analysisDurationMs: Long,
    val isZip64OrHuge: Boolean,
    val estimatedSizeKnown: Boolean
)

data class ExtractionConfig(
    val selectedCategories: Set<AssetCategory> = AssetCategory.entries.toSet(),
    val preserveSubfolders: Boolean = true,
    val smartGameGrouping: Boolean = true,
    val unpackNestedArchives: Boolean = true,
    val bufferSizeBytes: Int = BufferSizeOption.KB_256.bytes,
    val outputMode: OutputMode = OutputMode.APP_VAULT,
    val customTreeUri: Uri? = null,
    val customTreeLabel: String = ""
)

enum class ExtractionPhase {
    IDLE,
    ANALYZING,
    PREPARING,
    EXTRACTING,
    UNPACKING_NESTED,
    WRITING_REPORT,
    COMPLETED,
    CANCELLED,
    ERROR
}

data class ExtractionProgress(
    val phase: ExtractionPhase = ExtractionPhase.IDLE,
    val currentEntry: String = "",
    val currentCategory: AssetCategory? = null,
    val filesProcessed: Int = 0,
    val totalFilesEstimate: Int = 0,
    val bytesProcessed: Long = 0L,
    val totalBytesEstimate: Long = 0L,
    val speedBytesPerSec: Double = 0.0,
    val etaSeconds: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val nestedCountProcessed: Int = 0,
    val errorMessage: String? = null
) {
    val progressFraction: Float
        get() {
            if (totalBytesEstimate > 0L) {
                return (bytesProcessed.toDouble() / totalBytesEstimate.toDouble()).toFloat().coerceIn(0f, 1f)
            }
            if (totalFilesEstimate > 0) {
                return (filesProcessed.toFloat() / totalFilesEstimate.toFloat()).coerceIn(0f, 1f)
            }
            return 0f
        }
}

data class ExtractionResult(
    val archiveName: String,
    val outputFolderName: String,
    val outputPathDisplay: String,
    val isSafOutput: Boolean,
    val outputRootUriString: String?,
    val detectedEngine: String,
    val filesExtracted: Int,
    val bytesWritten: Long,
    val skippedFiles: Int,
    val categoryCounts: Map<AssetCategory, Int>,
    val categoryBytes: Map<AssetCategory, Long>,
    val extractedColors: List<String>,
    val durationMs: Long
)
