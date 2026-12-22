package com.example.sync

import com.example.data.Difficulty
import com.example.data.QuestionRepository
import com.example.data.RepeatLevel
import com.example.data.ReviewResult
import com.example.data.WrongQuestionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class SyncReport(
    val uploadedCount: Int,
    val downloadedCount: Int,
    val deletedCount: Int,
    val totalSynced: Int,
    val syncedAt: Long
) {
    fun toSummaryText(): String {
        val parts = mutableListOf<String>()
        if (uploadedCount > 0) parts.add("$uploadedCount yüklendi")
        if (downloadedCount > 0) parts.add("$downloadedCount indirildi")
        if (deletedCount > 0) parts.add("$deletedCount kaldırıldı")
        return if (parts.isEmpty()) {
            "Her şey güncel ($totalSynced soru)"
        } else {
            "${parts.joinToString(" • ")} ($totalSynced soru)"
        }
    }
}

private data class ManifestEntry(
    val syncUuid: String,
    val examType: String,
    val subjectId: String,
    val topic: String,
    val errorReason: String,
    val difficulty: String,
    val note: String,
    val isSolved: Boolean,
    val isFavorite: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean,
    val driveFileId: String?,
    val repeatLevel: String = RepeatLevel.MEDIUM.id,
    val repeatStep: Int = 0,
    val nextReviewAt: Long = createdAt,
    val lastReviewedAt: Long = 0L,
    val wrongCount: Int = 0,
    val correctStreak: Int = 0,
    val lastResult: String = ReviewResult.NONE.id
)

class DriveSyncManager(
    private val repository: QuestionRepository,
    private val prefs: DriveSyncPrefs,
    private val driveClient: DriveRestClient = DriveRestClient()
) {

    suspend fun syncWithAccessToken(
        accessToken: String,
        onProgress: (String) -> Unit = {}
    ): SyncReport = withContext(Dispatchers.IO) {
        val snapshot = prefs.read()
        val dao = repository.dao
        val photoStorage = repository.photoStorage

        onProgress("Drive klasörü kontrol ediliyor…")
        val folderId = resolveFolderId(accessToken, snapshot.driveFolderId)

        onProgress("Kayıt listesi okunuyor…")
        val manifestFileId = resolveManifestFileId(accessToken, folderId, snapshot.manifestFileId)
        val remoteEntries = if (manifestFileId != null) {
            runCatching {
                val bytes = driveClient.downloadBytes(accessToken, manifestFileId)
                parseManifest(String(bytes, Charsets.UTF_8))
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        // Backfill missing syncUuid for questions created before Drive sync existed
        val rawLocalRows = dao.getAllIncludingDeleted()
        val localRows = rawLocalRows.map { row ->
            if (row.syncUuid.isBlank()) {
                val newUuid = UUID.randomUUID().toString()
                dao.updateSyncUuid(row.id, newUuid)
                row.copy(syncUuid = newUuid)
            } else {
                row
            }
        }

        val localByUuid = localRows.associateBy { it.syncUuid }
        val remoteByUuid = remoteEntries.associateBy { it.syncUuid }
        val allUuids = (localByUuid.keys + remoteByUuid.keys).distinct()

        val mergedManifest = mutableListOf<ManifestEntry>()
        var uploadedCount = 0
        var downloadedCount = 0
        var deletedCount = 0
        var manifestNeedsUpload = manifestFileId == null

        for (uuid in allUuids) {
            val local = localByUuid[uuid]
            val remote = remoteByUuid[uuid]

            when {
                local != null && remote == null -> {
                    manifestNeedsUpload = true
                    if (local.isDeleted) {
                        if (!local.driveFileId.isNullOrBlank()) {
                            driveClient.deleteFileQuietly(accessToken, local.driveFileId)
                        }
                        mergedManifest.add(local.toManifestEntry(driveFileId = null))
                    } else {
                        val fileId = ensureLocalPhotoUploaded(accessToken, folderId, local, onProgress)
                        if (fileId != null && fileId != local.driveFileId) {
                            dao.updateDriveFileId(local.id, fileId)
                            uploadedCount++
                        }
                        mergedManifest.add(local.toManifestEntry(driveFileId = fileId))
                    }
                }

                local == null && remote != null -> {
                    if (!remote.isDeleted && !remote.driveFileId.isNullOrBlank()) {
                        onProgress("Yeni soru indiriliyor…")
                        val localPath = runCatching {
                            val bytes = driveClient.downloadBytes(accessToken, remote.driveFileId)
                            if (bytes.isNotEmpty()) photoStorage.saveDownloadedPhoto(bytes, remote.syncUuid) else null
                        }.getOrNull()
                        if (localPath != null) {
                            dao.insert(
                                WrongQuestionEntity(
                                    examType = remote.examType,
                                    subjectId = remote.subjectId,
                                    photoPath = localPath,
                                    topic = remote.topic,
                                    errorReason = remote.errorReason,
                                    difficulty = remote.difficulty,
                                    note = remote.note,
                                    isSolved = remote.isSolved,
                                    isFavorite = remote.isFavorite,
                                    createdAt = remote.createdAt,
                                    updatedAt = remote.updatedAt,
                                    syncUuid = remote.syncUuid,
                                    driveFileId = remote.driveFileId,
                                    isDeleted = false,
                                    repeatLevel = remote.repeatLevel,
                                    repeatStep = remote.repeatStep,
                                    nextReviewAt = remote.nextReviewAt,
                                    lastReviewedAt = remote.lastReviewedAt,
                                    wrongCount = remote.wrongCount,
                                    correctStreak = remote.correctStreak,
                                    lastResult = remote.lastResult
                                )
                            )
                            downloadedCount++
                        }
                    }
                    mergedManifest.add(remote)
                }

                local != null && remote != null -> {
                    when {
                        local.updatedAt > remote.updatedAt -> {
                            manifestNeedsUpload = true
                            if (local.isDeleted) {
                                val oldId = remote.driveFileId ?: local.driveFileId
                                if (!oldId.isNullOrBlank()) {
                                    driveClient.deleteFileQuietly(accessToken, oldId)
                                }
                                dao.updateDriveFileId(local.id, null)
                                deletedCount++
                                mergedManifest.add(local.toManifestEntry(driveFileId = null))
                            } else {
                                val targetDriveId = if (local.driveFileId == null) {
                                    // Local photo was replaced or rotated; upload new version
                                    if (!remote.driveFileId.isNullOrBlank()) {
                                        driveClient.deleteFileQuietly(accessToken, remote.driveFileId)
                                    }
                                    val newId = ensureLocalPhotoUploaded(accessToken, folderId, local, onProgress)
                                    if (newId != null) {
                                        dao.updateDriveFileId(local.id, newId)
                                        uploadedCount++
                                    }
                                    newId
                                } else {
                                    local.driveFileId
                                }
                                mergedManifest.add(local.toManifestEntry(driveFileId = targetDriveId))
                            }
                        }

                        remote.updatedAt > local.updatedAt -> {
                            if (remote.isDeleted) {
                                if (!local.isDeleted) {
                                    photoStorage.deletePhoto(local.photoPath)
                                    dao.softDeleteById(local.id, remote.updatedAt)
                                    dao.updateDriveFileId(local.id, null)
                                    deletedCount++
                                }
                                mergedManifest.add(remote.copy(driveFileId = null))
                            } else {
                                val needsPhotoDownload =
                                    !remote.driveFileId.isNullOrBlank() &&
                                        (remote.driveFileId != local.driveFileId || local.photoPath.isBlank() || !File(local.photoPath).exists())

                                val newLocalPath = if (needsPhotoDownload && remote.driveFileId != null) {
                                    onProgress("Güncel fotoğraf indiriliyor…")
                                    runCatching {
                                        val bytes = driveClient.downloadBytes(accessToken, remote.driveFileId)
                                        if (bytes.isNotEmpty()) {
                                            if (local.photoPath.isNotBlank()) photoStorage.deletePhoto(local.photoPath)
                                            photoStorage.saveDownloadedPhoto(bytes, remote.syncUuid)
                                        } else local.photoPath
                                    }.getOrDefault(local.photoPath)
                                } else {
                                    local.photoPath
                                }

                                dao.update(
                                    local.copy(
                                        examType = remote.examType,
                                        subjectId = remote.subjectId,
                                        photoPath = newLocalPath,
                                        topic = remote.topic,
                                        errorReason = remote.errorReason,
                                        difficulty = remote.difficulty,
                                        note = remote.note,
                                        isSolved = remote.isSolved,
                                        isFavorite = remote.isFavorite,
                                        createdAt = remote.createdAt,
                                        updatedAt = remote.updatedAt,
                                        driveFileId = remote.driveFileId,
                                        isDeleted = false,
                                        repeatLevel = remote.repeatLevel,
                                        repeatStep = remote.repeatStep,
                                        nextReviewAt = remote.nextReviewAt,
                                        lastReviewedAt = remote.lastReviewedAt,
                                        wrongCount = remote.wrongCount,
                                        correctStreak = remote.correctStreak,
                                        lastResult = remote.lastResult
                                    )
                                )
                                downloadedCount++
                                mergedManifest.add(remote)
                            }
                        }

                        else -> {
                            // Equal timestamps: ensure driveFileId & local file stay consistent
                            if (!local.isDeleted && local.driveFileId == null && !remote.driveFileId.isNullOrBlank()) {
                                dao.updateDriveFileId(local.id, remote.driveFileId)
                                mergedManifest.add(remote)
                            } else if (!local.isDeleted && local.driveFileId == null && remote.driveFileId == null) {
                                val newId = ensureLocalPhotoUploaded(accessToken, folderId, local, onProgress)
                                if (newId != null) {
                                    dao.updateDriveFileId(local.id, newId)
                                    uploadedCount++
                                    manifestNeedsUpload = true
                                }
                                mergedManifest.add(local.toManifestEntry(driveFileId = newId))
                            } else if (!remote.isDeleted && !remote.driveFileId.isNullOrBlank() && !File(local.photoPath).exists()) {
                                val localPath = runCatching {
                                    val bytes = driveClient.downloadBytes(accessToken, remote.driveFileId)
                                    if (bytes.isNotEmpty()) photoStorage.saveDownloadedPhoto(bytes, remote.syncUuid) else local.photoPath
                                }.getOrDefault(local.photoPath)
                                dao.update(local.copy(photoPath = localPath, driveFileId = remote.driveFileId))
                                mergedManifest.add(remote)
                            } else {
                                mergedManifest.add(remote)
                            }
                        }
                    }
                }
            }
        }

        val finalManifestId = if (manifestNeedsUpload || manifestFileId == null) {
            onProgress("Değişiklikler Drive'a kaydediliyor…")
            val jsonBytes = serializeManifest(mergedManifest).toByteArray(Charsets.UTF_8)
            driveClient.uploadMultipart(
                accessToken = accessToken,
                fileName = MANIFEST_FILE_NAME,
                mimeType = "application/json",
                content = jsonBytes,
                parentFolderId = folderId,
                existingFileId = manifestFileId
            )
        } else {
            manifestFileId
        }

        val activeCount = mergedManifest.count { !it.isDeleted }
        val now = System.currentTimeMillis()
        val report = SyncReport(
            uploadedCount = uploadedCount,
            downloadedCount = downloadedCount,
            deletedCount = deletedCount,
            totalSynced = activeCount,
            syncedAt = now
        )
        prefs.saveConnected(
            folderId = folderId,
            manifestFileId = finalManifestId,
            lastSyncAt = now,
            summary = report.toSummaryText()
        )
        report
    }

    private suspend fun resolveFolderId(accessToken: String, cachedId: String?): String {
        if (!cachedId.isNullOrBlank() && driveClient.checkFileExists(accessToken, cachedId)) {
            return cachedId
        }
        return driveClient.findFolder(accessToken, DRIVE_FOLDER_NAME)
            ?: driveClient.createFolder(accessToken, DRIVE_FOLDER_NAME)
    }

    private suspend fun resolveManifestFileId(
        accessToken: String,
        folderId: String,
        cachedId: String?
    ): String? {
        if (!cachedId.isNullOrBlank() && driveClient.checkFileExists(accessToken, cachedId)) {
            return cachedId
        }
        return driveClient.findFileInFolder(accessToken, folderId, MANIFEST_FILE_NAME)
    }

    private suspend fun ensureLocalPhotoUploaded(
        accessToken: String,
        folderId: String,
        local: WrongQuestionEntity,
        onProgress: (String) -> Unit
    ): String? {
        if (!local.driveFileId.isNullOrBlank()) return local.driveFileId
        val file = File(local.photoPath)
        if (!file.exists()) return null
        onProgress("Fotoğraf yükleniyor…")
        val bytes = file.readBytes()
        return driveClient.uploadMultipart(
            accessToken = accessToken,
            fileName = "q_${local.syncUuid}.jpg",
            mimeType = "image/jpeg",
            content = bytes,
            parentFolderId = folderId,
            existingFileId = null
        )
    }

    private fun WrongQuestionEntity.toManifestEntry(driveFileId: String?): ManifestEntry =
        ManifestEntry(
            syncUuid = syncUuid,
            examType = examType,
            subjectId = subjectId,
            topic = topic,
            errorReason = errorReason,
            difficulty = difficulty,
            note = note,
            isSolved = isSolved,
            isFavorite = isFavorite,
            createdAt = createdAt,
            updatedAt = updatedAt,
            isDeleted = isDeleted,
            driveFileId = driveFileId,
            repeatLevel = repeatLevel,
            repeatStep = repeatStep,
            nextReviewAt = nextReviewAt,
            lastReviewedAt = lastReviewedAt,
            wrongCount = wrongCount,
            correctStreak = correctStreak,
            lastResult = lastResult
        )

    private fun serializeManifest(entries: List<ManifestEntry>): String {
        val array = JSONArray()
        entries.forEach { e ->
            array.put(
                JSONObject()
                    .put("syncUuid", e.syncUuid)
                    .put("examType", e.examType)
                    .put("subjectId", e.subjectId)
                    .put("topic", e.topic)
                    .put("errorReason", e.errorReason)
                    .put("difficulty", e.difficulty)
                    .put("note", e.note)
                    .put("isSolved", e.isSolved)
                    .put("isFavorite", e.isFavorite)
                    .put("createdAt", e.createdAt)
                    .put("updatedAt", e.updatedAt)
                    .put("isDeleted", e.isDeleted)
                    .put("repeatLevel", e.repeatLevel)
                    .put("repeatStep", e.repeatStep)
                    .put("nextReviewAt", e.nextReviewAt)
                    .put("lastReviewedAt", e.lastReviewedAt)
                    .put("wrongCount", e.wrongCount)
                    .put("correctStreak", e.correctStreak)
                    .put("lastResult", e.lastResult)
                    .apply {
                        if (!e.driveFileId.isNullOrBlank()) put("driveFileId", e.driveFileId)
                    }
            )
        }
        return JSONObject()
            .put("version", 2)
            .put("updatedAt", System.currentTimeMillis())
            .put("items", array)
            .toString()
    }

    private fun parseManifest(json: String): List<ManifestEntry> {
        val root = JSONObject(json)
        val array = root.optJSONArray("items") ?: return emptyList()
        val now = System.currentTimeMillis()
        val result = mutableListOf<ManifestEntry>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val uuid = obj.optString("syncUuid")
            if (uuid.isBlank()) continue
            val createdAt = obj.optLong("createdAt", now)
            val rawLevel = obj.optString("repeatLevel", RepeatLevel.MEDIUM.id)
            val safeLevel = RepeatLevel.fromId(rawLevel).id
            val rawResult = obj.optString("lastResult", ReviewResult.NONE.id)
            val safeResult = ReviewResult.fromId(rawResult).id
            result.add(
                ManifestEntry(
                    syncUuid = uuid,
                    examType = obj.optString("examType", "TYT"),
                    subjectId = obj.optString("subjectId", "matematik"),
                    topic = obj.optString("topic", ""),
                    errorReason = obj.optString("errorReason", ""),
                    difficulty = obj.optString("difficulty", Difficulty.ORTA.label),
                    note = obj.optString("note", ""),
                    isSolved = obj.optBoolean("isSolved", false),
                    isFavorite = obj.optBoolean("isFavorite", false),
                    createdAt = createdAt,
                    updatedAt = obj.optLong("updatedAt", createdAt),
                    isDeleted = obj.optBoolean("isDeleted", false),
                    driveFileId = obj.optString("driveFileId").takeIf { it.isNotBlank() && it != "null" },
                    repeatLevel = safeLevel,
                    repeatStep = obj.optInt("repeatStep", 0).coerceAtLeast(0),
                    nextReviewAt = if (obj.has("nextReviewAt") && !obj.isNull("nextReviewAt")) {
                        obj.optLong("nextReviewAt", createdAt)
                    } else {
                        createdAt
                    },
                    lastReviewedAt = obj.optLong("lastReviewedAt", 0L).coerceAtLeast(0L),
                    wrongCount = obj.optInt("wrongCount", 0).coerceAtLeast(0),
                    correctStreak = obj.optInt("correctStreak", 0).coerceAtLeast(0),
                    lastResult = safeResult
                )
            )
        }
        return result
    }

    companion object {
        const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        const val DRIVE_FOLDER_NAME = "SoruDefteri_YKS"
        const val MANIFEST_FILE_NAME = "soru_defteri_manifest.json"
    }
}
