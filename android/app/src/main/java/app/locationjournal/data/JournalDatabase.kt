package app.locationjournal.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 1 was the first native schema. Version 2 adds visit confidence, which is derived
 * from GPS spread. Version 3 adds user-made video reels. Migrations keep existing journals.
 */
@Database(
    entities = [
        PointEntity::class,
        PlaceEntity::class,
        VisitEntity::class,
        PhotoEntity::class,
        JournalEntryEntity::class,
        UserReelEntity::class,
        ReelStateEntity::class,
        ReelCommentEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class JournalDatabase : RoomDatabase() {
    abstract fun pointDao(): PointDao
    abstract fun placeDao(): PlaceDao
    abstract fun visitDao(): VisitDao
    abstract fun photoDao(): PhotoDao
    abstract fun entryDao(): EntryDao
    abstract fun reelDao(): ReelDao
    abstract fun userReelDao(): UserReelDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE visits ADD COLUMN confidence REAL NOT NULL DEFAULT 1.0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `user_reels` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `title` TEXT NOT NULL, `caption` TEXT NOT NULL, `mediaPath` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `lat` REAL, `lng` REAL, PRIMARY KEY(`id`))",
                )
            }
        }
    }
}
