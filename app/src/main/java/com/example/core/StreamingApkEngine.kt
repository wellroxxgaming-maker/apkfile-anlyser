package com.example.core

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

class StreamingApkEngine(private val context: Context) {

    companion object {
        private const val MAX_PREVIEW_ENTRIES = 1500
        private const val MAX_COLOR_SAMPLES = 48
        private const val MAX_TEXT_SCAN_BYTES = 128 * 1024 // 128 KB max scan per text file for palette
        private const val PROGRESS_EMIT_INTERVAL_MS = 90L
        private val HEX_COLOR_REGEX = Regex("#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})\\b")
    }

    suspend fun analyzeArchive(
        uri: Uri,
        onProgress: (ExtractionProgress) -> Unit
    ): ArchiveAnalysis = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        val displayName = FormatUtils.queryUriDisplayName(context, uri)
        val archiveSize = FormatUtils.queryUriSize(context, uri)
        val isHuge = archiveSize >= 2L * 1024L * 1024L * 1024L // 2 GB+

        val categoryCounts = mutableMapOf<AssetCategory, Int>()
        val categoryUncomp = mutableMapOf<AssetCategory, Long>()
        val categoryComp = mutableMapOf<AssetCategory, Long>()
        val categorySamples = mutableMapOf<AssetCategory, MutableList<String>>()
        val tagCounts = mutableMapOf<String, Int>()
        val abiSet = linkedSetOf<String>()
        val nestedArchives = mutableListOf<String>()
        val engineProbePaths = mutableSetOf<String>()
        val previews = ArrayList<ArchiveEntryPreview>(512)

        var totalEntries = 0
        var totalUncompressed = 0L
        var lastEmit = 0L
        var estimatedSizeKnown = true
        val skipBuf = ByteArray(128 * 1024)

        val rawStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Cannot open selected archive. Please re-select the file.")

        BufferedInputStream(rawStream, 256 * 1024).use { bis ->
            ZipInputStream(bis).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    currentCoroutineContext().ensureActive()
                    if (!entry.isDirectory) {
                        val cleanPath = FormatUtils.sanitizeEntryPath(entry.name)
                        if (cleanPath != null) {
                            totalEntries++
                            val lower = cleanPath.lowercase(Locale.US)
                            if (lower.contains("lib/arm64-v8a/")) abiSet.add("arm64-v8a")
                            if (lower.contains("lib/armeabi-v7a/")) abiSet.add("armeabi-v7a")
                            if (lower.contains("lib/x86_64/")) abiSet.add("x86_64")
                            if (lower.contains("lib/x86/")) abiSet.add("x86")

                            if (engineProbePaths.size < 2500 ||
                                lower.endsWith(".so") || lower.endsWith(".pak") ||
                                lower.endsWith(".pck") || lower.endsWith(".html") ||
                                lower.endsWith(".dex") || lower.contains("assets/bin/data/") ||
                                lower.contains("flutter_assets/") || lower.contains("index.android.bundle")
                            ) {
                                engineProbePaths.add(lower)
                            }

                            if (AssetClassifier.isNestedArchive(cleanPath)) {
                                nestedArchives.add(cleanPath)
                            }

                            var size = entry.size
                            if (size < 0L) {
                                // Only drain to compute size for smaller archives (< 512 MB) so multi-GB scans stay super fast
                                if (archiveSize in 1L..536_870_912L) {
                                    var counted = 0L
                                    while (true) {
                                        val read = zis.read(skipBuf)
                                        if (read <= 0) break
                                        counted += read
                                    }
                                    size = counted
                                } else {
                                    size = 0L
                                    estimatedSizeKnown = false
                                }
                            }
                            if (size > 0L) totalUncompressed += size

                            val category = AssetClassifier.classify(cleanPath)
                            val subFolder = AssetClassifier.subFolderFor(cleanPath, category)
                            categoryCounts[category] = (categoryCounts[category] ?: 0) + 1
                            categoryUncomp[category] = (categoryUncomp[category] ?: 0L) + size
                            if (entry.compressedSize > 0L) {
                                categoryComp[category] = (categoryComp[category] ?: 0L) + entry.compressedSize
                            }
                            val samples = categorySamples.getOrPut(category) { mutableListOf() }
                            if (samples.size < 6) samples.add(cleanPath.substringAfterLast('/'))

                            val tags = AssetClassifier.detectTags(cleanPath)
                            for (tag in tags) {
                                tagCounts[tag] = (tagCounts[tag] ?: 0) + 1
                            }

                            if (previews.size < MAX_PREVIEW_ENTRIES) {
                                previews.add(
                                    ArchiveEntryPreview(
                                        path = cleanPath,
                                        fileName = cleanPath.substringAfterLast('/'),
                                        sizeBytes = size,
                                        category = category,
                                        subFolder = subFolder,
                                        tags = tags
                                    )
                                )
                            }

                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= PROGRESS_EMIT_INTERVAL_MS) {
                                lastEmit = now
                                val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000L).coerceAtLeast(0L)
                                onProgress(
                                    ExtractionProgress(
                                        phase = ExtractionPhase.ANALYZING,
                                        currentEntry = cleanPath.substringAfterLast('/'),
                                        currentCategory = category,
                                        filesProcessed = totalEntries,
                                        bytesProcessed = totalUncompressed,
                                        totalBytesEstimate = archiveSize,
                                        elapsedSeconds = elapsedSec
                                    )
                                )
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }

        if (totalEntries == 0) {
            throw IllegalStateException("No extractable ZIP/APK entries found in \"$displayName\". Make sure the file is a valid APK, XAPK, APKS, OBB, or ZIP archive.")
        }

        val summaries = AssetCategory.entries.associateWith { cat ->
            CategorySummary(
                category = cat,
                fileCount = categoryCounts[cat] ?: 0,
                totalUncompressedBytes = categoryUncomp[cat] ?: 0L,
                totalCompressedBytes = categoryComp[cat] ?: 0L,
                sampleFiles = categorySamples[cat].orEmpty()
            )
        }

        val detectedEngine = GameEngineDetector.detect(engineProbePaths, abiSet)
        val durationMs = (System.nanoTime() - startNs) / 1_000_000L

        ArchiveAnalysis(
            sourceUri = uri,
            fileName = displayName,
            archiveSizeBytes = archiveSize,
            totalEntries = totalEntries,
            totalUncompressedBytes = if (totalUncompressed > 0L) totalUncompressed else archiveSize,
            detectedEngine = detectedEngine,
            detectedAbis = abiSet.sorted(),
            nestedArchives = nestedArchives,
            tagCounts = tagCounts.entries.sortedByDescending { it.value }.associate { it.key to it.value },
            categorySummaries = summaries,
            entryPreviews = previews,
            hasMoreEntries = totalEntries > MAX_PREVIEW_ENTRIES,
            analysisDurationMs = durationMs,
            isZip64OrHuge = isHuge,
            estimatedSizeKnown = estimatedSizeKnown
        )
    }

    suspend fun extractArchive(
        analysis: ArchiveAnalysis,
        config: ExtractionConfig,
        onProgress: (ExtractionProgress) -> Unit
    ): ExtractionResult = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        val baseFolderName = FormatUtils.sanitizeFolderName(analysis.fileName)
        val timestampSuffix = (System.currentTimeMillis() / 1000L).toString().takeLast(5)
        val outputFolderName = "${baseFolderName}_$timestampSuffix"
        val buffer = ByteArray(config.bufferSizeBytes.coerceIn(32 * 1024, 2 * 1024 * 1024))

        val useSaf = config.outputMode == OutputMode.CUSTOM_SAF && config.customTreeUri != null
        val localRootDir = if (!useSaf) {
            val vaultBase = File(context.getExternalFilesDir(null) ?: context.filesDir, "Extracted")
            File(vaultBase, outputFolderName).apply { mkdirs() }
        } else null

        val safHelper = if (useSaf) {
            SafTreeWriter(context, config.customTreeUri!!, outputFolderName)
        } else null

        val categoryCounts = mutableMapOf<AssetCategory, Int>()
        val categoryBytes = mutableMapOf<AssetCategory, Long>()
        val discoveredColors = linkedSetOf<String>()
        val pendingNestedFiles = mutableListOf<Pair<File, String>>() // local temp nested archive -> relative label

        var filesExtracted = 0
        var skippedFiles = 0
        var bytesWritten = 0L
        var nestedProcessed = 0
        var lastEmit = 0L
        val estimatedTotalBytes = analysis.totalUncompressedBytes.coerceAtLeast(analysis.archiveSizeBytes)

        fun emit(phase: ExtractionPhase, entryName: String, cat: AssetCategory?) {
            val now = System.currentTimeMillis()
            if (phase == ExtractionPhase.EXTRACTING && now - lastEmit < PROGRESS_EMIT_INTERVAL_MS) return
            lastEmit = now
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            val speed = bytesWritten.toDouble() / (elapsedMs / 1000.0)
            val remainingBytes = (estimatedTotalBytes - bytesWritten).coerceAtLeast(0L)
            val eta = if (speed > 1024.0 && remainingBytes > 0L) (remainingBytes / speed).toLong() else 0L
            onProgress(
                ExtractionProgress(
                    phase = phase,
                    currentEntry = entryName,
                    currentCategory = cat,
                    filesProcessed = filesExtracted,
                    totalFilesEstimate = analysis.totalEntries,
                    bytesProcessed = bytesWritten,
                    totalBytesEstimate = estimatedTotalBytes,
                    speedBytesPerSec = speed,
                    etaSeconds = eta,
                    elapsedSeconds = elapsedMs / 1000L,
                    nestedCountProcessed = nestedProcessed
                )
            )
        }

        emit(ExtractionPhase.PREPARING, "Creating category folders…", null)

        suspend fun streamZip(
            inputStream: InputStream,
            prefixLabel: String,
            allowNestedCapture: Boolean
        ) {
            BufferedInputStream(inputStream, buffer.size).use { bis ->
                ZipInputStream(bis).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        currentCoroutineContext().ensureActive()
                        if (!entry.isDirectory) {
                            val cleanPath = FormatUtils.sanitizeEntryPath(entry.name)
                            if (cleanPath == null) {
                                skippedFiles++
                            } else {
                                val category = AssetClassifier.classify(cleanPath)
                                val isNested = allowNestedCapture &&
                                    config.unpackNestedArchives &&
                                    AssetClassifier.isNestedArchive(cleanPath)

                                if (!config.selectedCategories.contains(category) && !isNested) {
                                    skippedFiles++
                                } else {
                                    val subFolder = if (config.smartGameGrouping) {
                                        AssetClassifier.subFolderFor(cleanPath, category)
                                    } else ""
                                    val relativeSegments = buildRelativeOutputSegments(
                                        category = category,
                                        subFolder = subFolder,
                                        cleanEntryPath = cleanPath,
                                        prefixLabel = prefixLabel,
                                        preserveStructure = config.preserveSubfolders
                                    )

                                    val entryFileName = cleanPath.substringAfterLast('/')
                                    val shouldScanColors = discoveredColors.size < MAX_COLOR_SAMPLES &&
                                        isColorTextFile(entryFileName)
                                    val colorScanBuffer = if (shouldScanColors) StringBuilder() else null

                                    var entryBytesWritten = 0L
                                    val outStream: OutputStream? = if (localRootDir != null) {
                                        val targetFile = resolveUniqueFile(localRootDir, relativeSegments)
                                        targetFile.parentFile?.mkdirs()
                                        BufferedOutputStream(FileOutputStream(targetFile), buffer.size)
                                    } else {
                                        safHelper?.openOutputStream(relativeSegments, entryFileName)
                                            ?.let { BufferedOutputStream(it, buffer.size) }
                                    }

                                    // If nested APK/OBB inside XAPK/APKS and using local vault, track it to unpack right after!
                                    val savedNestedFile = if (isNested && localRootDir != null) {
                                        resolveExistingOrLast(localRootDir, relativeSegments)
                                    } else null

                                    if (outStream != null) {
                                        outStream.use { os ->
                                            while (true) {
                                                currentCoroutineContext().ensureActive()
                                                val read = zis.read(buffer)
                                                if (read <= 0) break
                                                os.write(buffer, 0, read)
                                                entryBytesWritten += read
                                                bytesWritten += read

                                                if (colorScanBuffer != null && colorScanBuffer.length < MAX_TEXT_SCAN_BYTES) {
                                                    val chunkLen = read.coerceAtMost(MAX_TEXT_SCAN_BYTES - colorScanBuffer.length)
                                                    colorScanBuffer.append(String(buffer, 0, chunkLen, Charsets.UTF_8))
                                                }

                                                if (bytesWritten % (buffer.size * 8L) < buffer.size) {
                                                    emit(ExtractionPhase.EXTRACTING, entryFileName, category)
                                                }
                                            }
                                            os.flush()
                                        }

                                        if (colorScanBuffer != null && colorScanBuffer.isNotEmpty()) {
                                            extractHexColors(colorScanBuffer.toString(), discoveredColors)
                                        }

                                        filesExtracted++
                                        categoryCounts[category] = (categoryCounts[category] ?: 0) + 1
                                        categoryBytes[category] = (categoryBytes[category] ?: 0L) + entryBytesWritten
                                        if (savedNestedFile != null && savedNestedFile.exists()) {
                                            pendingNestedFiles.add(savedNestedFile to FormatUtils.sanitizeFolderName(entryFileName))
                                        }
                                        emit(ExtractionPhase.EXTRACTING, entryFileName, category)
                                    } else {
                                        skippedFiles++
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
        }

        val rootInput = context.contentResolver.openInputStream(analysis.sourceUri)
            ?: throw IllegalStateException("Could not open archive stream for extraction.")
        streamZip(rootInput, prefixLabel = "", allowNestedCapture = true)

        // Recursively unpack nested APKs/OBBs (e.g. from XAPK/APKS game bundles)
        if (config.unpackNestedArchives && pendingNestedFiles.isNotEmpty()) {
            for ((nestedFile, nestedLabel) in pendingNestedFiles) {
                currentCoroutineContext().ensureActive()
                nestedProcessed++
                emit(ExtractionPhase.UNPACKING_NESTED, nestedFile.name, AssetCategory.APK_CORE)
                runCatching {
                    FileInputStream(nestedFile).use { fis ->
                        streamZip(fis, prefixLabel = "_nested_$nestedLabel", allowNestedCapture = false)
                    }
                }
            }
        }

        emit(ExtractionPhase.WRITING_REPORT, "Writing _extraction_summary.txt…", null)
        val durationMs = (System.nanoTime() - startNs) / 1_000_000L
        val outputPathDisplay = if (localRootDir != null) {
            localRootDir.absolutePath
        } else {
            "${config.customTreeLabel.ifBlank { "Selected Storage Folder" }}/$outputFolderName"
        }

        val summaryText = buildSummaryText(
            analysis = analysis,
            outputPathDisplay = outputPathDisplay,
            filesExtracted = filesExtracted,
            skippedFiles = skippedFiles,
            bytesWritten = bytesWritten,
            durationMs = durationMs,
            categoryCounts = categoryCounts,
            categoryBytes = categoryBytes,
            colors = discoveredColors.toList()
        )
        val reportJson = buildReportJson(
            analysis = analysis,
            outputPathDisplay = outputPathDisplay,
            filesExtracted = filesExtracted,
            skippedFiles = skippedFiles,
            bytesWritten = bytesWritten,
            durationMs = durationMs,
            categoryCounts = categoryCounts,
            categoryBytes = categoryBytes,
            colors = discoveredColors.toList()
        )

        if (localRootDir != null) {
            File(localRootDir, "_extraction_summary.txt").writeText(summaryText)
            File(localRootDir, "_extraction_report.json").writeText(reportJson)
        } else if (safHelper != null) {
            safHelper.openOutputStream(listOf("_extraction_summary.txt"), "_extraction_summary.txt")
                ?.bufferedWriter()?.use { it.write(summaryText) }
            safHelper.openOutputStream(listOf("_extraction_report.json"), "_extraction_report.json")
                ?.bufferedWriter()?.use { it.write(reportJson) }
        }

        ExtractionResult(
            archiveName = analysis.fileName,
            outputFolderName = outputFolderName,
            outputPathDisplay = outputPathDisplay,
            isSafOutput = useSaf,
            outputRootUriString = safHelper?.rootFolderUri?.toString(),
            detectedEngine = analysis.detectedEngine,
            filesExtracted = filesExtracted,
            bytesWritten = bytesWritten,
            skippedFiles = skippedFiles,
            categoryCounts = categoryCounts,
            categoryBytes = categoryBytes,
            extractedColors = discoveredColors.toList(),
            durationMs = durationMs
        )
    }

    private fun buildRelativeOutputSegments(
        category: AssetCategory,
        subFolder: String,
        cleanEntryPath: String,
        prefixLabel: String,
        preserveStructure: Boolean
    ): List<String> {
        val segments = mutableListOf(category.folderName)
        if (prefixLabel.isNotBlank()) segments.add(prefixLabel)
        if (subFolder.isNotBlank()) segments.add(subFolder)
        if (preserveStructure) {
            val parts = cleanEntryPath.split('/').filter { it.isNotBlank() }
            segments.addAll(parts)
        } else {
            segments.add(cleanEntryPath.substringAfterLast('/'))
        }
        return segments
    }

    private fun resolveUniqueFile(rootDir: File, relativeSegments: List<String>): File {
        var current = rootDir
        for (seg in relativeSegments) {
            current = File(current, sanitizeSegment(seg))
        }
        if (!current.exists()) return current
        val parent = current.parentFile ?: rootDir
        val name = current.name
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var counter = 1
        while (counter <= 5000) {
            val candidate = File(parent, "${stem}_$counter$ext")
            if (!candidate.exists()) return candidate
            counter++
        }
        return File(parent, "${stem}_${System.nanoTime()}$ext")
    }

    private fun resolveExistingOrLast(rootDir: File, relativeSegments: List<String>): File {
        var current = rootDir
        for (seg in relativeSegments) {
            current = File(current, sanitizeSegment(seg))
        }
        return current
    }

    private fun sanitizeSegment(raw: String): String {
        return raw.replace(Regex("[\\\\/:*?\"<>|\\u0000]"), "_").trim().ifBlank { "file" }
    }

    private fun isColorTextFile(fileName: String): Boolean {
        val lower = fileName.lowercase(Locale.US)
        return lower.endsWith(".xml") || lower.endsWith(".css") || lower.endsWith(".json") ||
            lower.endsWith(".html") || lower.endsWith(".htm") || lower.endsWith(".js") ||
            lower.endsWith(".scss") || lower.endsWith(".svg")
    }

    private fun extractHexColors(text: String, target: MutableSet<String>) {
        val matches = HEX_COLOR_REGEX.findAll(text)
        for (m in matches) {
            if (target.size >= MAX_COLOR_SAMPLES) break
            val hex = m.value.uppercase(Locale.US)
            target.add(hex)
        }
    }

    private fun buildSummaryText(
        analysis: ArchiveAnalysis,
        outputPathDisplay: String,
        filesExtracted: Int,
        skippedFiles: Int,
        bytesWritten: Long,
        durationMs: Long,
        categoryCounts: Map<AssetCategory, Int>,
        categoryBytes: Map<AssetCategory, Long>,
        colors: List<String>
    ): String = buildString {
        appendLine("==============================================")
        appendLine("  APK Forge - Organized Extraction Summary")
        appendLine("==============================================")
        appendLine("Archive       : ${analysis.fileName}")
        appendLine("Archive Size  : ${FormatUtils.formatBytes(analysis.archiveSizeBytes)}")
        appendLine("Engine        : ${analysis.detectedEngine}")
        appendLine("ABIs          : ${analysis.detectedAbis.joinToString(", ").ifBlank { "None / Universal" }}")
        appendLine("Output Path   : $outputPathDisplay")
        appendLine("Extracted     : $filesExtracted files (${FormatUtils.formatBytes(bytesWritten)})")
        appendLine("Skipped       : $skippedFiles files")
        appendLine("Duration      : ${FormatUtils.formatDuration(durationMs / 1000L)} (${durationMs} ms)")
        appendLine()
        appendLine("Folders Breakdown:")
        for (cat in AssetCategory.entries) {
            val count = categoryCounts[cat] ?: 0
            if (count > 0) {
                val bytes = categoryBytes[cat] ?: 0L
                appendLine("  - ${cat.folderName.padEnd(28)} : $count files  (${FormatUtils.formatBytes(bytes)})")
            }
        }
        if (analysis.tagCounts.isNotEmpty()) {
            appendLine()
            appendLine("Detected Game Tags:")
            analysis.tagCounts.forEach { (tag, count) ->
                appendLine("  * $tag ($count items)")
            }
        }
        if (colors.isNotEmpty()) {
            appendLine()
            appendLine("Extracted Color Palette (${colors.size}):")
            appendLine("  ${colors.joinToString(", ")}")
        }
    }

    private fun buildReportJson(
        analysis: ArchiveAnalysis,
        outputPathDisplay: String,
        filesExtracted: Int,
        skippedFiles: Int,
        bytesWritten: Long,
        durationMs: Long,
        categoryCounts: Map<AssetCategory, Int>,
        categoryBytes: Map<AssetCategory, Long>,
        colors: List<String>
    ): String {
        val root = JSONObject()
        root.put("archiveName", analysis.fileName)
        root.put("archiveSizeBytes", analysis.archiveSizeBytes)
        root.put("detectedEngine", analysis.detectedEngine)
        root.put("abis", JSONArray(analysis.detectedAbis))
        root.put("outputPath", outputPathDisplay)
        root.put("filesExtracted", filesExtracted)
        root.put("skippedFiles", skippedFiles)
        root.put("bytesWritten", bytesWritten)
        root.put("durationMs", durationMs)

        val catsJson = JSONObject()
        for (cat in AssetCategory.entries) {
            val count = categoryCounts[cat] ?: 0
            if (count > 0) {
                val item = JSONObject()
                item.put("displayName", cat.displayName)
                item.put("files", count)
                item.put("bytes", categoryBytes[cat] ?: 0L)
                catsJson.put(cat.folderName, item)
            }
        }
        root.put("categories", catsJson)
        root.put("detectedColors", JSONArray(colors))
        return root.toString(2)
    }

    /**
     * Copies an extracted local vault folder to any user-selected SAF directory tree
     * using streaming buffers so large games can be extracted fast and exported safely.
     */
    suspend fun exportLocalFolderToSaf(
        localDir: File,
        targetTreeUri: Uri,
        onProgress: (Int, Long, String) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        if (!localDir.exists() || !localDir.isDirectory) return@withContext 0
        val writer = SafTreeWriter(context, targetTreeUri, localDir.name)
        val copyBuffer = ByteArray(256 * 1024)
        var copiedFiles = 0
        var copiedBytes = 0L
        var lastEmit = 0L

        val baseLen = localDir.absolutePath.length + 1
        localDir.walkTopDown().filter { it.isFile }.forEach { file ->
            currentCoroutineContext().ensureActive()
            val rel = file.absolutePath.drop(baseLen).replace('\\', '/')
            val segments = rel.split('/').filter { it.isNotBlank() }
            if (segments.isNotEmpty()) {
                val out = writer.openOutputStream(segments, file.name)
                if (out != null) {
                    out.use { os ->
                        FileInputStream(file).use { fis ->
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = fis.read(copyBuffer)
                                if (read <= 0) break
                                os.write(copyBuffer, 0, read)
                                copiedBytes += read
                            }
                        }
                        os.flush()
                    }
                    copiedFiles++
                    val now = System.currentTimeMillis()
                    if (now - lastEmit >= 100L) {
                        lastEmit = now
                        onProgress(copiedFiles, copiedBytes, file.name)
                    }
                }
            }
        }
        copiedFiles
    }
}

/**
 * Fast DocumentsContract directory-URI cache writer so SAF tree extraction
 * does not perform expensive linear lookups on every file inside large APKs.
 */
private class SafTreeWriter(
    private val context: Context,
    treeUri: Uri,
    rootFolderName: String
) {
    private val resolver = context.contentResolver
    private val treeDocId: String = DocumentsContract.getTreeDocumentId(treeUri)
    private val baseTreeUri: Uri = treeUri
    private val dirCache = HashMap<String, Uri>(128)
    val rootFolderUri: Uri

    init {
        val treeRootUri = DocumentsContract.buildDocumentUriUsingTree(baseTreeUri, treeDocId)
        val created = runCatching {
            DocumentsContract.createDocument(
                resolver,
                treeRootUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                rootFolderName
            )
        }.getOrNull() ?: treeRootUri
        rootFolderUri = created
        dirCache[""] = rootFolderUri
    }

    private fun ensureDir(dirSegments: List<String>): Uri {
        val fullKey = dirSegments.joinToString("/")
        dirCache[fullKey]?.let { return it }

        var currentUri = rootFolderUri
        val pathBuilder = StringBuilder()
        for (segment in dirSegments) {
            if (pathBuilder.isNotEmpty()) pathBuilder.append('/')
            pathBuilder.append(segment)
            val key = pathBuilder.toString()
            val cached = dirCache[key]
            if (cached != null) {
                currentUri = cached
            } else {
                val created = DocumentsContract.createDocument(
                    resolver,
                    currentUri,
                    DocumentsContract.Document.MIME_TYPE_DIR,
                    segment
                ) ?: throw IllegalStateException("Unable to create folder '$segment' in selected storage.")
                dirCache[key] = created
                currentUri = created
            }
        }
        return currentUri
    }

    fun openOutputStream(relativeSegments: List<String>, fallbackName: String): OutputStream? {
        if (relativeSegments.isEmpty()) return null
        val dirParts = if (relativeSegments.size > 1) relativeSegments.dropLast(1) else emptyList()
        val fileName = relativeSegments.last().ifBlank { fallbackName }
        val parentUri = ensureDir(dirParts)
        val mime = guessMimeType(fileName)
        val docUri = DocumentsContract.createDocument(resolver, parentUri, mime, fileName) ?: return null
        return resolver.openOutputStream(docUri, "w")
    }

    private fun guessMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "svg" -> "image/svg+xml"
            "json" -> "application/json"
            "xml" -> "application/xml"
            "html", "htm" -> "text/html"
            "css" -> "text/css"
            "js", "mjs" -> "text/javascript"
            "txt", "md", "csv", "log", "c", "cpp", "h", "hpp", "java", "kt", "lua", "cs", "py", "glsl", "shader" -> "text/plain"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "mp4" -> "video/mp4"
            "webm" -> "video/webm"
            else -> "application/octet-stream"
        }
    }
}
