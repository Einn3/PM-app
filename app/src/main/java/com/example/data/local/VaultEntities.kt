package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_ciphers")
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
