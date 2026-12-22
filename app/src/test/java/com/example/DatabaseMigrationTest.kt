package com.example

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.RepeatLevel
import com.example.data.ReviewResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseMigrationTest {

    @Test
    fun migration1To4_preservesRowsAndPassesRoomValidation() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val dbName = "test_migration_v1_to_v4.db"
            context.deleteDatabase(dbName)

            val config = SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `wrong_questions` (" +
                                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                                "`examType` TEXT NOT NULL, " +
                                "`subjectId` TEXT NOT NULL, " +
                                "`photoPath` TEXT NOT NULL, " +
                                "`topic` TEXT NOT NULL, " +
                                "`errorReason` TEXT NOT NULL, " +
                                "`difficulty` TEXT NOT NULL, " +
                                "`note` TEXT NOT NULL, " +
                                "`isSolved` INTEGER NOT NULL, " +
                                "`isFavorite` INTEGER NOT NULL, " +
                                "`createdAt` INTEGER NOT NULL, " +
                                "`updatedAt` INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "INSERT INTO `wrong_questions` VALUES " +
                                "(1, 'TYT', 'matematik', '/tmp/q1.jpg', 'Problemler', 'İşlem Hatası', 'Orta', 'Not', 0, 1, 1000, 1000)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
            FrameworkSQLiteOpenHelperFactory().create(config).writableDatabase.close()

            val roomDb = androidx.room.Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4)
                .allowMainThreadQueries()
                .build()

            val all = roomDb.wrongQuestionDao().getAllIncludingDeleted()
            assertEquals(1, all.size)
            assertEquals("TYT", all[0].examType)
            assertEquals("Problemler", all[0].topic)
            assertEquals("", all[0].syncUuid)
            assertEquals(null, all[0].driveFileId)
            assertEquals(false, all[0].isDeleted)
            assertEquals(RepeatLevel.MEDIUM.id, all[0].repeatLevel)
            assertEquals(0, all[0].repeatStep)
            assertTrue(all[0].nextReviewAt > 0L)
            assertEquals(0, all[0].wrongCount)
            assertEquals(ReviewResult.NONE.id, all[0].lastResult)
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration2To4_preservesRowsAndClearsDefaultMismatch() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val dbName = "test_migration_v2_to_v4.db"
            context.deleteDatabase(dbName)

            val config = SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `wrong_questions` (" +
                                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                                "`examType` TEXT NOT NULL, " +
                                "`subjectId` TEXT NOT NULL, " +
                                "`photoPath` TEXT NOT NULL, " +
                                "`topic` TEXT NOT NULL, " +
                                "`errorReason` TEXT NOT NULL, " +
                                "`difficulty` TEXT NOT NULL, " +
                                "`note` TEXT NOT NULL, " +
                                "`isSolved` INTEGER NOT NULL, " +
                                "`isFavorite` INTEGER NOT NULL, " +
                                "`createdAt` INTEGER NOT NULL, " +
                                "`updatedAt` INTEGER NOT NULL, " +
                                "`syncUuid` TEXT NOT NULL DEFAULT '', " +
                                "`driveFileId` TEXT DEFAULT NULL, " +
                                "`isDeleted` INTEGER NOT NULL DEFAULT 0)"
                        )
                        db.execSQL(
                            "INSERT INTO `wrong_questions` VALUES " +
                                "(1, 'AYT', 'fizik', '/tmp/q2.jpg', 'Manyetizma', '', 'Zor', 'İpucu', 1, 0, 2000, 2500, 'abc-123', 'drv-9', 0)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
            FrameworkSQLiteOpenHelperFactory().create(config).writableDatabase.close()

            val roomDb = androidx.room.Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4)
                .allowMainThreadQueries()
                .build()

            val all = roomDb.wrongQuestionDao().getAllIncludingDeleted()
            assertEquals(1, all.size)
            assertEquals("AYT", all[0].examType)
            assertEquals("abc-123", all[0].syncUuid)
            assertEquals("drv-9", all[0].driveFileId)
            assertEquals(true, all[0].isSolved)
            assertEquals(RepeatLevel.MEDIUM.id, all[0].repeatLevel)
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration3To4_preservesRowsAndCreatesPdfTables() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val dbName = "test_migration_v3_to_v4.db"
            context.deleteDatabase(dbName)

            val config = SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `wrong_questions` (" +
                                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                                "`examType` TEXT NOT NULL, " +
                                "`subjectId` TEXT NOT NULL, " +
                                "`photoPath` TEXT NOT NULL, " +
                                "`topic` TEXT NOT NULL, " +
                                "`errorReason` TEXT NOT NULL, " +
                                "`difficulty` TEXT NOT NULL, " +
                                "`note` TEXT NOT NULL, " +
                                "`isSolved` INTEGER NOT NULL, " +
                                "`isFavorite` INTEGER NOT NULL, " +
                                "`createdAt` INTEGER NOT NULL, " +
                                "`updatedAt` INTEGER NOT NULL, " +
                                "`syncUuid` TEXT NOT NULL, " +
                                "`driveFileId` TEXT, " +
                                "`isDeleted` INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "INSERT INTO `wrong_questions` VALUES " +
                                "(1, 'AYT', 'matematik', '/tmp/q3.jpg', 'Türev', 'Unutmuşum', 'Zor', 'Zincir kuralı', 0, 1, 3000, 3500, 'uuid-3', 'drv-3', 0)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
            FrameworkSQLiteOpenHelperFactory().create(config).writableDatabase.close()

            val roomDb = androidx.room.Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4)
                .allowMainThreadQueries()
                .build()

            val all = roomDb.wrongQuestionDao().getAllIncludingDeleted()
            assertEquals(1, all.size)
            assertEquals("Türev", all[0].topic)
            assertEquals("uuid-3", all[0].syncUuid)
            assertEquals(false, all[0].isSolved)
            assertEquals(RepeatLevel.MEDIUM.id, all[0].repeatLevel)

            // Verify PDF tables & transactional batch grading work seamlessly
            val sessionId = roomDb.pdfTestDao().saveSessionWithItems(
                title = "Türev Testi",
                pdfPath = "/tmp/test.pdf",
                orderedQuestionIds = listOf(all[0].id),
                skippedCount = 0
            )
            val session = roomDb.pdfTestDao().getSessionWithItems(sessionId)!!
            assertEquals(1, session.orderedItems.size)
            val itemId = session.orderedItems.first().id

            val updatedCount = roomDb.pdfTestDao().evaluateSessionAndUpdateQuestions(
                sessionId = sessionId,
                resultsByItemId = mapOf(itemId to ReviewResult.WRONG),
                questionDao = roomDb.wrongQuestionDao(),
                nowMillis = 10_000L
            )
            assertEquals(1, updatedCount)
            val after = roomDb.wrongQuestionDao().getById(all[0].id)!!
            assertEquals(1, after.wrongCount)
            assertEquals(ReviewResult.WRONG.id, after.lastResult)
            assertEquals(0, after.repeatStep)
            assertTrue(roomDb.pdfTestDao().getSessionWithItems(sessionId)!!.session.isCompleted)

            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }
}
