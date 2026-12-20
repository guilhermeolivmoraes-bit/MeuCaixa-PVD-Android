package com.oliveira.meucaixa.model.entity

import com.oliveira.meucaixa.model.util.toMoney
import java.math.BigDecimal

/** Valores de um item vendido, lidos do snapshot em sale_items. */
data class SoldItemAmounts(
    val productPrice: BigDecimal?,
    val costPrice: BigDecimal?,
    val quantity: Double
)

/** Receita menos custo, somada em decimal exato e arredondada só no final (RNF08). */
fun List<SoldItemAmounts>.netProfit(): BigDecimal =
    fold(BigDecimal.ZERO) { total, item ->
        val unitProfit = (item.productPrice ?: BigDecimal.ZERO) - (item.costPrice ?: BigDecimal.ZERO)
        total + unitProfit.multiply(BigDecimal.valueOf(item.quantity))
    }.toMoney()
