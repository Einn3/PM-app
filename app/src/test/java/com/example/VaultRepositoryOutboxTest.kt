package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.crypto.BitwardenCrypto
import com.example.data.local.CachedCipherEntity
import com.example.data.local.MutationOperation
import com.example.data.local.PendingMutationEntity
import com.example.data.local.SecretProtector
import com.example.data.local.SessionPreferences
import com.example.data.local.StoredSecrets
import com.example.data.local.VaultDao
import com.example.data.local.VaultDatabase
import com.example.data.model.CipherType
import com.example.data.model.LoginData
import com.example.data.model.ServerSession
import com.example.data.model.VaultCipher
import com.example.data.repository.VaultRepository
import com.example.network.NetworkMonitor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VaultRepositoryOutboxTest {

    private lateinit var context: Context
    private lateinit var db: VaultDatabase
    private lateinit var dao: VaultDao

    private val passThroughProtector = object : SecretProtector {
        override fun encrypt(plaintext: String): String = plaintext
        override fun decrypt(payload: String): String = payload
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.vaultDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `atomic dao outbox transactions maintain consistency across cipher and folder lifecycles`() = runBlocking {
        val cipher = CachedCipherEntity(
            id = "local-1",
            type = 1,
            folderId = "local-folder-1",
            favorite = false,
            deletedDate = null,
            revisionDate = "2026-11-30T10:00:00Z",
            encryptedPayloadJson = "{}"
        )
        val mutation = PendingMutationEntity(
            mutationId = "mut-1",
            operation = MutationOperation.CREATE_CIPHER,
            targetId = "local-1",
            payloadJson = "{\"name\":\"enc\"}",
            createdAtMs = 1000L
        )
        dao.upsertPendingAndCacheCipher(cipher, mutation)

        assertEquals(1, dao.observePendingMutationsCount().first())
        assertEquals(1, dao.getAllCiphers().size)

        val syncedCipher = cipher.copy(id = "srv-1")
        dao.replaceLocalCipherWithSynced(
            oldId = "local-1",
            syncedCipher = syncedCipher,
            completedMutationId = "mut-1"
        )

        assertEquals(0, dao.observePendingMutationsCount().first())
        val all = dao.getAllCiphers()
        assertEquals(1, all.size)
        assertEquals("srv-1", all.first().id)
    }

    @Test
    fun `database migration 1 to 2 adds pending_mutations and cached_ciphers indices cleanly`() {
        val dbFile = File(context.cacheDir, "migration_test_v1.db")
        if (dbFile.exists()) dbFile.delete()

        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `cached_ciphers` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `type` INTEGER NOT NULL,
                `folderId` TEXT,
                `favorite` INTEGER NOT NULL,
                `deletedDate` TEXT,
                `revisionDate` TEXT NOT NULL,
                `encryptedPayloadJson` TEXT NOT NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `cached_folders` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `encryptedName` TEXT NOT NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL("INSERT INTO cached_ciphers VALUES ('c1', 1, NULL, 0, NULL, '2026-01-01', '{}')")
        rawDb.version = 1
        rawDb.close()

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbFile.absolutePath)
            .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    VaultDatabase.MIGRATION_1_2.migrate(db)
                }
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val migrated = helper.writableDatabase
        migrated.query("SELECT COUNT(*) FROM pending_mutations").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }
        migrated.query("SELECT id FROM cached_ciphers WHERE id = 'c1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("c1", cursor.getString(0))
        }
        helper.close()
        dbFile.delete()
    }

    @Test
    fun `offline non-demo mutations queue and coalesce cleanly in outbox`() = runBlocking {
        val sessionPrefs = SessionPreferences(context, passThroughProtector)
        val email = "worker@example.com"
        val password = "super-secret-master-password"
        val mk = BitwardenCrypto.deriveMasterKey(password, email, 0, 100_000)
        val stretched = BitwardenCrypto.stretchMasterKey(mk)
        mk.fill(0)
        val (protectedKey, _) = BitwardenCrypto.generateProtectedSymmetricKey(stretched)
        stretched.wipe()

        sessionPrefs.saveSession(
            session = ServerSession(
                serverUrl = "https://vault.example.workers.dev",
                email = email,
                userId = "u1",
                kdfType = 0,
                kdfIterations = 100_000,
                isDemoMode = false
            ),
            secrets = StoredSecrets(
                accessToken = "tok-1",
                refreshToken = "ref-1",
                protectedKey = protectedKey
            )
        )

        val networkMonitor = NetworkMonitor(null)
        networkMonitor.setOnlineForTesting(false)
        val repo = VaultRepository(
            vaultDao = dao,
            sessionPreferences = sessionPrefs,
            attachmentsDir = File(context.cacheDir, "test_att_${System.nanoTime()}"),
            networkMonitor = networkMonitor
        )
        assertFalse(repo.isOnline.value)
        repo.unlockVault(password).getOrThrow()

        // Create folder offline
        val folder = repo.createFolder("Trabajo").getOrThrow()
        assertTrue(folder.id.startsWith("local-folder-"))
        assertEquals(1, dao.getPendingMutations().size)

        // Create cipher offline inside that folder -> queued as CREATE_CIPHER
        val created = repo.saveCipher(
            VaultCipher(
                id = "",
                type = CipherType.LOGIN,
                folderId = folder.id,
                name = "Cloudflare",
                login = LoginData(username = "admin", password = "v1")
            ),
            isNew = true
        ).getOrThrow()
        assertTrue(created.id.startsWith("local-"))
        assertEquals(2, dao.getPendingMutations().size)

        // Update same local cipher offline -> MUST coalesce into the same CREATE_CIPHER (still 2 total mutations)
        repo.saveCipher(created.copy(name = "Cloudflare Pro"), isNew = false).getOrThrow()
        val mutationsAfterUpdate = dao.getPendingMutationsForTarget(created.id)
        assertEquals(1, mutationsAfterUpdate.size)
        assertEquals(MutationOperation.CREATE_CIPHER, mutationsAfterUpdate.first().operation)

        // Soft-delete then restore -> SOFT_DELETE_CIPHER is cancelled by restore
        repo.softDeleteCipher(created.id).getOrThrow()
        assertEquals(2, dao.getPendingMutationsForTarget(created.id).size)
        repo.restoreCipher(created.id).getOrThrow()
        assertEquals(1, dao.getPendingMutationsForTarget(created.id).size)

        // Hard-delete unpushed local cipher -> removes pending CREATE_CIPHER cleanly (0 mutations left for cipher)
        repo.hardDeleteCipher(created.id).getOrThrow()
        assertEquals(0, dao.getPendingMutationsForTarget(created.id).size)

        // Delete unpushed local folder -> removes pending CREATE_FOLDER cleanly (0 total mutations)
        repo.deleteFolder(folder.id).getOrThrow()
        assertEquals(0, dao.getPendingMutations().size)

        repo.lockVault()
        assertTrue(repo.ciphers.value.isEmpty())
        networkMonitor.dispose()
    }

    @Test
    fun `applyVaultDiff updates changed rows and handles chunked deletes above 500`() = runBlocking {
        val initialCiphers = (1..520).map { i ->
            CachedCipherEntity(
                id = "c-$i",
                type = 1,
                folderId = null,
                favorite = false,
                deletedDate = null,
                revisionDate = "2026-11-30T10:00:00Z",
                encryptedPayloadJson = "{\"v\":1}"
            )
        }
        val initialFolders = (1..3).map { i ->
            com.example.data.local.CachedFolderEntity(
                id = "f-$i",
                encryptedName = "enc-$i"
            )
        }
        dao.applyVaultDiff(
            ciphersToUpsert = initialCiphers,
            cipherIdsToDelete = emptyList(),
            foldersToUpsert = initialFolders,
            folderIdsToDelete = emptyList()
        )
        assertEquals(520, dao.getAllCiphers().size)
        assertEquals(3, dao.getAllFolders().size)

        val deleteIds = (1..510).map { "c-$it" }
        val updatedCipher = initialCiphers.last().copy(encryptedPayloadJson = "{\"v\":2}")
        val updatedFolder = initialFolders.first().copy(encryptedName = "enc-updated")

        dao.applyVaultDiff(
            ciphersToUpsert = listOf(updatedCipher),
            cipherIdsToDelete = deleteIds,
            foldersToUpsert = listOf(updatedFolder),
            folderIdsToDelete = listOf("f-3")
        )

        val remainingCiphers = dao.getAllCiphers()
        assertEquals(10, remainingCiphers.size)
        assertEquals("{\"v\":2}", remainingCiphers.first { it.id == "c-520" }.encryptedPayloadJson)

        val remainingFolders = dao.getAllFolders()
        assertEquals(2, remainingFolders.size)
        assertEquals("enc-updated", remainingFolders.first { it.id == "f-1" }.encryptedName)
    }
}
