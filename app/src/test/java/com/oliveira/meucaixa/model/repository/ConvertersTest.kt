package com.oliveira.meucaixa.model.repository

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConvertersTest {

    private val converters = Converters()

    @Test
    fun `nulo permanece nulo nos dois sentidos`() {
        assertNull(converters.fromString(null))
        assertNull(converters.toString(null))
    }

    @Test
    fun `grava o valor sem alterar a escala`() {
        assertEquals("3.50", converters.toString(BigDecimal("3.50")))
        assertEquals("1.200000", converters.toString(BigDecimal("1.200000")))
    }

    @Test
    fun `ida e volta preserva valor e escala`() {
        listOf("0", "0.00", "10.50", "-4.25", "0.333333", "99999999.99").forEach { texto ->
            val original = BigDecimal(texto)
            // equals de BigDecimal compara valor e escala.
            assertEquals(original, converters.fromString(converters.toString(original)))
        }
    }

    @Test
    fun `le valores convertidos de REAL pela migracao 11 para 12`() {
        assertEquals(0, BigDecimal("3.5").compareTo(converters.fromString("3.5")))
        assertEquals(0, BigDecimal.ZERO.compareTo(converters.fromString("0.0")))
    }
}
