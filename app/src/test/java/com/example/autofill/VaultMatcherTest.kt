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
    fun packageMatchesWebDomain() {
        // App nativa: identificador = paquete, login guarda la web.
        val discord = listOf(login("1", "Discord", listOf("https://discord.com/login")))
        assertEquals(listOf("1"), VaultMatcher.matchLogins(discord, "com.discord").map { it.id })
        val telegram = listOf(login("1", "Telegram", listOf("https://web.telegram.org")))
        assertEquals(
            listOf("1"),
            VaultMatcher.matchLogins(telegram, "org.telegram.messenger").map { it.id }
        )
        val dropbox = listOf(login("1", "Dropbox", listOf("https://www.dropbox.com")))
        assertEquals(
            listOf("1"),
            VaultMatcher.matchLogins(dropbox, "com.dropbox.android").map { it.id }
        )
    }

    @Test
    fun unrelatedPackageDoesNotMatch() {
        val ciphers = listOf(login("1", "Discord", listOf("https://discord.com")))
        assertTrue(VaultMatcher.matchLogins(ciphers, "com.example.app").isEmpty())
        assertTrue(VaultMatcher.matchLogins(ciphers, "org.telegram.messenger").isEmpty())
        // Sin evidencia extra: paquete largo con marca genérica no sugiere.
        val google = listOf(login("2", "Gmail", listOf("https://mail.google.com")))
        assertTrue(VaultMatcher.matchLogins(google, "com.google.android.gm").isEmpty())
    }

    @Test
    fun androidAppUriBeatsPackageDomain() {
        val ciphers = listOf(
            login("1", "Discord web", listOf("https://discord.com")),
            login("2", "Discord app", listOf("androidapp://com.discord"))
        )
        assertEquals(
            listOf("2", "1"),
            VaultMatcher.matchLogins(ciphers, "com.discord").map { it.id }
        )
    }

    @Test
    fun fieldClassifierHintsAndHeuristics() {
        val passwordInputType = 0x00000001 or 0x00000080 // text + password
        val emailInputType = 0x00000001 or 0x00000020 // text + email
        val plainText = 0x00000001
        // Hints oficiales mandan.
        assertEquals(
            AutofillFieldClassifier.Kind.PASSWORD,
            AutofillFieldClassifier.classify(listOf("password"), plainText, null, null, null)
        )
        // Sin hints: inputType.
        assertEquals(
            AutofillFieldClassifier.Kind.PASSWORD,
            AutofillFieldClassifier.classify(emptyList(), passwordInputType, null, null, null)
        )
        assertEquals(
            AutofillFieldClassifier.Kind.USERNAME,
            AutofillFieldClassifier.classify(emptyList(), emailInputType, null, null, null)
        )
        // Sin hints ni inputType útil: texto del hint / idEntry.
        assertEquals(
            AutofillFieldClassifier.Kind.PASSWORD,
            AutofillFieldClassifier.classify(
                emptyList(), plainText, "Contraseña", null, "android.widget.EditText"
            )
        )
        assertEquals(
            AutofillFieldClassifier.Kind.USERNAME,
            AutofillFieldClassifier.classify(
                emptyList(), plainText, null, "login_email", "android.widget.EditText"
            )
        )
        // Campo cualquiera no se clasifica.
        assertEquals(
            null,
            AutofillFieldClassifier.classify(
                emptyList(), plainText, "Buscar", "search_box", "android.widget.EditText"
            )
        )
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

    @Test
    fun migratedPasskeyB64PrefixMatchesRawAllowList() {
        // Forma de almacenamiento Bitwarden (migradas de Proton): "b64.<id>".
        val passkey = Fido2CredentialDto(
            credentialId = "b64.Y3JlZC0x", rpId = "www.dropbox.com", userName = "ana"
        )
        val ciphers = listOf(login("1", "Dropbox", listOf("https://www.dropbox.com"), listOf(passkey)))
        // allowCredentials trae el base64url crudo, sin prefijo.
        assertEquals(1, VaultMatcher.matchPasskeys(ciphers, "dropbox.com", setOf("Y3JlZC0x")).size)
        assertTrue(VaultMatcher.matchPasskeys(ciphers, "dropbox.com", setOf("b3Ryby1pZA")).isEmpty())
        // El id para la respuesta WebAuthn va sin prefijo.
        assertEquals("Y3JlZC0x", VaultMatcher.normalizeCredentialId(passkey.credentialId))
        assertEquals("Y3JlZC0x", VaultMatcher.normalizeCredentialId("Y3JlZC0x"))
        assertEquals("", VaultMatcher.normalizeCredentialId(null))
    }

    @Test
    fun rpIdSubdomainAndWwwMatch() {
        assertTrue(VaultMatcher.rpIdMatches("www.dropbox.com", "dropbox.com"))
        assertTrue(VaultMatcher.rpIdMatches("dropbox.com", "www.dropbox.com"))
        assertTrue(VaultMatcher.rpIdMatches("accounts.google.com", "google.com"))
        assertTrue(VaultMatcher.rpIdMatches("login.microsoft.com", "microsoft.com"))
        assertTrue(VaultMatcher.rpIdMatches("www.mercadolibre.com.mx", "mercadolibre.com.mx"))
        assertTrue(VaultMatcher.rpIdMatches("github.com", "github.com"))
    }

    @Test
    fun rpIdDifferentDomainDoesNotMatch() {
        assertTrue(!VaultMatcher.rpIdMatches("www.dropbox.com", "gitlab.com"))
        assertTrue(!VaultMatcher.rpIdMatches("dropbox.com.evil.com", "dropbox.com"))
        assertTrue(!VaultMatcher.rpIdMatches("evil-dropbox.com", "dropbox.com"))
        // Subdominios hermanos no cuentan.
        assertTrue(!VaultMatcher.rpIdMatches("accounts.google.com", "mail.google.com"))
        // Sufijo público de dos etiquetas: com.mx no es dominio registrable.
        assertTrue(!VaultMatcher.rpIdMatches("www.mercadolibre.com.mx", "otra.com.mx"))
        assertEquals("mercadolibre.com.mx", VaultMatcher.baseDomain("www.mercadolibre.com.mx"))
        assertEquals("github.com", VaultMatcher.baseDomain("login.github.com"))
    }
}
