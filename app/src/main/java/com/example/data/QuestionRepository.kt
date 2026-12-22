package com.example.data

import android.net.Uri
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class QuestionRepository(
    val dao: WrongQuestionDao,
    val photoStorage: PhotoStorageManager
) {
    val allQuestions: Flow<List<WrongQuestionEntity>> = dao.observeAll()

    fun observeByExam(examType: ExamType): Flow<List<WrongQuestionEntity>> =
        dao.observeByExam(examType.id)

    fun observeBySubject(examType: ExamType, subject: SubjectKey): Flow<List<WrongQuestionEntity>> =
        dao.observeBySubject(examType.id, subject.id)

    fun observeTopicsForSubject(examType: ExamType, subject: SubjectKey): Flow<List<String>> =
        dao.observeTopicsForSubject(examType.id, subject.id)

    fun observeById(id: Long): Flow<WrongQuestionEntity?> = dao.observeById(id)

    suspend fun getById(id: Long): WrongQuestionEntity? = dao.getById(id)

    suspend fun addQuestion(
        examType: ExamType,
        subject: SubjectKey,
        sourceUri: Uri,
        rotationDegrees: Int,
        topic: String,
        errorReason: String,
        difficulty: String,
        note: String,
        isSolved: Boolean,
        repeatLevel: RepeatLevel = RepeatLevel.MEDIUM
    ): Long {
        val savedPath = photoStorage.saveFromUri(sourceUri, rotationDegrees)
        val now = System.currentTimeMillis()
        val entity = WrongQuestionEntity(
            examType = examType.id,
            subjectId = subject.id,
            photoPath = savedPath,
            topic = topic.trim(),
            errorReason = errorReason,
            difficulty = difficulty,
            note = note.trim(),
            isSolved = isSolved,
            isFavorite = false,
            createdAt = now,
            updatedAt = now,
            syncUuid = UUID.randomUUID().toString(),
            driveFileId = null,
            isDeleted = false,
            repeatLevel = repeatLevel.id,
            repeatStep = 0,
            nextReviewAt = RepeatAlgorithm.initialNextReviewAt(repeatLevel, now),
            lastReviewedAt = 0L,
            wrongCount = 0,
            correctStreak = 0,
            lastResult = ReviewResult.NONE.id
        )
        return dao.insert(entity)
    }

    suspend fun updateQuestion(
        existing: WrongQuestionEntity,
        examType: ExamType,
        subject: SubjectKey,
        newPhotoUri: Uri?,
        extraRotationDegrees: Int,
        topic: String,
        errorReason: String,
        difficulty: String,
        note: String,
        isSolved: Boolean,
        repeatLevel: RepeatLevel = RepeatLevel.fromId(existing.repeatLevel)
    ) {
        val photoChanged = newPhotoUri != null || extraRotationDegrees % 360 != 0
        val finalPhotoPath = when {
            newPhotoUri != null -> {
                val saved = photoStorage.saveFromUri(newPhotoUri, extraRotationDegrees)
                photoStorage.deletePhoto(existing.photoPath)
                saved
            }
            extraRotationDegrees % 360 != 0 -> {
                photoStorage.rotateSavedPhoto(existing.photoPath, extraRotationDegrees)
            }
            else -> existing.photoPath
        }
        val now = System.currentTimeMillis()
        val levelChanged = !existing.repeatLevel.equals(repeatLevel.id, ignoreCase = true)
        val nextReviewAt = when {
            levelChanged && !isSolved -> RepeatAlgorithm.initialNextReviewAt(repeatLevel, now)
            existing.isSolved && !isSolved -> now
            else -> existing.nextReviewAt
        }
        val nextStep = if (levelChanged) 0 else existing.repeatStep.coerceAtMost(repeatLevel.intervalsDays.lastIndex)

        dao.update(
            existing.copy(
                examType = examType.id,
                subjectId = subject.id,
                photoPath = finalPhotoPath,
                topic = topic.trim(),
                errorReason = errorReason,
                difficulty = difficulty,
                note = note.trim(),
                isSolved = isSolved,
                updatedAt = now,
                syncUuid = existing.syncUuid.ifBlank { UUID.randomUUID().toString() },
                driveFileId = if (photoChanged) null else existing.driveFileId,
                repeatLevel = repeatLevel.id,
                repeatStep = nextStep,
                nextReviewAt = nextReviewAt
            )
        )
    }

    suspend fun recordReviewResult(
        question: WrongQuestionEntity,
        isCorrect: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): WrongQuestionEntity {
        val updated = if (isCorrect) {
            RepeatAlgorithm.applyCorrectReview(question, nowMillis)
        } else {
            RepeatAlgorithm.applyWrongReview(question, nowMillis)
        }
        dao.update(updated)
        return updated
    }

    suspend fun setRepeatLevel(
        question: WrongQuestionEntity,
        newLevel: RepeatLevel,
        resetSchedule: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): WrongQuestionEntity {
        val updated = RepeatAlgorithm.applyLevelChange(question, newLevel, resetSchedule, nowMillis)
        dao.update(updated)
        return updated
    }

    suspend fun restoreQuestionSnapshot(snapshot: WrongQuestionEntity) {
        dao.update(snapshot.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun rotateExistingPhoto(question: WrongQuestionEntity) {
        val rotatedPath = photoStorage.rotateSavedPhoto(question.photoPath, 90)
        dao.update(
            question.copy(
                photoPath = rotatedPath,
                updatedAt = System.currentTimeMillis(),
                syncUuid = question.syncUuid.ifBlank { UUID.randomUUID().toString() },
                driveFileId = null
            )
        )
    }

    suspend fun setSolved(id: Long, solved: Boolean) {
        val existing = dao.getById(id)
        if (existing != null) {
            val now = System.currentTimeMillis()
            val updated = if (solved) {
                existing.copy(isSolved = true, updatedAt = now)
            } else {
                existing.copy(
                    isSolved = false,
                    nextReviewAt = minOf(existing.nextReviewAt, now),
                    updatedAt = now
                )
            }
            dao.update(updated)
        } else {
            dao.setSolved(id, solved)
        }
    }

    suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)

    suspend fun deleteQuestion(question: WrongQuestionEntity) {
        photoStorage.deletePhoto(question.photoPath)
        if (question.driveFileId.isNullOrBlank()) {
            // Never uploaded to Drive yet; safe to remove locally immediately
            dao.deleteById(question.id)
        } else {
            // Keep tombstone so deletion syncs across devices
            dao.softDeleteById(question.id, System.currentTimeMillis())
        }
    }
}
