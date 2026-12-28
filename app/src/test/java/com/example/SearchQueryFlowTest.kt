package com.example

import com.example.ui.immediateAndDebouncedQuery
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Regresión: la lupa no buscaba porque el campo de texto (controlado)
 * recibía solo la query debounced y revertía cada carácter tecleado.
 * La query inmediata debe llegar al instante; la debounced, a los 110 ms.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchQueryFlowTest {

    @Test
    fun `query inmediata llega sin esperar el debounce y la debounced filtra despues`() = runTest {
        val source = MutableStateFlow("")
        val emissions = mutableListOf<Pair<String, String>>()
        val job = launch { immediateAndDebouncedQuery(source).collect { emissions.add(it) } }
        runCurrent()
        assertEquals(listOf("" to ""), emissions)

        source.value = "g"
        runCurrent()
        // El campo ya muestra "g" aunque el filtrado sigue con "".
        assertEquals("g" to "", emissions.last())

        source.value = "gi"
        runCurrent()
        assertEquals("gi" to "", emissions.last())

        advanceTimeBy(110)
        runCurrent()
        assertEquals("gi" to "gi", emissions.last())

        // Limpiar (X) es inmediato también para el filtrado.
        source.value = ""
        runCurrent()
        assertEquals("" to "", emissions.last())

        job.cancel()
    }
}
