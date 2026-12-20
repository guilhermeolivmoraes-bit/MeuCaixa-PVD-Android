package com.oliveira.meucaixa.view.common

import android.content.Context
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.model.entity.MeasureUnit
import com.oliveira.meucaixa.model.entity.Product
import com.oliveira.meucaixa.model.entity.isOutOfStock
import com.oliveira.meucaixa.model.entity.isSoldByWeight
import com.oliveira.meucaixa.model.util.format
import java.math.BigDecimal
import java.util.Locale

private val PT_BR = Locale("pt", "BR")

/** "R$ 1.234,50" */
internal fun BigDecimal?.toCurrency(): String = String.format(PT_BR, "R$ %,.2f", this ?: BigDecimal.ZERO)

/** Estoque com três casas para peso e inteiro para unidade: "Estoque: 1,250" ou "Estoque: 3". */
internal fun Context.stockLabel(product: Product): String = when {
    product.isOutOfStock -> getString(R.string.out_of_stock)
    product.isSoldByWeight -> getString(R.string.stock_value, String.format(PT_BR, "%,.3f", product.stock))
    else -> getString(R.string.stock_value, String.format(PT_BR, "%,d", product.stock.toLong()))
}

/** "1,000 kg", "900 ml" ou "30 un" */
internal fun MeasureUnit.label(quantity: Double): String = "${format(quantity)} $symbol"

/** "2" ou "1,250" */
internal fun Double.toCartQuantity(): String =
    if (this % 1.0 == 0.0) String.format(PT_BR, "%d", toLong()) else String.format(PT_BR, "%.3f", this)
