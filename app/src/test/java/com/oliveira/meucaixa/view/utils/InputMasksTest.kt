package com.oliveira.meucaixa.view.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class InputMasksTest {

    @Test
    fun `dinheiro interpreta digitos como centavos`() {
        assertEquals("0,00", formatMoneyInput(""))
        assertEquals("0,05", formatMoneyInput("5"))
        assertEquals("10,50", formatMoneyInput("10,50"))
        assertEquals("1.234,56", formatMoneyInput("R$ 1234,56"))
    }

    @Test
    fun `peso interpreta digitos como milesimos`() {
        assertEquals("0,000", formatWeightInput(""))
        assertEquals("0,250", formatWeightInput("250"))
        assertEquals("1.000,000", formatWeightInput("1000000"))
    }

    @Test
    fun `data e formatada progressivamente e limitada a oito digitos`() {
        assertEquals("", formatDateInput(""))
        assertEquals("01", formatDateInput("01"))
        assertEquals("01/0", formatDateInput("010"))
        assertEquals("01/02", formatDateInput("01/02"))
        assertEquals("01/02/2000", formatDateInput("01022000"))
        assertEquals("01/02/2000", formatDateInput("010220009"))
    }
}
