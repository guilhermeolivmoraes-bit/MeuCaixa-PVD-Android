package com.oliveira.meucaixa.model.service

import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.util.toMoney
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Custo proporcional dos insumos (RF09). A quantidade usada e a da embalagem estão sempre na
 * unidade cadastrada no insumo; não há conversão entre unidades.
 */
object RecipeCostCalculator {

    private const val INTERMEDIATE_SCALE = 10

    /** Parcela de um insumo, sem arredondar para centavos. Embalagem sem quantidade custa zero. */
    @JvmStatic
    fun ingredientCost(ingredient: Ingredient, quantityUsed: Double): BigDecimal {
        if (ingredient.packageQuantity <= 0) return BigDecimal.ZERO
        return (ingredient.packagePrice ?: BigDecimal.ZERO)
            .multiply(BigDecimal.valueOf(quantityUsed))
            .divide(
                BigDecimal.valueOf(ingredient.packageQuantity),
                INTERMEDIATE_SCALE,
                RoundingMode.HALF_UP
            )
    }

    /** Soma [baseCost] às parcelas dos insumos e só então arredonda para centavos. */
    fun totalCost(baseCost: BigDecimal, ingredientCosts: List<BigDecimal>): BigDecimal =
        ingredientCosts.fold(baseCost, BigDecimal::add).toMoney()
}
