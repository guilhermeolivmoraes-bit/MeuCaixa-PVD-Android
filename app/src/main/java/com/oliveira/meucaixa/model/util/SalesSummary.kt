package com.oliveira.meucaixa.model.util

import com.oliveira.meucaixa.model.entity.Sale
import java.math.BigDecimal

data class SalesSummary(val total: BigDecimal, val count: Int)

fun List<Sale>.toSummary() = SalesSummary(
    total = fold(BigDecimal.ZERO) { total, sale -> total + (sale.totalPrice ?: BigDecimal.ZERO) }.toMoney(),
    count = size
)
