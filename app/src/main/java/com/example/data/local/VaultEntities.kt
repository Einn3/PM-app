package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cached_ciphers",
    indices = [
        Index(value = ["folderId"]),
        Index(value = ["deletedDate"]),
        Index(value = ["favorite"]),
        Index(value = ["type"])
    ]
)
data class CachedCipherEntity(
    @PrimaryKey val id: String,
    val type: Int,
    val folderId: String?,
    val favorite: Boolean,
    val deletedDate: String?,
    val revisionDate: String,
    val encryptedPayloadJson: String
)

@Entity(tableName = "cached_folders")
data class CachedFolderEntity(
    @PrimaryKey val id: String,
    val encryptedName: String
)

object MutationOperation {
    const val CREATE_CIPHER = "CREATE_CIPHER"
    const val UPDATE_CIPHER = "UPDATE_CIPHER"
    const val SOFT_DELETE_CIPHER = "SOFT_DELETE_CIPHER"
    const val RESTORE_CIPHER = "RESTORE_CIPHER"
    const val HARD_DELETE_CIPHER = "HARD_DELETE_CIPHER"
    const val CREATE_FOLDER = "CREATE_FOLDER"
    const val DELETE_FOLDER = "DELETE_FOLDER"
}

@Entity(
    tableName = "pending_mutations",
    indices = [
        Index(value = ["targetId"]),
        Index(value = ["createdAtMs"])
    ]
)
data class PendingMutationEntity(
    @PrimaryKey val mutationId: String,
    val operation: String,
    val targetId: String,
    val payloadJson: String,
    val createdAtMs: Long,
    val retryCount: Int = 0,
    val lastError: String? = null
)
