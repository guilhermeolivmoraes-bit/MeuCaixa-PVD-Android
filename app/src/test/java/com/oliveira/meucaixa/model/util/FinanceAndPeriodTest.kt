package com.oliveira.meucaixa.model.util

import com.oliveira.meucaixa.model.entity.MeasureUnit
import com.oliveira.meucaixa.model.entity.SoldItemAmounts
import com.oliveira.meucaixa.model.entity.netProfit
import java.math.BigDecimal
import java.util.Calendar
import java.util.GregorianCalendar
import org.junit.Assert.assertEquals
import org.junit.Test

class FinanceAndPeriodTest {

    private fun item(preco: String?, custo: String?, quantidade: Double) =
        SoldItemAmounts(preco?.let(::BigDecimal), custo?.let(::BigDecimal), quantidade)

    @Test
    fun `lucro soma em decimal exato e arredonda so no final`() {
        // Em Double, 1,005 vira 1,00499... e arredondaria para 1,00.
        assertEquals(BigDecimal("1.01"), listOf(item("2.01", "0.00", 0.5)).netProfit())
        // 0,005 por item: arredondar antes de somar daria 0,02.
        assertEquals(BigDecimal("0.01"), List(2) { item("0.01", "0.00", 0.5) }.netProfit())
        assertEquals(BigDecimal("-1.00"), listOf(item("1.00", "2.00", 1.0)).netProfit())
    }

    @Test
    fun `lucro trata valores ausentes como zero`() {
        assertEquals(BigDecimal("0.00"), emptyList<SoldItemAmounts>().netProfit())
        assertEquals(BigDecimal("5.00"), listOf(item("5.00", null, 1.0), item(null, null, 3.0)).netProfit())
    }

    @Test
    fun `periodos comecam a meia noite e excluem o fim`() {
        val momento = GregorianCalendar(2026, Calendar.DECEMBER, 20, 10, 47, 33)
        val dia = TimePeriod.dayOf(momento)
        val mes = TimePeriod.monthOf(momento)

        assertEquals(GregorianCalendar(2026, Calendar.DECEMBER, 20).timeInMillis, dia.start)
        assertEquals(GregorianCalendar(2026, Calendar.DECEMBER, 21).timeInMillis, dia.end)
        assertEquals(GregorianCalendar(2026, Calendar.DECEMBER, 1).timeInMillis, mes.start)
        assertEquals(GregorianCalendar(2027, Calendar.JANUARY, 1).timeInMillis, mes.end)
    }

    @Test
    fun `unidade legada ou ausente e lida como kg`() {
        listOf("Kg/g", "kg", "KG", " kg ", "", null, "xícara").forEach {
            assertEquals(MeasureUnit.KILOGRAM, MeasureUnit.fromStored(it))
        }
        assertEquals(MeasureUnit.GRAM, MeasureUnit.fromStored("g"))
        assertEquals(MeasureUnit.LITER, MeasureUnit.fromStored("L"))
        assertEquals(MeasureUnit.MILLILITER, MeasureUnit.fromStored("ml"))
        assertEquals(MeasureUnit.UNIT, MeasureUnit.fromStored("un"))
    }
}
