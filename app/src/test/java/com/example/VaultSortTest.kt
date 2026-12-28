package com.example

import com.example.data.model.CipherType
import com.example.data.model.VaultCipher
import com.example.data.model.VaultSortOrder
import com.example.ui.vaultCipherComparator
import com.example.ui.vaultCipherRecencyComparator
import org.junit.Assert.assertEquals
import org.junit.Test

/** Orden de la bóveda: más nuevo/modificado primero, sin favoritos primero. */
class VaultSortTest {

    private fun cipher(
        name: String,
        revisionDate: String = "",
        creationDate: String = "",
        favorite: Boolean = false
    ) = VaultCipher(
        id = name,
        type = CipherType.LOGIN,
        name = name,
        favorite = favorite,
        revisionDate = revisionDate,
        creationDate = creationDate
    )

    @Test
    fun `ordena por revisionDate descendente sin favoritos primero`() {
        val sorted = listOf(
            cipher("viejo favorito", revisionDate = "2026-01-01T00:00:00Z", favorite = true),
            cipher("nuevo", revisionDate = "2026-12-27T20:00:00Z"),
            cipher("medio", revisionDate = "2026-06-01T00:00:00.500Z")
        ).sortedWith(vaultCipherRecencyComparator)
        assertEquals(listOf("nuevo", "medio", "viejo favorito"), sorted.map { it.name })
    }

    @Test
    fun `fallback a creationDate y nombre como desempate`() {
        val sorted = listOf(
            cipher("sin fechas"),
            cipher("beta", revisionDate = "no-es-fecha", creationDate = "2026-12-01T00:00:00Z"),
            cipher("alfa", creationDate = "2026-12-01T00:00:00Z"),
            cipher("offset", revisionDate = "2026-12-27T14:00:00-06:00")
        ).sortedWith(vaultCipherRecencyComparator)
        assertEquals(listOf("offset", "alfa", "beta", "sin fechas"), sorted.map { it.name })
    }

    @Test
    fun `nombre A-Z y favoritos primero`() {
        val items = listOf(
            cipher("zeta", revisionDate = "2026-12-27T00:00:00Z"),
            cipher("Alfa", revisionDate = "2026-01-01T00:00:00Z", favorite = true),
            cipher("medio", revisionDate = "2026-06-01T00:00:00Z")
        )
        assertEquals(
            listOf("Alfa", "medio", "zeta"),
            items.sortedWith(vaultCipherComparator(VaultSortOrder.NAME)).map { it.name }
        )
        assertEquals(
            listOf("Alfa", "medio", "zeta"),
            items.sortedWith(vaultCipherComparator(VaultSortOrder.FAVORITES)).map { it.name }
        )
        assertEquals(
            listOf("zeta", "medio", "Alfa"),
            items.sortedWith(vaultCipherComparator(VaultSortOrder.RECENT)).map { it.name }
        )
    }
}
