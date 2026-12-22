package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "wrong_questions")
data class WrongQuestionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val examType: String,
    val subjectId: String,
    val photoPath: String,
    val topic: String = "",
    val errorReason: String = "",
    val difficulty: String = Difficulty.ORTA.label,
    val note: String = "",
    val isSolved: Boolean = false,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncUuid: String = UUID.randomUUID().toString(),
    val driveFileId: String? = null,
    val isDeleted: Boolean = false,
    val repeatLevel: String = RepeatLevel.MEDIUM.id,
    val repeatStep: Int = 0,
    val nextReviewAt: Long = System.currentTimeMillis(),
    val lastReviewedAt: Long = 0L,
    val wrongCount: Int = 0,
    val correctStreak: Int = 0,
    val lastResult: String = ReviewResult.NONE.id
)
