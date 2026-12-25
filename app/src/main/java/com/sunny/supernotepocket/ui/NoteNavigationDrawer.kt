package com.sunny.supernotepocket.ui

import android.net.Uri
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sunny.supernotepocket.data.LocalTreeNode
import com.sunny.supernotepocket.data.PinnedDriveFolder
import com.sunny.supernotepocket.data.RecentNoteEntry

private data class FlattenedTreeRow(
    val node: LocalTreeNode,
    val depth: Int,
    val isExpanded: Boolean,
    val isLoading: Boolean,
)

private fun flattenLocalTree(
    parentDocumentId: String,
    depth: Int,
    childrenMap: Map<String, List<LocalTreeNode>>,
    expandedIds: Set<String>,
    loadingIds: Set<String>,
    out: MutableList<FlattenedTreeRow>,
) {
    val children = childrenMap[parentDocumentId] ?: return
    for (node in children) {
        val isExpanded = node.isDirectory && node.documentId in expandedIds
        val isLoading = node.isDirectory && node.documentId in loadingIds
        out.add(
            FlattenedTreeRow(
                node = node,
                depth = depth,
                isExpanded = isExpanded,
                isLoading = isLoading,
            ),
        )
        if (isExpanded) {
            flattenLocalTree(
                parentDocumentId = node.documentId,
                depth = depth + 1,
                childrenMap = childrenMap,
                expandedIds = expandedIds,
                loadingIds = loadingIds,
                out = out,
            )
        }
    }
}

@Composable
fun NoteNavigationDrawerContent(
    uiState: NoteViewerUiState,
    onBrowseDrive: () -> Unit,
    onPinDriveFolder: () -> Unit,
    onOpenPinnedFolder: (PinnedDriveFolder) -> Unit,
    onSetPinnedFolderAsDefault: (PinnedDriveFolder) -> Unit,
    onRequestRenamePinnedFolder: (PinnedDriveFolder) -> Unit,
    onRemovePinnedFolder: (PinnedDriveFolder) -> Unit,
    onLinkLocalFolder: () -> Unit,
    onRefreshLocalFolder: () -> Unit,
    onUnlinkLocalFolder: () -> Unit,
    onToggleLocalFolder: (documentId: String, relativePath: String) -> Unit,
    onOpenLocalNote: (LocalTreeNode) -> Unit,
    onOpenRecentNote: (RecentNoteEntry) -> Unit,
    onRemoveRecentNote: (String) -> Unit,
    onClearRecentNotes: () -> Unit,
    onOpenOptions: () -> Unit,
) {
    val activeUriString = uiState.currentNotebookUri?.toString()
    val defaultUriString = uiState.defaultFolderUri?.toString()

    val flattenedLocalRows = remember(
        uiState.localRootDocumentId,
        uiState.localFolderChildren,
        uiState.expandedLocalFolderIds,
        uiState.loadingLocalFolderIds,
    ) {
        val rootId = uiState.localRootDocumentId
        if (rootId == null) {
            emptyList()
        } else {
            mutableListOf<FlattenedTreeRow>().also { out ->
                flattenLocalTree(
                    parentDocumentId = rootId,
                    depth = 0,
                    childrenMap = uiState.localFolderChildren,
                    expandedIds = uiState.expandedLocalFolderIds,
                    loadingIds = uiState.loadingLocalFolderIds,
                    out = out,
                )
            }
        }
    }

    val groupedRecents = remember(uiState.recentNotes) {
        uiState.recentNotes.groupBy { it.folderName }
    }
    var collapsedRecentGroups by remember { mutableStateOf(emptySet<String>()) }

    ModalDrawerSheet(
        modifier = Modifier.widthIn(max = 330.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Text(
                    text = "Supernote Pocket",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Folders & Notes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onBrowseDrive,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Browse Google Drive")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Scrollable Drawer Body
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Section 1: Pinned Google Drive Folders
                item(key = "header_drive") {
                    DrawerSectionHeader(
                        title = "Google Drive Folders",
                        trailing = {
                            TextButton(
                                onClick = onPinDriveFolder,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Pin", style = MaterialTheme.typography.labelMedium)
                            }
                        },
                    )
                }

                if (uiState.pinnedDriveFolders.isEmpty()) {
                    item(key = "empty_drive") {
                        Text(
                            text = "Pin a Drive folder to jump straight to it with one tap.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                } else {
                    items(
                        items = uiState.pinnedDriveFolders,
                        key = { "pin_${it.id}" },
                    ) { folder ->
                        PinnedDriveFolderRow(
                            folder = folder,
                            isDefault = folder.anchorUri == defaultUriString,
                            onClick = { onOpenPinnedFolder(folder) },
                            onSetDefault = { onSetPinnedFolderAsDefault(folder) },
                            onRename = { onRequestRenamePinnedFolder(folder) },
                            onRemove = { onRemovePinnedFolder(folder) },
                        )
                    }
                }

                item(key = "divider_local") {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }

                // Section 2: Local Synced Folder (Live Nested Tree)
                item(key = "header_local") {
                    DrawerSectionHeader(
                        title = "Local Synced Folder",
                        trailing = {
                            if (uiState.localSyncTreeUri == null) {
                                TextButton(
                                    onClick = onLinkLocalFolder,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                ) {
                                    Text("Link", style = MaterialTheme.typography.labelMedium)
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = onRefreshLocalFolder,
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Refresh local folder",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = onLinkLocalFolder,
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FolderOpen,
                                            contentDescription = "Change local folder",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = onUnlinkLocalFolder,
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LinkOff,
                                            contentDescription = "Unlink local folder",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        },
                    )
                }

                if (uiState.localSyncTreeUri == null) {
                    item(key = "empty_local") {
                        Text(
                            text = "Link a folder on your phone (e.g. synced with Autosync/FolderSync) for live nested browsing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                } else {
                    item(key = "local_root_label") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = uiState.localSyncTreeLabel ?: "Synced Folder",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val rootLoading = uiState.localRootDocumentId in uiState.loadingLocalFolderIds
                            if (rootLoading) {
                                Spacer(modifier = Modifier.width(8.dp))
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    strokeWidth = 2.dp,
                                )
                            }
                        }
                    }

                    if (flattenedLocalRows.isEmpty() && uiState.localRootDocumentId !in uiState.loadingLocalFolderIds) {
                        item(key = "local_empty_nodes") {
                            Text(
                                text = "No .note files or subfolders found.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    } else {
                        items(
                            items = flattenedLocalRows,
                            key = { "local_${it.node.documentId}" },
                        ) { row ->
                            LocalTreeItemRow(
                                row = row,
                                isActive = row.node.uri.toString() == activeUriString,
                                onClick = {
                                    if (row.node.isDirectory) {
                                        onToggleLocalFolder(
                                            row.node.documentId,
                                            row.node.relativeFolderPath,
                                        )
                                    } else {
                                        onOpenLocalNote(row.node)
                                    }
                                },
                            )
                        }
                    }
                }

                item(key = "divider_recents") {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }

                // Section 3: Saved & Recent Notes (Grouped by Folder)
                item(key = "header_recents") {
                    DrawerSectionHeader(
                        title = "Saved & Recent Notes",
                        trailing = {
                            if (uiState.recentNotes.isNotEmpty()) {
                                TextButton(
                                    onClick = onClearRecentNotes,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                ) {
                                    Text("Clear", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        },
                    )
                }

                if (groupedRecents.isEmpty()) {
                    item(key = "empty_recents") {
                        Text(
                            text = "Notes you open will appear here grouped by folder.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                } else {
                    groupedRecents.forEach { (folderName, notes) ->
                        val isCollapsed = folderName in collapsedRecentGroups
                        item(key = "rgroup_$folderName") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        collapsedRecentGroups = if (isCollapsed) {
                                            collapsedRecentGroups - folderName
                                        } else {
                                            collapsedRecentGroups + folderName
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (isCollapsed) {
                                        Icons.Default.ExpandMore
                                    } else {
                                        Icons.Default.ExpandLess
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = folderName,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Text(
                                        text = notes.size.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }

                        if (!isCollapsed) {
                            items(
                                items = notes,
                                key = { "rnote_${it.uri}" },
                            ) { entry ->
                                RecentNoteRow(
                                    entry = entry,
                                    isActive = entry.uri == activeUriString,
                                    onClick = { onOpenRecentNote(entry) },
                                    onRemove = { onRemoveRecentNote(entry.uri) },
                                )
                            }
                        }
                    }
                }
            }

            // Footer
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenOptions)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Options",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (uiState.cachedFilePath != null) {
                    Text(
                        text = "Back exits",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerSectionHeader(
    title: String,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        trailing()
    }
}

@Composable
private fun PinnedDriveFolderRow(
    folder: PinnedDriveFolder,
    isDefault: Boolean,
    onClick: () -> Unit,
    onSetDefault: () -> Unit,
    onRename: () -> Unit,
    onRemove: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        color = if (isDefault) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Cloud,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isDefault) {
                    Text(
                        text = "Default",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Folder actions",
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    if (!isDefault) {
                        DropdownMenuItem(
                            text = { Text("Set as Default") },
                            onClick = {
                                menuExpanded = false
                                onSetDefault()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Remove") },
                        onClick = {
                            menuExpanded = false
                            onRemove()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalTreeItemRow(
    row: FlattenedTreeRow,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    val startPadding = (12 + (row.depth * 18)).dp
    Surface(
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = startPadding, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (row.node.isDirectory) {
                if (row.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = if (row.isExpanded) {
                            Icons.Default.ExpandLess
                        } else {
                            Icons.Default.ExpandMore
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = if (row.isExpanded) {
                        Icons.Default.FolderOpen
                    } else {
                        Icons.Default.Folder
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp),
                )
            } else {
                Spacer(modifier = Modifier.width(12.dp))
                Icon(
                    imageVector = Icons.Default.Description,
                    contentDescription = null,
                    tint = if (isActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(17.dp),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = row.node.name,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isActive || row.node.isDirectory) {
                        FontWeight.Medium
                    } else {
                        FontWeight.Normal
                    },
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RecentNoteRow(
    entry: RecentNoteEntry,
    isActive: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    Surface(
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = null,
                tint = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = entry.fileName,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove from recents",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
fun FolderNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    supportingText: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var nameInput by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!supportingText.isNullOrBlank()) {
                    Text(
                        text = supportingText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(nameInput.trim()) },
                enabled = nameInput.isNotBlank(),
            ) {
                Text(confirmLabel)
            }
        },
    )
}
