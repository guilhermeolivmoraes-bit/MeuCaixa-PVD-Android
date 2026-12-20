package com.oliveira.meucaixa.model.util

import com.oliveira.meucaixa.model.entity.MeasureUnit
import java.math.BigDecimal
import java.math.RoundingMode

/** Como a quantidade de uma unidade é digitada e exibida (RF06). */
enum class QuantityStyle {
    /** Inteiro simples: "30". */
    INTEGER,

    /** Decimal simples: "900" ou "12,5". */
    DECIMAL,

    /** Máscara de três casas: os dígitos "1250" valem 1,250. */
    THOUSANDTHS
}

val MeasureUnit.quantityStyle: QuantityStyle
    get() = when (this) {
        MeasureUnit.UNIT -> QuantityStyle.INTEGER
        MeasureUnit.GRAM, MeasureUnit.MILLILITER -> QuantityStyle.DECIMAL
        MeasureUnit.KILOGRAM, MeasureUnit.LITER -> QuantityStyle.THOUSANDTHS
    }

private val INTEGER_PATTERN = Regex("\\d+")
private val DECIMAL_PATTERN = Regex("\\d+([.,]\\d*)?|[.,]\\d+")

/** Interpreta o texto digitado; null se estiver vazio ou não for válido nesse estilo. */
fun QuantityStyle.parse(text: String): BigDecimal? {
    val typed = text.trim()
    return when (this) {
        QuantityStyle.INTEGER -> typed.takeIf(INTEGER_PATTERN::matches)?.let(::BigDecimal)
        QuantityStyle.DECIMAL ->
            typed.takeIf(DECIMAL_PATTERN::matches)?.let { BigDecimal("0${it.replace(',', '.')}".trimEnd('.')) }
        QuantityStyle.THOUSANDTHS ->
            typed.filter(Char::isDigit).takeIf(String::isNotEmpty)?.let { BigDecimal(it).movePointLeft(3) }
    }
}

/** Texto equivalente ao que seria digitado; [parse] o lê de volta com o mesmo valor. */
fun QuantityStyle.format(quantity: Double): String {
    val value = BigDecimal.valueOf(quantity)
    val text = when (this) {
        QuantityStyle.THOUSANDTHS -> value.setScale(3, RoundingMode.HALF_UP).toPlainString()
        QuantityStyle.INTEGER, QuantityStyle.DECIMAL -> value.stripTrailingZeros().toPlainString()
    }
    return text.replace('.', ',')
}

/** Para comparar formulários: "1.234,500" e "1234,5" têm o mesmo conteúdo; texto inválido vale como está. */
fun QuantityStyle.contentOf(text: String): Any =
    if (text.isBlank()) BigDecimal.ZERO else parse(text)?.stripTrailingZeros() ?: text

fun MeasureUnit.format(quantity: Double): String = quantityStyle.format(quantity)
