package com.sunny.supernotepocket.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

data class PinnedDriveFolder(
    val id: String,
    val name: String,
    val anchorUri: String,
)

data class RecentNoteEntry(
    val uri: String,
    val fileName: String,
    val folderName: String,
    val lastOpenedAt: Long,
)

class AppPreferencesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    fun getThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        return ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun getDefaultFolderUri(): Uri? {
        val raw = prefs.getString(KEY_DEFAULT_FOLDER_URI, null)?.takeIf { it.isNotBlank() }
        return raw?.let { Uri.parse(it) }
    }

    fun getDefaultFolderLabel(): String? {
        return prefs.getString(KEY_DEFAULT_FOLDER_LABEL, null)?.takeIf { it.isNotBlank() }
    }

    fun setDefaultFolder(uri: Uri, label: String) {
        prefs.edit()
            .putString(KEY_DEFAULT_FOLDER_URI, uri.toString())
            .putString(KEY_DEFAULT_FOLDER_LABEL, label)
            .apply()
    }

    fun clearDefaultFolder() {
        prefs.edit()
            .remove(KEY_DEFAULT_FOLDER_URI)
            .remove(KEY_DEFAULT_FOLDER_LABEL)
            .apply()
    }

    fun getPinnedDriveFolders(): List<PinnedDriveFolder> {
        val raw = prefs.getString(KEY_PINNED_DRIVE_FOLDERS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val name = obj.optString("name")
                    val anchorUri = obj.optString("anchorUri")
                    if (id.isNotBlank() && name.isNotBlank() && anchorUri.isNotBlank()) {
                        add(PinnedDriveFolder(id = id, name = name, anchorUri = anchorUri))
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun savePinnedDriveFolders(folders: List<PinnedDriveFolder>) {
        val array = JSONArray()
        for (folder in folders) {
            array.put(
                JSONObject()
                    .put("id", folder.id)
                    .put("name", folder.name)
                    .put("anchorUri", folder.anchorUri),
            )
        }
        prefs.edit().putString(KEY_PINNED_DRIVE_FOLDERS, array.toString()).apply()
    }

    fun getRecentNotes(): List<RecentNoteEntry> {
        val raw = prefs.getString(KEY_RECENT_NOTES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val uri = obj.optString("uri")
                    val fileName = obj.optString("fileName")
                    val folderName = obj.optString("folderName").ifBlank { "Google Drive" }
                    val lastOpenedAt = obj.optLong("lastOpenedAt", 0L)
                    if (uri.isNotBlank() && fileName.isNotBlank()) {
                        add(
                            RecentNoteEntry(
                                uri = uri,
                                fileName = fileName,
                                folderName = folderName,
                                lastOpenedAt = lastOpenedAt,
                            ),
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveRecentNotes(notes: List<RecentNoteEntry>) {
        val array = JSONArray()
        for (note in notes.take(MAX_RECENT_NOTES)) {
            array.put(
                JSONObject()
                    .put("uri", note.uri)
                    .put("fileName", note.fileName)
                    .put("folderName", note.folderName)
                    .put("lastOpenedAt", note.lastOpenedAt),
            )
        }
        prefs.edit().putString(KEY_RECENT_NOTES, array.toString()).apply()
    }

    fun getLocalSyncTreeUri(): Uri? {
        val raw = prefs.getString(KEY_LOCAL_SYNC_TREE_URI, null)?.takeIf { it.isNotBlank() }
        return raw?.let { Uri.parse(it) }
    }

    fun getLocalSyncTreeLabel(): String? {
        return prefs.getString(KEY_LOCAL_SYNC_TREE_LABEL, null)?.takeIf { it.isNotBlank() }
    }

    fun setLocalSyncTree(uri: Uri, label: String) {
        prefs.edit()
            .putString(KEY_LOCAL_SYNC_TREE_URI, uri.toString())
            .putString(KEY_LOCAL_SYNC_TREE_LABEL, label)
            .apply()
    }

    fun clearLocalSyncTree() {
        prefs.edit()
            .remove(KEY_LOCAL_SYNC_TREE_URI)
            .remove(KEY_LOCAL_SYNC_TREE_LABEL)
            .apply()
    }

    fun getGeminiModel(): String {
        return prefs.getString(KEY_GEMINI_MODEL, DEFAULT_GEMINI_MODEL)
            ?.trim()
            ?.removePrefix("models/")
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_GEMINI_MODEL
    }

    fun setGeminiModel(modelId: String) {
        val normalized = modelId.trim().removePrefix("models/").ifBlank { DEFAULT_GEMINI_MODEL }
        prefs.edit().putString(KEY_GEMINI_MODEL, normalized).apply()
    }

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-helium"
        private const val PREFS_NAME = "supernote_pocket_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DEFAULT_FOLDER_URI = "default_folder_uri"
        private const val KEY_DEFAULT_FOLDER_LABEL = "default_folder_label"
        private const val KEY_PINNED_DRIVE_FOLDERS = "pinned_drive_folders"
        private const val KEY_RECENT_NOTES = "recent_notes"
        private const val KEY_LOCAL_SYNC_TREE_URI = "local_sync_tree_uri"
        private const val KEY_LOCAL_SYNC_TREE_LABEL = "local_sync_tree_label"
        private const val KEY_GEMINI_MODEL = "gemini_model_id"
        private const val MAX_RECENT_NOTES = 30
    }
}
