package com.oliveira.meucaixa.model.service

import com.oliveira.meucaixa.model.entity.Ingredient
import com.oliveira.meucaixa.model.entity.MeasureUnit
import com.oliveira.meucaixa.model.repository.IngredientRepository
import kotlinx.coroutines.flow.Flow

class IngredientService(private val repository: IngredientRepository) {

    fun observeIngredients(userId: Long): Flow<List<Ingredient>> =
        repository.observeIngredients(userId)

    suspend fun getIngredientById(id: Long): Ingredient? = repository.getIngredientById(id)

    suspend fun isUsedInRecipe(id: Long): Boolean = repository.isUsedInRecipe(id)

    /**
     * Insere o insumo novo (id zero) ou atualiza o existente.
     *
     * @throws BusinessRuleException se a unidade mudar com o insumo em uso: a quantidade da receita
     * passaria a valer em outra unidade, sem conversão (RF06).
     */
    suspend fun save(ingredient: Ingredient) {
        if (ingredient.id == 0L) {
            repository.insert(ingredient)
            return
        }
        val stored = repository.getIngredientById(ingredient.id)
        val isUnitChanging = stored != null &&
            MeasureUnit.fromStored(stored.unitOfMeasure) != MeasureUnit.fromStored(ingredient.unitOfMeasure)
        if (isUnitChanging && repository.isUsedInRecipe(ingredient.id)) {
            throw BusinessRuleException(UNIT_LOCKED_MESSAGE)
        }
        repository.update(ingredient)
    }

    suspend fun delete(ingredient: Ingredient) = repository.delete(ingredient)

    private companion object {
        const val UNIT_LOCKED_MESSAGE = "Remova o insumo das receitas para mudar a unidade"
    }
}
