package com.oliveira.meucaixa.model.entity

/** Valores de products.unit_type gravados desde a primeira versão; mudar o texto exigiria migração. */
object ProductUnit {
    const val EACH = "un"
    const val WEIGHT = "kg/g"
}

val Product.isSoldByWeight: Boolean
    get() = ProductUnit.WEIGHT.equals(unitType, ignoreCase = true)

val Product.isOutOfStock: Boolean
    get() = stock <= 0
