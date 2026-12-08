package com.tivitrack.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.tivitrack.app.data.local.dao.HomeCacheDao
import com.tivitrack.app.data.local.dao.TrackedMediaDao
import com.tivitrack.app.data.local.dao.UserProfileDao
import com.tivitrack.app.data.local.dao.WatchedEpisodeDao
import com.tivitrack.app.data.local.entity.HomeCacheEntity
import com.tivitrack.app.data.local.entity.TrackedMediaEntity
import com.tivitrack.app.data.local.entity.UserProfileEntity
import com.tivitrack.app.data.local.entity.WatchedEpisodeEntity

@Database(
    entities = [
        UserProfileEntity::class,
        TrackedMediaEntity::class,
        WatchedEpisodeEntity::class,
        HomeCacheEntity::class
    ],
    version = 4,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class TiviTrackDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun trackedMediaDao(): TrackedMediaDao
    abstract fun watchedEpisodeDao(): WatchedEpisodeDao
    abstract fun homeCacheDao(): HomeCacheDao

    companion object {
        private const val DATABASE_NAME = "tivi_track.db"

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `home_cache` (
                        `id` INTEGER NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `lastDailySyncMillis` INTEGER NOT NULL,
                        `lastWeeklySyncMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_profile_new` (
                        `id` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `onboardingCompleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `user_profile_new` (`id`, `name`, `onboardingCompleted`)
                    SELECT `id`, `name`, `onboardingCompleted` FROM `user_profile`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `user_profile`")
                db.execSQL("ALTER TABLE `user_profile_new` RENAME TO `user_profile`")
                db.execSQL("DELETE FROM `home_cache`")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tracked_media_new` (
                        `mediaId` INTEGER NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `logoPath` TEXT,
                        `posterPath` TEXT,
                        `backdropPath` TEXT,
                        `releaseDate` TEXT,
                        `voteAverage` REAL NOT NULL,
                        `primaryGenreName` TEXT,
                        `status` TEXT NOT NULL,
                        `airedEpisodesCount` INTEGER NOT NULL,
                        `finishedAtMillis` INTEGER,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`mediaId`, `mediaType`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `tracked_media_new` (
                        `mediaId`, `mediaType`, `title`, `logoPath`, `posterPath`,
                        `backdropPath`, `releaseDate`, `voteAverage`, `primaryGenreName`,
                        `status`, `airedEpisodesCount`, `finishedAtMillis`, `updatedAtMillis`
                    )
                    SELECT
                        `mediaId`, `mediaType`, `title`, `logoPath`, `posterPath`,
                        `backdropPath`, `releaseDate`, `voteAverage`, `primaryGenreName`,
                        `status`, `airedEpisodesCount`, `finishedAtMillis`, `updatedAtMillis`
                    FROM `tracked_media`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `tracked_media`")
                db.execSQL("ALTER TABLE `tracked_media_new` RENAME TO `tracked_media`")
            }
        }

        @Volatile
        private var instance: TiviTrackDatabase? = null

        fun getInstance(context: Context): TiviTrackDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TiviTrackDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { created ->
                        instance = created
                    }
            }
        }
    }
}
