package com.aqua.groove.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LocalTrackEntity::class,
        LocalPlaylistEntity::class,
        LocalPlaylistTrackCrossRef::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun localMusicDao(): LocalMusicDao

    companion object {
        /**
         * Lossless schema upgrade v1 -> v2 adding SQLite B-Tree indices on hot query columns
         * (title, dateAddedSec, lastPlayedAt, playCount, isFavorite, and playlist join key)
         * while preserving all existing DokiMeki favorites, custom playlists, and matched lyrics.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_local_tracks_title` ON `local_tracks` (`title`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_local_tracks_dateAddedSec` ON `local_tracks` (`dateAddedSec`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_local_tracks_lastPlayedAt` ON `local_tracks` (`lastPlayedAt`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_local_tracks_playCount` ON `local_tracks` (`playCount`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_local_tracks_isFavorite` ON `local_tracks` (`isFavorite`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_local_playlist_tracks_mediaStoreId` ON `local_playlist_tracks` (`mediaStoreId`)")
            }
        }

        fun create(context: Context): AppDatabase = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "aqua_groove.db"
        )
            .addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }
}
