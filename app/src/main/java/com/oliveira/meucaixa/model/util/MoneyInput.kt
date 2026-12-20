package com.oliveira.meucaixa.model.util

import java.math.BigDecimal

/** Lê um campo com máscara de centavos: "1.234,50" e "123450" valem 1234,50. Vazio vale zero. */
fun parseMoneyInput(text: String): BigDecimal {
    val digits = text.filter(Char::isDigit)
    return if (digits.isEmpty()) BigDecimal.ZERO.toMoney() else BigDecimal(digits).movePointLeft(2)
}

/** Texto de [value] como a máscara de centavos o exibiria, sem separador de milhar. */
fun formatMoneyField(value: BigDecimal?): String =
    (value ?: BigDecimal.ZERO).toMoney().toPlainString().replace('.', ',')
