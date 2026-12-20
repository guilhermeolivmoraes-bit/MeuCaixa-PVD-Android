package com.oliveira.meucaixa.model.util

import java.math.BigDecimal
import java.math.RoundingMode

private const val MONEY_SCALE = 2

/** Arredonda para centavos. Usar apenas no valor final, nunca em parcelas intermediárias (RF09). */
fun BigDecimal.toMoney(): BigDecimal = setScale(MONEY_SCALE, RoundingMode.HALF_UP)
