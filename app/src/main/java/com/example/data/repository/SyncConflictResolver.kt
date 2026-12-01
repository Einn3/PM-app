package com.example.data.repository

import com.example.crypto.SymmetricKeys
import com.example.data.model.VaultCipher
import com.example.network.CipherDto
import java.time.Instant

data class SyncSummary(
    val pushedCount: Int = 0,
    val pulledCount: Int = 0,
    val conflictsResolved: Int = 0,
    val conflictNotes: List<String> = emptyList()
)

enum class UpdateConflictResolution {
    APPLY_LOCAL_UPDATE,
    FAST_FORWARD_REMOTE,
    CREATE_CONFLICT_COPY_KEEP_REMOTE,
    RECREATE_LOCAL_AS_NEW
}

enum class DeleteConflictResolution {
    APPLY_DELETE,
    KEEP_REMOTE_NEWER_EDIT,
    ALREADY_ABSENT
}

object SyncConflictResolver {

    fun resolveUpdateConflict(
        baseRevisionDate: String?,
        localCipher: VaultCipher?,
        remoteDto: CipherDto?,
        keys: SymmetricKeys
    ): UpdateConflictResolution {
        if (remoteDto == null) {
            return UpdateConflictResolution.RECREATE_LOCAL_AS_NEW
        }

        if (localCipher != null) {
            val remoteCipher = runCatching { VaultCryptoMapper.decryptCipherDto(remoteDto, keys) }.getOrNull()
            if (remoteCipher != null && areCiphersContentEqual(localCipher, remoteCipher)) {
                return UpdateConflictResolution.FAST_FORWARD_REMOTE
            }
        }

        val remoteRev = remoteDto.revisionDate
        if (!baseRevisionDate.isNullOrBlank() && !remoteRev.isNullOrBlank()) {
            if (isRemoteNewer(baseRevisionDate, remoteRev)) {
                return UpdateConflictResolution.CREATE_CONFLICT_COPY_KEEP_REMOTE
            }
        }
        return UpdateConflictResolution.APPLY_LOCAL_UPDATE
    }

    fun resolveSoftDeleteConflict(
        baseRevisionDate: String?,
        remoteDto: CipherDto?
    ): DeleteConflictResolution {
        if (remoteDto == null) {
            return DeleteConflictResolution.ALREADY_ABSENT
        }
        val remoteRev = remoteDto.revisionDate
        if (!baseRevisionDate.isNullOrBlank() &&
            !remoteRev.isNullOrBlank() &&
            remoteDto.deletedDate == null &&
            isRemoteNewer(baseRevisionDate, remoteRev)
        ) {
            return DeleteConflictResolution.KEEP_REMOTE_NEWER_EDIT
        }
        return DeleteConflictResolution.APPLY_DELETE
    }

    fun resolveHardDeleteConflict(
        baseRevisionDate: String?,
        remoteDto: CipherDto?
    ): DeleteConflictResolution {
        if (remoteDto == null) {
            return DeleteConflictResolution.ALREADY_ABSENT
        }
        val remoteRev = remoteDto.revisionDate
        if (!baseRevisionDate.isNullOrBlank() &&
            !remoteRev.isNullOrBlank() &&
            isRemoteNewer(baseRevisionDate, remoteRev)
        ) {
            return DeleteConflictResolution.KEEP_REMOTE_NEWER_EDIT
        }
        return DeleteConflictResolution.APPLY_DELETE
    }

    fun conflictCopyName(originalName: String): String {
        val base = originalName.trim().ifBlank { "Elemento" }
        val suffix = " (Conflicto local)"
        return if (base.endsWith(suffix)) base else "$base$suffix"
    }

    fun isRemoteNewer(baseRevisionDate: String, remoteRevisionDate: String): Boolean {
        val baseInstant = parseInstantOrNull(baseRevisionDate)
        val remoteInstant = parseInstantOrNull(remoteRevisionDate)
        if (baseInstant != null && remoteInstant != null) {
            return remoteInstant.isAfter(baseInstant)
        }
        return remoteRevisionDate > baseRevisionDate
    }

    private fun parseInstantOrNull(raw: String): Instant? = runCatching {
        Instant.parse(raw.trim())
    }.getOrNull()

    private fun areCiphersContentEqual(a: VaultCipher, b: VaultCipher): Boolean {
        val normA = a.copy(id = "", revisionDate = "", creationDate = "")
        val normB = b.copy(id = "", revisionDate = "", creationDate = "")
        return normA == normB
    }
}
