package com.example.sync

import android.content.Context

data class SyncMetadataSnapshot(
    val isConnected: Boolean = false,
    val lastSyncAt: Long = 0L,
    val lastSummary: String = "",
    val driveFolderId: String? = null,
    val manifestFileId: String? = null
)

/**
 * Stores only non-sensitive Google Drive sync metadata (never OAuth tokens).
 */
class DriveSyncPrefs(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(): SyncMetadataSnapshot = SyncMetadataSnapshot(
        isConnected = prefs.getBoolean(KEY_CONNECTED, false),
        lastSyncAt = prefs.getLong(KEY_LAST_SYNC_AT, 0L),
        lastSummary = prefs.getString(KEY_LAST_SUMMARY, "") ?: "",
        driveFolderId = prefs.getString(KEY_FOLDER_ID, null),
        manifestFileId = prefs.getString(KEY_MANIFEST_ID, null)
    )

    fun saveConnected(folderId: String?, manifestFileId: String?, lastSyncAt: Long, summary: String) {
        prefs.edit()
            .putBoolean(KEY_CONNECTED, true)
            .putString(KEY_FOLDER_ID, folderId)
            .putString(KEY_MANIFEST_ID, manifestFileId)
            .putLong(KEY_LAST_SYNC_AT, lastSyncAt)
            .putString(KEY_LAST_SUMMARY, summary)
            .apply()
    }

    fun disconnect() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "drive_sync_prefs"
        private const val KEY_CONNECTED = "is_connected"
        private const val KEY_LAST_SYNC_AT = "last_sync_at"
        private const val KEY_LAST_SUMMARY = "last_summary"
        private const val KEY_FOLDER_ID = "drive_folder_id"
        private const val KEY_MANIFEST_ID = "manifest_file_id"
    }
}
