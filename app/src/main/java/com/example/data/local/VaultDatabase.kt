package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CachedCipherEntity::class,
        CachedFolderEntity::class,
        PendingMutationEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class VaultDatabase : RoomDatabase() {
    abstract fun vaultDao(): VaultDao

    companion object {
        @Volatile
        private var instance: VaultDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cached_ciphers_folderId` ON `cached_ciphers` (`folderId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cached_ciphers_deletedDate` ON `cached_ciphers` (`deletedDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cached_ciphers_favorite` ON `cached_ciphers` (`favorite`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cached_ciphers_type` ON `cached_ciphers` (`type`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `pending_mutations` (
                        `mutationId` TEXT NOT NULL,
                        `operation` TEXT NOT NULL,
                        `targetId` TEXT NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `retryCount` INTEGER NOT NULL,
                        `lastError` TEXT,
                        PRIMARY KEY(`mutationId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pending_mutations_targetId` ON `pending_mutations` (`targetId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_pending_mutations_createdAtMs` ON `pending_mutations` (`createdAtMs`)")
            }
        }

        fun getInstance(context: Context): VaultDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    VaultDatabase::class.java,
                    "nodewarden_vault_cache.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
