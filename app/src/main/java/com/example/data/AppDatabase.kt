package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        WrongQuestionEntity::class,
        PdfTestSessionEntity::class,
        PdfTestSessionItemEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun wrongQuestionDao(): WrongQuestionDao
    abstract fun pdfTestDao(): PdfTestDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private const val CREATE_V3_TABLE_SQL =
            "CREATE TABLE IF NOT EXISTS `wrong_questions_new` (" +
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

        private const val CREATE_V4_TABLE_SQL =
            "CREATE TABLE IF NOT EXISTS `wrong_questions_v4` (" +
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
                "`isDeleted` INTEGER NOT NULL, " +
                "`repeatLevel` TEXT NOT NULL, " +
                "`repeatStep` INTEGER NOT NULL, " +
                "`nextReviewAt` INTEGER NOT NULL, " +
                "`lastReviewedAt` INTEGER NOT NULL, " +
                "`wrongCount` INTEGER NOT NULL, " +
                "`correctStreak` INTEGER NOT NULL, " +
                "`lastResult` TEXT NOT NULL)"

        private const val CREATE_PDF_SESSIONS_SQL =
            "CREATE TABLE IF NOT EXISTS `pdf_test_sessions` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, " +
                "`pdfPath` TEXT NOT NULL, " +
                "`skippedCount` INTEGER NOT NULL, " +
                "`isCompleted` INTEGER NOT NULL)"

        private const val CREATE_PDF_SESSION_ITEMS_SQL =
            "CREATE TABLE IF NOT EXISTS `pdf_test_session_items` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`sessionId` INTEGER NOT NULL, " +
                "`questionId` INTEGER NOT NULL, " +
                "`orderNumber` INTEGER NOT NULL, " +
                "`result` TEXT NOT NULL, " +
                "FOREIGN KEY(`sessionId`) REFERENCES `pdf_test_sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"

        private const val CREATE_PDF_SESSION_ITEMS_INDEX_SQL =
            "CREATE INDEX IF NOT EXISTS `index_pdf_test_session_items_sessionId` ON `pdf_test_session_items` (`sessionId`)"

        /**
         * Rebuilds table from v1 -> v2 without SQLite DEFAULT clauses so Room's TableInfo
         * schema validation matches WrongQuestionEntity (defaultValue = null) exactly.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `wrong_questions_new`")
                db.execSQL(CREATE_V3_TABLE_SQL)
                db.execSQL(
                    "INSERT INTO `wrong_questions_new` (" +
                        "`id`, `examType`, `subjectId`, `photoPath`, `topic`, `errorReason`, " +
                        "`difficulty`, `note`, `isSolved`, `isFavorite`, `createdAt`, `updatedAt`, " +
                        "`syncUuid`, `driveFileId`, `isDeleted`) " +
                        "SELECT `id`, `examType`, `subjectId`, `photoPath`, `topic`, `errorReason`, " +
                        "`difficulty`, `note`, `isSolved`, `isFavorite`, `createdAt`, `updatedAt`, " +
                        "'', NULL, 0 FROM `wrong_questions`"
                )
                db.execSQL("DROP TABLE `wrong_questions`")
                db.execSQL("ALTER TABLE `wrong_questions_new` RENAME TO `wrong_questions`")
            }
        }

        /**
         * Rebuilds any existing v2 table into exact v3 schema matching WrongQuestionEntity
         * (clearing any lingering DEFAULT clauses from earlier ALTER TABLE migrations).
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `wrong_questions_new`")
                db.execSQL(CREATE_V3_TABLE_SQL)
                db.execSQL(
                    "INSERT INTO `wrong_questions_new` (" +
                        "`id`, `examType`, `subjectId`, `photoPath`, `topic`, `errorReason`, " +
                        "`difficulty`, `note`, `isSolved`, `isFavorite`, `createdAt`, `updatedAt`, " +
                        "`syncUuid`, `driveFileId`, `isDeleted`) " +
                        "SELECT `id`, `examType`, `subjectId`, `photoPath`, `topic`, `errorReason`, " +
                        "`difficulty`, `note`, `isSolved`, `isFavorite`, `createdAt`, `updatedAt`, " +
                        "COALESCE(`syncUuid`, ''), `driveFileId`, COALESCE(`isDeleted`, 0) " +
                        "FROM `wrong_questions`"
                )
                db.execSQL("DROP TABLE `wrong_questions`")
                db.execSQL("ALTER TABLE `wrong_questions_new` RENAME TO `wrong_questions`")
            }
        }

        /**
         * Safe non-destructive migration v3 -> v4:
         * Rebuilds wrong_questions without SQLite DEFAULT clauses, preserving all legacy rows
         * and marking them immediately reviewable (nextReviewAt = now), plus creates local PDF test tables.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val nowMs = System.currentTimeMillis()
                db.execSQL("DROP TABLE IF EXISTS `wrong_questions_v4`")
                db.execSQL(CREATE_V4_TABLE_SQL)
                db.execSQL(
                    "INSERT INTO `wrong_questions_v4` (" +
                        "`id`, `examType`, `subjectId`, `photoPath`, `topic`, `errorReason`, " +
                        "`difficulty`, `note`, `isSolved`, `isFavorite`, `createdAt`, `updatedAt`, " +
                        "`syncUuid`, `driveFileId`, `isDeleted`, " +
                        "`repeatLevel`, `repeatStep`, `nextReviewAt`, `lastReviewedAt`, " +
                        "`wrongCount`, `correctStreak`, `lastResult`) " +
                        "SELECT `id`, `examType`, `subjectId`, `photoPath`, `topic`, `errorReason`, " +
                        "`difficulty`, `note`, `isSolved`, `isFavorite`, `createdAt`, `updatedAt`, " +
                        "COALESCE(`syncUuid`, ''), `driveFileId`, COALESCE(`isDeleted`, 0), " +
                        "'MEDIUM', 0, $nowMs, 0, 0, 0, 'NONE' " +
                        "FROM `wrong_questions`"
                )
                db.execSQL("DROP TABLE `wrong_questions`")
                db.execSQL("ALTER TABLE `wrong_questions_v4` RENAME TO `wrong_questions`")

                db.execSQL(CREATE_PDF_SESSIONS_SQL)
                db.execSQL(CREATE_PDF_SESSION_ITEMS_SQL)
                db.execSQL(CREATE_PDF_SESSION_ITEMS_INDEX_SQL)
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "soru_defteri.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
