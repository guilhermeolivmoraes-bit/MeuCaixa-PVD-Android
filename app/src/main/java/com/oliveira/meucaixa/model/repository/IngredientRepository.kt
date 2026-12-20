package com.oliveira.meucaixa.model.repository

import android.content.Context
import androidx.lifecycle.LiveData
import com.oliveira.meucaixa.model.dao.IngredientDao
import com.oliveira.meucaixa.model.entity.Ingredient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class IngredientRepository(private val ingredientDao: IngredientDao) {

    constructor(context: Context) : this(AppDatabase.getDatabase(context).ingredientDao())

    fun getAllIngredients(userId: Long): LiveData<List<Ingredient>> =
        ingredientDao.getAllIngredients(userId)

    suspend fun insert(ingredient: Ingredient): Long =
        withContext(Dispatchers.IO) { ingredientDao.insert(ingredient) }

    suspend fun getIngredientById(id: Long): Ingredient? =
        withContext(Dispatchers.IO) { ingredientDao.getIngredientById(id) }
}
