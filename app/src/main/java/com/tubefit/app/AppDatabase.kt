package com.tubefit.app

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Channel::class, SavedVideo::class, Category::class],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun channelDao(): ChannelDao
    abstract fun savedVideoDao(): SavedVideoDao
    abstract fun categoryDao(): CategoryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_videos` (
                        `videoId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`videoId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `channels` ADD COLUMN `category` TEXT NOT NULL DEFAULT 'Uncategorized'"
                )
                db.execSQL(
                    "ALTER TABLE `saved_videos` ADD COLUMN `category` TEXT NOT NULL DEFAULT 'Uncategorized'"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `channel_categories` (
                        `name` TEXT NOT NULL,
                        PRIMARY KEY(`name`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_video_categories` (
                        `name` TEXT NOT NULL,
                        PRIMARY KEY(`name`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `categories` (
                        `name` TEXT NOT NULL,
                        PRIMARY KEY(`name`)
                    )
                    """.trimIndent()
                )
                // Merge old category tables and any categories already present on rows.
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `categories`(`name`)
                    SELECT name FROM `channel_categories` WHERE TRIM(name) <> ''
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `categories`(`name`)
                    SELECT name FROM `saved_video_categories` WHERE TRIM(name) <> ''
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `categories`(`name`)
                    SELECT DISTINCT category FROM `channels` WHERE TRIM(category) <> ''
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `categories`(`name`)
                    SELECT DISTINCT category FROM `saved_videos` WHERE TRIM(category) <> ''
                    """.trimIndent()
                )
                // Keep old tables around? No need; drop to avoid confusion.
                db.execSQL("DROP TABLE IF EXISTS `channel_categories`")
                db.execSQL("DROP TABLE IF EXISTS `saved_video_categories`")
            }
        }

        fun get(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "tubefit.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build().also { INSTANCE = it }
            }
        }
    }
}
