package com.example

import com.example.crypto.BitwardenCrypto
import com.example.crypto.SymmetricKeys
import com.example.data.model.CipherType
import com.example.data.model.IdentityData
import com.example.data.model.LoginData
import com.example.data.model.VaultCipher
import com.example.data.repository.VaultCryptoMapper
import com.example.network.CipherDto
import com.example.network.Fido2CredentialDto
import com.example.network.PasswordHistoryDto
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric es obligatorio: BitwardenCrypto usa android.util.Base64,
// que en JVM sin Robolectric es un stub que lanza RuntimeException.
// Sin esto las 3 pruebas fallaban (run 47191212496: 3/3 FAILED).
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CipherPreservationTest {
    private val keys = SymmetricKeys(ByteArray(32) { 1 }, ByteArray(32) { 2 })

    @Test
    fun passkeysAndPasswordHistorySurviveSave() {
        // En memoria las passkeys van en claro (el mapper las cifra al
        // guardar); creationDate y el historial siguen pasando tal cual.
        val passkey = Fido2CredentialDto(
            credentialId = "cred-abc",
            rpId = "example.com",
            creationDate = "2026-01-01T00:00:00Z"
        )
        val history = PasswordHistoryDto(password = "2.ggg|hhh|iii", lastUsedDate = "2026-01-02T00:00:00Z")
        val cipher = VaultCipher(
            id = "c1",
            type = CipherType.LOGIN,
            name = "Sitio",
            login = LoginData(username = "ana", password = "secreto", passkeys = listOf(passkey)),
            passwordHistory = listOf(history)
        )

        val dto = VaultCryptoMapper.encryptCipherToDto(cipher, keys)
        val back = VaultCryptoMapper.decryptCipherDto(dto, keys)

        assertEquals(
            listOf(
                passkey.copy(
                    keyType = "",
                    keyAlgorithm = "",
                    keyCurve = "",
                    keyValue = "",
                    rpName = "",
                    counter = "",
                    userHandle = "",
                    userName = "",
                    userDisplayName = "",
                    discoverable = ""
                )
            ),
            back.login?.passkeys
        )
        assertEquals(listOf(history), back.passwordHistory)
        assertEquals("ana", back.login?.username)
        assertEquals("secreto", back.login?.password)
    }

    @Test
    fun identityFieldsNotShownInEditorSurviveSave() {
        val cipher = VaultCipher(
            id = "c2",
            type = CipherType.IDENTITY,
            name = "Yo",
            identity = IdentityData(
                firstName = "Ana",
                address2 = "Depto 3",
                state = "CDMX",
                ssn = "123",
                passportNumber = "P1",
                licenseNumber = "L1"
            )
        )

        val back = VaultCryptoMapper.decryptCipherDto(VaultCryptoMapper.encryptCipherToDto(cipher, keys), keys)

        assertEquals("Depto 3", back.identity?.address2)
        assertEquals("CDMX", back.identity?.state)
        assertEquals("123", back.identity?.ssn)
        assertEquals("P1", back.identity?.passportNumber)
        assertEquals("L1", back.identity?.licenseNumber)
    }

    @Test
    fun nativeBankAccountTypeIsNotReadAsWifi() {
        val dto = CipherDto(id = "c3", type = 6, name = BitwardenCrypto.encryptString("Mi banco", keys))

        val back = VaultCryptoMapper.decryptCipherDto(dto, keys)

        assertEquals(CipherType.SECURE_NOTE, back.type)
        assertEquals("Mi banco", back.name)
    }
}
