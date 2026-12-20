package com.oliveira.meucaixa.model.repository

import com.oliveira.meucaixa.model.dao.IngredientDao
import com.oliveira.meucaixa.model.entity.Ingredient
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** Uma gravação iniciada termina mesmo que o usuário saia da tela. */
class IngredientRepository(private val ingredientDao: IngredientDao) {

    fun observeIngredients(userId: Long): Flow<List<Ingredient>> =
        ingredientDao.getAllIngredients(userId)

    suspend fun getIngredientById(id: Long): Ingredient? =
        ingredientDao.getIngredientById(id)

    suspend fun isUsedInRecipe(id: Long): Boolean = ingredientDao.isUsedInRecipe(id)

    suspend fun insert(ingredient: Ingredient): Long =
        withContext(NonCancellable) { ingredientDao.insert(ingredient) }

    suspend fun update(ingredient: Ingredient) =
        withContext(NonCancellable) { ingredientDao.update(ingredient) }

    suspend fun delete(ingredient: Ingredient) =
        withContext(NonCancellable) { ingredientDao.delete(ingredient) }
}
