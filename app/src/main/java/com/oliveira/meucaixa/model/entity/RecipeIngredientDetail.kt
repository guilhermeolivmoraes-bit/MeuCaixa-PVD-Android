package com.oliveira.meucaixa.model.entity

/** Projeção do JOIN entre a receita e seus insumos; a quantidade está na unidade do insumo. */
data class RecipeIngredientDetail(
    val ingredientId: Long,
    val ingredientName: String?,
    val quantityUsed: Double
)
