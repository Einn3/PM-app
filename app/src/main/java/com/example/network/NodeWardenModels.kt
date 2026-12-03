package com.example.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class PreloginRequest(
    val email: String
)

@JsonClass(generateAdapter = true)
data class PreloginResponse(
    val kdf: Int? = null,
    @Json(name = "Kdf") val kdfPascal: Int? = null,
    val kdfIterations: Int? = null,
    @Json(name = "KdfIterations") val kdfIterationsPascal: Int? = null,
    val kdfMemory: Int? = null,
    val kdfParallelism: Int? = null
) {
    val resolvedKdf: Int get() = kdf ?: kdfPascal ?: 0
    val resolvedIterations: Int get() = kdfIterations ?: kdfIterationsPascal ?: 600_000
}

@JsonClass(generateAdapter = true)
data class TokenResponse(
    @Json(name = "access_token") val accessToken: String = "",
    @Json(name = "expires_in") val expiresIn: Long = 3600,
    @Json(name = "token_type") val tokenType: String = "Bearer",
    @Json(name = "refresh_token") val refreshToken: String? = null,
    @Json(name = "Key") val keyPascal: String? = null,
    @Json(name = "key") val keyCamel: String? = null,
    @Json(name = "PrivateKey") val privateKey: String? = null,
    @Json(name = "Kdf") val kdfPascal: Int? = null,
    @Json(name = "kdf") val kdfCamel: Int? = null,
    @Json(name = "KdfIterations") val kdfIterationsPascal: Int? = null,
    @Json(name = "kdfIterations") val kdfIterationsCamel: Int? = null,
    @Json(name = "TwoFactorProviders") val twoFactorProviders: List<Int>? = null,
    @Json(name = "error") val error: String? = null,
    @Json(name = "error_description") val errorDescription: String? = null
) {
    val resolvedKey: String? get() = keyPascal ?: keyCamel
    val resolvedKdf: Int get() = kdfPascal ?: kdfCamel ?: 0
    val resolvedIterations: Int get() = kdfIterationsPascal ?: kdfIterationsCamel ?: 600_000
}

@JsonClass(generateAdapter = true)
data class SyncResponse(
    val profile: ProfileDto? = null,
    val folders: List<FolderDto> = emptyList(),
    val ciphers: List<CipherDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ProfileDto(
    val id: String = "",
    val email: String = "",
    val name: String? = null,
    val key: String? = null,
    @Json(name = "Key") val keyPascal: String? = null
) {
    val resolvedKey: String? get() = key ?: keyPascal
}

@JsonClass(generateAdapter = true)
data class FolderDto(
    val id: String = "",
    val name: String? = null,
    val revisionDate: String? = null
)

@JsonClass(generateAdapter = true)
data class FolderRequest(
    val name: String
)

@JsonClass(generateAdapter = true)
data class CipherUriDto(
    val uri: String? = null,
    val match: Int? = null
)

@JsonClass(generateAdapter = true)
data class CipherFieldDto(
    val name: String? = null,
    val value: String? = null,
    val type: Int = 0
)

/** Passkey stored by Bitwarden-compatible clients. Every value is an EncString kept as-is. */
@JsonClass(generateAdapter = true)
data class Fido2CredentialDto(
    val credentialId: String? = null,
    val keyType: String? = null,
    val keyAlgorithm: String? = null,
    val keyCurve: String? = null,
    val keyValue: String? = null,
    val rpId: String? = null,
    val rpName: String? = null,
    val counter: String? = null,
    val userHandle: String? = null,
    val userName: String? = null,
    val userDisplayName: String? = null,
    val discoverable: String? = null,
    val creationDate: String? = null
)

@JsonClass(generateAdapter = true)
data class PasswordHistoryDto(
    val password: String? = null,
    val lastUsedDate: String? = null
)

@JsonClass(generateAdapter = true)
data class CipherLoginDto(
    val username: String? = null,
    val password: String? = null,
    val totp: String? = null,
    val uris: List<CipherUriDto>? = null,
    val fido2Credentials: List<Fido2CredentialDto>? = null
)

@JsonClass(generateAdapter = true)
data class CipherCardDto(
    val cardholderName: String? = null,
    val brand: String? = null,
    val number: String? = null,
    val expMonth: String? = null,
    val expYear: String? = null,
    val code: String? = null
)

@JsonClass(generateAdapter = true)
data class CipherIdentityDto(
    val title: String? = null,
    val firstName: String? = null,
    val middleName: String? = null,
    val lastName: String? = null,
    val username: String? = null,
    val company: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val address1: String? = null,
    val city: String? = null,
    val postalCode: String? = null,
    val country: String? = null,
    val address2: String? = null,
    val address3: String? = null,
    val state: String? = null,
    val ssn: String? = null,
    val passportNumber: String? = null,
    val licenseNumber: String? = null
)

@JsonClass(generateAdapter = true)
data class CipherNoteDto(
    val type: Int = 0
)

@JsonClass(generateAdapter = true)
data class CipherSshKeyDto(
    val privateKey: String? = null,
    val publicKey: String? = null,
    val keyFingerprint: String? = null
)

@JsonClass(generateAdapter = true)
data class CipherAttachmentDto(
    val id: String = "",
    val url: String? = null,
    val fileName: String? = null,
    val key: String? = null,
    val size: String? = null,
    val sizeName: String? = null
)

@JsonClass(generateAdapter = true)
data class CipherDto(
    val id: String = "",
    val type: Int = 1,
    val folderId: String? = null,
    val organizationId: String? = null,
    val name: String? = null,
    val notes: String? = null,
    val favorite: Boolean = false,
    val reprompt: Int = 0,
    val deletedDate: String? = null,
    val revisionDate: String? = null,
    val creationDate: String? = null,
    val key: String? = null,
    val login: CipherLoginDto? = null,
    val card: CipherCardDto? = null,
    val identity: CipherIdentityDto? = null,
    val secureNote: CipherNoteDto? = null,
    val sshKey: CipherSshKeyDto? = null,
    val fields: List<CipherFieldDto>? = null,
    val attachments: List<CipherAttachmentDto>? = null,
    val passwordHistory: List<PasswordHistoryDto>? = null
)

@JsonClass(generateAdapter = true)
data class CipherCreateRequest(
    val type: Int,
    val folderId: String? = null,
    val name: String,
    val notes: String? = null,
    val favorite: Boolean = false,
    val reprompt: Int = 0,
    val key: String? = null,
    val login: CipherLoginDto? = null,
    val card: CipherCardDto? = null,
    val identity: CipherIdentityDto? = null,
    val secureNote: CipherNoteDto? = null,
    val sshKey: CipherSshKeyDto? = null,
    val fields: List<CipherFieldDto>? = null,
    val passwordHistory: List<PasswordHistoryDto>? = null
)
