package com.oliveira.meucaixa.view.common

import java.math.BigDecimal
import java.util.Locale

private val PT_BR = Locale("pt", "BR")

/** "R$ 1.234,50" */
internal fun BigDecimal?.toCurrency(): String = String.format(PT_BR, "R$ %,.2f", this ?: BigDecimal.ZERO)
