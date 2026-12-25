package com.sunny.supernotepocket.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.chaquo.python.Python
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

data class RenderedPage(
    val pageIndex: Int,
    val bitmap: Bitmap,
    val embeddedText: String,
)

data class LoadedNotebook(
    val fileName: String,
    val cachedFilePath: String,
    val pageCount: Int,
)

data class LocalTreeNode(
    val documentId: String,
    val uri: Uri,
    val name: String,
    val isDirectory: Boolean,
    val relativeFolderPath: String,
)

class SupernoteRepository(private val context: Context) {

    // Serializes calls into Chaquopy's shared supernotelib Notebook instance so
    // background next-page prefetch cannot race foreground page or AI renders.
    private val bridgeMutex = Mutex()

    suspend fun openNotebook(uri: Uri): LoadedNotebook = withContext(Dispatchers.IO) {
        val displayName = try {
            resolveDisplayName(uri)
        } catch (_: SecurityException) {
            throw IOException(
                "Permission expired for this file. Reopen it from Google Drive or its pinned folder."
            )
        }
        if (!displayName.lowercase().endsWith(".note")) {
            throw IllegalArgumentException(
                "Please select a Supernote .note file (selected: $displayName)."
            )
        }

        val cacheFile = File(context.cacheDir, ACTIVE_NOTE_FILENAME)
        val inputStream = try {
            context.contentResolver.openInputStream(uri)
        } catch (_: SecurityException) {
            throw IOException(
                "Permission expired for this file. Reopen it from Google Drive or its pinned folder."
            )
        } ?: throw IOException("Unable to open the selected file stream.")

        try {
            inputStream.use { input ->
                cacheFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        } catch (_: SecurityException) {
            throw IOException(
                "Permission expired for this file. Reopen it from Google Drive or its pinned folder."
            )
        }

        if (!cacheFile.exists() || cacheFile.length() == 0L) {
            throw IOException("The selected .note file appears to be empty.")
        }

        val pageCount = bridgeMutex.withLock {
            val bridge = Python.getInstance().getModule(BRIDGE_MODULE)
            bridge.callAttr("get_page_count", cacheFile.absolutePath).toInt()
        }
        if (pageCount <= 0) {
            throw IOException("This notebook contains no readable pages.")
        }

        LoadedNotebook(
            fileName = displayName,
            cachedFilePath = cacheFile.absolutePath,
            pageCount = pageCount,
        )
    }

    suspend fun listLocalTreeChildren(
        treeUri: Uri,
        parentDocumentId: String,
        parentRelativePath: String,
    ): List<LocalTreeNode> = withContext(Dispatchers.IO) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri,
            parentDocumentId,
        )
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )

        val nodes = mutableListOf<LocalTreeNode>()
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)

            while (cursor.moveToNext()) {
                if (idIndex < 0 || nameIndex < 0 || mimeIndex < 0) continue
                val docId = cursor.getString(idIndex) ?: continue
                val name = cursor.getString(nameIndex) ?: continue
                val mime = cursor.getString(mimeIndex).orEmpty()
                val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                if (!isDir && !name.lowercase().endsWith(".note")) continue

                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                val relPath = if (isDir) {
                    if (parentRelativePath.isBlank()) name else "$parentRelativePath/$name"
                } else {
                    parentRelativePath
                }

                nodes.add(
                    LocalTreeNode(
                        documentId = docId,
                        uri = docUri,
                        name = name,
                        isDirectory = isDir,
                        relativeFolderPath = relPath,
                    ),
                )
            }
        }

        nodes.sortedWith(
            compareByDescending<LocalTreeNode> { it.isDirectory }
                .thenBy { it.name.lowercase() },
        )
    }

    fun resolveTreeDisplayName(treeUri: Uri): String {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val afterColon = docId.substringAfter(':', docId)
            afterColon.trimEnd('/').substringAfterLast('/').takeIf { it.isNotBlank() }
                ?: "Synced Folder"
        } catch (_: Exception) {
            treeUri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                ?: "Synced Folder"
        }
    }

    suspend fun renderPage(cachedFilePath: String, pageIndex: Int): RenderedPage =
        withContext(Dispatchers.IO) {
            bridgeMutex.withLock {
                val bridge = Python.getInstance().getModule(BRIDGE_MODULE)
                val resultMap = bridge.callAttr("render_page", cachedFilePath, pageIndex).asMap()

                val pyPngKey = Python.getInstance().builtins.callAttr("str", "png_bytes")
                val pyTextKey = Python.getInstance().builtins.callAttr("str", "embedded_text")

                val pngBytesObj = resultMap[pyPngKey]
                    ?: throw IOException("Renderer did not return PNG image data.")
                val pngBytes = pngBytesObj.toJava(ByteArray::class.java)
                val bitmap = BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size)
                    ?: throw IOException("Failed to decode rendered page image.")

                val embeddedText = resultMap[pyTextKey]?.toString()?.trim().orEmpty()

                RenderedPage(
                    pageIndex = pageIndex,
                    bitmap = bitmap,
                    embeddedText = embeddedText,
                )
            }
        }

    suspend fun renderPagePngBytes(cachedFilePath: String, pageIndex: Int): ByteArray =
        withContext(Dispatchers.IO) {
            bridgeMutex.withLock {
                val bridge = Python.getInstance().getModule(BRIDGE_MODULE)
                val resultMap = bridge.callAttr("render_page", cachedFilePath, pageIndex).asMap()
                val pyPngKey = Python.getInstance().builtins.callAttr("str", "png_bytes")
                val pngBytesObj = resultMap[pyPngKey]
                    ?: throw IOException(
                        "Renderer did not return PNG image data for page ${pageIndex + 1}."
                    )
                pngBytesObj.toJava(ByteArray::class.java)
            }
        }

    internal fun resolveDisplayName(uri: Uri): String {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0) {
                    val value = cursor.getString(nameIndex)
                    if (!value.isNullOrBlank()) {
                        return value
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "notebook"
    }

    private companion object {
        const val ACTIVE_NOTE_FILENAME = "active_supernote.note"
        const val BRIDGE_MODULE = "note_bridge"
    }
}
