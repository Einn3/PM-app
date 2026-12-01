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
    val lastError: String? = null,
    val baseRevisionDate: String? = null
)

object ActivityCategory {
    const val AUTH = "AUTH"
    const val CREDENTIAL = "CREDENTIAL"
    const val SYNC = "SYNC"
    const val FOLDER = "FOLDER"
    const val BACKUP = "BACKUP"
}

object ActivityAction {
    const val LOGIN_SUCCESS = "LOGIN_SUCCESS"
    const val LOGIN_2FA_REQUIRED = "LOGIN_2FA_REQUIRED"
    const val LOGIN_FAILED = "LOGIN_FAILED"
    const val DEMO_STARTED = "DEMO_STARTED"
    const val UNLOCK_PASSWORD = "UNLOCK_PASSWORD"
    const val UNLOCK_BIOMETRIC = "UNLOCK_BIOMETRIC"
    const val UNLOCK_FAILED = "UNLOCK_FAILED"
    const val LOCK_VAULT = "LOCK_VAULT"
    const val CIPHER_CREATED = "CIPHER_CREATED"
    const val CIPHER_UPDATED = "CIPHER_UPDATED"
    const val CIPHER_FAVORITED = "CIPHER_FAVORITED"
    const val CIPHER_UNFAVORITED = "CIPHER_UNFAVORITED"
    const val CIPHER_SOFT_DELETED = "CIPHER_SOFT_DELETED"
    const val CIPHER_RESTORED = "CIPHER_RESTORED"
    const val CIPHER_HARD_DELETED = "CIPHER_HARD_DELETED"
    const val ATTACHMENT_UPLOADED = "ATTACHMENT_UPLOADED"
    const val ATTACHMENT_DELETED = "ATTACHMENT_DELETED"
    const val FOLDER_CREATED = "FOLDER_CREATED"
    const val FOLDER_DELETED = "FOLDER_DELETED"
    const val SYNC_COMPLETED = "SYNC_COMPLETED"
    const val SYNC_FAILED = "SYNC_FAILED"
    const val CONFLICT_RESOLVED = "CONFLICT_RESOLVED"
    const val BACKUP_EXPORTED = "BACKUP_EXPORTED"
    const val BACKUP_IMPORTED = "BACKUP_IMPORTED"
}

@Entity(
    tableName = "activity_logs",
    indices = [
        Index(value = ["timestampMs"]),
        Index(value = ["cipherId"]),
        Index(value = ["category"])
    ]
)
data class ActivityLogEntity(
    @PrimaryKey val id: String,
    val category: String,
    val action: String,
    val title: String,
    val detail: String,
    val cipherId: String? = null,
    val cipherName: String? = null,
    val isSuccess: Boolean = true,
    val isOfflineQueued: Boolean = false,
    val timestampMs: Long
)
