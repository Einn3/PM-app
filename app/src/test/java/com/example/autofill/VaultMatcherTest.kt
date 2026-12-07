package com.example.autofill

import com.example.data.model.CipherType
import com.example.data.model.CipherUri
import com.example.data.model.LoginData
import com.example.data.model.VaultCipher
import com.example.network.Fido2CredentialDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lógica pura: JUnit plano, sin Robolectric ni Android. */
class VaultMatcherTest {

    private fun login(
        id: String,
        name: String,
        uris: List<String>,
        passkeys: List<Fido2CredentialDto> = emptyList()
    ) = VaultCipher(
        id = id,
        type = CipherType.LOGIN,
        name = name,
        login = LoginData(
            username = "ana",
            password = "secreto",
            uris = uris.map { CipherUri(it) },
            passkeys = passkeys
        )
    )

    @Test
    fun exactHostMatches() {
        val ciphers = listOf(login("1", "GitHub", listOf("https://github.com/login")))
        assertEquals(listOf("1"), VaultMatcher.matchLogins(ciphers, "github.com").map { it.id })
    }

    @Test
    fun androidAppUriMatchesPackage() {
        val ciphers = listOf(login("1", "App", listOf("androidapp://com.example.app")))
        assertEquals(listOf("1"), VaultMatcher.matchLogins(ciphers, "com.example.app").map { it.id })
    }

    @Test
    fun subdomainMatchesBaseDomain() {
        val ciphers = listOf(login("1", "GitHub", listOf("https://github.com")))
        assertEquals(listOf("1"), VaultMatcher.matchLogins(ciphers, "login.github.com").map { it.id })
    }

    @Test
    fun exactBeatsSubdomain() {
        val ciphers = listOf(
            login("1", "Sub", listOf("https://login.github.com")),
            login("2", "Base", listOf("https://github.com"))
        )
        assertEquals(listOf("2", "1"), VaultMatcher.matchLogins(ciphers, "github.com").map { it.id })
    }

    @Test
    fun noMatchForOtherHost() {
        val ciphers = listOf(login("1", "GitHub", listOf("https://github.com")))
        assertTrue(VaultMatcher.matchLogins(ciphers, "gitlab.com").isEmpty())
    }

    @Test
    fun deletedCiphersDoNotMatch() {
        val deleted = login("1", "GitHub", listOf("https://github.com"))
            .copy(deletedDate = "2026-01-01T00:00:00Z")
        assertTrue(VaultMatcher.matchLogins(listOf(deleted), "github.com").isEmpty())
    }

    @Test
    fun passkeysMatchRpIdAndAllowList() {
        val passkey = Fido2CredentialDto(credentialId = "cred-1", rpId = "github.com", userName = "ana")
        val other = Fido2CredentialDto(credentialId = "cred-2", rpId = "github.com", userName = "bob")
        val ciphers = listOf(login("1", "GitHub", listOf("https://github.com"), listOf(passkey, other)))
        assertEquals(
            listOf("cred-1"),
            VaultMatcher.matchPasskeys(ciphers, "github.com", setOf("cred-1")).map { it.passkey.credentialId }
        )
        assertEquals(
            2,
            VaultMatcher.matchPasskeys(ciphers, "github.com").size
        )
        assertTrue(VaultMatcher.matchPasskeys(ciphers, "gitlab.com").isEmpty())
    }
}
