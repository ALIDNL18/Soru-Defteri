package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WrongQuestionDao {

    @Query("SELECT * FROM wrong_questions WHERE isDeleted = 0 ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<WrongQuestionEntity>>

    @Query("SELECT * FROM wrong_questions WHERE examType = :examType AND isDeleted = 0 ORDER BY createdAt DESC")
    fun observeByExam(examType: String): Flow<List<WrongQuestionEntity>>

    @Query(
        "SELECT * FROM wrong_questions WHERE examType = :examType AND subjectId = :subjectId AND isDeleted = 0 ORDER BY createdAt DESC"
    )
    fun observeBySubject(examType: String, subjectId: String): Flow<List<WrongQuestionEntity>>

    @Query("SELECT * FROM wrong_questions WHERE id = :id AND isDeleted = 0 LIMIT 1")
    fun observeById(id: Long): Flow<WrongQuestionEntity?>

    @Query("SELECT * FROM wrong_questions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WrongQuestionEntity?

    @Query("SELECT * FROM wrong_questions")
    suspend fun getAllIncludingDeleted(): List<WrongQuestionEntity>

    @Query("SELECT * FROM wrong_questions WHERE syncUuid = :syncUuid LIMIT 1")
    suspend fun getBySyncUuid(syncUuid: String): WrongQuestionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(question: WrongQuestionEntity): Long

    @Update
    suspend fun update(question: WrongQuestionEntity)

    @Query("DELETE FROM wrong_questions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE wrong_questions SET isDeleted = 1, photoPath = '', updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDeleteById(id: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE wrong_questions SET isSolved = :solved, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setSolved(id: Long, solved: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE wrong_questions SET isFavorite = :favorite, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE wrong_questions SET syncUuid = :syncUuid WHERE id = :id")
    suspend fun updateSyncUuid(id: Long, syncUuid: String)

    @Query("UPDATE wrong_questions SET driveFileId = :driveFileId WHERE id = :id")
    suspend fun updateDriveFileId(id: Long, driveFileId: String?)

    @Query("SELECT * FROM wrong_questions WHERE id IN (:ids) AND isDeleted = 0")
    suspend fun getByIds(ids: List<Long>): List<WrongQuestionEntity>

    @Query(
        "SELECT DISTINCT TRIM(topic) FROM wrong_questions " +
            "WHERE examType = :examType AND subjectId = :subjectId AND isDeleted = 0 AND TRIM(topic) != '' " +
            "ORDER BY updatedAt DESC"
    )
    fun observeTopicsForSubject(examType: String, subjectId: String): Flow<List<String>>
}
