package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    @Query("SELECT * FROM cached_ciphers")
    fun observeCiphers(): Flow<List<CachedCipherEntity>>

    @Query("SELECT * FROM cached_ciphers")
    suspend fun getAllCiphers(): List<CachedCipherEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCiphers(items: List<CachedCipherEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCipher(item: CachedCipherEntity)

    @Query("DELETE FROM cached_ciphers WHERE id = :id")
    suspend fun deleteCipher(id: String)

    @Query("DELETE FROM cached_ciphers")
    suspend fun clearCiphers()

    @Query("SELECT * FROM cached_folders")
    suspend fun getAllFolders(): List<CachedFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolders(folders: List<CachedFolderEntity>)

    @Query("DELETE FROM cached_folders WHERE id = :id")
    suspend fun deleteFolder(id: String)

    @Query("DELETE FROM cached_folders")
    suspend fun clearFolders()

    @Transaction
    suspend fun replaceVault(
        ciphers: List<CachedCipherEntity>,
        folders: List<CachedFolderEntity>
    ) {
        clearCiphers()
        clearFolders()
        upsertCiphers(ciphers)
        upsertFolders(folders)
    }

    @Transaction
    suspend fun clearAll() {
        clearCiphers()
        clearFolders()
    }
}
