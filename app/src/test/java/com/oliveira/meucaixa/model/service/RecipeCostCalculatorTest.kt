package com.oliveira.meucaixa.model.service

import com.oliveira.meucaixa.model.entity.Ingredient
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class RecipeCostCalculatorTest {

    private fun insumo(preco: String?, quantidade: Double, unidade: String) = Ingredient(
        packagePrice = preco?.let(::BigDecimal),
        packageQuantity = quantidade,
        unitOfMeasure = unidade
    )

    private fun custoReceita(vararg itens: Pair<Ingredient, Double>): BigDecimal =
        RecipeCostCalculator.totalCost(
            BigDecimal.ZERO,
            itens.map { (insumo, usado) -> RecipeCostCalculator.ingredientCost(insumo, usado) }
        )

    @Test
    fun `cartela de 30 ovos usando 3 unidades`() {
        assertEquals(BigDecimal("1.80"), custoReceita(insumo("18.00", 30.0, "un") to 3.0))
    }

    @Test
    fun `oleo de 900 ml usando 100 ml nao distorce o custo`() {
        assertEquals(BigDecimal("0.80"), custoReceita(insumo("7.20", 900.0, "ml") to 100.0))
    }

    @Test
    fun `farinha de 1 kg usando 250 g em kg ou em g`() {
        assertEquals(BigDecimal("1.50"), custoReceita(insumo("6.00", 1.0, "kg") to 0.250))
        assertEquals(BigDecimal("1.50"), custoReceita(insumo("6.00", 1000.0, "g") to 250.0))
    }

    @Test
    fun `fracoes de centavo somam antes do arredondamento`() {
        // Cada parcela vale R$ 0,004: arredondadas uma a uma, dariam zero.
        val sal = insumo("2.00", 1000.0, "g")
        assertEquals(BigDecimal("0.00"), custoReceita(sal to 2.0))
        assertEquals(BigDecimal("0.01"), custoReceita(sal to 2.0, sal to 2.0, sal to 2.0))
    }

    @Test
    fun `dizima nao perde centavo no total`() {
        // 10 / 3 * 3: dividir antes e arredondar daria 9,99.
        assertEquals(BigDecimal("10.00"), custoReceita(insumo("10.00", 3.0, "un") to 3.0))
    }

    @Test
    fun `custo base entra no total com arredondamento HALF_UP`() {
        assertEquals(
            BigDecimal("2.01"),
            RecipeCostCalculator.totalCost(BigDecimal("2.00"), listOf(BigDecimal("0.005")))
        )
    }

    @Test
    fun `embalagem sem quantidade ou sem preco custa zero`() {
        assertEquals(BigDecimal("0.00"), custoReceita(insumo("5.00", 0.0, "g") to 10.0))
        assertEquals(BigDecimal("0.00"), custoReceita(insumo(null, 1.0, "kg") to 1.0))
    }
}
