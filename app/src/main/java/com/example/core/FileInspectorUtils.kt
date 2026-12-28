package com.example.core

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.Locale

data class ExtractedFileItem(
    val file: File,
    val relativePath: String,
    val sizeBytes: Long,
    val isDirectory: Boolean,
    val childCount: Int,
    val kind: PreviewKind
)

enum class PreviewKind {
    IMAGE,
    CODE_TEXT,
    HEX_BINARY
}

data class FilePreviewContent(
    val file: File,
    val kind: PreviewKind,
    val textContent: String = "",
    val truncated: Boolean = false
)

object FileInspectorUtils {
    private const val MAX_TEXT_PREVIEW_BYTES = 128 * 1024 // 128 KB max
    private const val MAX_HEX_PREVIEW_BYTES = 1024 // 1 KB hex dump header

    private val imageExts = setOf("png", "jpg", "jpeg", "webp", "bmp", "gif")
    private val textExts = setOf(
        "html", "htm", "js", "mjs", "cjs", "ts", "tsx", "jsx", "css", "scss",
        "c", "cc", "cpp", "cxx", "h", "hpp", "java", "kt", "kts", "cs", "lua",
        "py", "gd", "smali", "xml", "json", "yaml", "yml", "toml", "ini", "cfg",
        "conf", "properties", "csv", "tsv", "txt", "md", "sql", "sh", "bat",
        "glsl", "vert", "frag", "shader", "hlsl", "mtl", "obj", "svg", "pro", "atlas", "fnt"
    )

    fun detectKind(file: File): PreviewKind {
        val ext = file.extension.lowercase(Locale.US)
        return when {
            ext in imageExts -> PreviewKind.IMAGE
            ext in textExts -> PreviewKind.CODE_TEXT
            else -> PreviewKind.HEX_BINARY
        }
    }

    suspend fun listDirectory(rootDir: File, currentDir: File): List<ExtractedFileItem> =
        withContext(Dispatchers.IO) {
            if (!currentDir.exists() || !currentDir.isDirectory) return@withContext emptyList()
            val children = currentDir.listFiles().orEmpty()
            val baseLen = rootDir.absolutePath.length + 1
            children.map { f ->
                val rel = if (f.absolutePath.length > baseLen) f.absolutePath.drop(baseLen) else f.name
                ExtractedFileItem(
                    file = f,
                    relativePath = rel,
                    sizeBytes = if (f.isFile) f.length() else 0L,
                    isDirectory = f.isDirectory,
                    childCount = if (f.isDirectory) (f.listFiles()?.size ?: 0) else 0,
                    kind = detectKind(f)
                )
            }.sortedWith(compareByDescending<ExtractedFileItem> { it.isDirectory }.thenBy { it.file.name.lowercase(Locale.US) })
        }

    suspend fun loadPreview(file: File): FilePreviewContent = withContext(Dispatchers.IO) {
        val kind = detectKind(file)
        when (kind) {
            PreviewKind.IMAGE -> FilePreviewContent(file = file, kind = kind)
            PreviewKind.CODE_TEXT -> {
                val len = file.length()
                val toRead = len.coerceAtMost(MAX_TEXT_PREVIEW_BYTES.toLong()).toInt()
                val bytes = ByteArray(toRead)
                val read = FileInputStream(file).use { fis -> fis.read(bytes) }
                val text = if (read > 0) String(bytes, 0, read, Charsets.UTF_8) else ""
                FilePreviewContent(
                    file = file,
                    kind = kind,
                    textContent = text,
                    truncated = len > MAX_TEXT_PREVIEW_BYTES
                )
            }
            PreviewKind.HEX_BINARY -> {
                val len = file.length()
                val toRead = len.coerceAtMost(MAX_HEX_PREVIEW_BYTES.toLong()).toInt()
                val bytes = ByteArray(toRead)
                val read = FileInputStream(file).use { fis -> fis.read(bytes) }
                val hex = if (read > 0) formatHexDump(bytes, read) else "(empty file)"
                FilePreviewContent(
                    file = file,
                    kind = kind,
                    textContent = hex,
                    truncated = len > MAX_HEX_PREVIEW_BYTES
                )
            }
        }
    }

    private fun formatHexDump(bytes: ByteArray, length: Int): String = buildString {
        var offset = 0
        while (offset < length) {
            append(String.format(Locale.US, "%04X  ", offset))
            val lineEnd = (offset + 16).coerceAtMost(length)
            for (i in offset until offset + 16) {
                if (i < lineEnd) {
                    append(String.format(Locale.US, "%02X ", bytes[i].toInt() and 0xFF))
                } else {
                    append("   ")
                }
                if (i == offset + 7) append(' ')
            }
            append(" ")
            for (i in offset until lineEnd) {
                val c = bytes[i].toInt() and 0xFF
                append(if (c in 32..126) c.toChar() else '.')
            }
            appendLine()
            offset += 16
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String = "*/*") {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
    }

    fun shareTextAsFile(context: Context, fileName: String, content: String, mimeType: String = "text/plain") {
        val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(sharedDir, fileName).apply { writeText(content) }
        shareFile(context, file, mimeType)
    }

    suspend fun deleteDirectoryRecursively(dir: File): Boolean = withContext(Dispatchers.IO) {
        if (!dir.exists()) return@withContext true
        dir.deleteRecursively()
    }
}
