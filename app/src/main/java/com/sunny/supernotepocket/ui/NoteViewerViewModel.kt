package com.sunny.supernotepocket.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.LruCache
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunny.supernotepocket.data.AiMode
import com.sunny.supernotepocket.data.AiScope
import com.sunny.supernotepocket.data.ApiKeyStore
import com.sunny.supernotepocket.data.AppPreferencesStore
import com.sunny.supernotepocket.data.GeminiModelOption
import com.sunny.supernotepocket.data.GeminiNoteClient
import com.sunny.supernotepocket.data.LocalTreeNode
import com.sunny.supernotepocket.data.PinnedDriveFolder
import com.sunny.supernotepocket.data.RecentNoteEntry
import com.sunny.supernotepocket.data.RenderedPage
import com.sunny.supernotepocket.data.SupernoteRepository
import com.sunny.supernotepocket.data.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class OutputSheetContent(
    val title: String,
    val body: String,
)

data class NoteViewerUiState(
    val fileName: String? = null,
    val cachedFilePath: String? = null,
    val currentNotebookUri: Uri? = null,
    val pageCount: Int = 0,
    val currentPageIndex: Int = 0,
    val currentPage: RenderedPage? = null,
    val isLoadingPage: Boolean = false,
    val isProcessingAi: Boolean = false,
    val activeAiMode: AiMode? = null,
    val aiProgressMessage: String? = null,
    val hasApiKey: Boolean = false,
    val selectedGeminiModel: String = AppPreferencesStore.DEFAULT_GEMINI_MODEL,
    val availableGeminiModels: List<GeminiModelOption> = GeminiNoteClient.PRESET_MODELS,
    val isRefreshingModels: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultFolderUri: Uri? = null,
    val defaultFolderLabel: String? = null,
    val pinnedDriveFolders: List<PinnedDriveFolder> = emptyList(),
    val recentNotes: List<RecentNoteEntry> = emptyList(),
    val localSyncTreeUri: Uri? = null,
    val localSyncTreeLabel: String? = null,
    val localRootDocumentId: String? = null,
    val expandedLocalFolderIds: Set<String> = emptySet(),
    val localFolderChildren: Map<String, List<LocalTreeNode>> = emptyMap(),
    val loadingLocalFolderIds: Set<String> = emptySet(),
    val outputSheet: OutputSheetContent? = null,
    val errorMessage: String? = null,
    val requestApiKeyDialog: Boolean = false,
)

class NoteViewerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SupernoteRepository(application)
    private val apiKeyStore = ApiKeyStore(application)
    private val preferencesStore = AppPreferencesStore(application)
    private val geminiClient = GeminiNoteClient()

    private val _uiState = MutableStateFlow(NoteViewerUiState())
    val uiState: StateFlow<NoteViewerUiState> = _uiState.asStateFlow()

    private var renderJob: Job? = null
    private var prefetchJob: Job? = null
    private var aiJob: Job? = null
    private val localFolderPaths = mutableMapOf<String, String>()

    // Bounded in-memory cache (~48 MB) for instant back/forward page flipping.
    // Intentionally does not recycle Bitmaps on eviction so Compose never renders a recycled Bitmap.
    private val pageCache = object : LruCache<Int, RenderedPage>(MAX_PAGE_CACHE_KB) {
        override fun sizeOf(key: Int, value: RenderedPage): Int {
            return maxOf(1, value.bitmap.allocationByteCount / 1024)
        }
    }

    init {
        val defaultUri = preferencesStore.getDefaultFolderUri()
        val defaultLabel = preferencesStore.getDefaultFolderLabel()
        var pinned = preferencesStore.getPinnedDriveFolders()

        // Seed existing CHG-004 default Google Drive folder into pinned folders automatically
        if (defaultUri != null && pinned.isEmpty()) {
            val seedName = defaultLabel
                ?.removePrefix("Google Drive — ")
                ?.takeIf { it.isNotBlank() }
                ?: "Default Drive Folder"
            val seeded = PinnedDriveFolder(
                id = UUID.randomUUID().toString(),
                name = seedName,
                anchorUri = defaultUri.toString(),
            )
            pinned = listOf(seeded)
            preferencesStore.savePinnedDriveFolders(pinned)
        }

        val recents = preferencesStore.getRecentNotes()
        val localTreeUri = preferencesStore.getLocalSyncTreeUri()
        val localTreeLabel = preferencesStore.getLocalSyncTreeLabel()
        val rootDocId = localTreeUri?.let {
            try {
                DocumentsContract.getTreeDocumentId(it)
            } catch (_: Exception) {
                null
            }
        }

        _uiState.value = NoteViewerUiState(
            hasApiKey = apiKeyStore.hasApiKey(),
            selectedGeminiModel = preferencesStore.getGeminiModel(),
            themeMode = preferencesStore.getThemeMode(),
            defaultFolderUri = defaultUri,
            defaultFolderLabel = defaultLabel,
            pinnedDriveFolders = pinned,
            recentNotes = recents,
            localSyncTreeUri = localTreeUri,
            localSyncTreeLabel = localTreeLabel,
            localRootDocumentId = rootDocId,
        )

        if (localTreeUri != null && rootDocId != null) {
            loadLocalFolderChildren(
                treeUri = localTreeUri,
                documentId = rootDocId,
                relativePath = "",
            )
        }
    }

    fun openNotebook(uri: Uri, folderNameOverride: String? = null) {
        renderJob?.cancel()
        prefetchJob?.cancel()
        pageCache.evictAll()
        renderJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingPage = true,
                    errorMessage = null,
                    outputSheet = null,
                )
            }
            try {
                try {
                    getApplication<Application>().contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                } catch (_: SecurityException) {
                    // Some providers do not grant persistable permissions for single documents.
                }

                val loaded = repository.openNotebook(uri)
                val uriString = uri.toString()
                val existingEntry = _uiState.value.recentNotes.firstOrNull { it.uri == uriString }
                val resolvedFolderName = folderNameOverride?.takeIf { it.isNotBlank() }
                    ?: existingEntry?.folderName
                    ?: if (uri.authority?.contains("docs.storage", ignoreCase = true) == true) {
                        "Google Drive"
                    } else {
                        "Local Files"
                    }

                val updatedEntry = RecentNoteEntry(
                    uri = uriString,
                    fileName = loaded.fileName,
                    folderName = resolvedFolderName,
                    lastOpenedAt = System.currentTimeMillis(),
                )
                val updatedRecents = listOf(updatedEntry) +
                    _uiState.value.recentNotes.filterNot { it.uri == uriString }
                val cappedRecents = updatedRecents.take(30)
                preferencesStore.saveRecentNotes(cappedRecents)

                _uiState.update {
                    it.copy(
                        fileName = loaded.fileName,
                        cachedFilePath = loaded.cachedFilePath,
                        currentNotebookUri = uri,
                        pageCount = loaded.pageCount,
                        currentPageIndex = 0,
                        currentPage = null,
                        recentNotes = cappedRecents,
                    )
                }
                val firstPage = repository.renderPage(loaded.cachedFilePath, 0)
                pageCache.put(0, firstPage)
                _uiState.update {
                    it.copy(
                        currentPage = firstPage,
                        isLoadingPage = false,
                    )
                }
                prefetchAdjacentPage(loaded.cachedFilePath, 1, loaded.pageCount)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingPage = false,
                        errorMessage = e.message ?: "Failed to open the selected .note file.",
                    )
                }
            }
        }
    }

    fun goToPreviousPage() {
        val state = _uiState.value
        val filePath = state.cachedFilePath ?: return
        if (state.currentPageIndex <= 0) return
        loadPage(filePath, state.currentPageIndex - 1)
    }

    fun goToNextPage() {
        val state = _uiState.value
        val filePath = state.cachedFilePath ?: return
        if (state.currentPageIndex >= state.pageCount - 1) return
        loadPage(filePath, state.currentPageIndex + 1)
    }

    private fun loadPage(filePath: String, targetIndex: Int) {
        renderJob?.cancel()
        prefetchJob?.cancel()

        val cached = pageCache.get(targetIndex)
        if (cached != null) {
            _uiState.update {
                it.copy(
                    currentPageIndex = targetIndex,
                    currentPage = cached,
                    isLoadingPage = false,
                    errorMessage = null,
                )
            }
            prefetchAdjacentPage(filePath, targetIndex + 1, _uiState.value.pageCount)
            return
        }

        renderJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    currentPageIndex = targetIndex,
                    isLoadingPage = true,
                    errorMessage = null,
                )
            }
            try {
                val rendered = repository.renderPage(filePath, targetIndex)
                pageCache.put(targetIndex, rendered)
                _uiState.update {
                    it.copy(
                        currentPage = rendered,
                        isLoadingPage = false,
                    )
                }
                prefetchAdjacentPage(filePath, targetIndex + 1, _uiState.value.pageCount)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingPage = false,
                        errorMessage = e.message ?: "Failed to render page ${targetIndex + 1}.",
                    )
                }
            }
        }
    }

    private fun prefetchAdjacentPage(filePath: String, targetIndex: Int, pageCount: Int) {
        if (targetIndex < 0 || targetIndex >= pageCount) return
        if (pageCache.get(targetIndex) != null) return
        if (_uiState.value.isProcessingAi) return

        prefetchJob = viewModelScope.launch {
            try {
                val prefetched = repository.renderPage(filePath, targetIndex)
                if (_uiState.value.cachedFilePath == filePath) {
                    pageCache.put(targetIndex, prefetched)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                // Non-fatal; foreground navigation will render on demand if needed.
            }
        }
    }

    fun showEmbeddedText() {
        val state = _uiState.value
        val page = state.currentPage ?: return
        if (page.embeddedText.isBlank()) return
        _uiState.update {
            it.copy(
                outputSheet = OutputSheetContent(
                    title = "Embedded Text — Page ${page.pageIndex + 1}",
                    body = page.embeddedText,
                )
            )
        }
    }

    fun runGemini(mode: AiMode, scope: AiScope = AiScope.CURRENT_PAGE) {
        val state = _uiState.value
        if (state.isProcessingAi) return

        val apiKey = apiKeyStore.getApiKey()
        if (apiKey.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    requestApiKeyDialog = true,
                    errorMessage = "Enter your Gemini API key to use AI actions.",
                )
            }
            return
        }

        when (scope) {
            AiScope.CURRENT_PAGE -> {
                val page = state.currentPage ?: return
                val startMessage = when (mode) {
                    AiMode.TRANSCRIBE -> "Transcribing page ${page.pageIndex + 1} to Markdown…"
                    AiMode.SUMMARIZE -> "Summarizing page ${page.pageIndex + 1} with Gemini…"
                }
                aiJob = viewModelScope.launch {
                    _uiState.update {
                        it.copy(
                            isProcessingAi = true,
                            activeAiMode = mode,
                            aiProgressMessage = startMessage,
                            errorMessage = null,
                        )
                    }
                    try {
                        val output = geminiClient.analyzePage(
                            apiKey = apiKey,
                            bitmap = page.bitmap,
                            mode = mode,
                            modelId = state.selectedGeminiModel,
                        )
                        val sheetTitle = when (mode) {
                            AiMode.TRANSCRIBE -> "Markdown — Page ${page.pageIndex + 1}"
                            AiMode.SUMMARIZE -> "Summary — Page ${page.pageIndex + 1}"
                        }
                        _uiState.update {
                            it.copy(
                                isProcessingAi = false,
                                activeAiMode = null,
                                aiProgressMessage = null,
                                outputSheet = OutputSheetContent(
                                    title = sheetTitle,
                                    body = output,
                                ),
                            )
                        }
                    } catch (ce: CancellationException) {
                        _uiState.update {
                            it.copy(
                                isProcessingAi = false,
                                activeAiMode = null,
                                aiProgressMessage = null,
                            )
                        }
                        throw ce
                    } catch (e: Exception) {
                        _uiState.update {
                            it.copy(
                                isProcessingAi = false,
                                activeAiMode = null,
                                aiProgressMessage = null,
                                errorMessage = e.message ?: "Gemini request failed.",
                            )
                        }
                    }
                }
            }

            AiScope.WHOLE_NOTE -> {
                val filePath = state.cachedFilePath ?: return
                val totalPages = state.pageCount
                if (totalPages <= 0) return

                prefetchJob?.cancel()
                aiJob = viewModelScope.launch {
                    _uiState.update {
                        it.copy(
                            isProcessingAi = true,
                            activeAiMode = mode,
                            aiProgressMessage = "Preparing all $totalPages pages…",
                            errorMessage = null,
                        )
                    }
                    try {
                        val renderedPages = mutableListOf<Pair<Int, ByteArray>>()
                        for (idx in 0 until totalPages) {
                            _uiState.update {
                                it.copy(
                                    aiProgressMessage = "Rendering page ${idx + 1} of $totalPages…",
                                )
                            }
                            val pngBytes = repository.renderPagePngBytes(filePath, idx)
                            renderedPages.add((idx + 1) to pngBytes)
                        }

                        val output = geminiClient.analyzeWholeNote(
                            apiKey = apiKey,
                            pages = renderedPages,
                            mode = mode,
                            modelId = state.selectedGeminiModel,
                            onStatus = { status ->
                                _uiState.update { it.copy(aiProgressMessage = status) }
                            },
                        )

                        val sheetTitle = when (mode) {
                            AiMode.TRANSCRIBE -> "Markdown — All $totalPages Pages"
                            AiMode.SUMMARIZE -> "Summary — All $totalPages Pages"
                        }
                        _uiState.update {
                            it.copy(
                                isProcessingAi = false,
                                activeAiMode = null,
                                aiProgressMessage = null,
                                outputSheet = OutputSheetContent(
                                    title = sheetTitle,
                                    body = output,
                                ),
                            )
                        }
                    } catch (ce: CancellationException) {
                        _uiState.update {
                            it.copy(
                                isProcessingAi = false,
                                activeAiMode = null,
                                aiProgressMessage = null,
                            )
                        }
                        throw ce
                    } catch (e: Exception) {
                        _uiState.update {
                            it.copy(
                                isProcessingAi = false,
                                activeAiMode = null,
                                aiProgressMessage = null,
                                errorMessage = e.message ?: "Whole-note Gemini request failed.",
                            )
                        }
                    }
                }
            }
        }
    }

    fun cancelAiProcessing() {
        aiJob?.cancel()
        aiJob = null
        _uiState.update {
            it.copy(
                isProcessingAi = false,
                activeAiMode = null,
                aiProgressMessage = null,
            )
        }
    }

    fun setGeminiModel(modelId: String) {
        val normalized = modelId.trim().removePrefix("models/")
        if (normalized.isEmpty()) return
        preferencesStore.setGeminiModel(normalized)
        _uiState.update { it.copy(selectedGeminiModel = normalized) }
    }

    fun refreshAvailableGeminiModels() {
        val apiKey = apiKeyStore.getApiKey()
        if (apiKey.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    requestApiKeyDialog = true,
                    errorMessage = "Enter your Gemini API key to refresh available models.",
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingModels = true, errorMessage = null) }
            try {
                val liveModels = geminiClient.fetchAvailableModels(apiKey)
                val merged = if (liveModels.isEmpty()) {
                    GeminiNoteClient.PRESET_MODELS
                } else {
                    val liveIds = liveModels.map { it.id }.toSet()
                    val matchingPresets = GeminiNoteClient.PRESET_MODELS.filter { it.id in liveIds }
                    val otherLive = liveModels.filter { live ->
                        GeminiNoteClient.PRESET_MODELS.none { it.id == live.id }
                    }
                    val missingPresets = GeminiNoteClient.PRESET_MODELS.filter { it.id !in liveIds }
                    matchingPresets + otherLive + missingPresets
                }
                _uiState.update {
                    it.copy(
                        availableGeminiModels = merged,
                        isRefreshingModels = false,
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isRefreshingModels = false,
                        errorMessage = e.message ?: "Failed to refresh Gemini models.",
                    )
                }
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        preferencesStore.setThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun suggestFolderNameForUri(uri: Uri): String {
        val displayName = try {
            repository.resolveDisplayName(uri)
        } catch (_: Exception) {
            "Drive Folder"
        }
        return if (uri.authority?.contains("docs.storage", ignoreCase = true) == true) {
            "Drive (${displayName.removeSuffix(".note")})"
        } else {
            displayName.removeSuffix(".note")
        }
    }

    fun pinDriveFolder(uri: Uri, name: String) {
        val trimmedName = name.trim().ifBlank { suggestFolderNameForUri(uri) }
        try {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            // Best effort; URI may still function as EXTRA_INITIAL_URI hint.
        }

        val uriStr = uri.toString()
        val current = _uiState.value.pinnedDriveFolders
        val existing = current.firstOrNull { it.anchorUri == uriStr }
        val updatedFolders = if (existing != null) {
            current.map { if (it.id == existing.id) it.copy(name = trimmedName) else it }
        } else {
            current + PinnedDriveFolder(
                id = UUID.randomUUID().toString(),
                name = trimmedName,
                anchorUri = uriStr,
            )
        }
        preferencesStore.savePinnedDriveFolders(updatedFolders)

        var newDefaultUri = _uiState.value.defaultFolderUri
        var newDefaultLabel = _uiState.value.defaultFolderLabel
        if (newDefaultUri == null) {
            newDefaultUri = uri
            newDefaultLabel = trimmedName
            preferencesStore.setDefaultFolder(uri, trimmedName)
        }

        _uiState.update {
            it.copy(
                pinnedDriveFolders = updatedFolders,
                defaultFolderUri = newDefaultUri,
                defaultFolderLabel = newDefaultLabel,
            )
        }
    }

    fun renamePinnedDriveFolder(id: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val state = _uiState.value
        val target = state.pinnedDriveFolders.firstOrNull { it.id == id } ?: return
        val oldName = target.name

        val updatedFolders = state.pinnedDriveFolders.map {
            if (it.id == id) it.copy(name = trimmed) else it
        }
        preferencesStore.savePinnedDriveFolders(updatedFolders)

        val updatedRecents = state.recentNotes.map {
            if (it.folderName == oldName) it.copy(folderName = trimmed) else it
        }
        if (updatedRecents != state.recentNotes) {
            preferencesStore.saveRecentNotes(updatedRecents)
        }

        var defaultLabel = state.defaultFolderLabel
        if (state.defaultFolderUri?.toString() == target.anchorUri) {
            defaultLabel = trimmed
            preferencesStore.setDefaultFolder(state.defaultFolderUri, trimmed)
        }

        _uiState.update {
            it.copy(
                pinnedDriveFolders = updatedFolders,
                recentNotes = updatedRecents,
                defaultFolderLabel = defaultLabel,
            )
        }
    }

    fun removePinnedDriveFolder(id: String) {
        val updatedFolders = _uiState.value.pinnedDriveFolders.filterNot { it.id == id }
        preferencesStore.savePinnedDriveFolders(updatedFolders)
        _uiState.update { it.copy(pinnedDriveFolders = updatedFolders) }
    }

    fun setPinnedFolderAsDefault(folder: PinnedDriveFolder) {
        val uri = Uri.parse(folder.anchorUri)
        preferencesStore.setDefaultFolder(uri, folder.name)
        _uiState.update {
            it.copy(
                defaultFolderUri = uri,
                defaultFolderLabel = folder.name,
            )
        }
    }

    fun setDefaultFolderFromDocumentUri(uri: Uri) {
        try {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            // Best effort; the URI may still work as EXTRA_INITIAL_URI hint.
        }

        val displayName = repository.resolveDisplayName(uri)
        val label = if (uri.authority?.contains("docs.storage", ignoreCase = true) == true) {
            "Google Drive — folder of $displayName"
        } else {
            "Folder of $displayName"
        }

        preferencesStore.setDefaultFolder(uri, label)

        // Keep pinned Google Drive folders synced
        val uriStr = uri.toString()
        val currentPinned = _uiState.value.pinnedDriveFolders
        val updatedPinned = if (currentPinned.any { it.anchorUri == uriStr }) {
            currentPinned
        } else {
            val shortName = if (uri.authority?.contains("docs.storage", ignoreCase = true) == true) {
                "Folder of ${displayName.removeSuffix(".note")}"
            } else {
                displayName.removeSuffix(".note")
            }
            val added = currentPinned + PinnedDriveFolder(
                id = UUID.randomUUID().toString(),
                name = shortName,
                anchorUri = uriStr,
            )
            preferencesStore.savePinnedDriveFolders(added)
            added
        }

        _uiState.update {
            it.copy(
                defaultFolderUri = uri,
                defaultFolderLabel = label,
                pinnedDriveFolders = updatedPinned,
            )
        }
    }

    fun setDefaultFolderFromCurrentNotebook() {
        val currentUri = _uiState.value.currentNotebookUri ?: return
        setDefaultFolderFromDocumentUri(currentUri)
    }

    fun clearDefaultFolder() {
        preferencesStore.clearDefaultFolder()
        _uiState.update {
            it.copy(
                defaultFolderUri = null,
                defaultFolderLabel = null,
            )
        }
    }

    fun removeRecentNote(uriString: String) {
        val updated = _uiState.value.recentNotes.filterNot { it.uri == uriString }
        preferencesStore.saveRecentNotes(updated)
        _uiState.update { it.copy(recentNotes = updated) }
    }

    fun clearRecentNotes() {
        preferencesStore.saveRecentNotes(emptyList())
        _uiState.update { it.copy(recentNotes = emptyList()) }
    }

    fun linkLocalSyncFolder(treeUri: Uri) {
        try {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            // Some providers may still grant session access.
        }

        val label = repository.resolveTreeDisplayName(treeUri)
        val rootDocId = try {
            DocumentsContract.getTreeDocumentId(treeUri)
        } catch (e: Exception) {
            _uiState.update {
                it.copy(errorMessage = "Unable to read the selected folder tree.")
            }
            return
        }

        preferencesStore.setLocalSyncTree(treeUri, label)
        _uiState.update {
            it.copy(
                localSyncTreeUri = treeUri,
                localSyncTreeLabel = label,
                localRootDocumentId = rootDocId,
                expandedLocalFolderIds = emptySet(),
                localFolderChildren = emptyMap(),
                loadingLocalFolderIds = emptySet(),
            )
        }
        loadLocalFolderChildren(treeUri = treeUri, documentId = rootDocId, relativePath = "")
    }

    fun unlinkLocalSyncFolder() {
        preferencesStore.clearLocalSyncTree()
        _uiState.update {
            it.copy(
                localSyncTreeUri = null,
                localSyncTreeLabel = null,
                localRootDocumentId = null,
                expandedLocalFolderIds = emptySet(),
                localFolderChildren = emptyMap(),
                loadingLocalFolderIds = emptySet(),
            )
        }
    }

    fun toggleLocalFolder(documentId: String, relativePath: String) {
        val state = _uiState.value
        val treeUri = state.localSyncTreeUri ?: return
        val currentlyExpanded = documentId in state.expandedLocalFolderIds
        val updatedExpanded = if (currentlyExpanded) {
            state.expandedLocalFolderIds - documentId
        } else {
            state.expandedLocalFolderIds + documentId
        }
        _uiState.update { it.copy(expandedLocalFolderIds = updatedExpanded) }

        if (!currentlyExpanded && documentId !in state.localFolderChildren) {
            localFolderPaths[documentId] = relativePath
            loadLocalFolderChildren(
                treeUri = treeUri,
                documentId = documentId,
                relativePath = relativePath,
            )
        }
    }

    fun refreshLocalSyncFolder() {
        val state = _uiState.value
        val treeUri = state.localSyncTreeUri ?: return
        val rootDocId = state.localRootDocumentId ?: return
        _uiState.update { it.copy(localFolderChildren = emptyMap()) }
        loadLocalFolderChildren(treeUri = treeUri, documentId = rootDocId, relativePath = "")
        state.expandedLocalFolderIds.forEach { folderId ->
            loadLocalFolderChildren(
                treeUri = treeUri,
                documentId = folderId,
                relativePath = localFolderPaths[folderId].orEmpty(),
            )
        }
    }

    private fun loadLocalFolderChildren(
        treeUri: Uri,
        documentId: String,
        relativePath: String,
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(loadingLocalFolderIds = it.loadingLocalFolderIds + documentId)
            }
            try {
                val children = repository.listLocalTreeChildren(
                    treeUri = treeUri,
                    parentDocumentId = documentId,
                    parentRelativePath = relativePath,
                )
                _uiState.update {
                    it.copy(
                        localFolderChildren = it.localFolderChildren + (documentId to children),
                        loadingLocalFolderIds = it.loadingLocalFolderIds - documentId,
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        loadingLocalFolderIds = it.loadingLocalFolderIds - documentId,
                        errorMessage = "Could not read local synced folder. Try relinking it.",
                    )
                }
            }
        }
    }

    fun saveApiKey(key: String) {
        apiKeyStore.saveApiKey(key)
        _uiState.update {
            it.copy(
                hasApiKey = apiKeyStore.hasApiKey(),
                requestApiKeyDialog = false,
            )
        }
    }

    fun clearApiKey() {
        apiKeyStore.clearApiKey()
        _uiState.update {
            it.copy(
                hasApiKey = false,
                requestApiKeyDialog = false,
            )
        }
    }

    fun consumeApiKeyDialogRequest() {
        _uiState.update { it.copy(requestApiKeyDialog = false) }
    }

    fun dismissSheet() {
        _uiState.update { it.copy(outputSheet = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    override fun onCleared() {
        renderJob?.cancel()
        prefetchJob?.cancel()
        aiJob?.cancel()
        pageCache.evictAll()
        super.onCleared()
    }

    private companion object {
        const val MAX_PAGE_CACHE_KB = 48 * 1024
    }
}
