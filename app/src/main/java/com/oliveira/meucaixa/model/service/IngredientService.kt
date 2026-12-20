package com.oliveira.meucaixa.model.service

import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.repository.IngredientRepository
import kotlinx.coroutines.flow.Flow

class IngredientService(private val repository: IngredientRepository) {

    fun observeIngredients(userId: Long): Flow<List<Ingredient>> =
        repository.observeIngredients(userId)

    suspend fun getIngredientById(id: Long): Ingredient? = repository.getIngredientById(id)

    /** Insere o insumo novo (id zero) ou atualiza o existente. */
    suspend fun save(ingredient: Ingredient) {
        if (ingredient.id == 0L) repository.insert(ingredient) else repository.update(ingredient)
    }

    suspend fun delete(ingredient: Ingredient) = repository.delete(ingredient)
}
