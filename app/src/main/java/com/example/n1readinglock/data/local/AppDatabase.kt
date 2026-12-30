package com.example.n1readinglock.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StudySessionEntity::class,
        ArticleEntity::class,
        KanjiEntity::class,
        KanjiWordEntity::class,
        GrammarEntity::class,
        GrammarExampleEntity::class,
        DailySlotEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun studyDao(): StudyDao
    abstract fun kanjiDao(): KanjiDao
    abstract fun grammarDao(): GrammarDao
    abstract fun dailySlotDao(): DailySlotDao

    companion object {
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE articles ADD COLUMN translationVi TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `kanji_entries` (
                        `kanji` TEXT NOT NULL,
                        `jlptLevel` INTEGER NOT NULL,
                        `familiarity` TEXT NOT NULL,
                        `freqRank` INTEGER,
                        `strokeCount` INTEGER NOT NULL,
                        `onReadingsJson` TEXT NOT NULL,
                        `kunReadingsJson` TEXT NOT NULL,
                        `meaningsEn` TEXT NOT NULL,
                        `meaningVi` TEXT NOT NULL DEFAULT '',
                        `hanViet` TEXT NOT NULL DEFAULT '',
                        `note` TEXT NOT NULL DEFAULT '',
                        `isCustom` INTEGER NOT NULL DEFAULT 0,
                        `aiEnriched` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`kanji`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `kanji_words` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `kanji` TEXT NOT NULL,
                        `word` TEXT NOT NULL,
                        `reading` TEXT NOT NULL,
                        `meaning` TEXT NOT NULL,
                        `isCustom` INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(`kanji`) REFERENCES `kanji_entries`(`kanji`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_kanji_words_kanji` ON `kanji_words` (`kanji`)"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `grammar_entries` (
                        `pattern` TEXT NOT NULL,
                        `jlptLevel` INTEGER NOT NULL,
                        `connection` TEXT NOT NULL,
                        `explanationJa` TEXT NOT NULL,
                        `meaningVi` TEXT NOT NULL DEFAULT '',
                        `explanationVi` TEXT NOT NULL DEFAULT '',
                        `aiEnriched` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`pattern`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `grammar_examples` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `pattern` TEXT NOT NULL,
                        `orderIndex` INTEGER NOT NULL,
                        `sentenceJp` TEXT NOT NULL,
                        `meaningEn` TEXT NOT NULL,
                        `meaningVi` TEXT NOT NULL DEFAULT '',
                        FOREIGN KEY(`pattern`) REFERENCES `grammar_entries`(`pattern`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_grammar_examples_pattern` ON `grammar_examples` (`pattern`)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_grammar_examples_pattern_orderIndex` ON `grammar_examples` (`pattern`, `orderIndex`)"
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE grammar_entries ADD COLUMN mastery TEXT NOT NULL DEFAULT 'RED'"
                )
                db.execSQL(
                    "ALTER TABLE grammar_entries ADD COLUMN isCustom INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_slot_logs` (
                        `dateString` TEXT NOT NULL,
                        `slot` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`dateString`, `slot`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `daily_slot_logs` (`dateString`, `slot`, `status`, `updatedAt`)
                    SELECT `dateString`, `slot`, 'COMPLETED', `createdAt`
                    FROM `study_sessions`
                    WHERE `isCompleted` = 1
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "n1_reading_lock.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
