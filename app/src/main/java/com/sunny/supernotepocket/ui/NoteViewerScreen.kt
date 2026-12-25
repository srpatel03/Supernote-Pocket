package com.sunny.supernotepocket.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TextSnippet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunny.supernotepocket.data.AiMode
import com.sunny.supernotepocket.data.AiScope
import com.sunny.supernotepocket.data.GeminiModelOption
import com.sunny.supernotepocket.data.PinnedDriveFolder
import com.sunny.supernotepocket.data.RenderedPage
import com.sunny.supernotepocket.data.ThemeMode
import com.sunny.supernotepocket.ui.theme.PaperBackground
import com.sunny.supernotepocket.ui.theme.isAppInDarkTheme
import kotlinx.coroutines.launch

private class OpenDocumentWithInitialUri : ActivityResultContract<Uri?, Uri?>() {
    override fun createIntent(context: Context, input: Uri?): Intent {
        return Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
            if (input != null) {
                putExtra(DocumentsContract.EXTRA_INITIAL_URI, input)
            }
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        return if (resultCode == Activity.RESULT_OK) intent?.data else null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteViewerScreen(
    viewModel: NoteViewerViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val isDark = isAppInDarkTheme(uiState.themeMode)

    var showApiKeyDialog by remember { mutableStateOf(false) }
    var showModelDialog by remember { mutableStateOf(false) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var pendingAiScopeMode by remember { mutableStateOf<AiMode?>(null) }
    var pendingDriveFolderName by remember { mutableStateOf<String?>(null) }
    var pendingPinUri by remember { mutableStateOf<Uri?>(null) }
    var renamingFolder by remember { mutableStateOf<PinnedDriveFolder?>(null) }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = OpenDocumentWithInitialUri(),
    ) { uri ->
        val folderName = pendingDriveFolderName
        pendingDriveFolderName = null
        if (uri != null) {
            viewModel.openNotebook(uri, folderNameOverride = folderName)
        }
    }

    val pickDefaultFolderAnchorLauncher = rememberLauncherForActivityResult(
        contract = OpenDocumentWithInitialUri(),
    ) { uri ->
        if (uri != null) {
            viewModel.setDefaultFolderFromDocumentUri(uri)
            scope.launch {
                snackbarHostState.showSnackbar("Default Google Drive folder saved")
            }
        }
    }

    val pinDriveFolderLauncher = rememberLauncherForActivityResult(
        contract = OpenDocumentWithInitialUri(),
    ) { uri ->
        if (uri != null) {
            pendingPinUri = uri
        }
    }

    val linkLocalFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.linkLocalSyncFolder(treeUri)
            scope.launch {
                snackbarHostState.showSnackbar("Local folder linked")
            }
        }
    }

    val launchOpenDocument: () -> Unit = {
        pendingDriveFolderName = null
        val initialUri = uiState.defaultFolderUri
        try {
            openDocumentLauncher.launch(initialUri)
        } catch (_: Exception) {
            openDocumentLauncher.launch(null)
        }
    }

    val launchOpenPinnedFolder: (PinnedDriveFolder) -> Unit = { folder ->
        pendingDriveFolderName = folder.name
        val anchorUri = Uri.parse(folder.anchorUri)
        try {
            openDocumentLauncher.launch(anchorUri)
        } catch (_: Exception) {
            openDocumentLauncher.launch(null)
        }
    }

    val launchFolderAnchorPicker: () -> Unit = {
        try {
            pickDefaultFolderAnchorLauncher.launch(uiState.defaultFolderUri)
        } catch (_: Exception) {
            pickDefaultFolderAnchorLauncher.launch(null)
        }
    }

    val launchPinDriveFolderPicker: () -> Unit = {
        try {
            pinDriveFolderLauncher.launch(uiState.defaultFolderUri)
        } catch (_: Exception) {
            pinDriveFolderLauncher.launch(null)
        }
    }

    // Intercept Back when viewing a notebook to open the navigation drawer instead of exiting.
    // Pressing Back again while the drawer is open exits the app normally.
    BackHandler(
        enabled = uiState.cachedFilePath != null &&
            !drawerState.isOpen &&
            !showOptionsSheet &&
            !showApiKeyDialog &&
            !showModelDialog &&
            pendingAiScopeMode == null &&
            uiState.outputSheet == null &&
            pendingPinUri == null &&
            renamingFolder == null,
    ) {
        scope.launch { drawerState.open() }
    }

    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearError()
    }

    LaunchedEffect(uiState.requestApiKeyDialog) {
        if (uiState.requestApiKeyDialog) {
            showApiKeyDialog = true
            viewModel.consumeApiKeyDialogRequest()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            NoteNavigationDrawerContent(
                uiState = uiState,
                onBrowseDrive = {
                    scope.launch { drawerState.close() }
                    launchOpenDocument()
                },
                onPinDriveFolder = {
                    scope.launch { drawerState.close() }
                    launchPinDriveFolderPicker()
                },
                onOpenPinnedFolder = { folder ->
                    scope.launch { drawerState.close() }
                    launchOpenPinnedFolder(folder)
                },
                onSetPinnedFolderAsDefault = { folder ->
                    viewModel.setPinnedFolderAsDefault(folder)
                    scope.launch {
                        snackbarHostState.showSnackbar("Default folder set to ${folder.name}")
                    }
                },
                onRequestRenamePinnedFolder = { folder ->
                    renamingFolder = folder
                },
                onRemovePinnedFolder = { folder ->
                    viewModel.removePinnedDriveFolder(folder.id)
                    scope.launch {
                        snackbarHostState.showSnackbar("Removed pinned folder")
                    }
                },
                onLinkLocalFolder = {
                    linkLocalFolderLauncher.launch(null)
                },
                onRefreshLocalFolder = {
                    viewModel.refreshLocalSyncFolder()
                },
                onUnlinkLocalFolder = {
                    viewModel.unlinkLocalSyncFolder()
                    scope.launch {
                        snackbarHostState.showSnackbar("Local folder unlinked")
                    }
                },
                onToggleLocalFolder = { docId, relPath ->
                    viewModel.toggleLocalFolder(docId, relPath)
                },
                onOpenLocalNote = { node ->
                    scope.launch { drawerState.close() }
                    val folderLabel = node.relativeFolderPath.ifBlank {
                        uiState.localSyncTreeLabel ?: "Local Folder"
                    }
                    viewModel.openNotebook(node.uri, folderNameOverride = folderLabel)
                },
                onOpenRecentNote = { entry ->
                    scope.launch { drawerState.close() }
                    viewModel.openNotebook(
                        uri = Uri.parse(entry.uri),
                        folderNameOverride = entry.folderName,
                    )
                },
                onRemoveRecentNote = { uriStr ->
                    viewModel.removeRecentNote(uriStr)
                },
                onClearRecentNotes = {
                    viewModel.clearRecentNotes()
                },
                onOpenOptions = {
                    scope.launch { drawerState.close() }
                    showOptionsSheet = true
                },
            )
        },
    ) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface,
                ),
                navigationIcon = {
                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Open navigation drawer",
                        )
                    }
                },
                title = {
                    Text(
                        text = uiState.fileName ?: "Supernote Pocket",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                },
                actions = {
                    IconButton(onClick = launchOpenDocument) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = "Open from Drive",
                        )
                    }
                    IconButton(onClick = { showApiKeyDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "Gemini API Key Settings",
                            tint = if (uiState.hasApiKey) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    IconButton(onClick = { showOptionsSheet = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Options",
                        )
                    }
                },
            )
        },
        bottomBar = {
            if (uiState.cachedFilePath != null && uiState.pageCount > 0) {
                BottomControlBar(
                    currentPageIndex = uiState.currentPageIndex,
                    pageCount = uiState.pageCount,
                    hasEmbeddedText = uiState.currentPage?.embeddedText?.isNotBlank() == true,
                    isLoadingPage = uiState.isLoadingPage,
                    isProcessingAi = uiState.isProcessingAi,
                    onPreviousPage = { viewModel.goToPreviousPage() },
                    onNextPage = { viewModel.goToNextPage() },
                    onEmbeddedText = { viewModel.showEmbeddedText() },
                    onTranscribe = {
                        if (uiState.pageCount <= 1) {
                            viewModel.runGemini(AiMode.TRANSCRIBE, AiScope.CURRENT_PAGE)
                        } else {
                            pendingAiScopeMode = AiMode.TRANSCRIBE
                        }
                    },
                    onSummarize = {
                        if (uiState.pageCount <= 1) {
                            viewModel.runGemini(AiMode.SUMMARIZE, AiScope.CURRENT_PAGE)
                        } else {
                            pendingAiScopeMode = AiMode.SUMMARIZE
                        }
                    },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
        ) {
            val currentPage = uiState.currentPage
            when {
                uiState.cachedFilePath == null && !uiState.isLoadingPage -> {
                    EmptyNotebookState(
                        defaultFolderLabel = uiState.defaultFolderLabel,
                        onBrowseClick = launchOpenDocument,
                    )
                }

                currentPage != null -> {
                    ZoomablePageViewer(
                        page = currentPage,
                        isDark = isDark,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            if (uiState.isLoadingPage) {
                LoadingOverlay(
                    message = if (uiState.currentPage == null) {
                        "Opening notebook…"
                    } else {
                        "Rendering page ${uiState.currentPageIndex + 1}…"
                    },
                )
            } else if (uiState.isProcessingAi) {
                val aiLabel = uiState.aiProgressMessage ?: when (uiState.activeAiMode) {
                    AiMode.TRANSCRIBE -> "Transcribing page to Markdown…"
                    AiMode.SUMMARIZE -> "Summarizing page with Gemini…"
                    null -> "Processing with Gemini…"
                }
                LoadingOverlay(
                    message = aiLabel,
                    onCancel = { viewModel.cancelAiProcessing() },
                )
            }
        }
    }
    }

    val scopeMode = pendingAiScopeMode
    if (scopeMode != null) {
        AiScopeDialog(
            mode = scopeMode,
            currentPageIndex = uiState.currentPageIndex,
            pageCount = uiState.pageCount,
            onDismiss = { pendingAiScopeMode = null },
            onSelectScope = { scopeChoice ->
                pendingAiScopeMode = null
                viewModel.runGemini(scopeMode, scopeChoice)
            },
        )
    }

    val pinUri = pendingPinUri
    if (pinUri != null) {
        val suggestedName = remember(pinUri) { viewModel.suggestFolderNameForUri(pinUri) }
        FolderNameDialog(
            title = "Pin Google Drive Folder",
            initialName = suggestedName,
            confirmLabel = "Pin Folder",
            supportingText = "Name this folder shortcut. Tapping it opens Google Drive directly in that file's parent folder.",
            onDismiss = { pendingPinUri = null },
            onConfirm = { name ->
                viewModel.pinDriveFolder(pinUri, name)
                pendingPinUri = null
                scope.launch {
                    snackbarHostState.showSnackbar("Pinned \"$name\"")
                }
            },
        )
    }

    val folderToRename = renamingFolder
    if (folderToRename != null) {
        FolderNameDialog(
            title = "Rename Folder",
            initialName = folderToRename.name,
            confirmLabel = "Save",
            onDismiss = { renamingFolder = null },
            onConfirm = { newName ->
                viewModel.renamePinnedDriveFolder(folderToRename.id, newName)
                renamingFolder = null
            },
        )
    }

    if (showOptionsSheet) {
        val optionsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showOptionsSheet = false },
            sheetState = optionsSheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            OptionsSheetBody(
                themeMode = uiState.themeMode,
                defaultFolderLabel = uiState.defaultFolderLabel,
                hasDefaultFolder = uiState.defaultFolderUri != null,
                canUseCurrentNotebook = uiState.currentNotebookUri != null,
                selectedGeminiModel = uiState.selectedGeminiModel,
                selectedGeminiModelLabel = uiState.availableGeminiModels
                    .firstOrNull { it.id == uiState.selectedGeminiModel }
                    ?.displayName
                    ?: uiState.selectedGeminiModel,
                hasApiKey = uiState.hasApiKey,
                onThemeModeChange = { viewModel.setThemeMode(it) },
                onSelectDefaultFolder = {
                    showOptionsSheet = false
                    launchFolderAnchorPicker()
                },
                onUseCurrentNotebookFolder = {
                    viewModel.setDefaultFolderFromCurrentNotebook()
                    scope.launch {
                        snackbarHostState.showSnackbar("Current notebook's folder saved as default")
                    }
                },
                onClearDefaultFolder = {
                    viewModel.clearDefaultFolder()
                    scope.launch {
                        snackbarHostState.showSnackbar("Default folder cleared")
                    }
                },
                onOpenModelDialog = {
                    showOptionsSheet = false
                    showModelDialog = true
                },
                onOpenApiKeyDialog = {
                    showOptionsSheet = false
                    showApiKeyDialog = true
                },
            )
        }
    }

    val sheetContent = uiState.outputSheet
    if (sheetContent != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.dismissSheet() },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            OutputSheetBody(
                title = sheetContent.title,
                body = sheetContent.body,
                onCopy = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText(sheetContent.title, sheetContent.body))
                    scope.launch {
                        snackbarHostState.showSnackbar("Copied to clipboard")
                    }
                },
                onShare = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, sheetContent.title)
                        putExtra(Intent.EXTRA_TEXT, sheetContent.body)
                    }
                    context.startActivity(
                        Intent.createChooser(sendIntent, "Share note output")
                    )
                },
            )
        }
    }

    if (showModelDialog) {
        GeminiModelSelectorDialog(
            selectedModelId = uiState.selectedGeminiModel,
            models = uiState.availableGeminiModels,
            isRefreshing = uiState.isRefreshingModels,
            onRefresh = { viewModel.refreshAvailableGeminiModels() },
            onSelectModel = { modelId, displayName ->
                viewModel.setGeminiModel(modelId)
                showModelDialog = false
                scope.launch {
                    snackbarHostState.showSnackbar("Gemini model set to $displayName")
                }
            },
            onDismiss = { showModelDialog = false },
        )
    }

    if (showApiKeyDialog) {
        ApiKeyDialog(
            hasExistingKey = uiState.hasApiKey,
            onDismiss = { showApiKeyDialog = false },
            onSave = { key ->
                viewModel.saveApiKey(key)
                showApiKeyDialog = false
                scope.launch {
                    snackbarHostState.showSnackbar("Gemini API key saved securely")
                }
            },
            onClear = {
                viewModel.clearApiKey()
                showApiKeyDialog = false
                scope.launch {
                    snackbarHostState.showSnackbar("Gemini API key cleared")
                }
            },
        )
    }
}

@Composable
private fun EmptyNotebookState(
    defaultFolderLabel: String?,
    onBrowseClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.size(88.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Supernote Pocket",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Open a .note notebook from Google Drive to read pages offline, view embedded recognition text, or transcribe individual pages with Gemini.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = onBrowseClick,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
        ) {
            Icon(
                imageVector = Icons.Default.FolderOpen,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(text = "Browse Google Drive")
        }
        if (!defaultFolderLabel.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Default folder: $defaultFolderLabel",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ZoomablePageViewer(
    page: RenderedPage,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    var scale by remember(page.pageIndex) { mutableFloatStateOf(1f) }
    var offset by remember(page.pageIndex) { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val imageBitmap = remember(page.bitmap) { page.bitmap.asImageBitmap() }

    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
            .onSizeChanged { containerSize = it }
            .pointerInput(page.pageIndex) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.2f
                        }
                    },
                )
            }
            .pointerInput(page.pageIndex) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                    if (newScale <= 1f) {
                        scale = 1f
                        offset = Offset.Zero
                    } else {
                        val maxOffsetX = (containerSize.width * (newScale - 1f)) / 2f
                        val maxOffsetY = (containerSize.height * (newScale - 1f)) / 2f
                        val updatedOffset = offset + pan
                        scale = newScale
                        offset = Offset(
                            x = updatedOffset.x.coerceIn(-maxOffsetX, maxOffsetX),
                            y = updatedOffset.y.coerceIn(-maxOffsetY, maxOffsetY),
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = PaperBackground,
            shape = RoundedCornerShape(if (isDark) 8.dp else 0.dp),
            border = if (isDark) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            } else {
                null
            },
            shadowElevation = if (isDark) 4.dp else 0.dp,
            modifier = Modifier
                .padding(8.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        ) {
            Image(
                bitmap = imageBitmap,
                contentDescription = "Supernote page ${page.pageIndex + 1}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun BottomControlBar(
    currentPageIndex: Int,
    pageCount: Int,
    hasEmbeddedText: Boolean,
    isLoadingPage: Boolean,
    isProcessingAi: Boolean,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onEmbeddedText: () -> Unit,
    onTranscribe: () -> Unit,
    onSummarize: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Row 1: Prev | Page X of Y | Next
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                OutlinedButton(
                    onClick = onPreviousPage,
                    enabled = currentPageIndex > 0 && !isLoadingPage && !isProcessingAi,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Prev")
                }

                Text(
                    text = "Page ${currentPageIndex + 1} of $pageCount",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )

                OutlinedButton(
                    onClick = onNextPage,
                    enabled = currentPageIndex < pageCount - 1 && !isLoadingPage && !isProcessingAi,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text("Next")
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // Row 2: Embedded Text | To Markdown | Summarize
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onEmbeddedText,
                    enabled = hasEmbeddedText && !isLoadingPage && !isProcessingAi,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.TextSnippet,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Embedded Text",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }

                Button(
                    onClick = onTranscribe,
                    enabled = !isLoadingPage && !isProcessingAi,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "To Markdown",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }

                Button(
                    onClick = onSummarize,
                    enabled = !isLoadingPage && !isProcessingAi,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Summarize,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Summarize",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingOverlay(
    message: String,
    onCancel: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.25f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                if (onCancel != null) {
                    TextButton(onClick = onCancel) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}

@Composable
private fun AiScopeDialog(
    mode: AiMode,
    currentPageIndex: Int,
    pageCount: Int,
    onDismiss: () -> Unit,
    onSelectScope: (AiScope) -> Unit,
) {
    val title = when (mode) {
        AiMode.TRANSCRIBE -> "To Markdown"
        AiMode.SUMMARIZE -> "Summarize"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Choose whether to send only the current page or the entire notebook to Gemini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { onSelectScope(AiScope.CURRENT_PAGE) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Current Page (Page ${currentPageIndex + 1})")
                }
                FilledTonalButton(
                    onClick = { onSelectScope(AiScope.WHOLE_NOTE) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Whole Note ($pageCount pages)")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OptionsSheetBody(
    themeMode: ThemeMode,
    defaultFolderLabel: String?,
    hasDefaultFolder: Boolean,
    canUseCurrentNotebook: Boolean,
    selectedGeminiModel: String,
    selectedGeminiModelLabel: String,
    hasApiKey: Boolean,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSelectDefaultFolder: () -> Unit,
    onUseCurrentNotebookFolder: () -> Unit,
    onClearDefaultFolder: () -> Unit,
    onOpenModelDialog: () -> Unit,
    onOpenApiKeyDialog: () -> Unit,
) {
    val themeOptions = listOf(
        ThemeMode.LIGHT to "Light",
        ThemeMode.DARK to "Dark",
        ThemeMode.SYSTEM to "System",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            text = "Options",
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )

        // 1. Appearance
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Appearance",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                themeOptions.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        selected = themeMode == mode,
                        onClick = { onThemeModeChange(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = themeOptions.size,
                        ),
                    ) {
                        Text(label)
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // 2. Default Google Drive Folder
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Default Google Drive Folder",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = defaultFolderLabel ?: "Not set — opens Drive's default location",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Choose any .note file inside your target Google Drive folder. Android will open directly to that folder when browsing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onSelectDefaultFolder,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Select in Google Drive",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (hasDefaultFolder) {
                    OutlinedButton(onClick = onClearDefaultFolder) {
                        Text("Clear")
                    }
                }
            }

            if (canUseCurrentNotebook) {
                FilledTonalButton(
                    onClick = onUseCurrentNotebookFolder,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Use Current Notebook's Folder")
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // 3. Gemini Model
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Gemini Model",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = selectedGeminiModelLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = selectedGeminiModel,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(onClick = onOpenModelDialog) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Change")
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // 4. Gemini API Key
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Gemini API Key",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (hasApiKey) "Saved" else "Not configured",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (hasApiKey) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            OutlinedButton(onClick = onOpenApiKeyDialog) {
                Icon(
                    imageVector = Icons.Default.Key,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (hasApiKey) "Manage" else "Set Key")
            }
        }
    }
}

@Composable
private fun OutputSheetBody(
    title: String,
    body: String,
    onCopy: () -> Unit,
    onShare: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilledTonalButton(
                onClick = onCopy,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Copy")
            }
            Button(
                onClick = onShare,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Share")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp),
        ) {
            SelectionContainer {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                )
            }
        }
    }
}

@Composable
private fun GeminiModelSelectorDialog(
    selectedModelId: String,
    models: List<GeminiModelOption>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onSelectModel: (modelId: String, displayName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var customModelInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Gemini Model")
                TextButton(
                    onClick = onRefresh,
                    enabled = !isRefreshing,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Refresh from API", style = MaterialTheme.typography.labelMedium)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    models.forEach { option ->
                        val isSelected = option.id == selectedModelId
                        Surface(
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                Color.Transparent
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectModel(option.id, option.displayName) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { onSelectModel(option.id, option.displayName) },
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.displayName,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = option.id,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (option.description.isNotBlank()) {
                                        Text(
                                            text = option.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = customModelInput,
                        onValueChange = { customModelInput = it },
                        label = { Text("Custom Model ID") },
                        placeholder = { Text("e.g. gemini-helium") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val cleaned = customModelInput.trim().removePrefix("models/")
                            if (cleaned.isNotEmpty()) {
                                onSelectModel(cleaned, cleaned)
                            }
                        },
                        enabled = customModelInput.isNotBlank(),
                    ) {
                        Text("Use")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun ApiKeyDialog(
    hasExistingKey: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onClear: () -> Unit,
) {
    var apiKeyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = if (hasExistingKey) "Update Gemini API Key" else "Gemini API Key")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Stored locally with Android EncryptedSharedPreferences and sent only when you tap To Markdown or Summarize.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("API Key") },
                    placeholder = {
                        Text(if (hasExistingKey) "Enter new key to replace saved key" else "AIza...")
                    },
                    singleLine = true,
                    visualTransformation = if (showKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) {
                                    Icons.Default.VisibilityOff
                                } else {
                                    Icons.Default.Visibility
                                },
                                contentDescription = if (showKey) "Hide API key" else "Show API key",
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            Row {
                if (hasExistingKey) {
                    TextButton(onClick = onClear) {
                        Text("Clear")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(apiKeyInput) },
                enabled = apiKeyInput.isNotBlank(),
            ) {
                Text("Save")
            }
        },
    )
}
