package com.example.data.repository

import com.example.crypto.SshKeyAlgorithm
import com.example.crypto.SshKeyGenerator
import com.example.data.model.ApiCredentialData
import com.example.data.model.CardData
import com.example.data.model.CipherType
import com.example.data.model.CipherUri
import com.example.data.model.CryptoWalletData
import com.example.data.model.CustomField
import com.example.data.model.DatabaseData
import com.example.data.model.DocumentData
import com.example.data.model.IdentityData
import com.example.data.model.LicenseData
import com.example.data.model.LoginData
import com.example.data.model.SshKeyData
import com.example.data.model.VaultAttachment
import com.example.data.model.VaultCipher
import com.example.data.model.VaultFolder
import com.example.data.model.WifiData
import java.nio.charset.StandardCharsets
import java.util.UUID

object DemoVaultFixtures {
    const val DEMO_PASSWORD = "demo"
    const val DEMO_EMAIL = "sofia.martinez@correo.com"
    const val DEMO_SERVER = "https://boveda.ejemplo.workers.dev"
    const val DEMO_ATTACHMENT_ID = "demo-att-ssh-recovery"
    const val DEMO_ATTACHMENT_CONTENT =
        "# NodeWarden · Archivo de ejemplo cifrado\n" +
            "Host: vps.estudio-brisa.dev\n" +
            "Usuario: deploy\n" +
            "Puerto SSH: 2222\n" +
            "Nota: Usa siempre la clave ECDSA P-256 almacenada en este elemento.\n"

    fun sampleFolders(): List<VaultFolder> = listOf(
        VaultFolder(id = "folder-entretenimiento", name = "Entretenimiento"),
        VaultFolder(id = "folder-redes", name = "Redes y Correo"),
        VaultFolder(id = "folder-banco", name = "Banco y Hogar"),
        VaultFolder(id = "folder-dev", name = "Trabajo y Tech")
    )

    fun sampleCiphers(): List<VaultCipher> {
        val now = "2026-11-29T10:00:00Z"
        val sampleSsh = SshKeyGenerator.generateKeyPair(
            algorithm = SshKeyAlgorithm.ECDSA_P256,
            comment = "sofia@estudio-brisa"
        )
        return listOf(
            VaultCipher(
                id = UUID.randomUUID().toString(),
                type = CipherType.LOGIN,
                folderId = "folder-redes",
                name = "Correo Personal (Gmail)",
                notes = "Cuenta principal para compras, recibos y recuperación de apps.",
                favorite = true,
                revisionDate = now,
                creationDate = now,
                login = LoginData(
                    username = "sofia.martinez@correo.com",
                    password = "Luna!Azul#4829Nube",
                    totp = "JBSWY3DPEHPK3PXP",
                    uris = listOf(CipherUri("https://accounts.google.com"))
                ),
                fields = listOf(
                    CustomField("Correo alternativo", "sofia.backup@correo.com", 0)
                )
            ),
            VaultCipher(
                id = UUID.randomUUID().toString(),
                type = CipherType.LOGIN,
                folderId = "folder-entretenimiento",
                name = "Spotify Familiar",
                notes = "Plan compartido con casa. Renovación el día 5.",
                favorite = true,
                revisionDate = now,
                creationDate = now,
                login = LoginData(
                    username = "sofia.musica",
                    password = "Ritmo*Verde77!Solar",
                    totp = "GEZDGNBVGY3TQOJQ",
                    uris = listOf(CipherUri("https://accounts.spotify.com"))
                )
            ),
            VaultCipher(
                id = UUID.randomUUID().toString(),
                type = CipherType.LOGIN,
                folderId = "folder-redes",
                name = "Instagram",
                favorite = true,
                revisionDate = now,
                creationDate = now,
                login = LoginData(
                    username = "@sofia.creativa",
                    password = "Brisa#Mar91!Camara",
                    totp = "MFRGGZDFMZTWQ2LK",
                    uris = listOf(CipherUri("https://www.instagram.com"))
                )
            ),
            VaultCipher(
                id = UUID.randomUUID().toString(),
                type = CipherType.LOGIN,
                folderId = "folder-entretenimiento",
                name = "Netflix Sala",
                notes = "Perfil principal — recordar cambiar esta clave por una más larga.",
                favorite = false,
                revisionDate = now,
                creationDate = now,
                login = LoginData(
                    username = "sofia.martinez@correo.com",
                    password = "sofa1234",
                    uris = listOf(CipherUri("https://www.netflix.com"))
                )
            ),
            VaultCipher(
                id = UUID.randomUUID().toString(),
                type = CipherType.LOGIN,
                folderId = "folder-banco",
                name = "Portal del Vecindario",
                favorite = false,
                revisionDate = now,
                creationDate = now,
                login = LoginData(
                    username = "depto.4b",
                    password = "sofa1234",
                    uris = listOf(CipherUri("http://portal-vecinos.local"))
                )
            ),
            VaultCipher(
                id = UUID.randomUUID().toString(),
                type = CipherType.SSH_KEY,
                folderId = "folder-dev",
                name = "GitHub & Servidor VPS",
                notes = "Llave principal para despliegues y commits firmados.",
                favorite = true,
                revisionDate = now,
                creationDate = now,
                sshKey = SshKeyData(
                    privateKey = sampleSsh.privateKey,
                    publicKey = sampleSsh.publicKey,
                    keyFingerprint = sampleSsh.fingerprint
                ),
                attachments = listOf(
                    VaultAttachment(
                        id = DEMO_ATTACHMENT_ID,
                        fileName = "ssh-vps-config.txt",
                        sizeBytes = DEMO_ATTACHMENT_CONTENT.toByteArray(StandardCharsets.UTF_8).size.toLong(),
                        sizeName = "${DEMO_ATTACHMENT_CONTENT.toByteArray(StandardCharsets.UTF_8).size} B"
                    )
                )
            ),
            VaultCipher(
                id = UUID.randomUUID().toString(),
                type = CipherType.WIFI,
                folderId = "folder-banco",
                name = "Wi-Fi Casa Fibra 5G",
                notes = "Router del salón. Puerto admin en 192.168.1.1",
                favorite = false,
                revisionDate = now,
                creationDate = now,
                wifi = WifiData(
                    ssid = "CasaBrisa_5G",
                    password = "CafeConLeche!2026#Sol",
                    securityType = "WPA3",
                    hidden = false
                )
            ),
            VaultCipher(
                id = UUID.randomUUID().toString(),
                type = CipherType.API_KEY,
                folderId = "folder-dev",
                name = "Cloudflare Workers API",
                notes = "Token para deploy automático de NodeWarden.",
                favorite = false,
                revisionDate = now,
                creationDate = now,
                apiCredential = ApiCredentialData(
                    provider = "Cloudflare",
                    apiKey = "cf_live_98k2LxP4mQ7vR1zT8wN5yB3c",
                    apiSecret = "sec_4f91a0d2e8b745a1c3f60928d1",
                    endpoint = "https://api.cloudflare.com/client/v4",
                    environment = "Producción"
                )
            ),
            VaultCipher(
                id = UUID.randomUUID().toString(),
                type = CipherType.DATABASE,
                folderId = "folder-dev",
                name = "PostgreSQL Estudio",
                favorite = false,
                revisionDate = now,
                creationDate = now,
                database = DatabaseData(
                    engine = "PostgreSQL",
                    host = "db.estudio-brisa.internal",
                    port = "5432",
                    databaseName = "clientes_prod",
                    username = "brisa_admin",
                    password = "Pg#92Vector!Sierra48"
                )
            ),
            VaultCipher(
                id = UUID.randomUUID().toString(),
                type = CipherType.SOFTWARE_LICENSE,
                folderId = "folder-dev",
                name = "Affinity Studio Suite",
                favorite = false,
                revisionDate = now,
                creationDate = now,
                license = LicenseData(
                    licenseKey = "AFNT-84K2-91LP-44ZX-2026",
                    registeredTo = "sofia.martinez@correo.com",
                    version = "v2.5 Universal",
                    expiresOn = "Vitalicia",
                    website = "https://affinity.serif.com"
                )
            ),
            VaultCipher(
                id = UUID.randomUUID().toString(),
                type = CipherType.CRYPTO_WALLET,
                folderId = "folder-banco",
                name = "Billetera Ahorros ETH",
                notes = "No compartir nunca las 12 palabras con nadie.",
                favorite = false,
                revisionDate = now,
                creationDate = now,
                cryptoWallet = CryptoWalletData(
                    network = "Ethereum",
                    seedPhrase = "bruma faro isla nube prisma roble selva titan zenit acero lago puerto",
                    walletAddress = "0x71C7656EC7ab88b098defB751B7401B5f6d8976F",
                    privateKeyOrPin = "492817"
                )
            ),
            VaultCipher(
                id = UUID.randomUUID().toString(),
                type = CipherType.DOCUMENT,
                folderId = "folder-banco",
                name = "Pasaporte Español",
                favorite = false,
                revisionDate = now,
                creationDate = now,
                document = DocumentData(
                    documentType = "Pasaporte",
                    documentNumber = "PAE4829104",
                    issuingCountry = "España",
                    issueDate = "14/05/2023",
                    expiryDate = "14/05/2033"
                )
            ),
            VaultCipher(
                id = UUID.randomUUID().toString(),
                type = CipherType.CARD,
                folderId = "folder-banco",
                name = "Tarjeta Débito Principal",
                notes = "Para suscripciones y pagos del día a día.",
                favorite = true,
                revisionDate = now,
                creationDate = now,
                card = CardData(
                    cardholderName = "SOFIA MARTINEZ",
                    brand = "Visa",
                    number = "4532891044219084",
                    expMonth = "09",
                    expYear = "2029",
                    code = "842"
                )
            ),
            VaultCipher(
                id = UUID.randomUUID().toString(),
                type = CipherType.SECURE_NOTE,
                folderId = "folder-banco",
                name = "Código de Alarma y Portal",
                notes = "Código de puerta: 4820#\nAlarma entrada: 9173\nLlave buzón: cajón derecho",
                favorite = false,
                revisionDate = now,
                creationDate = now
            ),
            VaultCipher(
                id = UUID.randomUUID().toString(),
                type = CipherType.IDENTITY,
                folderId = null,
                name = "Mis Datos para Envíos",
                favorite = false,
                revisionDate = now,
                creationDate = now,
                identity = IdentityData(
                    title = "",
                    firstName = "Sofía",
                    lastName = "Martínez",
                    username = "sofiam",
                    company = "Estudio Brisa",
                    email = "sofia.martinez@correo.com",
                    phone = "+34 612 345 678",
                    address1 = "Calle del Sol 24, 4ºB",
                    city = "Madrid",
                    postalCode = "28013",
                    country = "España"
                )
            )
        )
    }
}
