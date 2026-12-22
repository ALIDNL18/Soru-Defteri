package com.example.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "pdf_test_sessions")
data class PdfTestSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val pdfPath: String,
    val skippedCount: Int = 0,
    val isCompleted: Boolean = false
)

@Entity(
    tableName = "pdf_test_session_items",
    foreignKeys = [
        ForeignKey(
            entity = PdfTestSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"])]
)
data class PdfTestSessionItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val sessionId: Long,
    val questionId: Long,
    val orderNumber: Int,
    val result: String = ReviewResult.NONE.id
)

data class PdfTestWithItems(
    @Embedded val session: PdfTestSessionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "sessionId"
    )
    val items: List<PdfTestSessionItemEntity>
) {
    val orderedItems: List<PdfTestSessionItemEntity>
        get() = items.sortedBy { it.orderNumber }
}

@Dao
interface PdfTestDao {

    @Transaction
    @Query("SELECT * FROM pdf_test_sessions ORDER BY createdAt DESC")
    fun observeSessionsWithItems(): Flow<List<PdfTestWithItems>>

    @Transaction
    @Query("SELECT * FROM pdf_test_sessions WHERE id = :sessionId LIMIT 1")
    fun observeSessionWithItems(sessionId: Long): Flow<PdfTestWithItems?>

    @Transaction
    @Query("SELECT * FROM pdf_test_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionWithItems(sessionId: Long): PdfTestWithItems?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: PdfTestSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<PdfTestSessionItemEntity>)

    @Query("UPDATE pdf_test_session_items SET result = :result WHERE id = :itemId")
    suspend fun updateItemResult(itemId: Long, result: String)

    @Query("UPDATE pdf_test_sessions SET isCompleted = :completed WHERE id = :sessionId")
    suspend fun setSessionCompleted(sessionId: Long, completed: Boolean)

    @Query("DELETE FROM pdf_test_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Transaction
    suspend fun saveSessionWithItems(
        title: String,
        pdfPath: String,
        orderedQuestionIds: List<Long>,
        skippedCount: Int,
        createdAt: Long = System.currentTimeMillis()
    ): Long {
        val sessionId = insertSession(
            PdfTestSessionEntity(
                title = title,
                createdAt = createdAt,
                pdfPath = pdfPath,
                skippedCount = skippedCount,
                isCompleted = false
            )
        )
        val items = orderedQuestionIds.mapIndexed { index, qId ->
            PdfTestSessionItemEntity(
                sessionId = sessionId,
                questionId = qId,
                orderNumber = index + 1,
                result = ReviewResult.NONE.id
            )
        }
        if (items.isNotEmpty()) {
            insertItems(items)
        }
        return sessionId
    }

    /**
     * Atomically evaluates a PDF test session and updates each marked question's spaced repetition state.
     * Unmarked items (NONE) remain untouched so skipping never distorts review history.
     */
    @Transaction
    suspend fun evaluateSessionAndUpdateQuestions(
        sessionId: Long,
        resultsByItemId: Map<Long, ReviewResult>,
        questionDao: WrongQuestionDao,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val sessionWithItems = getSessionWithItems(sessionId) ?: return 0
        var updatedQuestionCount = 0

        for (item in sessionWithItems.orderedItems) {
            val selected = resultsByItemId[item.id] ?: ReviewResult.NONE
            updateItemResult(item.id, selected.id)
            if (selected == ReviewResult.NONE) continue

            val question = questionDao.getById(item.questionId) ?: continue
            if (question.isDeleted) continue

            val updated = when (selected) {
                ReviewResult.CORRECT -> RepeatAlgorithm.applyCorrectReview(question, nowMillis)
                ReviewResult.WRONG -> RepeatAlgorithm.applyWrongReview(question, nowMillis)
                ReviewResult.NONE -> question
            }
            questionDao.update(updated)
            updatedQuestionCount++
        }

        setSessionCompleted(sessionId, true)
        return updatedQuestionCount
    }
}
