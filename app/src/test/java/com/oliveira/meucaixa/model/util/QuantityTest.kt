package com.oliveira.meucaixa.model.util

import com.oliveira.meucaixa.model.entity.MeasureUnit
import com.oliveira.meucaixa.model.entity.MeasureUnit.GRAM
import com.oliveira.meucaixa.model.entity.MeasureUnit.KILOGRAM
import com.oliveira.meucaixa.model.entity.MeasureUnit.UNIT
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuantityTest {

    private fun ler(unidade: MeasureUnit, texto: String) = unidade.quantityStyle.parse(texto)

    @Test
    fun `o mesmo texto vale conforme a unidade`() {
        assertEquals(BigDecimal("1.250"), ler(KILOGRAM, "1250"))
        assertEquals(BigDecimal("1250"), ler(GRAM, "1250"))
        assertEquals(BigDecimal("1250"), ler(UNIT, "1250"))
    }

    @Test
    fun `decimal aceita virgula e ponto`() {
        listOf("12,5", "12.5").forEach { assertEquals(BigDecimal("012.5"), ler(GRAM, it)) }
        assertEquals(0, BigDecimal("0.5").compareTo(ler(GRAM, ",5")))
        assertEquals(0, BigDecimal("12").compareTo(ler(GRAM, "12,")))
    }

    @Test
    fun `texto invalido nao vira outro numero`() {
        // Ler "1,5" un como 15 dobraria o estoque sem ninguém perceber.
        listOf("", "1,5", "1.5", "-1").forEach { assertNull(it, ler(UNIT, it)) }
        listOf("", ",", "1,2,3", "1.000,5").forEach { assertNull(it, ler(GRAM, it)) }
        assertNull(ler(KILOGRAM, ""))
    }

    @Test
    fun `exibir e ler de volta preserva o valor`() {
        val casos = mapOf(
            UNIT to 30.0, GRAM to 900.0, MeasureUnit.MILLILITER to 12.5, KILOGRAM to 1234.567, MeasureUnit.LITER to 0.25
        )
        casos.forEach { (unidade, valor) ->
            assertEquals(valor, ler(unidade, unidade.format(valor))!!.toDouble(), 0.0)
        }
        assertEquals("30", UNIT.format(30.0))
        assertEquals("0,250", MeasureUnit.LITER.format(0.25))
        assertEquals("12,5", GRAM.format(12.5))
    }
}
