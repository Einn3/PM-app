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

    @Query("SELECT * FROM cached_ciphers WHERE id = :id LIMIT 1")
    suspend fun getCipherById(id: String): CachedCipherEntity?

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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: CachedFolderEntity)

    @Query("DELETE FROM cached_folders WHERE id = :id")
    suspend fun deleteFolder(id: String)

    @Query("DELETE FROM cached_folders")
    suspend fun clearFolders()

    @Query("SELECT COUNT(*) FROM pending_mutations")
    fun observePendingMutationsCount(): Flow<Int>

    @Query("SELECT * FROM pending_mutations ORDER BY createdAtMs ASC")
    suspend fun getPendingMutations(): List<PendingMutationEntity>

    @Query("SELECT * FROM pending_mutations WHERE targetId = :targetId ORDER BY createdAtMs ASC")
    suspend fun getPendingMutationsForTarget(targetId: String): List<PendingMutationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPendingMutation(mutation: PendingMutationEntity)

    @Query("DELETE FROM pending_mutations WHERE mutationId = :mutationId")
    suspend fun deletePendingMutation(mutationId: String)

    @Query("DELETE FROM pending_mutations WHERE targetId = :targetId")
    suspend fun deletePendingMutationsForTarget(targetId: String)

    @Query("DELETE FROM pending_mutations")
    suspend fun clearPendingMutations()

    @Transaction
    suspend fun upsertPendingAndCacheCipher(
        cipher: CachedCipherEntity,
        mutation: PendingMutationEntity
    ) {
        upsertCipher(cipher)
        upsertPendingMutation(mutation)
    }

    @Transaction
    suspend fun upsertPendingAndDeleteCipher(
        cipherId: String,
        mutation: PendingMutationEntity?
    ) {
        deleteCipher(cipherId)
        deletePendingMutationsForTarget(cipherId)
        if (mutation != null) {
            upsertPendingMutation(mutation)
        }
    }

    @Transaction
    suspend fun replaceLocalCipherWithSynced(
        oldId: String,
        syncedCipher: CachedCipherEntity,
        completedMutationId: String
    ) {
        if (oldId != syncedCipher.id) {
            deleteCipher(oldId)
            remapActivityLogCipherId(oldId, syncedCipher.id)
        }
        upsertCipher(syncedCipher)
        deletePendingMutation(completedMutationId)
    }

    @Transaction
    suspend fun replaceLocalFolderWithSynced(
        oldId: String,
        syncedFolder: CachedFolderEntity,
        completedMutationId: String
    ) {
        if (oldId != syncedFolder.id) {
            deleteFolder(oldId)
        }
        upsertFolder(syncedFolder)
        deletePendingMutation(completedMutationId)
    }

    @Query("DELETE FROM cached_ciphers WHERE id IN (:ids)")
    suspend fun deleteCiphersByIds(ids: List<String>)

    @Query("DELETE FROM cached_folders WHERE id IN (:ids)")
    suspend fun deleteFoldersByIds(ids: List<String>)

    @Transaction
    suspend fun applyVaultDiff(
        ciphersToUpsert: List<CachedCipherEntity>,
        cipherIdsToDelete: List<String>,
        foldersToUpsert: List<CachedFolderEntity>,
        folderIdsToDelete: List<String>
    ) {
        if (cipherIdsToDelete.isNotEmpty()) {
            cipherIdsToDelete.chunked(500).forEach { deleteCiphersByIds(it) }
        }
        if (ciphersToUpsert.isNotEmpty()) {
            upsertCiphers(ciphersToUpsert)
        }
        if (folderIdsToDelete.isNotEmpty()) {
            folderIdsToDelete.chunked(500).forEach { deleteFoldersByIds(it) }
        }
        if (foldersToUpsert.isNotEmpty()) {
            upsertFolders(foldersToUpsert)
        }
    }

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

    @Query("SELECT * FROM activity_logs ORDER BY timestampMs DESC LIMIT :limit")
    fun observeActivityLogs(limit: Int = 250): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE cipherId = :cipherId ORDER BY timestampMs DESC LIMIT :limit")
    fun observeActivityLogsForCipher(cipherId: String, limit: Int = 40): Flow<List<ActivityLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityLog(entry: ActivityLogEntity)

    @Query("UPDATE activity_logs SET cipherId = :newCipherId WHERE cipherId = :oldCipherId")
    suspend fun remapActivityLogCipherId(oldCipherId: String, newCipherId: String)

    @Query(
        "DELETE FROM activity_logs WHERE id NOT IN " +
            "(SELECT id FROM activity_logs ORDER BY timestampMs DESC LIMIT :keepCount)"
    )
    suspend fun trimActivityLogs(keepCount: Int = 400)

    @Query("DELETE FROM activity_logs")
    suspend fun clearActivityLogs()

    @Transaction
    suspend fun appendActivityLog(entry: ActivityLogEntity, keepCount: Int = 400) {
        insertActivityLog(entry)
        trimActivityLogs(keepCount)
    }

    @Transaction
    suspend fun clearAll() {
        clearCiphers()
        clearFolders()
        clearPendingMutations()
        clearActivityLogs()
    }
}
